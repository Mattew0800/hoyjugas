package hoyjugas.DTO.Login;

import hoyjugas.DTO.PasswordRules;
import hoyjugas.Model.User;
import hoyjugas.Enum.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;


@Data
public class UserUpdateDTO {
    @Pattern(regexp = "^[A-Za-zÁÉÍÓÚáéíóúÑñ]{2,}(?:\\s[A-Za-zÁÉÍÓÚáéíóúÑñ]{2,})+$",
            message = "Debe ingresar nombre y apellido válidos")
    @Size(min = 2, max = 50, message = "El nombre debe tener entre 2 y 50 caracteres")
    private String name;

    @Email(message = "Email inválido")
    @Size(max = 100, message = "El email no puede superar los 100 caracteres")
    private String email;

    @Size(min = PasswordRules.MIN, max = PasswordRules.MAX, message = PasswordRules.SIZE_MESSAGE)
    @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.REGEX_MESSAGE)
    private String password;

    @Pattern(regexp = "^\\d{7,9}$", message = "El DNI debe tener entre 7 y 9 dígitos numéricos")
    private String dni;

    @Pattern(regexp = "^[0-9]{10}$", message = "El teléfono debe tener 10 dígitos numéricos")
    private String phone;

    private String oldPassword;

    private String newNewPassword;

    @Size(min = PasswordRules.MIN, max = PasswordRules.MAX, message = PasswordRules.SIZE_MESSAGE)
    @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.REGEX_MESSAGE)
    private String newPassword;

    private Role role;

    public void applyToEntity(User user, boolean allowRoleChange) {
        if (this.name != null && !this.name.isBlank())
            user.setName(this.name.trim());
        if (this.email != null && !this.email.isBlank())
            user.setEmail(this.email.trim());
        if (this.phone != null && !this.phone.isBlank())
            user.setPhone("+549" + this.phone.trim());
        if (this.dni != null && !this.dni.isBlank())
            user.setDni(this.dni);
        if (this.role != null && allowRoleChange)
            user.setRole(this.role);
    }
}