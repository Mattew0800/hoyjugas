package hoyjugas.Controller;

import hoyjugas.Config.UserDetailsImpl;
import hoyjugas.DTO.AccountBalance.AccountDebtDTO;
import hoyjugas.DTO.AccountBalance.AccountTotalDebtDTO;
import hoyjugas.DTO.AccountBalance.PayAccountRequestDTO;
import hoyjugas.DTO.AccountBalance.ToggleAccountClientRequestDTO;
import hoyjugas.DTO.Booking.BookingIdRequestDTO;
import hoyjugas.DTO.RecurringBooking.RecurringBookingIdRequestDTO;
import hoyjugas.DTO.User.ClientIdRequestDTO;
import hoyjugas.Enum.PaymentType;
import hoyjugas.Model.AccountPayment;
import hoyjugas.Model.Payment;
import hoyjugas.Model.User;
import hoyjugas.Repository.PaymentRepository;
import hoyjugas.Service.AccountBalanceService;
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
    private final PaymentRepository paymentRepository;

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

    @GetMapping("/pending-refunds")//POR EL BENDITO EDGE CASE DE QUE MP ESTE CAÍDO
    public ResponseEntity<List<Payment>> getPendingRefunds() {
        List<Payment> pending = paymentRepository.findByType(PaymentType.DEVOLUCION_PENDIENTE);
        return ResponseEntity.ok(pending);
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
