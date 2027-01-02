package hoyjugas.DTO.AccountBalance;

import hoyjugas.Enum.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class PayAccountRequestDTO {
    @NotNull(message = "El id del cliente no puede ser nulo")
    private Long clientId;
    @DecimalMin(value = "0.01", message = "El monto debe ser mayor a cero")
    private BigDecimal amount;
    private boolean payTotal=false;
    @NotNull private PaymentMethod paymentMethod;
    private String transactionId;
    @Pattern(regexp = "^[0-9a-fA-F-]{36}$", message = "El identificador de la operación no es válido")
    private String operationId;
    private BigDecimal expectedDebt;
    @NotBlank(message = "El pin no puede ser nulo")
    private String employeePin;
}