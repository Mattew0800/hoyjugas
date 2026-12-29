package hoyjugas.Model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalTime;

@Entity
@Getter
@Setter
@Table(name = "system_config")
public class SystemConfig {

    @Id
    private Integer id=1;

    private Integer cancellationHoursLimit;
    private Integer reminderHoursBeforeBooking;

    @Column(columnDefinition = "TEXT")
    private String termsAndConditions;

    private Integer recurringMonthsAhead;

    private BigDecimal recurringDepositMultiplier;

    private int recurringInitialDepositTurns;
    
    private Integer maxRecurringCancellations;

    private String address; //precargar o ver si quitar ya que no es un dato del back

    private String sportsComplexName;

    private boolean onVacation=false;
}