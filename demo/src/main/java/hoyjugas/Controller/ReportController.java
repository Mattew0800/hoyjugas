package hoyjugas.Controller;

import hoyjugas.DTO.Report.ReportRequestDTO;
import hoyjugas.DTO.Report.ReportTable;
import hoyjugas.Enum.ReportFormat;
import hoyjugas.Service.ExcelService;
import hoyjugas.Service.PdfReportService;
import hoyjugas.Service.ReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Listados imprimibles (PDF A4) y descargables (Excel). El formato se elige en el body ("PDF" o "EXCEL").
 * Los comprobantes de un solo registro siguen en TicketController.
 */
@RestController
@RequestMapping("/reports")
@RequiredArgsConstructor
public class ReportController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportService reportService;
    private final PdfReportService pdfReportService;
    private final ExcelService excelService;

    @PostMapping("/clients")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> clients(@Valid @RequestBody(required = false) ReportRequestDTO dto) {
        ReportRequestDTO request = orDefault(dto);
        return respond(reportService.clients(request), request, "clientes");
    }

    @PostMapping("/employees")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> employees(@Valid @RequestBody(required = false) ReportRequestDTO dto) {
        ReportRequestDTO request = orDefault(dto);
        return respond(reportService.employees(request), request, "empleados");
    }

    @PostMapping("/products")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> products(@Valid @RequestBody(required = false) ReportRequestDTO dto) {
        ReportRequestDTO request = orDefault(dto);
        return respond(reportService.products(request), request, "productos");
    }

    @PostMapping("/inventory")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> inventory(@Valid @RequestBody(required = false) ReportRequestDTO dto) {
        ReportRequestDTO request = orDefault(dto);
        return respond(reportService.inventory(request), request, "inventario");
    }

    @PostMapping("/suppliers")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> suppliers(@Valid @RequestBody(required = false) ReportRequestDTO dto) {
        ReportRequestDTO request = orDefault(dto);
        return respond(reportService.suppliers(request), request, "proveedores");
    }

    @PostMapping("/categories")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> categories(@Valid @RequestBody(required = false) ReportRequestDTO dto) {
        ReportRequestDTO request = orDefault(dto);
        return respond(reportService.categories(request), request, "rubros");
    }

    @PostMapping("/expenses")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<byte[]> expenses(@Valid @RequestBody(required = false) ReportRequestDTO dto) {
        ReportRequestDTO request = orDefault(dto);
        return respond(reportService.expenses(request), request, "gastos");
    }

    private ReportRequestDTO orDefault(ReportRequestDTO dto) {
        return dto != null ? dto : new ReportRequestDTO();
    }

    private ResponseEntity<byte[]> respond(ReportTable table, ReportRequestDTO dto, String name) {
        String filename = "listado-" + name + "-" + LocalDate.now();
        if (dto.getFormat() == ReportFormat.EXCEL) {
            List<List<String>> rows = new ArrayList<>(table.rows());
            if (table.totalRow() != null) {
                rows.add(table.totalRow());
            }
            byte[] excel = excelService.export(table.headers(), rows, table.title());
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=" + filename + ".xlsx")
                    .contentType(XLSX)
                    .body(excel);
        }
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=" + filename + ".pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdfReportService.render(table));
    }
}
