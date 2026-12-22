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
    @Retryable(value = CannotAcquireLockException.class, maxAttempts = 3, backoff = @Backoff(delay = 100))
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
        mpPaymentAuditRepository.findFirstByExternalReferenceOrderByCreatedAtDesc(externalRef).ifPresent(audit -> {
            audit.setRawWebhookPayload(rawPayload);
            mpPaymentAuditRepository.save(audit);
        });
        if ("refunded".equalsIgnoreCase(mpPayment.getStatus())) {
            processRefund(mpPayment);
            updateAuditStatus(mpPayment);
            return;
        }
        if (!"approved".equalsIgnoreCase(mpPayment.getStatus())) {
            updateAuditStatus(mpPayment);
            return;
        }
        processApprovedPayment(mpPayment);
        updateAuditOnApproval(mpPayment);
    }

    private String getExternalReference(Payment mpPayment) {
        return mpPayment.getExternalReference();
    }

    private void processApprovedPayment(Payment mpPayment) {
        String externalRef = mpPayment.getExternalReference();
        if (externalRef == null || externalRef.isBlank() || mpPayment.getTransactionAmount() == null) {
            return;
        }
        // Si la referencia no es una reserva nuestra (pago de prueba, otra app) se loguea y se responde OK:
        // si se lanzara error, MP reintentaria el webhook durante dias.
        Long bookingId;
        try {
            bookingId = Long.parseLong(externalRef);
        } catch (NumberFormatException e) {
            log.warn("Pago MP {} ignorado: external_reference '{}' no es una reserva.", mpPayment.getId(), externalRef);
            return;
        }
        Booking booking = bookingRepository.findById(bookingId).orElse(null);//ya que la preferencia se guarda linkeada al id de la reserva, se empieza buscando por ahi
        if (booking == null) {
            log.warn("Pago MP {} aprobado por ${} pero no existe la reserva {}. Revisar a mano en el panel de MP.",
                    mpPayment.getId(), mpPayment.getTransactionAmount(), bookingId);
            return;
        }
        String transactionId = String.valueOf(mpPayment.getId());
        if (paymentRepository.findByTransactionId(transactionId).isPresent()) {//este if evita duplicados por si llega el mismo id dos veces
            return;
        }
        BigDecimal transactionAmount = mpPayment.getTransactionAmount();
        // Se toma el lock del espacio para que dos webhooks de la misma reserva no se pisen al calcular lo ya cobrado
        spaceRepository.findByIdForUpdate(booking.getSpace().getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
        BigDecimal alreadyPaid = paymentRepository.findTotalCobradoByBookingId(bookingId);
        // Doble pago: la reserva ya tenia plata cobrada y este pago la haria pasar del total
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
            return;
        }
        if (booking.getBookingStatus() == BookingStatus.CANCELADO) {
            boolean slotAvailable = canReactivate(booking);
            if (slotAvailable) {
                booking.setBookingStatus(BookingStatus.CONFIRMADO);
                booking.setCancelledAt(null);
                booking.setCancellationReason(null);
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
    }

    // Devolucion total hecha desde el panel de MP (refunded). Los contracargos no se manejan: los resuelve el duenio desde MP.
    // El pago queda REEMBOLSADO, con lo que sale de todas las sumas (que cuentan solo PAGADO) y de la lista de devoluciones pendientes.
    // La reserva NO se cancela: el complejo decide que hacer con el turno.
    private void processRefund(Payment mpPayment) {
        paymentRepository.findByTransactionId(String.valueOf(mpPayment.getId())).ifPresent(payment -> {
            if (payment.getStatus() == PaymentStatus.REEMBOLSADO) {
                return; // webhook repetido
            }
            boolean wasPendingRefund = payment.getType() == PaymentType.DEVOLUCION_PENDIENTE;
            Booking booking = payment.getBooking();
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
        });
    }

    // Reactiva solo si se cancelo por falta de pago, el turno es futuro y el horario sigue libre.
    // Toma el lock del espacio antes de chequear, para no pisarse con una reserva nueva en paralelo.
    private boolean canReactivate(Booking booking) {
        if (!CANCEL_REASON_PAYMENT_TIMEOUT.equals(booking.getCancellationReason())) {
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
                return; // webhook repetido sin cambios: no se guarda otra fila de historial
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
                return; // webhook repetido: se refrescan los datos pero no se agrega otra fila de historial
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