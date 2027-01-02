package hoyjugas.Service;

import hoyjugas.DTO.Booking.*;
import hoyjugas.DTO.ComplexSchedule.ComplexScheduleResponseDTO;
import hoyjugas.DTO.Payment.PaymentRequestDTO;
import hoyjugas.DTO.Payment.PaymentStatusDTO;
import hoyjugas.DTO.Payment.ProcessRefundRequestDTO;
import hoyjugas.DTO.Booking.RescheduleBookingRequestDTO;
import hoyjugas.Enum.*;
import hoyjugas.Model.*;
import hoyjugas.Repository.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

import org.springframework.data.domain.Pageable;

@Slf4j
@Service
public class BookingService extends BaseBookingService {

    private final BookingRepository bookingRepository;
    private final SpaceRepository spaceRepository;
    private final UserRepository userRepository;
    private final PricingService pricingService;
    private final SpaceScheduleRepository spaceScheduleRepository;
    private final PaymentRepository paymentRepository;
    private final WhatsAppService whatsAppService;
    private final SystemConfigService systemConfigService;
    private final ComplexScheduleRepository complexScheduleRepository;
    private final MercadoPagoService mercadoPagoService;
    private final PlatformTransactionManager transactionManager;

    public BookingService(
            BookingNotificationRepository bookingNotificationRepository,
            SystemConfigRepository systemConfigRepository,
            BookingRepository bookingRepository,
            SpaceRepository spaceRepository,
            UserRepository userRepository,
            PricingService pricingService, SpaceScheduleRepository spaceScheduleRepository, PaymentRepository paymentRepository, MercadoPagoService mercadoPagoService, WhatsAppService whatsAppService, SystemConfigService systemConfigService, ComplexScheduleRepository complexScheduleRepository, PlatformTransactionManager transactionManager) {
        super(bookingNotificationRepository, systemConfigRepository,userRepository,spaceRepository,paymentRepository,bookingRepository);
        this.bookingRepository = bookingRepository;
        this.spaceRepository = spaceRepository;
        this.userRepository = userRepository;
        this.pricingService = pricingService;
        this.spaceScheduleRepository=spaceScheduleRepository;
        this.paymentRepository=paymentRepository;
        this.whatsAppService = whatsAppService;
        this.systemConfigService = systemConfigService;
        this.complexScheduleRepository = complexScheduleRepository;
        this.mercadoPagoService = mercadoPagoService;
        this.transactionManager = transactionManager;
    }

