package hoyjugas.Service;

import hoyjugas.DTO.AccountBalance.AccountDebtBookingDTO;
import hoyjugas.DTO.AccountBalance.AccountDebtDTO;
import hoyjugas.DTO.AccountBalance.AccountTotalDebtDTO;
import hoyjugas.DTO.AccountBalance.PayAccountRequestDTO;
import hoyjugas.Enum.*;
import hoyjugas.Model.*;
import hoyjugas.Repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@Slf4j
@RequiredArgsConstructor
public class AccountBalanceService {

    private final BookingRepository bookingRepository;
    private final UserRepository userRepository;
    private final PaymentRepository paymentRepository;
    private final CashMovementRepository cashMovementRepository;
    private final AccountPaymentRepository accountPaymentRepository;


    @Transactional
    public void toggleAccountClient(Long clientId) {
        User client = getClientOrThrow(clientId);
        client.setAccountClient(!client.getAccountClient());
        userRepository.save(client);
    }

    @Transactional
    public void toggleAccountBalance(Long bookingId) {
        Booking b = bookingRepository.findById(bookingId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Turno no encontrado"));
        b.setAccountBalance(!b.getAccountBalance());
        bookingRepository.save(b);
    }

    @Transactional
    public void toggleRecurringAccountBalance(Long recurringBookingId) {
        List<Booking> future = bookingRepository
                .findByRecurringBookingIdAndStartDatetimeAfterAndBookingStatusNot(
                        recurringBookingId, LocalDateTime.now(), BookingStatus.CANCELADO);
        boolean newValue = future.stream().findFirst()
                .map(b -> !b.getAccountBalance()).orElse(true);
        future.forEach(b -> b.setAccountBalance(newValue));
        bookingRepository.saveAll(future);
    }

    @Transactional(readOnly = true)
    public AccountDebtDTO getDebt(Long clientId) {
        User client = getClientOrThrow(clientId);
        List<AccountDebtBookingDTO> pending = pendingBookings(clientId);
        BigDecimal total = pending.stream()
                .map(AccountDebtBookingDTO::getPendingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new AccountDebtDTO(client.getId(), client.getName(),
                client.getAccountClient(), total, pending);
    }

    @Transactional
    public AccountDebtDTO pay(PayAccountRequestDTO dto, User employee) {
        User client = getClientOrThrow(dto.getClientId());
        List<Booking> bookings = bookingRepository.findFinishedAccountBookings(
                client.getId(), BookingStatus.CANCELADO, LocalDateTime.now());
        Map<Booking, BigDecimal> pendingByBooking = new LinkedHashMap<>();
        BigDecimal totalDebt = BigDecimal.ZERO;
        for (Booking b : bookings) {
            BigDecimal p = pendingOf(b);
            if (p.signum() > 0) {
                pendingByBooking.put(b, p);
                totalDebt = totalDebt.add(p);
            }
        }
        if (totalDebt.signum() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El cliente no tiene deuda");
        }
        BigDecimal amount = dto.isPayTotal() ? totalDebt : dto.getAmount();
        if (amount.compareTo(totalDebt) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El monto no puede superar la deuda de $" + totalDebt);
        }
        BigDecimal left = amount;
        for (Map.Entry<Booking, BigDecimal> e : pendingByBooking.entrySet()) {
            if (left.signum() <= 0) break;
            BigDecimal toPay = e.getValue().min(left);
            Booking b = e.getKey();
            Payment p = new Payment();
            p.setBooking(b);
            p.setType(PaymentType.PAGO_CUENTA_CORRIENTE);
            p.setMethod(dto.getPaymentMethod());
            p.setAmount(toPay);
            p.setStatus(PaymentStatus.PAGADO);
            p.setTransactionId(dto.getTransactionId());
            p.setCollectedBy(employee);
            paymentRepository.save(p);
            b.setPaymentStatus(toPay.compareTo(e.getValue()) >= 0
                    ? PaymentStatus.PAGADO : PaymentStatus.RESERVADO);
            bookingRepository.save(b);
            left = left.subtract(toPay);
        }
        AccountPayment record = new AccountPayment();
        record.setClient(client);
        record.setAmount(amount);
        record.setPaymentMethod(dto.getPaymentMethod());
        record.setCollectedBy(employee);
        accountPaymentRepository.save(record);
        CashMovement movement = new CashMovement();
        movement.setReceiptNumber(String.format("REC-%08d", cashMovementRepository.count() + 1));
        movement.setType(CashMovementType.TURNO);
        movement.setPaymentMethod(dto.getPaymentMethod());
        movement.setAmount(amount);
        movement.setRegisteredBy(employee);
        movement.setNotes("Cobro cuenta corriente - " + client.getName());
        cashMovementRepository.save(movement);
        return getDebt(client.getId());
    }

    public List<AccountPayment> getPaymentHistory(Long clientId) {
        return accountPaymentRepository.findByClientIdOrderByCreatedAtDesc(clientId);
    }

    private List<AccountDebtBookingDTO> pendingBookings(Long clientId) {
        return bookingRepository.findFinishedAccountBookings(
                        clientId, BookingStatus.CANCELADO, LocalDateTime.now())
                .stream()
                .map(b -> {
                    BigDecimal pending = pendingOf(b);
                    return new AccountDebtBookingDTO(b.getId(), b.getBookingNumber(),
                            b.getSpace().getName(), b.getStartDatetime(),
                            b.getTotalAmount(), b.getTotalAmount().subtract(pending), pending);
                })
                .filter(d -> d.getPendingAmount().signum() > 0)
                .toList();
    }

    private BigDecimal pendingOf(Booking b) {
        BigDecimal paid = paymentRepository.findTotalByBookingIdExcludingType(
                b.getId(), PaymentType.DEVOLUCION, PaymentStatus.PAGADO);
        return b.getTotalAmount().subtract(paid).max(BigDecimal.ZERO);
    }

    private User getClientOrThrow(Long id) {
        User u = userRepository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Cliente no encontrado"));
        if (u.getRole() != Role.USER) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "El usuario no es un cliente");
        }
        return u;
    }
    @Transactional(readOnly = true)
    public AccountTotalDebtDTO getTotalDebt(Long clientId) {
        getClientOrThrow(clientId);
        BigDecimal total = pendingBookings(clientId).stream()
                .map(AccountDebtBookingDTO::getPendingAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new AccountTotalDebtDTO(total);
    }
}