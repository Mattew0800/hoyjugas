package hoyjugas.DTO.AccountBalance;

import hoyjugas.Model.Payment;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@NoArgsConstructor
public class PendingRefundDTO {
    private Long paymentId;
    private Long bookingId;
    private String bookingNumber;
    private Long clientId;
    private String clientName;
    private BigDecimal amount;
    private String transactionId;
    private LocalDateTime createdAt;

    public static PendingRefundDTO fromEntity(Payment p) {
        PendingRefundDTO dto = new PendingRefundDTO();
        dto.setPaymentId(p.getId());
        dto.setBookingId(p.getBooking().getId());
        dto.setBookingNumber(p.getBooking().getBookingNumber());
        dto.setClientId(p.getBooking().getClient().getId());
        dto.setClientName(p.getBooking().getClient().getName());
        dto.setAmount(p.getAmount());
        dto.setTransactionId(p.getTransactionId());
        dto.setCreatedAt(p.getCreatedAt());
        return dto;
    }
}