    public List<SpaceAvailabilityDTO> getAvailability(Long spaceId, LocalDate date) {
        Space space = spaceRepository.findByIdAndIsActiveTrue(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
        List<SpaceSchedule> schedules = resolveSchedules(spaceId, date.getDayOfWeek());
        if (schedules.isEmpty()) {
            return List.of();
        }
        List<Booking> occupiedBookings = bookingRepository.findBySpaceAndDate(
                spaceId,
                date.atStartOfDay(),
                date.plusDays(1).atStartOfDay(),
                BookingStatus.CANCELADO
        );
        List<SpaceAvailabilityDTO> slots = new ArrayList<>();
        for (SpaceSchedule schedule : schedules) {
            LocalDateTime startOfDay = date.atTime(schedule.getOpeningTime());
            LocalDateTime endOfDay = date.atTime(schedule.getClosingTime());
            boolean crossesMidnight = !schedule.getClosingTime().isAfter(schedule.getOpeningTime());
            if (crossesMidnight) {
                endOfDay = date.plusDays(1).atTime(schedule.getClosingTime());
            }
            LocalDateTime current = startOfDay;
            while (current.isBefore(endOfDay)) {
                LocalDateTime slotEnd = current.plusMinutes(space.getSlotDuration());
                final LocalDateTime slotStart = current;

                boolean occupied = occupiedBookings.stream().anyMatch(b ->
                        b.getStartDatetime().isBefore(slotEnd) &&
                                b.getEndDatetime().isAfter(slotStart)
                );
                BigDecimal price = pricingService.getPriceForSlot(space, slotStart);
                SpaceAvailabilityDTO slot = new SpaceAvailabilityDTO();
                slot.setSpaceId(space.getId());
                slot.setSpaceName(space.getName());
                slot.setSpaceType(space.getType());
                slot.setStartDatetime(slotStart);
                slot.setEndDatetime(slotEnd);
                slot.setPrice(price);
                slot.setAvailable(!occupied);
                slots.add(slot);
                current = slotEnd;
            }
        }
        return slots;
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponseDTO createBookingByClient(ClientBookingRequestDTO dto, User client) {
        requireCompleteProfile(client);
        // Siempre espacio primero y cliente despues: el mismo orden que usan las demas altas de turnos, para no
        // generar deadlocks. Con el cliente bloqueado, dos reservas suyas en paralelo no leen el mismo conteo.
        Space space = lockActiveSpaceOrThrow(dto.getSpaceId());
        userRepository.findByIdForUpdate(client.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado"));
        long pendingBookings = bookingRepository.countPendingWebBookings(
                client.getId(), BookingStatus.CONFIRMADO, PaymentStatus.NO_PAGADO, LocalDateTime.now());
        if (pendingBookings >= MAX_PENDING_WEB_BOOKINGS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, String.format(
                    "Tenés %d reservas pendientes de pago. Completá el pago o esperá a que venzan (se liberan a los %d minutos) para reservar de nuevo.",
                    pendingBookings, PAYMENT_HOLD_MINUTES));
        }
        int slots = dto.getSlots() != null ? dto.getSlots() : 1;
        LocalDateTime endDatetime = dto.getStartDatetime()
                .plusMinutes(space.getSlotDuration() * slots);
        validateAvailability(space.getId(), dto.getStartDatetime(), endDatetime);
        BigDecimal totalPrice = pricingService.getPriceForSlot(space, dto.getStartDatetime()).multiply(BigDecimal.valueOf(slots));
        Booking booking = buildBooking(client, space, dto.getStartDatetime(), endDatetime, totalPrice);
        booking.setSlots(slots);
        booking.setTermsAccepted(dto.getTermsAccepted());
        booking.setTermsAcceptedAt(LocalDateTime.now());
        Booking saved = bookingRepository.save(booking);
        saved = assignBookingNumber(saved);
        bookingRepository.save(saved);
        // El recordatorio lo crea MpPaymentConfirmationService cuando se acredita el pago
        return buildBookingResponseDTO(saved);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponseDTO createBookingByEmployee(EmployeeBookingRequestDTO dto, User employee) {
        Space space = lockActiveSpaceOrThrow(dto.getSpaceId());
        lockClientOrThrow(dto.getClientId());
        User client = getClientOrThrow(dto.getClientId());
        boolean onAccount = Boolean.TRUE.equals(client.getAccountClient())
                || Boolean.TRUE.equals(dto.getAccountBalance());
        if (!onAccount && dto.getPaymentMethod() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El método de pago es obligatorio si no es cuenta corriente");
        }
        int slots = dto.getSlots() != null ? dto.getSlots() : 1;
        LocalDateTime endDatetime = dto.getStartDatetime()
                .plusMinutes(space.getSlotDuration() * slots);
        validateAvailability(space.getId(), dto.getStartDatetime(), endDatetime);
        BigDecimal totalPrice = pricingService.getPriceForSlot(space, dto.getStartDatetime())
                .multiply(BigDecimal.valueOf(slots));
        Booking booking = buildBooking(client, space, dto.getStartDatetime(), endDatetime, totalPrice);
        booking.setSlots(slots);
        booking.setAccountBalance(onAccount);
        booking.setCreatedBy(employee);
        booking.setTermsAccepted(dto.getTermsAccepted());
        booking.setTermsAcceptedAt(LocalDateTime.now());
        Booking saved = bookingRepository.save(booking);
        saved = assignBookingNumber(saved);
        if (!onAccount) {
            BigDecimal minimumDeposit = calculateDeposit(space, totalPrice);
            BigDecimal depositAmount = getDepositAmount(dto, minimumDeposit, totalPrice);
            PaymentType type = depositAmount.compareTo(totalPrice) >= 0
                    ? PaymentType.PAGO_TOTAL : PaymentType.SEÑA;
            Payment deposit = buildPayment(saved, dto.getPaymentMethod(), depositAmount,
                    dto.getTransactionId(), employee, type);
            paymentRepository.save(deposit);
            saved.setPaymentStatus(calculatePaymentStatus(saved.getId(), totalPrice));
            bookingRepository.save(saved);
        }
        scheduleReminder(saved);
        return buildBookingResponseDTO(saved);
    }

    private static BigDecimal getDepositAmount(EmployeeBookingRequestDTO dto, BigDecimal minimumDeposit, BigDecimal price) {
        BigDecimal depositAmount = dto.getDepositAmount() != null
                ? dto.getDepositAmount()
                : minimumDeposit;
        if (depositAmount.compareTo(minimumDeposit) < 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La seña no puede ser menor a " + minimumDeposit
            );
        }
        if (depositAmount.compareTo(price) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La seña no puede superar el total"
            );
        }
        return depositAmount;
    }

    private PaymentStatus determinePaymentStatus(BigDecimal paidAmount, BigDecimal totalPrice) {
        if (paidAmount.compareTo(totalPrice) == 0) {
            return PaymentStatus.PAGADO;
        } else if (paidAmount.compareTo(BigDecimal.ZERO) > 0) {
            return PaymentStatus.RESERVADO;
        }
        return PaymentStatus.NO_PAGADO;
    }

    private Booking buildBooking(User client, Space space, LocalDateTime start,
                                 LocalDateTime end, BigDecimal price) {
        Booking booking = new Booking();
        booking.setClient(client);
        booking.setSpace(space);
        booking.setStartDatetime(start);
        booking.setEndDatetime(end);
        booking.setTotalAmount(price);
        booking.setBookingStatus(BookingStatus.CONFIRMADO);
        booking.setPaymentStatus(PaymentStatus.NO_PAGADO);
        return booking;
    }

    private void validateAvailability(Long spaceId, LocalDateTime start, LocalDateTime end) {
        boolean overlaps = bookingRepository.existsOverlappingBooking(
                spaceId, start, end, BookingStatus.CANCELADO);
        if (overlaps) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El espacio ya está reservado en ese horario");
        }
    }

