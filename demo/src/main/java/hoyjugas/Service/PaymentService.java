package hoyjugas.Service;

import hoyjugas.DTO.AccountBalance.PendingRefundDTO;
import hoyjugas.Enum.PaymentStatus;
import hoyjugas.Enum.PaymentType;
import hoyjugas.Repository.PaymentRepository;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
@AllArgsConstructor
public class PaymentService {
    private final PaymentRepository paymentRepository;

    @Transactional(readOnly = true)
    public List<PendingRefundDTO> getPendingRefunds() {
        return paymentRepository.findByType(PaymentType.DEVOLUCION_PENDIENTE)
                .stream().filter(p -> p.getStatus() != PaymentStatus.REEMBOLSADO)
                .map(PendingRefundDTO::fromEntity).toList();
    }

    @Transactional(readOnly = true)
    public List<PendingRefundDTO> getPendingRefundsByClient(Long clientId) {
        List<PendingRefundDTO> result = paymentRepository
                .findByTypeAndClientId(PaymentType.DEVOLUCION_PENDIENTE, clientId)
                .stream().filter(p -> p.getStatus() != PaymentStatus.REEMBOLSADO)
                .map(PendingRefundDTO::fromEntity).toList();
        if (result.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "El cliente no tiene devoluciones pendientes");
        }
        return result;
    }
}
