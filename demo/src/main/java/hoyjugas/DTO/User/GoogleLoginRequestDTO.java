package hoyjugas.DTO.User;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class GoogleLoginRequestDTO {
    @NotBlank(message = "El token de Google es requerido")
    private String idToken;
}
