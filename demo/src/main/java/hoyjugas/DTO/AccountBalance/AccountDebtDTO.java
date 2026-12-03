package hoyjugas.DTO.AccountBalance;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
@AllArgsConstructor
public class AccountDebtDTO {
    private Long clientId;
    private String clientName;
    private Boolean accountClient;
    private BigDecimal totalDebt;
    private List<AccountDebtBookingDTO> bookingsLeftToPay;
}