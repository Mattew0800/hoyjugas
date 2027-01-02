package hoyjugas.DTO.AccountBalance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ToggleAccountClientRequestDTO {
    @NotNull
    private Long clientId;
    private Boolean enabled;
    @NotBlank
    private String employeePin;
}