package hoyjugas.Service;

import hoyjugas.DTO.User.LoginResponseDTO;
import hoyjugas.DTO.User.SocialLoginResult;
import hoyjugas.DTO.User.SocialProfile;
import hoyjugas.Enum.AuthProvider;
import hoyjugas.Enum.Role;
import hoyjugas.Model.User;
import hoyjugas.Model.UserIdentity;
import hoyjugas.Repository.UserIdentityRepository;
import hoyjugas.Repository.UserRepository;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.SecretKey;
import java.util.Date;
import java.util.function.Supplier;

@Slf4j
@Service
@RequiredArgsConstructor
public class SocialAuthService {

    private final UserRepository userRepository;
    private final UserIdentityRepository identityRepository;
    private final GoogleTokenVerifier googleTokenVerifier;
    private final AuthService authService;
    private final FacebookTokenVerifier facebookTokenVerifier;
    private final SecretKey key;
    private final PlatformTransactionManager transactionManager;

    private static final String FB_SIGNUP_PURPOSE = "FB_SIGNUP";
    private static final long FB_SIGNUP_TTL_MS = 10 * 60 * 1000L;

    public LoginResponseDTO loginWithGoogle(String idToken) {
        // la verificacion contra Google va FUERA de la transaccion (no se retiene la conexion a la base mientras se espera la red)
        SocialProfile profile = googleTokenVerifier.verify(idToken);
        return inTransactionWithRetry(() -> loginOrCreate(AuthProvider.GOOGLE, profile));
    }

    public SocialLoginResult loginWithFacebook(String accessToken) {
        SocialProfile profile = facebookTokenVerifier.verify(accessToken);
        return inTransactionWithRetry(() -> {
            boolean known = identityRepository
                    .findByProviderAndProviderUserId(AuthProvider.FACEBOOK, profile.providerUserId())
                    .isPresent();
            if (!known && (profile.email() == null || profile.email().isBlank())) {
                // Facebook no nos dio el mail: se lo pedimos a la persona en un segundo paso
                return new SocialLoginResult(null, createFacebookSignupToken(profile));
            }
            return new SocialLoginResult(loginOrCreate(AuthProvider.FACEBOOK, profile), null);
        });
    }

    public LoginResponseDTO completeFacebookSignup(String signupToken, String email) {
        Claims claims = parseFacebookSignupToken(signupToken);
        SocialProfile profile = new SocialProfile(
                claims.get("fbId", String.class),
                email.trim(),
                claims.get("name", String.class),
                false
        );
        return inTransactionWithRetry(() -> loginOrCreate(AuthProvider.FACEBOOK, profile));
    }

    /**
     * Si dos requests identicas llegan casi juntas (doble clic, reintento), las dos pueden intentar crear el
     * mismo usuario/identidad y una choca con el UNIQUE de la base. Se reintenta UNA vez en una transaccion
     * nueva: ahora el registro ya existe y simplemente se hace login.
     */
    private <T> T inTransactionWithRetry(Supplier<T> action) {
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        try {
            return template.execute(status -> action.get());
        } catch (DataIntegrityViolationException e) {
            return template.execute(status -> action.get());
        }
    }

    private String createFacebookSignupToken(SocialProfile profile) {
        // subject que no es un email: el JwtAuthFilter lo ignora si alguien lo manda como sesion
        return Jwts.builder()
                .setSubject("fb-signup")
                .claim("purpose", FB_SIGNUP_PURPOSE)
                .claim("fbId", profile.providerUserId())
                .claim("name", profile.name())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + FB_SIGNUP_TTL_MS))
                .signWith(key, SignatureAlgorithm.HS512)
                .compact();
    }

    private Claims parseFacebookSignupToken(String token) {
        try {
            Claims claims = Jwts.parser()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();
            if (!FB_SIGNUP_PURPOSE.equals(claims.get("purpose", String.class))) {
                throw new JwtException("purpose invalido");
            }
            return claims;
        } catch (JwtException | IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "El registro con Facebook venció, volvé a intentarlo");
        }
    }

    private LoginResponseDTO loginOrCreate(AuthProvider provider, SocialProfile profile) {
        User user = identityRepository
                .findByProviderAndProviderUserId(provider, profile.providerUserId())
                .map(UserIdentity::getUser)
                .orElseGet(() -> linkOrCreateUser(provider, profile));

        if (!user.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Tu cuenta ha sido dada de baja, si piensas que es un error, comunicate con el complejo");
        }
        String token = authService.generateToken(user);
        return new LoginResponseDTO(token, user.getEmail(), user.getName(), user.getRole().name(), user.isProfileComplete());
    }

    private User linkOrCreateUser(AuthProvider provider, SocialProfile profile) {
        if (profile.email() == null || profile.email().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No pudimos obtener tu email desde " + provider.getDisplayName());
        }
        User user = userRepository.findByEmail(profile.email()).orElse(null);
        if (user != null) {
            if (!profile.emailVerified()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Ya existe una cuenta con ese email, ingresá con tu contraseña o con Google");
            }
            if (identityRepository.existsByUserIdAndProvider(user.getId(), provider)) {
                // la cuenta ya tiene OTRA cuenta de este proveedor vinculada
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Ese email ya está vinculado a otra cuenta de " + provider.getDisplayName());
            }
            // El registro con contraseña no verifica el email: pudo haberlo hecho otra persona. El proveedor si lo
            // verifico, asi que la contraseña anterior deja de valer (se crea otra con "Olvidé mi contraseña").
            // Empleados y admins la conservan: esas cuentas las da de alta el complejo.
            if (user.getRole() == Role.USER && user.hasPassword()) {
                user.setPassword(null);
                user = userRepository.save(user);
                log.info("Usuario {} vinculó {}: se anuló la contraseña previa.", user.getId(), provider.getDisplayName());
            }
        } else {
            user = userRepository.save(User.fromSocialLogin(resolveName(profile), profile.email()));
        }
        identityRepository.save(UserIdentity.of(user, provider, profile.providerUserId()));
        return user;
    }

    private String resolveName(SocialProfile profile) {
        if (profile.name() != null && !profile.name().isBlank()) {
            return profile.name().trim();
        }
        return profile.email().substring(0, profile.email().indexOf('@'));
    }
}
