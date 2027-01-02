package hoyjugas.DTO.AccountBalance;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class ToggleAccountBookingRequestDTO {
    @NotNull(message = "El id de la reserva es obligatorio")
    private Long id;
    private Boolean enabled;
    @NotBlank(message = "El PIN es obligatorio")
    private String employeePin;
}
