package hoyjugas.DTO.Payment;

import lombok.Data;

@Data
public class PaymentStatusDTO {
    private String paymentStatus;
    private String bookingStatus;
    private boolean refundPending;
}
