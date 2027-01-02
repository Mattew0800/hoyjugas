package hoyjugas.Service;

import hoyjugas.DTO.Login.UserResponseDTO;
import hoyjugas.DTO.User.*;
import hoyjugas.Enum.Role;
import hoyjugas.Model.UserIdentity;
import hoyjugas.Repository.UserIdentityRepository;
import hoyjugas.Model.User;
import hoyjugas.Repository.UserRepository;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.SignatureAlgorithm;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.security.Key;
import java.security.SecureRandom;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final UserIdentityRepository userIdentityRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final Key key;
    private final long jwtExpirationMs;
    private final AccountBalanceService accountBalanceService;
    @Value("${app.cookie.secure:false}")
    private boolean cookieSecure;

    public AuthService(UserRepository userRepository, UserIdentityRepository userIdentityRepository, Key key, BCryptPasswordEncoder passwordEncoder, @Value("${jwt.expiration}") long jwtExpirationMs, AccountBalanceService accountBalanceService) {
        this.userRepository = userRepository;
        this.userIdentityRepository = userIdentityRepository;
        this.passwordEncoder = passwordEncoder;
        this.key = key;
        this.jwtExpirationMs = jwtExpirationMs;
        this.accountBalanceService = accountBalanceService;
    }

    @Transactional(readOnly = true)
    public LoginResponseDTO login(LoginRequestDTO request) {
        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Correo o contraseña incorrectos"));
        if (!user.isEnabled()){
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tu cuenta ha sido dada de baja, si piensas que es un error, comunicate con el complejo");
        }
        if (!user.hasPassword()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, noPasswordMessage(user));
        }
        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Correo o contraseña incorrectos");
        }
        String token = generateToken(user);
        return new LoginResponseDTO(token, user.getEmail(), user.getName(),user.getRole().name(), user.isProfileComplete());
    }

    private String providersOf(User user) {
        return userIdentityRepository.findByUserId(user.getId()).stream()
                .map(UserIdentity::getProvider)
                .map(p -> p.getDisplayName())
                .distinct()
                .collect(Collectors.joining(" o "));
    }

    private String noPasswordMessage(User user) {
        String providers = providersOf(user);
        if (providers.isEmpty()) {
            return "Correo o contraseña incorrectos";
        }
        return "Esta cuenta no tiene contraseña. Ingresá con " + providers
                + " o usá \"Olvidé mi contraseña\" para crear una.";
    }

    @Transactional
    public LoginResponseDTO registerUser(RegisterRequestDTO request) {
        User user = createUser(request, Role.USER, false, null);
        String token = generateToken(user);
        return new LoginResponseDTO(token, user.getEmail(), user.getName(),user.getRole().name(), user.isProfileComplete());
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmployeeCreatedDTO registerEmployee(RegisterRequestDTO request) {
        if (userRepository.existsByEmail(request.getEmail())) {
            return promoteToEmployee(request.getEmail());
        }
        String rawPin = generateRawPin();
        User user = createUser(request, Role.EMPLOYEE, true, rawPin);
        return new EmployeeCreatedDTO(user, rawPin);
    }

    // Bloquea al cliente igual que las altas de turnos: si hay una en curso la espera y la ve al validar la cuenta
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public EmployeeCreatedDTO promoteToEmployee(String email) {
        User user = userRepository.findByEmailForUpdate(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Email no encontrado"));
        if (user.getRole() == Role.EMPLOYEE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El usuario ya es empleado");
        }
        if (user.getRole() == Role.ADMIN) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese email pertenece a un administrador");
        }
        accountBalanceService.validateNoOpenAccount(user.getId());
        String rawPin = generateRawPin();
        user.setRole(Role.EMPLOYEE);
        user.setPin(passwordEncoder.encode(rawPin));
        User savedUser = userRepository.save(user);
        return new EmployeeCreatedDTO(savedUser, rawPin);
    }

    @Transactional
    public EmployeeCreatedDTO updatePin(Long id, String pin, Long requesterId) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe"));
        boolean isEmployee = user.getRole() == Role.EMPLOYEE;
        boolean isAdminUpdatingSelf = user.getRole() == Role.ADMIN && requesterId.equals(user.getId());
        if (!isEmployee && !isAdminUpdatingSelf) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No puede modificar el PIN de otro admin o de un usuario sin PIN");
        }if (isPinAlreadyInUse(pin, user.getId())){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese PIN ya está en uso por otro usuario");
        }
        user.setPin(passwordEncoder.encode(pin));
        User savedUser = userRepository.save(user);
        return new EmployeeCreatedDTO(savedUser, pin);
    }

    private boolean isPinAlreadyInUse(String rawPin, Long excludeUserId) {
        List<User> usersWithPin = userRepository.findAllByPinIsNotNull();
        return usersWithPin.stream()
                .filter(u -> !u.getId().equals(excludeUserId))
                .anyMatch(u -> passwordEncoder.matches(rawPin, u.getPin()));
    }

    @Transactional
    public void dismissEmployee(Long id, Long requesterId) {
        User employee=userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El empleado no existe"));
        User admin=userRepository.findById(requesterId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El empleado no existe"));
        if(admin.getRole() == Role.ADMIN&&employee.getRole() == Role.EMPLOYEE&&employee.isEnabled()) {
            employee.setEnabled(false);
            userRepository.save(employee);
        } else if(!employee.isEnabled()){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este empleado ya ha sido dado de baja");
        }else throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No podes dar de baja a este empleado debido a que es un admin");
    }

    @Transactional
    public void rehireEmployee(Long id, Long requesterId) {
        User employee=userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El empleado no existe"));
        User admin=userRepository.findById(requesterId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El empleado no existe"));
        if(admin.getRole() == Role.ADMIN&&employee.getRole() == Role.EMPLOYEE&&!employee.isEnabled()) {
            employee.setEnabled(true);
            userRepository.save(employee);
        } else if(employee.isEnabled()){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este empleado ya ha sido dado de alta");
        }else throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No podes dar de alta a este Empleado");
    }

    @Transactional
    public void deactivateUser(Long id, Long requesterId) {
        User user=userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe"));
        User admin=userRepository.findById(requesterId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe"));
        if(admin.getRole() == Role.ADMIN&&user.getRole() == Role.USER&&user.isEnabled()) {
            user.setEnabled(false);
            userRepository.save(user);
        }else if(!user.isEnabled()){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este usuario ya ha sido dado de baja");
        }
        else throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No podes dar de baja a este usuario");
    }

    @Transactional
    public void activateUser(Long id, Long requesterId) {
        User user=userRepository.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe"));
        User admin=userRepository.findById(requesterId).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "El usuario no existe"));
        if(admin.getRole() == Role.ADMIN&&user.getRole() == Role.USER&&!user.isEnabled()) {
            user.setEnabled(true);
            userRepository.save(user);
        }else if(user.isEnabled()){
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Este usuario ya ha sido dado de alta");
        }
        else throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No podes dar de alta a este usuario");
    }

    @Transactional
    public EmployeeCreatedDTO registerAdmin(RegisterRequestDTO request) {
        String rawPin = generateRawPin();
        User user = createUser(request, Role.ADMIN, true, rawPin);
        return new EmployeeCreatedDTO(user,rawPin);
    }

    private User createUser(RegisterRequestDTO request, Role role, boolean hasPin, String rawPin) {
        Optional<User> existingByEmail = userRepository.findByEmail(request.getEmail());
        if (existingByEmail.isPresent()) {
            String message = "Ese mail ya pertenece a una cuenta";
            if (!existingByEmail.get().hasPassword()) {
                String providers = providersOf(existingByEmail.get());
                if (!providers.isEmpty()) {
                    message = "Ese mail ya está registrado con " + providers + ", ingresá con ese método";
                }
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, message);
        }
        String formattedPhone="+549" + request.getPhone();
        if (userRepository.existsByPhone(formattedPhone)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese telefono ya pertenece a una cuenta");
        }
        if (userRepository.existsByDni(request.getDni())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese DNI ya pertenece a una cuenta");
        }
        User user = User.fromRegisterDTO(request, passwordEncoder);
        user.setEnabled(true);
        user.setRole(role);
        if (hasPin && rawPin != null) {
            user.setPin(passwordEncoder.encode(rawPin));
        }
        return userRepository.save(user);
    }

    private static final SecureRandom RANDOM = new SecureRandom();

    private String generateRawPin() {
        List<String> existingPins = userRepository.findAllPinHashes();
        String rawPin;
        boolean isUnique;
        do {
            int number = RANDOM.nextInt(10000);
            rawPin = String.format("%04d", number);
            final String candidate = rawPin;
            isUnique = existingPins.stream().noneMatch(hash -> passwordEncoder.matches(candidate, hash));
        } while (!isUnique);
        return rawPin;
    }

    public String generateToken(User user) {
        var tokenBuilder = Jwts.builder()
                .setSubject(user.getEmail())
                .claim("name", user.getName())
                .claim("role", user.getRole().name())
                .claim("ver", user.getTokenVersion())
                .setIssuedAt(new Date())
                .signWith(key, SignatureAlgorithm.HS512);
        if (jwtExpirationMs > 0) {
            tokenBuilder.setExpiration(new Date(System.currentTimeMillis() + jwtExpirationMs));
        }
        return tokenBuilder.compact();
    }

    public void setAuthCookie(HttpServletResponse response, String token) {
        Cookie cookie = new Cookie("authToken", token);
        cookie.setHttpOnly(false);
        cookie.setSecure(cookieSecure);//cambiar en prod
        cookie.setPath("/");
        cookie.setMaxAge(86400);
        response.addCookie(cookie);
    }

    public List<EmployeeCardDTO> viewStaff() {
        return userRepository.findByRoleIn(List.of(Role.EMPLOYEE, Role.ADMIN)).stream()
                .map(u -> new EmployeeCardDTO(u.getId(),u.getName(),u.getEmail(), u.getPhone(),u.getRole(),u.isEnabled()))
                .collect(Collectors.toList());
    }

    public List<EmployeeCardDTO> viewActiveStaff() {
        return userRepository.findByRoleInAndEnabledTrue(List.of(Role.EMPLOYEE, Role.ADMIN)).stream()
                .map(u -> new EmployeeCardDTO(
                        u.getId(),
                        u.getName(),
                        u.getEmail(),
                        u.getPhone(),
                        u.getRole(),
                        u.isEnabled()
                ))
                .collect(Collectors.toList());
    }

    @Transactional
    public UserResponseDTO updateEmployee(UpdateEmployeeRequestDTO dto,Long requesterId) {
        User employee = userRepository.findById(dto.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empleado no encontrado"));
        User requester =userRepository.findById(requesterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empleado no encontrado"));
        if (!employee.getRole().equals(Role.EMPLOYEE) && !requester.getId().equals(employee.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No podés editar los datos de este usuario");
        }
        String password=dto.getPassword();
        if(password!=null) {
            if(passwordEncoder.matches(password, employee.getPassword())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "La contraseña nueva no puede ser igual a la actual");
            }
            employee.setPassword(passwordEncoder.encode(password));
            employee.revokeSessions();
        }
        if (dto.getName() != null) employee.setName(dto.getName());
        String formattedPhone="+549" + dto.getPhone();
        if (dto.getPhone() != null && !formattedPhone.equals(employee.getPhone())) {
            if (userRepository.existsByPhoneAndIdNot(formattedPhone, employee.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un usuario con ese teléfono");
            }
            employee.setPhone(formattedPhone);
        }
        if (dto.getDni() != null && !dto.getDni().equals(employee.getDni())) {
            if (userRepository.existsByDniAndIdNot(dto.getDni(), dto.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un usuario con ese DNI");
            }
            employee.setDni(dto.getDni());
        }
        if (dto.getEmail() != null && !dto.getEmail().equals(employee.getEmail())) {
            if (userRepository.existsByEmailAndIdNot(dto.getEmail(), dto.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Ya existe un usuario con ese email");
            }
            employee.setEmail(dto.getEmail());
        }
        return UserResponseDTO.fromEntity(userRepository.save(employee), true);
    }

    public List<UserResponseDTO> getClients(Boolean enabled) {
        List<User> clients;
        if (enabled == null) {
            clients = userRepository.findByRole(Role.USER);
        } else {
            clients = userRepository.findByRoleAndEnabled(Role.USER, enabled);
        }
        return clients.stream()
                .map(u -> UserResponseDTO.fromEntity(u, true))
                .toList();
    }

    public EmployeeDetailDTO getEmployeeById(Long id) {
        User employee = userRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empleado no encontrado"));
        if (!employee.getRole().equals(Role.EMPLOYEE)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario no es un empleado");
        }
        return EmployeeDetailDTO.fromEntity(employee);
    }
}