    @Transactional
    public BookingResponseDTO completeBooking(Long bookingId, PaymentRequestDTO dto, User employee,String observations) {
        Booking booking = getBookingOrThrow(bookingId);
        if (!booking.getBookingStatus().equals(BookingStatus.CONFIRMADO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El turno no está confirmado");
        }
        BigDecimal leftAmount = bookingRepository.findRemainingAmount(bookingId);
        if (leftAmount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El turno ya está completamente pago");
        }
        if (dto.getAmount() != null && dto.getAmount().compareTo(leftAmount) != 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El monto cobrado ($" + dto.getAmount() + ") no coincide con el saldo pendiente ($" + leftAmount + ")");
        }
        BigDecimal amountToPay = dto.getAmount() != null ? dto.getAmount() : leftAmount;
        Payment payment = buildPayment(
                booking,
                dto.getPaymentMethod(),
                amountToPay,
                dto.getTransactionId(),
                employee,
                PaymentType.PAGO_TOTAL
        );
        paymentRepository.save(payment);
        booking.setBookingStatus(BookingStatus.FINALIZADO);
        booking.setPaymentStatus(calculatePaymentStatus(bookingId, booking.getTotalAmount()));
        booking.setObservations(observations);
        bookingRepository.save(booking);
        return buildBookingResponseDTO(booking);
    }

    @Transactional
    public BookingResponseDTO cancelBooking(CancelBookingRequestDTO dto, User cancelledBy) {
        Long bookingId = dto.getBookingId();
        Booking booking = getBookingOrThrow(bookingId);
        if (cancelledBy.getRole().equals(Role.USER) && !booking.getClient().getId().equals(cancelledBy.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tenés permiso para cancelar este turno");
        }
        if (booking.getBookingStatus().equals(BookingStatus.FINALIZADO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No se puede cancelar un turno finalizado");
        }
        if (booking.getBookingStatus().equals(BookingStatus.CANCELADO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El turno ya está cancelado");
        }
        if (booking.isRecurring()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Para cancelar un turno fijo usá el endpoint de cancelación de ciclo");
        }
//        SystemConfig config = getSystemConfig();   AGREGAR ESTO EN CASO DE DEVOLUCIONES
//        long hoursTillBooking = ChronoUnit.HOURS.between(LocalDateTime.now(), booking.getStartDatetime());
//        boolean devolution = hoursTillBooking >= config.getCancellationHoursLimit();
//        if (devolution) {
//            BigDecimal totalCollected = paymentRepository.findTotalCobradoByBookingId(bookingId);
//            if (totalCollected.compareTo(BigDecimal.ZERO) > 0) {
//                Payment refund = buildPayment(
//                        booking,
//                        null,  TIPO DE METODO DE PAGO
//                        totalCollected,
//                        null,
//                        employee,
//                        PaymentType.DEVOLUCION
//                );
//                refund.setStatus(PaymentStatus.PENDIENTE);
//                paymentRepository.save(refund);
//                booking.setRefunded(false);
//            }
//        }
        booking.setBookingStatus(BookingStatus.CANCELADO);
        booking.setCancelledAt(LocalDateTime.now());
        booking.setCancellationReason(dto.getCancellationReason());
        booking.setCancelledBy(cancelledBy);
        booking.setPaymentStatus(calculatePaymentStatus(bookingId, booking.getTotalAmount()));
        bookingRepository.save(booking);
        // ver esto xd scheduleNotification(booking, NotificationType.CANCELACION);
        whatsAppService.sendCancellationNotification(booking);
        return buildBookingResponseDTO(booking);
    }

    public Page<BookingListDTO> getBookings(Long clientId, Long spaceId, BookingStatus status,
                                            Long employeeId, LocalDateTime dateFrom, LocalDateTime dateTo, Pageable pageable) {
        return bookingRepository
                .findAllWithFilters(clientId, spaceId, status, employeeId, dateFrom, dateTo, pageable)
                .map(booking -> {
                    BookingListDTO dto = BookingListDTO.fromEntity(booking);

                    BigDecimal totalCobrado = paymentRepository.findTotalByBookingIdExcludingType(
                            booking.getId(), PaymentType.DEVOLUCION, PaymentStatus.PAGADO);
                    dto.setRemainingAmount(booking.getTotalAmount()
                            .subtract(totalCobrado).max(BigDecimal.ZERO));

                    paymentRepository.findFirstByBookingIdAndTypeOrderByCreatedAtDesc(
                                    booking.getId(), PaymentType.PAGO_TOTAL)
                            .ifPresent(p -> {
                                if (p.getCollectedBy() != null) {
                                    dto.setPaymentCollectedByName(p.getCollectedBy().getName());
                                }
                            });

                    return dto;
                });
    }

    public BookingResponseDTO getBooking(Long bookingId, Long userId, Role role) {
        Booking booking = getBookingOrThrow(bookingId);
        if (role.equals(Role.USER) && !booking.getClient().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No podes ver este turno");
        }
        BookingResponseDTO response = buildBookingResponseDTO(booking);
        if (!role.equals(Role.USER)) {
            response.setObservations(booking.getObservations());
            response.setCancelledByName(booking.getCancelledBy() != null
                    ? booking.getCancelledBy().getName() : null);
        }
        return response;
    }

    public BigDecimal getClientDebt(Long clientId,Long requesterId) {
        User requester = userRepository.findById(requesterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if (requester.getRole().equals(Role.USER) && !requesterId.equals(clientId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tenés permiso para ver la deuda de otro cliente");
        }
        return bookingRepository.findDebtByClientId(
                clientId,
                PaymentStatus.NO_PAGADO,
                BookingStatus.FINALIZADO,
                PaymentStatus.PAGADO,
                PaymentType.DEVOLUCION
        );
    }

    public List<BookingListDTO> getClientHistory(Long clientId,Long requesterId) {
        User requester = userRepository.findById(requesterId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        if (requester.getRole().equals(Role.USER) && !requesterId.equals(clientId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tenés permiso para ver el historial de otro cliente");
        }
        return bookingRepository
                .findByClientIdOrderByStartDatetimeDesc(clientId)
                .stream()
                .map(BookingListDTO::fromEntity)
                .toList();
    }

    @Transactional
    public BookingResponseDTO processRefund(Long bookingId, ProcessRefundRequestDTO dto, User employee) {
        Booking booking = getBookingOrThrow(bookingId);
        if (!booking.getBookingStatus().equals(BookingStatus.CANCELADO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El turno no está cancelado");
        }
        if (booking.getRefunded()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "La devolución ya fue procesada");
        }
        Payment refund = paymentRepository
                .findByBookingIdAndTypeAndStatus(bookingId, PaymentType.DEVOLUCION, PaymentStatus.PENDIENTE)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No hay devolución pendiente"));
        refund.setMethod(dto.getPaymentMethod());
        refund.setCollectedBy(employee);
        refund.setStatus(PaymentStatus.PAGADO);
        refund.setTransactionId(dto.getTransactionId());
        paymentRepository.save(refund);
        booking.setRefunded(true);
        bookingRepository.save(booking);
        return buildBookingResponseDTO(booking);
    }

    private Booking getBookingOrThrow(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Turno no encontrado"));
    }

    private Optional<Payment> findLastCollector(Long bookingId) {
        return paymentRepository.findFirstByBookingIdAndTypeOrderByCreatedAtDesc(
                bookingId, PaymentType.PAGO_TOTAL
        );
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public BookingResponseDTO rescheduleBooking(RescheduleBookingRequestDTO dto, User employee) {
        Long clientId = bookingRepository.findClientIdById(dto.getOriginalBookingId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Turno no encontrado"));
        // El turno y lo pagado se leen recien con los locks tomados, para no transferir credito ya devuelto por MP
        Space space = lockActiveSpaceOrThrow(dto.getSpaceId());
        lockClientOrThrow(clientId);
        Booking original = getBookingOrThrow(dto.getOriginalBookingId());
        if (original.getBookingStatus().equals(BookingStatus.FINALIZADO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No se puede reprogramar un turno finalizado");
        }
        if (original.getBookingStatus().equals(BookingStatus.CANCELADO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El turno ya está cancelado");
        }
        if (original.isRecurring()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "No se puede reprogramar un turno fijo");
        }
        SystemConfig config = getSystemConfig();
        long hoursTillBooking = ChronoUnit.HOURS.between(LocalDateTime.now(), original.getStartDatetime());
        if (hoursTillBooking < config.getCancellationHoursLimit()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    String.format("No se puede reprogramar con menos de %d horas de anticipación",
                            config.getCancellationHoursLimit()));
        }
        BigDecimal alreadyPaid = paymentRepository.findTotalByBookingIdExcludingType(
                original.getId(),
                PaymentType.DEVOLUCION,
                PaymentStatus.PAGADO
        );
        boolean onAccount = Boolean.TRUE.equals(original.getAccountBalance());
        if (original.getCreatedBy() == null && !onAccount && alreadyPaid.signum() == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede reprogramar una reserva web sin pagos registrados");
        }
        int slots = original.getSlots() != null ? original.getSlots() : 1;
        LocalDateTime endDatetime = dto.getStartDatetime().plusMinutes(space.getSlotDuration() * slots);
        if (bookingRepository.existsActiveBookingInSlot(
                space.getId(), dto.getStartDatetime(), endDatetime, original.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "El espacio ya está reservado en ese horario");
        }
        BigDecimal newPrice = pricingService.getPriceForSlot(space, dto.getStartDatetime())
                .multiply(BigDecimal.valueOf(slots));
        original.setBookingStatus(BookingStatus.CANCELADO);
        original.setCancelledAt(LocalDateTime.now());
        original.setCancellationReason(dto.getCancellationReason() != null
                ? dto.getCancellationReason()
                : "Reprogramado");
        original.setCancelledBy(employee);
        original.setRefunded(false);
        bookingRepository.save(original);
        Booking newBooking = buildBooking(
                original.getClient(),
                space,
                dto.getStartDatetime(),
                endDatetime,
                newPrice
        );
        newBooking.setSlots(slots);
        newBooking.setAccountBalance(onAccount);
        newBooking.setRescheduledFrom(original);
        newBooking.setCreatedBy(employee);
        newBooking.setTermsAccepted(dto.getTermsAccepted());
        newBooking.setTermsAcceptedAt(LocalDateTime.now());
        newBooking.setBookingStatus(BookingStatus.CONFIRMADO);
        Booking saved = bookingRepository.save(newBooking);
        saved.setBookingNumber("BK-" + String.format("%08d", saved.getId()));
        paymentRepository.save(buildTransferPayment(original,newBooking,alreadyPaid,employee));
        saved.setPaymentStatus(calculatePaymentStatus(saved.getId(), newPrice));
        bookingRepository.save(saved);
        scheduleReminder(saved);
        // ver esto de vuelta scheduleNotification(saved, NotificationType.CANCELACION);
        whatsAppService.sendRescheduleNotification(original, saved);
        BookingResponseDTO response = buildBookingResponseDTO(saved);
        // booking_number es updatable = false: el setter de arriba solo cambia el objeto, se guarda con esta query.
        // Va al final porque limpia la sesion de Hibernate.
        bookingRepository.flush();
        bookingRepository.updateBookingNumber(saved.getId(), saved.getBookingNumber());
        return response;
    }

    //public void markAsPaymentError(Long bookingId){
      //  Booking booking = getBookingOrThrow(bookingId);
        //booking.setBookingStatus(BookingStatus.ERROR_DE_PAGO);
        //bookingRepository.save(booking);
    //}

    @Transactional
    public void markAbsent(Long bookingId, User employee) {
        Booking booking = getBookingOrThrow(bookingId);
        if (!booking.getBookingStatus().equals(BookingStatus.CONFIRMADO)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El turno no está confirmado");
        }
        booking.setBookingStatus(BookingStatus.FINALIZADO);
        booking.setMarkedAbsentBy(employee);
        bookingRepository.save(booking);
        whatsAppService.sendAbsentNotification(booking);
    }

    public ComplexScheduleResponseDTO getComplexSchedule() {
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();
        List<ComplexSchedule> yesterdaySchedules = findSchedules(today.minusDays(1));
        for (ComplexSchedule schedule : yesterdaySchedules) {
            boolean crossesMidnight = schedule.getClosingTime().equals(LocalTime.MIDNIGHT)
                    || schedule.getClosingTime().isBefore(schedule.getOpeningTime());
            if (crossesMidnight && now.isBefore(schedule.getClosingTime())) {
                return new ComplexScheduleResponseDTO(schedule.getOpeningTime(),formatDayOfWeek(today.minusDays(1).getDayOfWeek()), schedule.getClosingTime(),true);
            }
        }
        List<ComplexSchedule> todaySchedules = findSchedules(today);
        for (ComplexSchedule schedule : todaySchedules) {
            boolean crossesMidnight = schedule.getClosingTime().equals(LocalTime.MIDNIGHT)
                    || schedule.getClosingTime().isBefore(schedule.getOpeningTime());
            boolean isOpen = crossesMidnight
                    ? !now.isBefore(schedule.getOpeningTime()) || now.isBefore(schedule.getClosingTime())
                    : !now.isBefore(schedule.getOpeningTime()) && now.isBefore(schedule.getClosingTime());
            if (isOpen) {
                return new ComplexScheduleResponseDTO(
                        schedule.getOpeningTime(),
                        formatDayOfWeek(today.getDayOfWeek()),
                        schedule.getClosingTime(),
                        true
                );
            }
        }
        for (ComplexSchedule schedule : todaySchedules) {
            if (now.isBefore(schedule.getOpeningTime())) {
                return new ComplexScheduleResponseDTO(
                        schedule.getOpeningTime(),
                        formatDayType(DayType.HOY),
                        schedule.getClosingTime(),
                        false
                );
            }
        }
        for (int i = 1; i <= 7; i++) {
            LocalDate nextDay = today.plusDays(i);
            List<ComplexSchedule> schedules = findSchedules(nextDay);
            if (!schedules.isEmpty()) {
                ComplexSchedule first = schedules.getFirst();
                return new ComplexScheduleResponseDTO(
                        first.getOpeningTime(),
                        formatDayOfWeek(nextDay.getDayOfWeek()),
                        first.getClosingTime(),
                        false
                );
            }
        }
        return new ComplexScheduleResponseDTO();
    }

    private String formatDayType(DayType dayType) {
        return switch (dayType) {
            case LUNES -> "Lunes";
            case MARTES -> "Martes";
            case MIERCOLES -> "Miércoles";
            case JUEVES -> "Jueves";
            case VIERNES -> "Viernes";
            case SABADO -> "Sábado";
            case DOMINGO -> "Domingo";
            default -> dayType.name();
        };
    }


    private List<ComplexSchedule> findSchedules(LocalDate date) {
        DayType specificDay = switch (date.getDayOfWeek()) {
            case MONDAY -> DayType.LUNES;
            case TUESDAY -> DayType.MARTES;
            case WEDNESDAY -> DayType.MIERCOLES;
            case THURSDAY -> DayType.JUEVES;
            case FRIDAY -> DayType.VIERNES;
            case SATURDAY -> DayType.SABADO;
            case SUNDAY -> DayType.DOMINGO;
        };
        List<ComplexSchedule> schedules =
                complexScheduleRepository.findAllByDayTypeOrderByOpeningTime(specificDay);
        if (!schedules.isEmpty()) {
            return schedules;
        }
        DayType grouped = switch (date.getDayOfWeek()) {
            case MONDAY, TUESDAY, WEDNESDAY, THURSDAY, FRIDAY -> DayType.DIA_DE_SEMANA;
            case SATURDAY, SUNDAY -> DayType.FIN_DE_SEMANA;
        };
        return complexScheduleRepository.findAllByDayTypeOrderByOpeningTime(grouped);
    }

    private String formatDayOfWeek(DayOfWeek day) {
        return switch (day) {
            case MONDAY -> "Lunes";
            case TUESDAY -> "Martes";
            case WEDNESDAY -> "Miércoles";
            case THURSDAY -> "Jueves";
            case FRIDAY -> "Viernes";
            case SATURDAY -> "Sábado";
            case SUNDAY -> "Domingo";
        };
    }

    private Integer countAvailableSlotsForDate(LocalDate date) {
        List<Space> spaces = spaceRepository.findByIsActiveTrue();
        int totalAvailable = 0;
        LocalDateTime now = LocalDateTime.now();
        for (Space space : spaces) {
            List<SpaceSchedule> schedules = resolveSchedules(space.getId(), date.getDayOfWeek());
            if (schedules.isEmpty()) continue;
            LocalDateTime queryStart = date.atStartOfDay();
            LocalDateTime queryEnd = date.plusDays(1).atStartOfDay();
            for (SpaceSchedule schedule : schedules) {
                LocalDateTime scheduleEnd = date.atTime(schedule.getClosingTime());
                boolean crossesMidnight = !schedule.getClosingTime().isAfter(schedule.getOpeningTime());
                if (crossesMidnight) {
                    scheduleEnd = date.plusDays(1).atTime(schedule.getClosingTime());
                }
                if (scheduleEnd.isAfter(queryEnd)) {
                    queryEnd = scheduleEnd;
                }
            }
            List<Booking> occupied = bookingRepository.findBySpaceAndDateRange(
                    space.getId(),
                    queryStart,
                    queryEnd,
                    BookingStatus.CANCELADO);
            for (SpaceSchedule schedule : schedules) {
                LocalDateTime scheduleStart = date.atTime(schedule.getOpeningTime());
                LocalDateTime scheduleEnd = date.atTime(schedule.getClosingTime());
                boolean crossesMidnight = !schedule.getClosingTime().isAfter(schedule.getOpeningTime());
                if (crossesMidnight) {
                    scheduleEnd = date.plusDays(1).atTime(schedule.getClosingTime());
                }
                LocalDateTime current = scheduleStart;
                while (current.isBefore(scheduleEnd)) {
                    LocalDateTime slotEnd = current.plusMinutes(space.getSlotDuration());
                    if (slotEnd.isAfter(scheduleEnd)) break;
                    if (current.isAfter(now)) {
                        final LocalDateTime slotStart = current;
                        boolean isOccupied = occupied.stream().anyMatch(b ->
                                b.getStartDatetime().isBefore(slotEnd) &&
                                        b.getEndDatetime().isAfter(slotStart)
                        );
                        if (!isOccupied) {
                            totalAvailable++;
                        }
                    }
                    current = slotEnd;
                }
            }
        }
        return totalAvailable;
    }

    public Integer countAvailableSlotsToday() {
        return countAvailableSlotsForDate(LocalDate.now());
    }

    public BookingResponseDTO getNextBooking(Long clientId) {
        return bookingRepository
                .findNextBookingByClientId(clientId,LocalDateTime.now(),BookingStatus.CONFIRMADO,PageRequest.of(0, 1))
                .stream()
                .findFirst()
                .map(this::buildBookingResponseDTO)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NO_CONTENT, "No tenés turnos próximos"));
    }

    private Optional<SpaceSchedule> resolveScheduleOptional(Long spaceId, DayOfWeek dayOfWeek) {
        DayType specificDay = pricingService.resolveSpecificDayType(dayOfWeek);
        DayType generalDay = pricingService.resolveDayType(dayOfWeek);

        return spaceScheduleRepository
                .findBySpaceIdAndDayType(spaceId, specificDay)
                .or(() -> spaceScheduleRepository.findBySpaceIdAndDayType(spaceId, generalDay));
    }

    private List<SpaceSchedule> resolveSchedules(Long spaceId, DayOfWeek dayOfWeek) {
        DayType specificDay = pricingService.resolveSpecificDayType(dayOfWeek);
        DayType generalDay = pricingService.resolveDayType(dayOfWeek);
        List<SpaceSchedule> specificSchedules = spaceScheduleRepository
                .findAllBySpaceIdAndDayType(spaceId, specificDay);
        if (!specificSchedules.isEmpty()) {
            return specificSchedules;
        }
        List<SpaceSchedule> generalSchedules = spaceScheduleRepository
                .findAllBySpaceIdAndDayType(spaceId, generalDay);
        if (!generalSchedules.isEmpty()) {
            return generalSchedules;
        }
        return spaceScheduleRepository
                .findAllBySpaceIdAndDayType(spaceId, pricingService.resolveGroupDay(dayOfWeek));
    }

    @Transactional
    public void addObservations(Long bookingId, String content) {
        Booking booking = bookingRepository.findById(bookingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Turno no encontrado"));
        booking.setObservations(content);
        bookingRepository.save(booking);
    }

    public AvailabilitySummaryDTO getAvailabilityNext30Days(Long spaceId) {
        LocalDate today = LocalDate.now();
        LocalDate endDate = today.plusDays(30);
        Space space = spaceRepository.findByIdAndIsActiveTrue(spaceId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Espacio no encontrado"));
        List<SpaceSchedule> allSchedules = spaceScheduleRepository
                .findBySpaceIdIn(List.of(spaceId));
        List<Booking> allBookings = bookingRepository
                .findBySpaceIdInAndDateRange(
                        List.of(spaceId),
                        today.atStartOfDay(),
                        endDate.plusDays(1).atStartOfDay(),
                        BookingStatus.CANCELADO);
        Map<Long, List<SpaceSchedule>> schedulesBySpace = allSchedules.stream()
                .collect(Collectors.groupingBy(s -> s.getSpace().getId()));
        Map<Long, List<Booking>> bookingsBySpace = allBookings.stream()
                .collect(Collectors.groupingBy(b -> b.getSpace().getId()));
        List<DailyAvailabilityDTO> days = new ArrayList<>();
        int total = 0;
        for (int i = 0; i < 30; i++) {
            LocalDate date = today.plusDays(i);
            DayOfWeek dayOfWeek = date.getDayOfWeek();
            List<SpaceSchedule> schedules = resolveSchedulesInMemory(
                    schedulesBySpace.getOrDefault(spaceId, List.of()),
                    dayOfWeek);
            List<Booking> bookings = bookingsBySpace
                    .getOrDefault(spaceId, List.of());
            int slotsForDay = countSlotsForSpace(space, schedules, bookings, date);
            days.add(new DailyAvailabilityDTO(date, slotsForDay));
            total += slotsForDay;
        }
        return new AvailabilitySummaryDTO(days, total);
    }

    private List<SpaceSchedule> resolveSchedulesInMemory(List<SpaceSchedule> allSchedules, DayOfWeek dayOfWeek) {
        DayType specificDay = pricingService.resolveSpecificDayType(dayOfWeek);
        DayType generalDay = pricingService.resolveDayType(dayOfWeek);
        DayType groupDay = pricingService.resolveGroupDay(dayOfWeek);
        List<SpaceSchedule> specific = allSchedules.stream()
                .filter(s -> s.getDayType() == specificDay)
                .toList();
        if (!specific.isEmpty()) {
            return specific;
        }
        List<SpaceSchedule> general = allSchedules.stream()
                .filter(s -> s.getDayType() == generalDay)
                .toList();
        if (!general.isEmpty()) {
            return general;
        }
        return allSchedules.stream()
                .filter(s -> s.getDayType() == groupDay)
                .toList();
    }

    private int countSlotsForSpace(Space space, List<SpaceSchedule> schedules, List<Booking> bookings, LocalDate date) {
        int count = 0;
        LocalDateTime now = LocalDateTime.now();
        boolean isToday = date.equals(now.toLocalDate());
        for (SpaceSchedule schedule : schedules) {
            LocalDateTime startOfDay = date.atTime(schedule.getOpeningTime());
            LocalDateTime endOfDay = date.atTime(schedule.getClosingTime());
            boolean crossesMidnight = !schedule.getClosingTime().isAfter(schedule.getOpeningTime());
            if (crossesMidnight) {
                endOfDay = date.plusDays(1).atTime(schedule.getClosingTime());
            }
            LocalDateTime current = startOfDay;
            while (current.isBefore(endOfDay)) {
                LocalDateTime slotEnd = current.plusMinutes(space.getSlotDuration());
                if (slotEnd.isAfter(endOfDay)) break;
                final LocalDateTime slotStart = current;
                boolean occupied = bookings.stream().anyMatch(b ->
                        b.getStartDatetime().isBefore(slotEnd) &&
                                b.getEndDatetime().isAfter(slotStart)
                );
                if (!occupied && (!isToday || slotStart.isAfter(now))) {
                    count++;
                }
                current = slotEnd;
            }
        }
        return count;
    }

    // Sin @Transactional a proposito: la reserva se confirma (y se libera el lock del espacio)
    // antes de llamar a Mercado Pago, para no bloquear el espacio mientras dura la llamada HTTP.
    public BookingWebCreatedResponseDTO createBookingAndPayment(ClientBookingRequestDTO dto, User client) {
        if (dto.getPaymentType() != PaymentType.SEÑA && dto.getPaymentType() != PaymentType.PAGO_TOTAL) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Tipo de pago invalido");
        }
        TransactionTemplate tx = new TransactionTemplate(transactionManager);
        tx.setIsolationLevel(TransactionDefinition.ISOLATION_READ_COMMITTED);
        BookingResponseDTO bookingResponse = tx.execute(status -> createBookingByClient(dto, client));
        try {
            Booking bookingEntity = getBookingEntity(bookingResponse.getId());
            String mpUrl = mercadoPagoService.createPreference(bookingEntity, dto.getPaymentType());
            log.info("Booking {} creado exitosamente con preferencia de MP", bookingResponse.getId());
            return new BookingWebCreatedResponseDTO(bookingResponse, mpUrl);
        } catch (Exception e) {
            log.error("Error creando preferencia de MP para booking {}: {}",
                    bookingResponse.getId(), e.getMessage(), e);
            markAsPaymentError(bookingResponse.getId());
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error al procesar el pago en Mercado Pago. Por favor intentá de nuevo.");
        }
    }

    public Booking getBookingEntity(Long id) {
        return bookingRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Turno no encontrado"));
    }

    public void markAsPaymentError(Long bookingId) {
        Booking booking = getBookingOrThrow(bookingId);
        if (booking.getBookingStatus() != BookingStatus.CONFIRMADO) {
            return;
        }
        booking.setBookingStatus(BookingStatus.CANCELADO);
        booking.setCancelledAt(LocalDateTime.now());
        booking.setCancellationReason(CANCEL_REASON_PAYMENT_ERROR);
        try {
            bookingRepository.save(booking);
        } catch (ObjectOptimisticLockingFailureException e) {
            log.info("La reserva {} cambió mientras fallaba el checkout; se conserva ese cambio.", bookingId);
        }
    }

    @Scheduled(cron = "0 * * * * *")
    public void cancelExpiredUnpaidBookings() {
        try {
            new TransactionTemplate(transactionManager).execute(status -> {
                cancelExpiredUnpaidBookingsInTransaction();
                return null;
            });
        } catch (ObjectOptimisticLockingFailureException e) {
            log.info("Conflicto con un pago concurrente al cancelar reservas vencidas; se reintenta en el próximo ciclo.");
        }
    }

    private void cancelExpiredUnpaidBookingsInTransaction() {
        LocalDateTime expiryThreshold = LocalDateTime.now().minusMinutes(PAYMENT_HOLD_MINUTES + PAYMENT_GRACE_MINUTES);
        LocalDateTime now = LocalDateTime.now();
        List<Booking> expiredBookings = bookingRepository.findExpiredUnpaidBookings(
                BookingStatus.CONFIRMADO,
                PaymentStatus.NO_PAGADO,
                expiryThreshold,
                now);
        for (Booking booking : expiredBookings) {
            booking.setBookingStatus(BookingStatus.CANCELADO);
            booking.setCancelledAt(now);
            booking.setCancellationReason(CANCEL_REASON_PAYMENT_TIMEOUT);
        }
        if (!expiredBookings.isEmpty()) {
            bookingRepository.saveAll(expiredBookings);
            log.info("Se cancelaron {} reservas expiradas sin pago.", expiredBookings.size());
        }
    }

    public PaymentStatusDTO getPaymentStatus(Long bookingId, Long userId) {
        Booking booking = getBookingOrThrow(bookingId);
        User requester = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario no encontrado"));
        boolean isClient = Objects.equals(booking.getClient().getId(), userId);
        boolean isAdmin = requester.getRole() == Role.ADMIN;
        boolean isEmployee = requester.getRole() == Role.EMPLOYEE;
        if (!isClient && !isAdmin && !isEmployee) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "No tenés permisos para ver el estado de esta reserva");
        }
        PaymentStatusDTO paymentStatusDTO = new PaymentStatusDTO();
        paymentStatusDTO.setPaymentStatus(booking.getPaymentStatus().toString());
        paymentStatusDTO.setBookingStatus(booking.getBookingStatus().toString());
        paymentStatusDTO.setRefundPending(paymentRepository.findByBookingId(bookingId).stream()
                .anyMatch(p -> p.getType() == PaymentType.DEVOLUCION_PENDIENTE
                        && p.getStatus() != PaymentStatus.REEMBOLSADO));
        return paymentStatusDTO;
    }

    public String getTermsAndConditions() {
        return systemConfigService.getTermsAndConditions();
    }

    public boolean isOnVacation(){
        return systemConfigService.isOnVacation();
    }
}