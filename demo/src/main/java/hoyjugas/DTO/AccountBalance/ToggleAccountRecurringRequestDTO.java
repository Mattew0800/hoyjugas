package hoyjugas.DTO.AccountBalance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ToggleAccountRecurringRequestDTO {
    @NotNull(message = "El ID del turno fijo es obligatorio")
    private Long recurringBookingId;
    private Boolean enabled;
    @NotBlank(message = "El PIN es obligatorio")
    private String employeePin;
}
