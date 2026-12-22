package hoyjugas.DTO.Payment;

import lombok.Data;

@Data
public class PaymentStatusDTO {
    private String paymentStatus;
    private String bookingStatus;
    // true si el pago llego pero el turno ya no estaba disponible y hay que devolver el dinero
    private boolean refundPending;
}
