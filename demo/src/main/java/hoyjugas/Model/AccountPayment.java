package hoyjugas.Model;

import hoyjugas.Enum.PaymentMethod;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "account_payment")
@Getter
@Setter
@NoArgsConstructor
public class AccountPayment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "client_id", nullable = false)
    private User client;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING) @Column(nullable = false, columnDefinition = "VARCHAR(30)")
    private PaymentMethod paymentMethod;

    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "collected_by", nullable = false)
    private User collectedBy;

    @Column(unique = true, length = 36)
    private String operationId;

    @Column(nullable = false, columnDefinition = "BOOLEAN NOT NULL DEFAULT FALSE")
    private boolean payTotal;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();
}
