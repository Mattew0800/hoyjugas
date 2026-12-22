package hoyjugas.Config;

import hoyjugas.Exception.RateLimitExceededException;
import hoyjugas.Service.RateLimitService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Set;

/**
 * Limites por IP para los endpoints publicos. Se registra en SecurityConfig DESPUES del CorsFilter,
 * asi la respuesta 429 lleva los headers CORS y el front puede leerla.
 * Los limites por email (login, forgot-password) estan en AuthController, porque necesitan el body.
 */
public class RateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> SOCIAL_PATHS = Set.of(
            "/auth/google", "/auth/facebook", "/auth/facebook/complete");

    private static final Set<String> PUBLIC_READ_PATHS = Set.of(
            "/bookings/schedule",
            "/bookings/available-slots-today",
            "/complex-schedule/get-all",
            "/bookings/spaces-card",
            "/bookings/space-card",
            "/bookings/availability",
            "/bookings/get-terms",
            "/bookings/availability-next-30-days",
            "/bookings/get-deposit-value",
            "/bookings/is-on-vacation");

    private final RateLimitService rateLimitService;

    public RateLimitFilter(RateLimitService rateLimitService) {
        this.rateLimitService = rateLimitService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        // El preflight de CORS no cuenta
        if (!"OPTIONS".equalsIgnoreCase(request.getMethod())) {
            try {
                apply(pathOf(request), ClientIp.of(request));
            } catch (RateLimitExceededException e) {
                response.setStatus(429);
                response.setHeader("Retry-After", String.valueOf(e.getRetryAfterSeconds()));
                response.setContentType("text/plain;charset=UTF-8");
                response.getOutputStream().write(e.getMessage().getBytes(StandardCharsets.UTF_8));
                return;
            }
        }
        chain.doFilter(request, response);
    }

    private void apply(String path, String ip) {
        if ("/auth/login".equals(path)) {
            rateLimitService.consume("login-ip:" + ip, RateLimitService.LOGIN_IP);
        } else if ("/auth/register".equals(path)) {
            rateLimitService.consume("register-ip:" + ip, RateLimitService.REGISTER_IP);
        } else if ("/auth/reset-password".equals(path)) {
            rateLimitService.consume("reset-ip:" + ip, RateLimitService.RESET_IP);
        } else if ("/auth/forgot-password".equals(path)) {
            rateLimitService.consume("forgot-ip:" + ip, RateLimitService.FORGOT_IP);
        } else if (SOCIAL_PATHS.contains(path)) {
            rateLimitService.consume("social-ip:" + ip, RateLimitService.SOCIAL_IP);
        } else if (PUBLIC_READ_PATHS.contains(path)) {
            rateLimitService.consume("public-read-ip:" + ip, RateLimitService.PUBLIC_READ_IP);
        }
    }

    // getServletPath ya viene decodificado y sin el context-path (/hoyjugas), igual que lo ve Spring MVC.
    // Con getRequestURI (crudo), /auth/%67oogle llegaba al controller pero esquivaba el limite.
    private String pathOf(HttpServletRequest request) {
        String pathInfo = request.getPathInfo();
        return pathInfo == null ? request.getServletPath() : request.getServletPath() + pathInfo;
    }
}
