package hoyjugas.Controller;

import hoyjugas.Config.UserDetailsImpl;
import hoyjugas.DTO.Login.ResetPasswordRequestDTO;
import hoyjugas.DTO.Login.UserResponseDTO;
import hoyjugas.DTO.User.*;
import hoyjugas.Service.AuthService;
import hoyjugas.Config.ClientIp;
import hoyjugas.Service.PasswordResetService;
import hoyjugas.Service.RateLimitService;
import hoyjugas.Service.SocialAuthService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import java.util.Map;

import java.util.List;

@RestController
@RequestMapping("/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;
    private final SocialAuthService socialAuthService;
    private final RateLimitService rateLimitService;

    @PostMapping("/register")
    public ResponseEntity<LoginResponseDTO> register(@Valid @RequestBody RegisterRequestDTO request,HttpServletResponse response) {
        LoginResponseDTO result = authService.registerUser(request);
        authService.setAuthCookie(response, result.getToken());
        result.setToken(null);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PostMapping("/google")
    public ResponseEntity<LoginResponseDTO> googleLogin(@Valid @RequestBody GoogleLoginRequestDTO request, HttpServletResponse response) {
        LoginResponseDTO result = socialAuthService.loginWithGoogle(request.getIdToken());
        authService.setAuthCookie(response, result.getToken());
        result.setToken(null);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/facebook")
    public ResponseEntity<?> facebookLogin(@Valid @RequestBody FacebookLoginRequestDTO request, HttpServletResponse response) {
        SocialLoginResult result = socialAuthService.loginWithFacebook(request.getAccessToken());
        if (result.login() == null) {
            return ResponseEntity.accepted().body(Map.of("needsEmail", true, "signupToken", result.signupToken()));
        }
        LoginResponseDTO login = result.login();
        authService.setAuthCookie(response, login.getToken());
        login.setToken(null);
        return ResponseEntity.ok(login);
    }

    @PostMapping("/facebook/complete")
    public ResponseEntity<LoginResponseDTO> facebookComplete(@Valid @RequestBody FacebookCompleteRequestDTO request, HttpServletResponse response) {
        LoginResponseDTO result = socialAuthService.completeFacebookSignup(request.getSignupToken(), request.getEmail());
        authService.setAuthCookie(response, result.getToken());
        result.setToken(null);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/register-employee")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeCreatedDTO> registerEmployee(@Valid @RequestBody RegisterRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerEmployee(request));
    }

    @PostMapping("/get-employee")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeDetailDTO> getEmployee(@Valid @RequestBody ClientIdRequestDTO dto) {
        return ResponseEntity.ok(authService.getEmployeeById(dto.getId()));
    }

    @PostMapping("/edit-employee")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<UserResponseDTO> updateEmployee(@Valid @RequestBody UpdateEmployeeRequestDTO dto,@AuthenticationPrincipal UserDetailsImpl me) {
        return ResponseEntity.ok(authService.updateEmployee(dto,me.getId()));
    }

    @PostMapping("/promote-to-employee")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?> promoteToEmployee(@Valid @RequestBody EmailRequestDTO dto) {
        authService.promoteToEmployee(dto.getEmail());
        return ResponseEntity.ok(Map.of("message", "Empleado promocionado correctamente!"));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody @Valid EmailRequestDTO request) {
        // Se cuenta por email exista o no, asi el limite no revela que cuentas estan registradas
        rateLimitService.consume("forgot-email:" + RateLimitService.normalizeEmail(request.getEmail()),
                RateLimitService.FORGOT_EMAIL);
        passwordResetService.sendResetLink(request.getEmail());
        return ResponseEntity.ok("Si el email existe, se envió un link de recuperación. Revisá también la carpeta de spam.");
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody @Valid ResetPasswordRequestDTO request) {
        passwordResetService.resetPassword(request.getToken(), request.getNewPassword());
        return ResponseEntity.ok("Contraseña actualizada correctamente");
    }

    @PostMapping("/register-admin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeCreatedDTO> registerAdmin(@Valid @RequestBody RegisterRequestDTO request) {
        EmployeeCreatedDTO result = authService.registerAdmin(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }

    @PutMapping("/update-pin")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<EmployeeCreatedDTO>updatePin(@Valid @RequestBody UpdatePinRequestDTO dto, @AuthenticationPrincipal UserDetailsImpl me){
        return ResponseEntity.ok(authService.updatePin(dto.getId(), dto.getPin(),me.getId()));
    }

    @PutMapping("/dismiss-employee")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?>dismiss(@Valid @RequestBody ClientIdRequestDTO dto, @AuthenticationPrincipal UserDetailsImpl me){
        authService.dismissEmployee(dto.getId(),me.getId());
        return ResponseEntity.ok(Map.of("message", "Empleado dado de baja correctamente"));
    }

    @GetMapping("/clients")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<List<UserResponseDTO>> getClients(@RequestParam(required = false) Boolean enabled) {
        return ResponseEntity.ok(authService.getClients(enabled));
    }

    @GetMapping("/view-current-staff")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<EmployeeCardDTO>> viewActiveStaff(){
        return ResponseEntity.ok(authService.viewActiveStaff());
    }

    @GetMapping("/view-history-staff")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<EmployeeCardDTO>> viewHistoryStaff(){
        return ResponseEntity.ok(authService.viewStaff());
    }

    @PutMapping("/deactivate-user")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?>deactivateUser(@Valid @RequestBody ClientIdRequestDTO dto,@AuthenticationPrincipal UserDetailsImpl me){
        authService.deactivateUser(dto.getId(),me.getId());
        return ResponseEntity.ok(Map.of("message", "Usuario dado de baja correctamente"));
    }

    @PutMapping("/activate-user")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?>activateUser(@Valid @RequestBody ClientIdRequestDTO dto,@AuthenticationPrincipal UserDetailsImpl me){
        authService.activateUser(dto.getId(),me.getId());
        return ResponseEntity.ok(Map.of("message", "Usuario dado de alta correctamente"));
    }

    @PutMapping("/rehire-employee")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<?>rehireEmployee(@Valid @RequestBody ClientIdRequestDTO dto,@AuthenticationPrincipal UserDetailsImpl me){
        authService.rehireEmployee(dto.getId(),me.getId());
        return ResponseEntity.ok(Map.of("message", "Empleado dado de alta correctamente"));
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponseDTO> login(@Valid @RequestBody LoginRequestDTO request,
                                                  HttpServletRequest httpRequest, HttpServletResponse response) {
        // Se cuentan solo los intentos fallidos (contraseña o email incorrectos), por email + IP.
        // Un bloqueo solo por email dejaria que cualquiera bloquee la cuenta de otra persona.
        String failKey = "login-fail:" + RateLimitService.normalizeEmail(request.getEmail())
                + "|" + ClientIp.of(httpRequest);
        rateLimitService.assertAvailable(failKey, RateLimitService.LOGIN_FAILURES);
        LoginResponseDTO result;
        try {
            result = authService.login(request);
        } catch (ResponseStatusException e) {
            if (e.getStatusCode().value() == HttpStatus.UNAUTHORIZED.value()) {
                rateLimitService.registerFailure(failKey, RateLimitService.LOGIN_FAILURES);
            }
            throw e;
        }
        rateLimitService.reset(failKey);
        authService.setAuthCookie(response, result.getToken());
        result.setToken(null);
        return ResponseEntity.ok(result);
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletResponse response) {
        Cookie cookie = new Cookie("authToken", null);
        cookie.setHttpOnly(true);
        cookie.setSecure(false);
        cookie.setPath("/");
        cookie.setMaxAge(0);
        response.addCookie(cookie);
        return ResponseEntity.ok(Map.of("message","Sesión cerrada"));
    }
}