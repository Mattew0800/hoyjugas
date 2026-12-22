package hoyjugas.DTO.Login;

import hoyjugas.DTO.PasswordRules;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ResetPasswordRequestDTO {
    @NotBlank
    private String token;

    @Size(min = PasswordRules.MIN, max = PasswordRules.MAX, message = PasswordRules.SIZE_MESSAGE)
    @Pattern(regexp = PasswordRules.REGEX, message = PasswordRules.REGEX_MESSAGE)
    private String newPassword;
}