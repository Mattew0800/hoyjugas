package hoyjugas.Controller;

import hoyjugas.Config.UserDetailsImpl;
import hoyjugas.DTO.Booking.*;
import hoyjugas.DTO.Booking.BookingDetailRequestDTO;
import hoyjugas.DTO.ComplexSchedule.ComplexScheduleResponseDTO;
import hoyjugas.DTO.Payment.CompleteBookingPaymentDTO;
import hoyjugas.DTO.Payment.PaymentStatusDTO;
import hoyjugas.DTO.Space.SpaceCardDTO;
import hoyjugas.DTO.Space.SpaceIdRequestDTO;
import hoyjugas.DTO.Space.SpaceSimpleResponseDTO;
import hoyjugas.Enum.Role;
import hoyjugas.Model.User;
import hoyjugas.Service.*;
import jakarta.validation.Valid;
import hoyjugas.Service.SpaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.Pageable;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/bookings")
@RequiredArgsConstructor
public class BookingController {

    private final BookingService bookingService;
    private final UserService userService;
    private final WhatsAppService whatsAppService;
    private final SpaceService spaceService;
    private final RateLimitService rateLimitService;

    @PostMapping("/create")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<BookingResponseDTO> createBookingByEmployee(@Valid @RequestBody EmployeeBookingRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(bookingService.createBookingByEmployee(dto, userService.validateStaffPin(dto.getEmployeePin())));
    }

    @PostMapping("/public/create")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<BookingWebCreatedResponseDTO> createBookingByClient(@Valid @RequestBody ClientBookingRequestDTO dto, @AuthenticationPrincipal UserDetailsImpl client) {
        rateLimitService.consume("booking-create:" + client.getId(), RateLimitService.BOOKING_USER);
        User user = userService.getClientById(client.getId());
        BookingWebCreatedResponseDTO result = bookingService.createBookingAndPayment(dto, user);
        return ResponseEntity.status(HttpStatus.CREATED).body(new BookingWebCreatedResponseDTO(result.getBooking(), result.getMpUrl()));
    }

    @PostMapping("/detail")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<BookingResponseDTO> getBooking(@Valid @RequestBody BookingDetailRequestDTO dto,@AuthenticationPrincipal UserDetailsImpl client) {
        return ResponseEntity.ok(bookingService.getBooking(dto.getBookingId(),client.getId(),client.getRole()));
    }

    @PostMapping("/complete")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<BookingResponseDTO> completeBooking(@Valid @RequestBody CompleteBookingPaymentDTO dto) {
        return ResponseEntity.ok(bookingService.completeBooking(dto.getBookingId(), dto, userService.validateStaffPin(dto.getEmployeePin()),dto.getObservations()));
    }

