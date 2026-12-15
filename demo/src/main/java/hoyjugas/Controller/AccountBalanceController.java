package hoyjugas.Controller;

import hoyjugas.Config.UserDetailsImpl;
import hoyjugas.DTO.AccountBalance.*;
import hoyjugas.DTO.Booking.BookingIdRequestDTO;
import hoyjugas.DTO.RecurringBooking.RecurringBookingIdRequestDTO;
import hoyjugas.DTO.User.ClientIdRequestDTO;
import hoyjugas.Enum.PaymentType;
import hoyjugas.Model.AccountPayment;
import hoyjugas.Model.Payment;
import hoyjugas.Model.User;
import hoyjugas.Repository.PaymentRepository;
import hoyjugas.Service.AccountBalanceService;
import hoyjugas.Service.PaymentService;
import hoyjugas.Service.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/account-balance")
@RequiredArgsConstructor
public class AccountBalanceController {

    private final AccountBalanceService accountBalanceService;
    private final UserService userService;
    private final PaymentService paymentService;

    @PostMapping("/toggle-client")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<?> toggleClient(@Valid @RequestBody ToggleAccountClientRequestDTO dto) {
        userService.validateStaffPin(dto.getEmployeePin());
        accountBalanceService.toggleAccountClient(dto.getClientId());
        return ResponseEntity.ok(Map.of("message", "Cuenta corriente del cliente actualizada"));
    }

    @PostMapping("/toggle-booking")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<?> toggleBooking(@Valid @RequestBody BookingIdRequestDTO dto) {
        userService.validateStaffPin(dto.getEmployeePin());
        accountBalanceService.toggleAccountBalance(dto.getId());
        return ResponseEntity.ok(Map.of("message", "Estado de cuenta corriente actualizado"));
    }

    @PostMapping("/toggle-recurring")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<?> toggleRecurring(@Valid @RequestBody RecurringBookingIdRequestDTO dto) {
        userService.validateStaffPin(dto.getEmployeePin());
        accountBalanceService.toggleRecurringAccountBalance(dto.getRecurringBookingId());
        return ResponseEntity.ok(Map.of("message", "Cuenta corriente actualizada para los turnos futuros del ciclo"));
    }

    @PostMapping("/debt")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<AccountDebtDTO> getDebt(@Valid @RequestBody ClientIdRequestDTO dto) {
        return ResponseEntity.ok(accountBalanceService.getDebt(dto.getId()));
    }

    @PostMapping("/pay")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<AccountDebtDTO> pay(@Valid @RequestBody PayAccountRequestDTO dto) {
        User employee = userService.validateStaffPin(dto.getEmployeePin());
        return ResponseEntity.ok(accountBalanceService.pay(dto, employee));
    }

    @PostMapping("/payment-history")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<List<AccountPayment>> history(@Valid @RequestBody ClientIdRequestDTO dto) {
        return ResponseEntity.ok(accountBalanceService.getPaymentHistory(dto.getId()));
    }

    @GetMapping("/pending-refunds")//POR EL BENDITO CASO DE QUE TARDE EL PAGO Y LE CAGUEN EL TURNO JIJOX
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<List<PendingRefundDTO>> getPendingRefunds() {
        return ResponseEntity.ok(paymentService.getPendingRefunds());
    }

    @PostMapping("/pending-refunds/by-client")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<List<PendingRefundDTO>> getPendingRefundsByClient(@Valid @RequestBody ClientIdRequestDTO dto) {
        return ResponseEntity.ok(paymentService.getPendingRefundsByClient(dto.getId()));
    }

    @PostMapping("/total-debt")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<AccountTotalDebtDTO> totalDebt(@Valid @RequestBody ClientIdRequestDTO dto) {
        return ResponseEntity.ok(accountBalanceService.getTotalDebt(dto.getId()));
    }

    @PostMapping("/my-total-debt")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<AccountTotalDebtDTO> myTotalDebt(@AuthenticationPrincipal UserDetailsImpl me) {
        return ResponseEntity.ok(accountBalanceService.getTotalDebt(me.getId()));
    }
}
