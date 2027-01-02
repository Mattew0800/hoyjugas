package hoyjugas.Service;

import com.mercadopago.resources.payment.Payment;
import hoyjugas.Enum.BookingStatus;
import hoyjugas.Enum.PaymentMethod;
import hoyjugas.Enum.PaymentStatus;
import hoyjugas.Enum.PaymentType;
import hoyjugas.Model.Booking;
import hoyjugas.Model.MpPaymentAudit;
import hoyjugas.Model.MpPaymentStatusHistory;
import hoyjugas.Repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.retry.annotation.Retryable;
import org.springframework.retry.annotation.Backoff;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;

@Slf4j
@Service
public class MpPaymentConfirmationService extends BaseBookingService {

    private final MercadoPagoService mercadoPagoService;
    private final BookingRepository bookingRepository;
    private final MpPaymentAuditRepository mpPaymentAuditRepository;
    private final MpPaymentStatusHistoryRepository mpPaymentStatusHistoryRepository;
    private final PlatformTransactionManager transactionManager;

    public MpPaymentConfirmationService(
            BookingNotificationRepository bookingNotificationRepository,
            SystemConfigRepository systemConfigRepository,
            UserRepository userRepository,
            SpaceRepository spaceRepository,
            PaymentRepository paymentRepository,
            BookingRepository bookingRepository,
            MercadoPagoService mercadoPagoService,
            MpPaymentAuditRepository mpPaymentAuditRepository,
            MpPaymentStatusHistoryRepository mpPaymentStatusHistoryRepository,
            PlatformTransactionManager transactionManager
    ) {
        super(
                bookingNotificationRepository,
                systemConfigRepository,
                userRepository,
                spaceRepository,
                paymentRepository,
                bookingRepository
        );
        this.mercadoPagoService = mercadoPagoService;
        this.bookingRepository = bookingRepository;
        this.mpPaymentAuditRepository = mpPaymentAuditRepository;
        this.mpPaymentStatusHistoryRepository = mpPaymentStatusHistoryRepository;
        this.transactionManager = transactionManager;
    }

    // Sin @Transactional: la llamada HTTP a MP va fuera de la transaccion y un webhook duplicado (DataIntegrityViolation)
    // se atrapa afuera de la transaccion, para no dejarla en rollback-only y responder 500.
    // ObjectOptimisticLockingFailure: otro webhook o el scheduler modifico la reserva mientras se esperaba el lock
    @Retryable(value = {CannotAcquireLockException.class, ObjectOptimisticLockingFailureException.class}, maxAttempts = 3, backoff = @Backoff(delay = 100))
    public void confirmMpPaymentFromPaymentId(Long paymentId, String rawPayload) {
        Payment mpPayment = mercadoPagoService.getPayment(paymentId.toString());
        if (mpPayment == null) return;
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        try {
            template.executeWithoutResult(status -> handleMpPayment(mpPayment, rawPayload));
        } catch (DataIntegrityViolationException e) {
            log.info("Webhook duplicado ignorado: pago MP {} ya procesado.", paymentId);
        } catch (RuntimeException e) {
            if (e.getCause() instanceof DataIntegrityViolationException) {
                log.info("Webhook duplicado ignorado: pago MP {} ya procesado.", paymentId);
            } else {
                log.error("Error inesperado procesando pago {}", paymentId, e);
                throw e;
            }
        }
    }

    private void handleMpPayment(Payment mpPayment, String rawPayload) {
        String externalRef = mpPayment.getExternalReference();
        if (externalRef == null) return;
        Booking booking = findBookingAndLock(mpPayment);//ya que la preferencia se guarda linkeada al id de la reserva, se empieza buscando por ahi
        if (booking == null) return;
        mpPaymentAuditRepository.findFirstByExternalReferenceOrderByCreatedAtDesc(externalRef).ifPresent(audit -> {
            audit.setRawWebhookPayload(rawPayload);
            mpPaymentAuditRepository.save(audit);
        });
        if (isRegisteredInAnotherBooking(mpPayment, booking)) {
            updateAuditStatus(mpPayment);
            return;
        }
        if ("refunded".equalsIgnoreCase(mpPayment.getStatus())) {
            processRefund(mpPayment, booking);
            updateAuditStatus(mpPayment);
            return;
        }
        if (!"approved".equalsIgnoreCase(mpPayment.getStatus())) {
            updateAuditStatus(mpPayment);
            return;
        }
        if (processApprovedPayment(mpPayment, booking)) {
            updateAuditOnApproval(mpPayment);
        }
    }

