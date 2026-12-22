package hoyjugas.DTO.User;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class FacebookLoginRequestDTO {
    @NotBlank(message = "El token de Facebook es requerido")
    private String accessToken;
}
