package hoyjugas.DTO.AccountBalance;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.math.BigDecimal;

@Data
@AllArgsConstructor
public class AccountTotalDebtDTO {
    private BigDecimal totalDebt;
}