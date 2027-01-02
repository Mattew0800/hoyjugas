package hoyjugas.Service;

import hoyjugas.DTO.Login.UserResponseDTO;
import hoyjugas.DTO.Login.UserUpdateDTO;
import hoyjugas.DTO.User.AdminUpdateUserRequestDTO;
import hoyjugas.DTO.User.CompleteProfileRequestDTO;
import hoyjugas.DTO.User.EmployeeCreatedDTO;
import hoyjugas.DTO.User.UserDetailDTO;
import hoyjugas.Enum.Role;
import hoyjugas.Model.User;
import hoyjugas.Repository.BookingRepository;
import hoyjugas.Repository.UserRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.Random;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final AuthService authService;
    private final BookingRepository bookingRepository;

    public Optional<User> findByEmail(String email) {
        return userRepository.findByEmail(email);
    }
    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    @Transactional
    public UserResponseDTO updateSelf(Long userId, UserUpdateDTO dto) {
        User me = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        validateRoleChange(me, dto);
        String oldEmail = me.getEmail();
        int oldTokenVersion = me.getTokenVersion();
        User updated = updateUser(me.getId(), dto, false);
        UserResponseDTO response = UserResponseDTO.fromEntity(updated,false );
        if (!updated.getEmail().equals(oldEmail) || updated.getTokenVersion() != oldTokenVersion) {
            String newToken = authService.generateToken(updated);
            response.setToken(newToken);
        }
        return response;
    }

    @Transactional
    public UserResponseDTO completeProfile(Long userId, CompleteProfileRequestDTO dto) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if (user.isProfileComplete()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Tu perfil ya está completo, podés modificar tus datos desde tu cuenta");
        }
        String formattedPhone = "+549" + dto.getPhone();
        if (userRepository.existsByPhoneAndIdNot(formattedPhone, userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese teléfono ya pertenece a una cuenta");
        }
        if (userRepository.existsByDniAndIdNot(dto.getDni(), userId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese DNI ya pertenece a una cuenta");
        }
        user.setPhone(formattedPhone);
        user.setDni(dto.getDni());
        return UserResponseDTO.fromEntity(userRepository.save(user), true);
    }

    @Transactional
    public User updateUser(Long id, UserUpdateDTO dto, boolean allowRoleChange) {
        User existing = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));
        if (dto.getEmail() != null &&
                userRepository.existsByEmailIgnoreCaseAndIdNot(dto.getEmail().trim().toLowerCase(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El email ya está en uso");
        }
        if (notBlank(dto.getPhone())
                && userRepository.existsByPhoneAndIdNot("+549" + dto.getPhone().trim(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese teléfono ya pertenece a una cuenta");
        }
        if (notBlank(dto.getDni()) && userRepository.existsByDniAndIdNot(dto.getDni(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese DNI ya pertenece a una cuenta");
        }
        validateAndProcessPasswordChange(existing, dto);
        dto.applyToEntity(existing, allowRoleChange);
        return userRepository.save(existing);
    }

    public EmployeeCreatedDTO resetPin(Long employeeId) {
        User employee = userRepository.findById(employeeId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Empleado no encontrado"));
        if (!employee.getRole().equals(Role.EMPLOYEE)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario no es un empleado");
        }
        String rawPin = String.format("%04d", new Random().nextInt(10000));
        employee.setPin(passwordEncoder.encode(rawPin));
        userRepository.save(employee);
        return new EmployeeCreatedDTO(employee, rawPin);
    }

    private void validateAndProcessPasswordChange(User user, UserUpdateDTO dto) {
        boolean wantsPasswordChange = notBlank(dto.getOldPassword()) ||
                notBlank(dto.getNewPassword()) ||
                notBlank(dto.getNewNewPassword());
        if (!wantsPasswordChange) {
            return;
        }
        if (!notBlank(dto.getOldPassword()) ||
                !notBlank(dto.getNewPassword()) ||
                !notBlank(dto.getNewNewPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Para cambiar la contraseña debés completar todos los campos");
        }

        if (!passwordEncoder.matches(dto.getOldPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La contraseña actual es incorrecta.");
        }

        if (!dto.getNewPassword().equals(dto.getNewNewPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Las contraseñas nuevas no coinciden.");
        }

        if (passwordEncoder.matches(dto.getNewPassword(), user.getPassword())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La nueva contraseña no puede ser igual a la actual.");
        }
        user.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        user.revokeSessions();
    }

    private boolean notBlank(String value) {
        return value != null && !value.isBlank();
    }

    private void validateRoleChange(User user, UserUpdateDTO dto) {
        if (dto.getRole() != null && dto.getRole() != user.getRole() && user.getRole() == Role.USER) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tenés permisos para cambiar el rol de usuario.");
        }
    }

    public User validateStaffPin(String rawPin) {
        List<User> matches = userRepository.findByRoleInAndEnabledTrue(List.of(Role.EMPLOYEE, Role.ADMIN)).stream()
                .filter(e -> e.getPin() != null && passwordEncoder.matches(rawPin, e.getPin()))
                .toList();
        if (matches.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "PIN incorrecto");
        }
        if (matches.size() > 1) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Ese PIN lo tiene más de una persona, pedile a un administrador que lo cambie");
        }
        return matches.get(0);
    }

    public User getClientById(Long id) {
        return userRepository.findById(id)
                .filter(user -> user.getRole().equals(Role.USER))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cliente no encontrado"
                ));
    }

    public User getEmployeeById(Long id) {
        return userRepository.findById(id)
                .filter(user -> user.getRole().equals(Role.EMPLOYEE))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Cliente no encontrado"
                ));
    }

    public UserDetailDTO getUserDetail(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if (!user.getRole().equals(Role.USER)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No podes ver a este usuario");
        }
        List<String> observations = bookingRepository
                .findByClientIdOrderByStartDatetimeDesc(userId)
                .stream()
                .filter(b -> b.getObservations() != null && !b.getObservations().isBlank())
                .map(b -> b.getStartDatetime().format(
                        DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")) +
                        " - " + b.getSpace().getName() +
                        ": " + b.getObservations())
                .toList();
        return UserDetailDTO.fromEntity(user, observations);
    }

    @Transactional
    public UserResponseDTO adminUpdateUser(AdminUpdateUserRequestDTO dto) {
        User user = userRepository.findById(dto.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if(!user.getRole().equals(Role.USER)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "El usuario no es un cliente");
        }
        if (dto.getName() != null) user.setName(dto.getName());
        String formattedPhone = dto.getPhone() == null ? null : "+549" + dto.getPhone();
        if (formattedPhone != null && !formattedPhone.equals(user.getPhone())) {
            if (userRepository.existsByPhoneAndIdNot(formattedPhone, dto.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,  "Ya existe un usuario con ese teléfono");
            }
            user.setPhone(formattedPhone);
        }
        if (dto.getDni() != null && !dto.getDni().equals(user.getDni())) {
            if (userRepository.existsByDniAndIdNot(dto.getDni(), dto.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Ya existe un usuario con ese DNI");
            }
            user.setDni(dto.getDni());
        }
        if (dto.getEmail() != null && !dto.getEmail().equals(user.getEmail())) {
            if (userRepository.existsByEmailAndIdNot(dto.getEmail(), dto.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Ya existe un usuario con ese email");
            }
            user.setEmail(dto.getEmail());
        }
        return UserResponseDTO.fromEntity(userRepository.save(user), true);
    }
}


