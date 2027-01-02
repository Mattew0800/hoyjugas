package hoyjugas.DTO.Report;

import java.util.List;

public record ReportTable(
        String title,
        String filters,
        List<String> headers,
        List<List<String>> rows,
        List<String> totalRow
) {}
