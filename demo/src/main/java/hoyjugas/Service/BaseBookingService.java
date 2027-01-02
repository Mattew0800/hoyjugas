package hoyjugas.Service;

import hoyjugas.DTO.Booking.BookingResponseDTO;
import hoyjugas.Enum.*;
import hoyjugas.Model.*;
import hoyjugas.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.util.List;

@RequiredArgsConstructor
public abstract class BaseBookingService{

    // Tiempo que se retiene el horario de una reserva web sin pagar. El link de MP vence a los HOLD minutos;
    // el scheduler cancela con GRACE minutos extra para no pisar un pago que se estaba procesando.
    public static final int PAYMENT_HOLD_MINUTES = 20;
    public static final int PAYMENT_GRACE_MINUTES = 2;
    public static final int MAX_PENDING_WEB_BOOKINGS = 3;
    public static final String CANCEL_REASON_PAYMENT_TIMEOUT = "Pago no realizado en término";
    public static final String CANCEL_REASON_PAYMENT_ERROR = "Error al iniciar el pago";

    protected final BookingNotificationRepository bookingNotificationRepository;
    protected final SystemConfigRepository systemConfigRepository;
    protected final UserRepository userRepository;
    protected final SpaceRepository spaceRepository;
    protected final PaymentRepository paymentRepository;
    protected final BookingRepository bookingRepository;

    protected void scheduleNotification(Booking booking, NotificationType type) {
        BookingNotification notif = new BookingNotification();
        notif.setBooking(booking);
        notif.setType(type);
        notif.setStatus(NotificationStatus.PENDIENTE);
        bookingNotificationRepository.save(notif);
    }

