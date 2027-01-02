package hoyjugas.Repository;

import hoyjugas.Model.AccountPayment;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AccountPaymentRepository extends JpaRepository<AccountPayment, Long> {
    List<AccountPayment> findByClientIdOrderByCreatedAtDesc(Long clientId);
    Optional<AccountPayment> findByOperationId(String operationId);
}