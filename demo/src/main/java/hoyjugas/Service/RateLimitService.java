package hoyjugas.Service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import hoyjugas.Exception.RateLimitExceededException;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.ConsumptionProbe;
import io.github.bucket4j.EstimationProbe;
import org.springframework.stereotype.Service;
import java.time.Duration;
import java.util.Locale;

/**
 * Rate limiting en memoria (una sola instancia). Si algun dia hay varias instancias,
 * los buckets tienen que pasar a Redis o a la base (Bucket4j lo soporta).
 */
@Service
public class RateLimitService {

    // El %s del mensaje se reemplaza por el tiempo de espera ("3 minutos", "unos segundos")
    public record Rule(int capacity, Duration period, String message) {}

    public static final Rule LOGIN_IP = new Rule(30, Duration.ofMinutes(15),
            "Hiciste demasiados intentos de ingreso desde esta conexión. Probá de nuevo en %s.");
    public static final Rule LOGIN_FAILURES = new Rule(5, Duration.ofMinutes(10),
            "Demasiados intentos fallidos. Esperá %s o usá \"Olvidé mi contraseña\".");
    public static final Rule FORGOT_EMAIL = new Rule(5, Duration.ofHours(1),
            "Pediste demasiados mails de recuperación. Probá de nuevo en %s.");
    public static final Rule FORGOT_IP = new Rule(15, Duration.ofHours(1),
            "Pediste demasiados mails de recuperación. Probá de nuevo en %s.");
    public static final Rule RESET_IP = new Rule(10, Duration.ofMinutes(15),
            "Hiciste demasiados intentos. Probá de nuevo en %s.");
    public static final Rule REGISTER_IP = new Rule(10, Duration.ofHours(1),
            "Se crearon demasiadas cuentas desde esta conexión. Probá de nuevo en %s.");
    public static final Rule SOCIAL_IP = new Rule(30, Duration.ofMinutes(1),
            "Hiciste demasiados intentos de ingreso. Probá de nuevo en %s.");
    public static final Rule PUBLIC_READ_IP = new Rule(120, Duration.ofMinutes(1),
            "Hiciste demasiadas solicitudes. Probá de nuevo en %s.");
    public static final Rule BOOKING_USER = new Rule(10, Duration.ofMinutes(1),
            "Estás reservando demasiado rápido. Probá de nuevo en %s.");

    // Los buckets inactivos se descartan solos
    private final Cache<String, Bucket> buckets = Caffeine.newBuilder()
            .expireAfterAccess(Duration.ofHours(2))
            .maximumSize(200_000)
            .build();

    private Bucket bucket(String key, Rule rule) {
        return buckets.get(key, k -> Bucket.builder()
                .addLimit(limit -> limit.capacity(rule.capacity())
                        .refillIntervally(rule.capacity(), rule.period()))
                .build());
    }

    /** Gasta 1 intento; si no quedan, lanza 429. */
    public void consume(String key, Rule rule) {
        ConsumptionProbe probe = bucket(key, rule).tryConsumeAndReturnRemaining(1);
        if (!probe.isConsumed()) {
            throw exceeded(rule, probe.getNanosToWaitForRefill());
        }
    }

    /** Verifica que queden intentos sin gastar ninguno (para contar solo los fallos). */
    public void assertAvailable(String key, Rule rule) {
        EstimationProbe probe = bucket(key, rule).estimateAbilityToConsume(1);
        if (!probe.canBeConsumed()) {
            throw exceeded(rule, probe.getNanosToWaitForRefill());
        }
    }

    public void registerFailure(String key, Rule rule) {
        bucket(key, rule).tryConsume(1);
    }

    public void reset(String key) {
        buckets.invalidate(key);
    }

    public static String normalizeEmail(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }

    private RateLimitExceededException exceeded(Rule rule, long nanosToWait) {
        long seconds = Math.max(1, (long) Math.ceil(nanosToWait / 1_000_000_000.0));
        return new RateLimitExceededException(String.format(rule.message(), waitText(seconds)), seconds);
    }

    static String waitText(long seconds) {
        if (seconds < 60) {
            return "unos segundos";
        }
        long minutes = (long) Math.ceil(seconds / 60.0);
        if (minutes < 60) {
            return minutes == 1 ? "1 minuto" : minutes + " minutos";
        }
        long hours = (long) Math.ceil(minutes / 60.0);
        return hours == 1 ? "1 hora" : hours + " horas";
    }
}
