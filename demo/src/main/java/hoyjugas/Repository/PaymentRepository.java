package hoyjugas.Repository;

import hoyjugas.Enum.PaymentStatus;
import hoyjugas.Enum.PaymentType;
import hoyjugas.Model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByBookingId(@Param("bookingId") Long bookingId);
    @Query("""
    SELECT COALESCE(SUM(p.amount), 0)
    FROM Payment p
    WHERE p.booking.id = :bookingId
    AND p.status = 'PAGADO'
    AND p.type NOT IN ('DEVOLUCION', 'DEVOLUCION_PENDIENTE')
""")
    BigDecimal findTotalCobradoByBookingId(@Param("bookingId") Long bookingId);

    Optional<Payment> findFirstByBookingIdAndStatusOrderByCreatedAtAsc(
            Long bookingId,
            PaymentStatus status
    );

    @Query("""
    SELECT COALESCE(SUM(p.amount), 0)
    FROM Payment p
    WHERE p.booking.id = :bookingId
    AND p.type IN :types
    AND p.status = :status
    """)
    BigDecimal findTotalByBookingIdAndTypes(
            @Param("bookingId") Long bookingId,
            @Param("types") List<PaymentType> types,
            @Param("status") PaymentStatus status
    );

    @Query("""
    SELECT COALESCE(SUM(p.amount), 0)
    FROM Payment p
    WHERE p.booking.id = :bookingId
    AND p.type NOT IN :excludedTypes
    AND p.status = :status
""")
    BigDecimal findTotalByBookingIdExcludingTypes(
            @Param("bookingId") Long bookingId,
            @Param("excludedTypes") Collection<PaymentType> excludedTypes,
            @Param("status") PaymentStatus status
    );

    default BigDecimal findTotalByBookingIdExcludingType(
            Long bookingId, PaymentType excludeType, PaymentStatus status) {
        Set<PaymentType> excluded = new HashSet<>();
        excluded.add(PaymentType.DEVOLUCION_PENDIENTE);
        excluded.add(excludeType);
        return findTotalByBookingIdExcludingTypes(bookingId, excluded, status);
    }

    Optional<Payment> findFirstByBookingIdAndTypeOrderByCreatedAtDesc(
            Long bookingId,
            PaymentType type
    );

    Optional<Payment> findByBookingIdAndTypeAndStatus(Long bookingId, PaymentType type, PaymentStatus status);
    @Query("""
        SELECT COALESCE(SUM(p.amount), 0) FROM Payment p
        WHERE p.booking.id = :bookingId
        AND p.type = :type
        AND p.status = :status
        """)
    BigDecimal findTotalByBookingIdAndTypeAndStatus(
            @Param("bookingId") Long bookingId,
            @Param("type") PaymentType type,
            @Param("status") PaymentStatus status
    );

    Optional<Payment> findByTransactionId(String transactionId);

    @Query("""
    SELECT COALESCE(SUM(p.amount), 0)
    FROM Payment p
    WHERE p.booking.id = :bookingId
    AND p.type = :type
    AND p.status = :status
    """)
    BigDecimal findTotalByBookingIdAndType(
            @Param("bookingId") Long bookingId,
            @Param("type") PaymentType type,
            @Param("status") PaymentStatus status
    );
    List<Payment> findByType(PaymentType type);

    @Query("""
        SELECT p FROM Payment p
        WHERE p.type = :type
        AND p.booking.client.id = :clientId
        ORDER BY p.createdAt DESC
        """)
    List<Payment> findByTypeAndClientId(@Param("type") PaymentType type,
                                        @Param("clientId") Long clientId);
    List<Payment> findAllByBookingIdAndTypeAndStatus(Long bookingId, PaymentType type, PaymentStatus status);
}
