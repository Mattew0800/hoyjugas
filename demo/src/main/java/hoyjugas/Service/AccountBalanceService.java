package hoyjugas.Service;

import hoyjugas.DTO.AccountBalance.AccountDebtBookingDTO;
import hoyjugas.DTO.AccountBalance.AccountDebtDTO;
import hoyjugas.DTO.AccountBalance.AccountPaymentDTO;
import hoyjugas.DTO.AccountBalance.AccountTotalDebtDTO;
import hoyjugas.DTO.AccountBalance.PayAccountRequestDTO;
import hoyjugas.Enum.*;
import hoyjugas.Model.*;
import hoyjugas.Repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static hoyjugas.Service.FormatUtils.formatAmount;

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
    public void toggleAccountClient(Long clientId, Boolean enabled) {
        User client = lockClientOrThrow(clientId);
        client.setAccountClient(enabled != null ? enabled : !client.getAccountClient());
        userRepository.save(client);
    }

    @Transactional
    public void toggleAccountBalance(Long bookingId, Boolean enabled) {
        Booking b = bookingRepository.findById(bookingId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Turno no encontrado"));
        boolean newValue = enabled != null ? enabled : !b.getAccountBalance();
        if (newValue) {
            lockClientOrThrow(b.getClient().getId());
        }
        b.setAccountBalance(newValue);
        bookingRepository.save(b);
    }

    @Transactional
    public void toggleRecurringAccountBalance(Long recurringBookingId, Boolean enabled) {
        List<Booking> future = bookingRepository
                .findByRecurringBookingIdAndStartDatetimeAfterAndBookingStatusNot(
                        recurringBookingId, LocalDateTime.now(), BookingStatus.CANCELADO);
        boolean newValue = enabled != null ? enabled : future.stream().findFirst()
                .map(b -> !b.getAccountBalance()).orElse(true);
        if (newValue && !future.isEmpty()) {
            lockClientOrThrow(future.get(0).getClient().getId());
        }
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

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public AccountDebtDTO pay(PayAccountRequestDTO dto, User employee) {
        if (!dto.isPayTotal() && dto.getAmount() == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Ingresá el monto a cobrar");
        }
        User client = lockClientOrThrow(dto.getClientId());
        if (isAlreadyRegistered(dto)) {
            return getDebt(client.getId());
        }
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
        if (dto.getExpectedDebt() != null && dto.getExpectedDebt().compareTo(totalDebt) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "La deuda cambió, ahora es de $" + formatAmount(totalDebt) + ". Revisala antes de cobrar");
        }
        BigDecimal amount = dto.isPayTotal() ? totalDebt : dto.getAmount();
        if (amount.compareTo(totalDebt) > 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "El monto no puede superar la deuda de $" + totalDebt);
        }
        String transactionId = dto.getTransactionId() == null || dto.getTransactionId().isBlank()
                ? null : dto.getTransactionId().trim();
        if (transactionId != null && paymentRepository.findByTransactionId(transactionId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Ese número de transacción ya está registrado");
        }
        boolean first = true;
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
            if (first) {
                p.setTransactionId(transactionId);
            } else if (transactionId != null) {
                p.setNotes("Pagado con la transacción " + transactionId);
            }
            first = false;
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
        record.setOperationId(dto.getOperationId());
        record.setPayTotal(dto.isPayTotal());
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

    private boolean isAlreadyRegistered(PayAccountRequestDTO dto) {
        if (dto.getOperationId() == null) {
            return false;
        }
        AccountPayment existing = accountPaymentRepository.findByOperationId(dto.getOperationId()).orElse(null);
        if (existing == null) {
            return false;
        }
        boolean sameData = existing.getClient().getId().equals(dto.getClientId())
                && existing.getPaymentMethod() == dto.getPaymentMethod()
                && existing.isPayTotal() == dto.isPayTotal()
                && (dto.isPayTotal() || existing.getAmount().compareTo(dto.getAmount()) == 0);
        if (!sameData) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Esa operación ya se registró con otros datos, actualizá la pantalla");
        }
        return true;
    }

    @Transactional(readOnly = true)
    public List<AccountPaymentDTO> getPaymentHistory(Long clientId) {
        return accountPaymentRepository.findByClientIdOrderByCreatedAtDesc(clientId).stream()
                .map(AccountPaymentDTO::fromEntity)
                .toList();
    }

    @Transactional(readOnly = true)
    public void validateNoOpenAccount(Long clientId) {
        BigDecimal debt = getTotalDebt(clientId).getTotalDebt();
        if (debt.signum() > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede promover: el cliente debe $" + formatAmount(debt) + " en cuenta corriente");
        }
        boolean hasUpcoming = bookingRepository.findByClientIdOrderByStartDatetimeDesc(clientId).stream()
                .anyMatch(b -> Boolean.TRUE.equals(b.getAccountBalance())
                        && b.getBookingStatus() == BookingStatus.CONFIRMADO
                        && b.getEndDatetime().isAfter(LocalDateTime.now()));
        if (hasUpcoming) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "No se puede promover: el cliente tiene turnos pendientes en cuenta corriente");
        }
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

    private User lockClientOrThrow(Long id) {
        userRepository.findByIdForUpdate(id);
        return getClientOrThrow(id);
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