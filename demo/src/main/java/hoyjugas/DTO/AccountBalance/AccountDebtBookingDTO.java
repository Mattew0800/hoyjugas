package hoyjugas.DTO.AccountBalance;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
public class AccountDebtBookingDTO {
    private Long bookingId;
    private String bookingNumber;
    private String spaceName;
    private LocalDateTime startDatetime;
    private BigDecimal totalAmount;
    private BigDecimal paidAmount;
    private BigDecimal pendingAmount;
}