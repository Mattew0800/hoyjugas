package hoyjugas.DTO.Report;

import hoyjugas.Enum.ReportFormat;
import lombok.Data;
import java.time.LocalDateTime;

//dto que sirve para filtro general
@Data
public class ReportRequestDTO {
    private ReportFormat format = ReportFormat.PDF;
    private Boolean enabled;
    private Boolean isActive;
    private Boolean lowStock;
    private Long categoryId;
    private Long supplierId;
    private String search;
    private Long conceptId;
    private LocalDateTime dateFrom;
    private LocalDateTime dateTo;
}
