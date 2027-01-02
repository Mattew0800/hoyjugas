package hoyjugas.DTO.AccountBalance;

import hoyjugas.Enum.PaymentMethod;
import hoyjugas.Model.AccountPayment;
import hoyjugas.Model.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AccountPaymentDTO(
        Long id,
        BigDecimal amount,
        PaymentMethod paymentMethod,
        LocalDateTime createdAt,
        PersonDTO client,
        PersonDTO collectedBy
) {
    public record PersonDTO(Long id, String name) {
        static PersonDTO of(User user) {
            return new PersonDTO(user.getId(), user.getName());
        }
    }

    public static AccountPaymentDTO fromEntity(AccountPayment payment) {
        return new AccountPaymentDTO(
                payment.getId(),
                payment.getAmount(),
                payment.getPaymentMethod(),
                payment.getCreatedAt(),
                PersonDTO.of(payment.getClient()),
                PersonDTO.of(payment.getCollectedBy())
        );
    }
}
