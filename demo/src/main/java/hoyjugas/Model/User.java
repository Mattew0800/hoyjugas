package hoyjugas.Model;

import hoyjugas.DTO.User.RegisterRequestDTO;
import hoyjugas.Enum.Role;
import jakarta.persistence.*;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import jakarta.validation.constraints.Email;
import lombok.Setter;
import org.springframework.security.crypto.password.PasswordEncoder;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name="user", uniqueConstraints = @UniqueConstraint(name = "uk_user_email", columnNames = "email"))
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    private String password;

    @Email(message = "El mail tiene que tener un formato correcto")
    @Column(nullable = false)
    private String email;

    @Size(min = 7,max = 9)
    private String dni;

    @Column(unique = true, length = 14)
    private String phone;

    @Column(length = 60)
    private String pin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false,length = 10)
    private Role role;

    @Column(nullable = false)
    private Boolean accountClient = false;

    public static User fromRegisterDTO(RegisterRequestDTO dto, PasswordEncoder encoder) {
        User user = new User();
        user.setName(dto.getName());
        user.setEmail(dto.getEmail());
        user.setPassword(encoder.encode(dto.getPassword()));
        user.setDni(dto.getDni());
        user.setPhone("+549"+dto.getPhone());
        return user;
    }

    private boolean enabled;

    @Column(nullable = false, columnDefinition = "INT NOT NULL DEFAULT 0")
    private int tokenVersion;

    // Cada token lleva la version con la que se emitio: al subirla dejan de valer todas las sesiones abiertas
    public void revokeSessions() {
        tokenVersion++;
    }

    public static User fromSocialLogin(String name, String email) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setRole(Role.USER);
        user.setEnabled(true);
        return user;
    }

    public boolean isProfileComplete() {
        return phone != null && !phone.isBlank() && dni != null && !dni.isBlank();
    }

    public boolean hasPassword() {
        return password != null && !password.isBlank();
    }
}