    // Reserva a la que apunta el pago, o null si la referencia no es nuestra. Toma los locks del espacio y del cliente
    // antes de cargarla, asi los webhooks de un mismo cliente se procesan de a uno y cada uno ve lo que guardo el anterior.
    // En null no se lanza error: MP reintentaria el webhook durante dias.
    private Booking findBookingAndLock(Payment mpPayment) {
        String externalRef = mpPayment.getExternalReference();
        Long bookingId;
        try {
            bookingId = Long.parseLong(externalRef);
        } catch (NumberFormatException e) {
            log.warn("Pago MP {} ignorado: external_reference '{}' no es una reserva.", mpPayment.getId(), externalRef);
            return null;
        }
        Long spaceId = bookingRepository.findSpaceIdById(bookingId).orElse(null);
        Long clientId = bookingRepository.findClientIdById(bookingId).orElse(null);
        if (spaceId == null || clientId == null) {
            log.warn("Pago MP {} ({}) por ${} pero no existe la reserva {}. Revisar a mano en el panel de MP.",
                    mpPayment.getId(), mpPayment.getStatus(), mpPayment.getTransactionAmount(), bookingId);
            return null;
        }
        spaceRepository.findByIdForUpdate(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
        lockClientOrThrow(clientId);
        return bookingRepository.findById(bookingId).orElse(null);
    }

    // El numero de transaccion tambien lo cargan a mano los empleados. Si el de este pago ya figura en otra reserva no
    // se toca ninguna de las dos: no hay forma de saber cual de los dos datos esta mal.
    private boolean isRegisteredInAnotherBooking(Payment mpPayment, Booking booking) {
        Booking registeredIn = paymentRepository.findByTransactionId(String.valueOf(mpPayment.getId()))
                .map(hoyjugas.Model.Payment::getBooking)
                .orElse(null);
        if (registeredIn == null || registeredIn.getId().equals(booking.getId())) {
            return false;
        }
        log.error("REVISAR A MANO: el pago MP {} ({}) de ${} es de la reserva {}, pero ese número de transacción está cargado en la reserva {}. No se modificó ninguna.",
                mpPayment.getId(), mpPayment.getStatus(), mpPayment.getTransactionAmount(),
                booking.getBookingNumber(), registeredIn.getBookingNumber());
        return true;
    }

    private String getExternalReference(Payment mpPayment) {
        return mpPayment.getExternalReference();
    }

    // Devuelve false si el aviso llego viejo: el pago ya figura devuelto y no hay que volver a marcarlo aprobado
    private boolean processApprovedPayment(Payment mpPayment, Booking booking) {
        if (mpPayment.getTransactionAmount() == null) {
            return true;
        }
        String transactionId = String.valueOf(mpPayment.getId());
        hoyjugas.Model.Payment existing = paymentRepository.findByTransactionId(transactionId).orElse(null);
        if (existing != null) {//este if evita duplicados por si llega el mismo id dos veces
            return existing.getStatus() != PaymentStatus.REEMBOLSADO;
        }
        BigDecimal transactionAmount = mpPayment.getTransactionAmount();
        BigDecimal alreadyPaid = paymentRepository.findTotalCobradoByBookingId(booking.getId());
        boolean overpaid = alreadyPaid.signum() > 0
                && alreadyPaid.add(transactionAmount).compareTo(booking.getTotalAmount()) > 0;
        PaymentType paymentType = overpaid
                ? PaymentType.DEVOLUCION_PENDIENTE
                : determinePaymentType(booking, transactionAmount);
        hoyjugas.Model.Payment payment = new hoyjugas.Model.Payment();
        payment.setBooking(booking);
        payment.setMethod(PaymentMethod.MERCADOPAGO);
        payment.setType(paymentType);
        payment.setAmount(transactionAmount);
        payment.setStatus(PaymentStatus.PAGADO);
        payment.setTransactionId(transactionId);
        paymentRepository.save(payment);
        if (overpaid) {
            log.warn("DEVOLUCION PENDIENTE (doble pago): pago MP {} de ${} para la reserva {} (cliente {}). La reserva ya tenía ${} cobrados de ${}; hay que devolver este pago.",
                    transactionId, transactionAmount, booking.getBookingNumber(), booking.getClient().getId(),
                    alreadyPaid, booking.getTotalAmount());
            return true;
        }
        if (booking.getBookingStatus() == BookingStatus.CANCELADO) {
            boolean slotAvailable = canReactivate(booking);
            if (slotAvailable) {
                booking.setBookingStatus(BookingStatus.CONFIRMADO);
                booking.setCancelledAt(null);
                booking.setCancellationReason(null);
                booking.setCancelledBy(null);
                PaymentStatus newPaymentStatus = calculatePaymentStatus(booking.getId(), booking.getTotalAmount());
                booking.setPaymentStatus(newPaymentStatus);
                bookingRepository.save(booking);
                scheduleReminder(booking);
            } else {
                payment.setType(PaymentType.DEVOLUCION_PENDIENTE);
                paymentRepository.save(payment);
                log.warn("DEVOLUCION PENDIENTE: pago MP {} de ${} para la reserva {} (cliente {}). El turno estaba cancelado y no se pudo reactivar; hay que devolver el dinero.",
                        transactionId, transactionAmount, booking.getBookingNumber(), booking.getClient().getId());
            }
        } else {
            PaymentStatus newPaymentStatus = calculatePaymentStatus(booking.getId(), booking.getTotalAmount());
            booking.setPaymentStatus(newPaymentStatus);
            bookingRepository.save(booking);
            scheduleReminder(booking);
        }
        return true;
    }

    // La reserva NO se cancela: el complejo decide que hacer con el turno.
    private void processRefund(Payment mpPayment, Booking booking) {
        paymentRepository.findByTransactionId(String.valueOf(mpPayment.getId())).ifPresentOrElse(payment -> {
            if (payment.getStatus() == PaymentStatus.REEMBOLSADO) {
                return;
            }
            boolean wasPendingRefund = payment.getType() == PaymentType.DEVOLUCION_PENDIENTE;
            payment.setStatus(PaymentStatus.REEMBOLSADO);
            payment.setNotes("Devolución registrada por Mercado Pago el " + LocalDateTime.now());
            paymentRepository.save(payment);
            if (wasPendingRefund) {
                log.info("DEVOLUCION CERRADA: pago MP {} de ${} de la reserva {} fue devuelto desde Mercado Pago.",
                        payment.getTransactionId(), payment.getAmount(), booking.getBookingNumber());
                return;
            }
            PaymentStatus recalculated = calculatePaymentStatus(booking.getId(), booking.getTotalAmount());
            booking.setPaymentStatus(recalculated == PaymentStatus.NO_PAGADO ? PaymentStatus.REEMBOLSADO : recalculated);
            bookingRepository.save(booking);
            log.warn("DEVOLUCION MP: pago {} de ${} de la reserva {} (cliente {}, estado del turno {}). El pago se descontó; el turno NO se canceló, hay que decidir qué hacer con él.",
                    payment.getTransactionId(), payment.getAmount(), booking.getBookingNumber(),
                    booking.getClient().getId(), booking.getBookingStatus());
            reverseTransferredCredit(booking, payment.getAmount());
        }, () -> registerRefundWithoutPayment(mpPayment, booking));
    }

    // Si el turno se reprogramo, lo pagado paso como credito interno al turno nuevo (y de ese al siguiente, si se
    // reprogramo de nuevo). Se descuenta lo devuelto en toda la cadena, sin tocar otros pagos que tenga cada turno.
    private void reverseTransferredCredit(Booking original, BigDecimal refundedAmount) {
        Booking replacement = bookingRepository.findFirstByRescheduledFromIdOrderByIdDesc(original.getId()).orElse(null);
        while (replacement != null) {
            hoyjugas.Model.Payment transfer = paymentRepository.findByBookingId(replacement.getId()).stream()
                    .filter(p -> p.getMethod() == PaymentMethod.INTERNO && p.getStatus() == PaymentStatus.PAGADO)
                    .filter(p -> p.getTransactionId() != null && p.getTransactionId().startsWith(TRANSFER_PREFIX))
                    .findFirst()
                    .orElse(null);
            if (transfer == null) {
                return;
            }
            BigDecimal remainingCredit = transfer.getAmount().subtract(refundedAmount);
            if (remainingCredit.signum() > 0) {
                transfer.setAmount(remainingCredit);
            } else {
                transfer.setStatus(PaymentStatus.REEMBOLSADO);
            }
            transfer.setNotes("Se descontaron $" + refundedAmount + " devueltos por Mercado Pago el " + LocalDateTime.now());
            paymentRepository.save(transfer);
            replacement.setPaymentStatus(calculatePaymentStatus(replacement.getId(), replacement.getTotalAmount()));
            bookingRepository.save(replacement);
            log.warn("DEVOLUCION MP: se descontaron ${} del crédito del turno reprogramado {} (viene de {}).",
                    refundedAmount, replacement.getBookingNumber(), original.getBookingNumber());
            replacement = bookingRepository.findFirstByRescheduledFromIdOrderByIdDesc(replacement.getId()).orElse(null);
        }
    }

    // La devolucion llego antes de que se guardara el pago (webhooks cruzados, o el "approved" nunca llego).
    // Se guarda directo como REEMBOLSADO: no suma en ningun lado y, si despues llega el "approved" viejo, ese id
    // de pago ya existe y no se vuelve a cobrar. La reserva no se toca, porque ese pago nunca se le acredito.
    private void registerRefundWithoutPayment(Payment mpPayment, Booking booking) {
        if (mpPayment.getTransactionAmount() == null) {
            return;
        }
        hoyjugas.Model.Payment payment = new hoyjugas.Model.Payment();
        payment.setBooking(booking);
        payment.setMethod(PaymentMethod.MERCADOPAGO);
        payment.setType(determinePaymentType(booking, mpPayment.getTransactionAmount()));
        payment.setAmount(mpPayment.getTransactionAmount());
        payment.setStatus(PaymentStatus.REEMBOLSADO);
        payment.setTransactionId(String.valueOf(mpPayment.getId()));
        payment.setNotes("Devolución de Mercado Pago recibida antes que la acreditación, el " + LocalDateTime.now());
        paymentRepository.save(payment);
        log.warn("DEVOLUCION MP sin pago previo: pago {} de ${} de la reserva {}. Se registra como devuelto, sin acreditarlo.",
                payment.getTransactionId(), payment.getAmount(), booking.getBookingNumber());
    }

    private boolean canReactivate(Booking booking) {
        if (booking.getCancelledBy() != null
                || !CANCEL_REASON_PAYMENT_TIMEOUT.equals(booking.getCancellationReason())) {
            return false;
        }
        if (!booking.getStartDatetime().isAfter(LocalDateTime.now())) {
            return false;
        }
        spaceRepository.findByIdForUpdate(booking.getSpace().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
        return !bookingRepository.existsActiveBookingInSlot(
                booking.getSpace().getId(),
                booking.getStartDatetime(),
                booking.getEndDatetime(),
                booking.getId()
        );
    }

    @Transactional
    public void updateAuditStatus(Payment mpPayment) {
        LocalDateTime now = LocalDateTime.now();
        String externalRef = getExternalReference(mpPayment);
        if (externalRef == null) return;
        mpPaymentAuditRepository.findFirstByExternalReferenceOrderByCreatedAtDesc(externalRef).ifPresent(audit -> {
            String previousStatus = audit.getPaymentStatus();
            if (isRepeatedStatus(audit, mpPayment)) {
                return;
            }
            audit.setPaymentId(mpPayment.getId() != null ? String.valueOf(mpPayment.getId()) : null);
            audit.setPaymentStatus(mpPayment.getStatus());
            audit.setPaymentStatusDetail(mpPayment.getStatusDetail());
            audit.setPaymentLastUpdated(now);
            mpPaymentAuditRepository.save(audit);
            MpPaymentStatusHistory history = buildHistory(
                    audit,
                    previousStatus,
                    mpPayment.getStatus(),
                    mpPayment.getStatusDetail(),
                    now
            );
            mpPaymentStatusHistoryRepository.save(history);
        });
    }

    @Transactional
    public void updateAuditOnApproval(Payment mpPayment) {
        LocalDateTime now = LocalDateTime.now();
        String externalRef = getExternalReference(mpPayment);
        if (externalRef == null) return;
        mpPaymentAuditRepository.findFirstByExternalReferenceOrderByCreatedAtDesc(externalRef).ifPresent(audit -> {
            String previousStatus = audit.getPaymentStatus();
            boolean repeated = isRepeatedStatus(audit, mpPayment);
            audit.setPaymentId(mpPayment.getId() != null ? String.valueOf(mpPayment.getId()) : null);
            audit.setPaymentStatus(mpPayment.getStatus());
            audit.setPaymentStatusDetail(mpPayment.getStatusDetail());
            audit.setPaymentCreatedAt(mpPayment.getDateApproved() != null
                    ? mpPayment.getDateApproved().toLocalDateTime()
                    : null);
            audit.setPaymentLastUpdated(now);
            audit.setPaidAmount(mpPayment.getTransactionAmount());
            audit.setNetAmount(mpPayment.getTransactionDetails() != null
                    ? mpPayment.getTransactionDetails().getNetReceivedAmount()
                    : null);
            if (mpPayment.getTransactionDetails() != null&& mpPayment.getTransactionDetails().getNetReceivedAmount() != null) {
                audit.setMpCommission(mpPayment.getTransactionAmount()
                        .subtract(mpPayment.getTransactionDetails().getNetReceivedAmount()));
            }
            if (mpPayment.getPayer() != null) {
                String firstName = mpPayment.getPayer().getFirstName() != null
                        ? mpPayment.getPayer().getFirstName()
                        : "";
                String lastName = mpPayment.getPayer().getLastName() != null
                        ? mpPayment.getPayer().getLastName()
                        : "";
                audit.setPayerName((firstName + " " + lastName).trim());
                audit.setPayerEmail(mpPayment.getPayer().getEmail());
            }
            if (mpPayment.getCard() != null && mpPayment.getCard().getCardholder() != null) {
                audit.setCardholderName(mpPayment.getCard().getCardholder().getName());
            }
            audit.setPaymentMethodId(mpPayment.getPaymentMethodId());
            audit.setPaymentTypeId(mpPayment.getPaymentTypeId());
            audit.setInstallments(mpPayment.getInstallments());
            mpPaymentAuditRepository.save(audit);
            if (repeated) {
                return;
            }
            MpPaymentStatusHistory history = buildHistory(
                    audit,
                    previousStatus,
                    mpPayment.getStatus(),
                    mpPayment.getStatusDetail(),
                    now
            );
            mpPaymentStatusHistoryRepository.save(history);
        });
    }

    // Mismo pago, mismo estado y mismo detalle. Compara el id del pago porque una reserva puede tener varios
    // intentos (ej: dos tarjetas rechazadas) y cada uno tiene que quedar en el historial.
    private boolean isRepeatedStatus(MpPaymentAudit audit, Payment mpPayment) {
        return Objects.equals(audit.getPaymentId(), String.valueOf(mpPayment.getId()))
                && Objects.equals(audit.getPaymentStatus(), mpPayment.getStatus())
                && Objects.equals(audit.getPaymentStatusDetail(), mpPayment.getStatusDetail());
    }

    private MpPaymentStatusHistory buildHistory(MpPaymentAudit audit,String previousStatus, String newStatus,String statusDetail,LocalDateTime changedAt) {
        MpPaymentStatusHistory history = new MpPaymentStatusHistory();
        history.setAudit(audit);
        history.setPaymentId(audit.getPaymentId());
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setStatusDetail(statusDetail);
        history.setChangedAt(changedAt);
        history.setRawPayload(audit.getRawWebhookPayload());
        return history;
    }

    private String getPreferenceId(Payment mpPayment) {
        return mpPayment.getOrder() != null && mpPayment.getOrder().getId() != null
                ? mpPayment.getOrder().getId().toString()
                : null;
    }

    private PaymentType determinePaymentType(Booking booking, BigDecimal paidAmount) {
        return paidAmount.compareTo(booking.getTotalAmount()) >= 0
                ? PaymentType.PAGO_TOTAL
                : PaymentType.SEÑA;
    }
}