    protected SystemConfig getSystemConfig() {
        return systemConfigRepository.findById(1)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR,
                        "Configuración del sistema no encontrada"
                ));
    }

    protected User getClientOrThrow(Long clientId) {
        User client = userRepository.findById(clientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado"));
        if (!client.getRole().equals(Role.USER)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario no es un cliente");
        }
        if (!client.isEnabled()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "El cliente está dado de baja");
        }
        return client;
    }

    protected void requireCompleteProfile(User client) {
        if (!client.isProfileComplete()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Completá tu DNI y teléfono para poder reservar");
        }
    }

    protected Space getActiveSpaceOrThrow(Long spaceId) {
        return spaceRepository.findByIdAndIsActiveTrue(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
    }

    // Toma el lock de la fila del espacio: serializa las altas de turnos del mismo espacio.
    // Solo se puede llamar dentro de una transaccion (idealmente READ_COMMITTED).
    protected Space lockActiveSpaceOrThrow(Long spaceId) {
        return spaceRepository.findActiveByIdForUpdate(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
    }

    // El credito de un turno reprogramado se mueve entre turnos del mismo cliente, que pueden estar en espacios
    // distintos: quien lo lee o lo descuenta toma antes este lock. Las altas de turnos tambien, para no cruzarse con la
    // promocion del cliente a empleado. Va siempre despues del lock del espacio.
    protected void lockClientOrThrow(Long clientId) {
        userRepository.findByIdForUpdate(clientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado"));
    }

    protected Payment buildPayment(Booking booking, PaymentMethod method,
                                   BigDecimal amount, String transactionId,
                                   User employee, PaymentType type) {
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setType(type);
        payment.setMethod(method);
        payment.setAmount(amount);
        payment.setStatus(PaymentStatus.PAGADO);
        payment.setTransactionId(transactionId);
        payment.setCollectedBy(employee);
        return payment;
    }

    protected PaymentStatus calculatePaymentStatus(Long bookingId, BigDecimal totalAmount) {
        List<Payment> payments = paymentRepository.findByBookingId(bookingId);
        BigDecimal totalPaid = payments.stream()
                .filter(p -> p.getStatus() == PaymentStatus.PAGADO)
                .filter(p -> p.getType() != PaymentType.DEVOLUCION)
                .filter(p -> p.getType() != PaymentType.DEVOLUCION_PENDIENTE)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal totalReturned = payments.stream()
                .filter(p -> p.getStatus() == PaymentStatus.PAGADO
                        || p.getStatus() == PaymentStatus.REEMBOLSADO)
                .filter(p -> p.getType() == PaymentType.DEVOLUCION)
                .map(Payment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal netPaid = totalPaid.subtract(totalReturned);
        if (totalPaid.compareTo(BigDecimal.ZERO) > 0 && netPaid.compareTo(BigDecimal.ZERO) <= 0) {
            return PaymentStatus.REEMBOLSADO;
        }
        if (netPaid.compareTo(totalAmount) >= 0) {
            return PaymentStatus.PAGADO;
        }
        if (netPaid.compareTo(BigDecimal.ZERO) > 0) {
            return PaymentStatus.RESERVADO;
        }
        return PaymentStatus.NO_PAGADO;
    }

    protected BigDecimal calculateDeposit(Space space, BigDecimal totalPrice) {
        return space.getDepositValue()
                .min(totalPrice);
    }

    protected void assignBookingNumbers(List<Booking> bookings) {
        bookings.forEach(b ->
                b.setBookingNumber("BK-" + String.format("%08d", b.getId()))
        );
        bookingRepository.saveAllAndFlush(bookings);
    }

    protected Booking assignBookingNumber(Booking booking) {
        String bookingNumber = "BK-" + String.format("%08d", booking.getId());
        bookingRepository.updateBookingNumber(booking.getId(), bookingNumber);
        booking.setBookingNumber(bookingNumber);
        return booking;
    }

    protected BookingResponseDTO buildBookingResponseDTO(Booking booking) {
        BigDecimal depositAmount = paymentRepository
                .findTotalByBookingIdAndTypes(booking.getId(), List.of(PaymentType.DEPOSITO, PaymentType.SEÑA), PaymentStatus.PAGADO);
        BigDecimal totalCollected = paymentRepository
                .findTotalByBookingIdExcludingType(booking.getId(), PaymentType.DEVOLUCION, PaymentStatus.PAGADO);
        BigDecimal remainingAmount = booking.getTotalAmount().subtract(totalCollected).max(BigDecimal.ZERO);
        String createdByName = booking.getCreatedBy() != null
                ? booking.getCreatedBy().getName()
                : null;
        String collectedByName = paymentRepository
                .findFirstByBookingIdAndTypeOrderByCreatedAtDesc(booking.getId(), PaymentType.PAGO_TOTAL)
                .map(p -> p.getCollectedBy() != null ? p.getCollectedBy().getName() : null)
                .orElse(null);
        return BookingResponseDTO.fromEntity(booking, depositAmount, remainingAmount, createdByName, collectedByName);
    }

    protected static final String TRANSFER_PREFIX = "TRANSFER-FROM-";

    protected Payment buildTransferPayment(Booking original, Booking newBooking, BigDecimal amount, User employee) {
        Payment transfer = buildPayment(
                newBooking,
                PaymentMethod.INTERNO,
                amount,
                TRANSFER_PREFIX + original.getBookingNumber(),
                employee,
                PaymentType.DEPOSITO
        );
        transfer.setStatus(PaymentStatus.PAGADO);
        return transfer;
    }

    protected void scheduleReminder(Booking booking) {
        boolean alreadyExists = bookingNotificationRepository.existsByBookingIdAndType(booking.getId(), NotificationType.RECUERDO_24H);
        if (!alreadyExists) {
            SystemConfig config = getSystemConfig();
            BookingNotification notif = new BookingNotification();
            notif.setBooking(booking);
            notif.setType(NotificationType.RECUERDO_24H);
            notif.setStatus(NotificationStatus.PENDIENTE);
            notif.setHoursBefore(config.getReminderHoursBeforeBooking());
            bookingNotificationRepository.save(notif);
        }
    }

}