    @PostMapping("/cancel")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<BookingResponseDTO> cancelBooking(@Valid @RequestBody CancelBookingRequestDTO dto,@AuthenticationPrincipal UserDetailsImpl me) {
        User cancelledBy;
        if (me.getRole() == Role.EMPLOYEE || me.getRole() == Role.ADMIN) {
            cancelledBy = userService.validateStaffPin(dto.getEmployeePin());
        } else {
            cancelledBy = userService.findById(me.getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Usuario no encontrado"));
        }
        return ResponseEntity.ok(bookingService.cancelBooking(dto, cancelledBy));
    }

    @PostMapping("/list")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<Page<BookingListDTO>> getBookings(@Valid @RequestBody BookingFilterRequestDTO dto) {
        Pageable pageable = PageRequest.of(dto.getPage(),dto.getSize(),Sort.by(Sort.Direction.fromString(dto.getSortDirection()), dto.getSortBy())
        );
        return ResponseEntity.ok(bookingService.getBookings(
                dto.getClientId(),
                dto.getSpaceId(),
                dto.getStatus(),
                dto.getEmployeeId(),
                dto.getDateFrom(),
                dto.getDateTo(),
                pageable
        ));
    }

    @GetMapping("/my-bookings")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<Page<BookingListDTO>> getMyBookings(
            @Valid @ModelAttribute BookingFilterRequestDTO dto,
            @AuthenticationPrincipal UserDetailsImpl me) {
        return ResponseEntity.ok(bookingService.getBookings(
                me.getId(),
                dto.getSpaceId(),
                dto.getStatus(),
                null,
                dto.getDateFrom(),
                dto.getDateTo(),
                PageRequest.of(dto.getPage(), dto.getSize(),
                        Sort.by(Sort.Direction.fromString(dto.getSortDirection()), dto.getSortBy()))
        ));
    }
//    @PostMapping("/process-refund")
//    @PreAuthorize("hasRole('EMPLOYEE')")
//    public ResponseEntity<BookingResponseDTO> processRefund(
//            @Valid @RequestBody ProcessRefundRequestDTO dto) {
//        User employee = userService.validateStaffPin(dto.getEmployeePin());
//        return ResponseEntity.ok(bookingService.processRefund(dto.getBookingId(), dto, employee));
//    }


//    @PostMapping("/client-debt")
//    @PreAuthorize("hasRole('USER')")
//    public ResponseEntity<BigDecimal> getClientDebt(@Valid @RequestBody ClientIdRequestDTO dto,@AuthenticationPrincipal UserDetailsImpl me) {
//        return ResponseEntity.ok(bookingService.getClientDebt(dto.getClientId(),me.getId()));
//    }

    @PostMapping("/reschedule")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<BookingResponseDTO> rescheduleBooking(@Valid @RequestBody RescheduleBookingRequestDTO dto) {
        if (dto.getEmployeePin() == null || dto.getEmployeePin().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El PIN es obligatorio");
        }
        User employee = userService.validateStaffPin(dto.getEmployeePin());
        return ResponseEntity.ok(bookingService.rescheduleBooking(dto, employee));
    }

    @PostMapping("/mark-absent")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<?> markAbsent(@Valid @RequestBody MarkAbsentRequestDTO dto) {
        bookingService.markAbsent(dto.getBookingId(), userService.validateStaffPin(dto.getEmployeePin()));
        return ResponseEntity.ok(Map.of("message","Reserva marcada como ausente exitosamente"));
    }

    @PostMapping("/test-reminder")
    public ResponseEntity<Void>testReminder() {
        whatsAppService.sendBookingReminder(bookingService.getBookingEntity(307L), BigDecimal.valueOf(120000));
        return ResponseEntity.ok().build();
    }

    @PostMapping("test-cancellation")
    public ResponseEntity<Void>testCancellation() {
        whatsAppService.sendCancellationNotification(bookingService.getBookingEntity(310L));
        return ResponseEntity.ok().build();
    }

    @PostMapping("/add-observation")
    @PreAuthorize("hasAnyRole('EMPLOYEE')")
    public ResponseEntity<?> addObservation(@Valid @RequestBody BookingObservationRequestDTO dto) {
        bookingService.addObservations(dto.getBookingId(), dto.getContent());
        return ResponseEntity.ok(Map.of("message", "Observación agregada correctamente"));
    }

    @GetMapping("/next")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<BookingResponseDTO> getNextBooking(@AuthenticationPrincipal UserDetailsImpl me) {
        return ResponseEntity.ok(bookingService.getNextBooking(me.getId()));
    }

    @PostMapping("/verify-payment-status")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<PaymentStatusDTO>verifyPaymentStatus(@AuthenticationPrincipal UserDetailsImpl me, @RequestBody @Valid BookingIdRequestDTO dto ){
        return ResponseEntity.ok(bookingService.getPaymentStatus(dto.getId(), me.getId()));
    }

    //------------------------ENDPOINTS PUBLICOS----------------------------------------------------
    @GetMapping("/available-slots-today")
    public ResponseEntity<?> getAvailableSlotsToday() {
        return ResponseEntity.ok(Map.of("Turnos disponibles totales:",bookingService.countAvailableSlotsToday()));
    }

    @GetMapping("/schedule")
    public ResponseEntity<ComplexScheduleResponseDTO> getComplexSchedule() {
        return ResponseEntity.ok(bookingService.getComplexSchedule());
    }

    @PostMapping("/availability")
    public ResponseEntity<List<SpaceAvailabilityDTO>> getAvailability(@Valid @RequestBody AvailabilityRequestDTO dto) {
        return ResponseEntity.ok(bookingService.getAvailability(dto.getSpaceId(), dto.getDate()));
    }

    @GetMapping("/spaces-card")
    public ResponseEntity<List<SpaceCardDTO>> getSpaceCards() {
        return ResponseEntity.ok(spaceService.getSpaceCards());
    }

    @PostMapping("/space-card")
    public ResponseEntity<SpaceCardDTO> getSpace(@Valid @RequestBody SpaceIdRequestDTO dto) {
        return ResponseEntity.ok(spaceService.getSpaceCard(dto.getSpaceId()));
    }

    @PostMapping("/availability-next-30-days")
    public ResponseEntity<AvailabilitySummaryDTO> getAvailabilityNext30Days(@Valid @RequestBody SpaceIdRequestDTO dto) {
        return ResponseEntity.ok(bookingService.getAvailabilityNext30Days(dto.getSpaceId()));
    }

    @PostMapping("/get-deposit-value")
    public ResponseEntity<SpaceSimpleResponseDTO>getDepositValue(@Valid @RequestBody SpaceIdRequestDTO dto){
        return ResponseEntity.ok(spaceService.getSpaceDepositValue(dto.getSpaceId()));
    }

    @GetMapping("/get-terms")
    public ResponseEntity<String> getTerms() {
        return ResponseEntity.ok(bookingService.getTermsAndConditions());
    }

    @GetMapping("/is-on-vacation")
    public ResponseEntity<Boolean> isOnVacation() {
        return ResponseEntity.ok(bookingService.isOnVacation());
    }
}
