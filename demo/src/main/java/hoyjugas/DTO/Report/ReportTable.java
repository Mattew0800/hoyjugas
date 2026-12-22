package hoyjugas.DTO.Report;

import java.util.List;

/**
 * Listado ya armado, independiente del formato de salida (PDF o Excel).
 * totalRow es opcional (null si el listado no suma nada) y tiene el mismo largo que headers.
 */
public record ReportTable(
        String title,
        String filters,
        List<String> headers,
        List<List<String>> rows,
        List<String> totalRow
) {}
