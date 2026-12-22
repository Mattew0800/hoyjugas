package hoyjugas.Service;

import com.itextpdf.io.font.constants.StandardFonts;
import com.itextpdf.kernel.colors.Color;
import com.itextpdf.kernel.colors.ColorConstants;
import com.itextpdf.kernel.colors.DeviceRgb;
import com.itextpdf.kernel.font.PdfFont;
import com.itextpdf.kernel.font.PdfFontFactory;
import com.itextpdf.kernel.geom.PageSize;
import com.itextpdf.kernel.pdf.PdfDocument;
import com.itextpdf.kernel.pdf.PdfWriter;
import com.itextpdf.layout.Document;
import com.itextpdf.layout.element.Cell;
import com.itextpdf.layout.element.Paragraph;
import com.itextpdf.layout.element.Table;
import com.itextpdf.layout.properties.TextAlignment;
import com.itextpdf.layout.properties.UnitValue;
import com.itextpdf.layout.properties.VerticalAlignment;
import hoyjugas.DTO.Report.ReportTable;
import hoyjugas.Model.SystemConfig;
import hoyjugas.Repository.SystemConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.regex.Pattern;

/**
 * PDF A4 de un listado. Pasa a horizontal solo cuando hay muchas columnas,
 * repite el encabezado en cada pagina y numera las paginas.
 */
@Service
@RequiredArgsConstructor
public class PdfReportService {

    private static final int MAX_PORTRAIT_COLUMNS = 6;
    private static final Pattern NUMERIC = Pattern.compile("^[\\$\\d.,\\-\\s]+$");
    private static final Color ZEBRA = new DeviceRgb(242, 242, 242);
    private static final Color TOTAL_BG = new DeviceRgb(217, 217, 217);

    private final SystemConfigRepository systemConfigRepository;

    public byte[] render(ReportTable report) {
        SystemConfig config = systemConfigRepository.findById(1)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.INTERNAL_SERVER_ERROR, "Configuración del sistema no encontrada"));
        try {
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            PdfFont bold = PdfFontFactory.createFont(StandardFonts.HELVETICA_BOLD);
            PdfFont normal = PdfFontFactory.createFont(StandardFonts.HELVETICA);
            int columns = report.headers().size();
            PageSize pageSize = columns > MAX_PORTRAIT_COLUMNS ? PageSize.A4.rotate() : PageSize.A4;
            float fontSize = columns > MAX_PORTRAIT_COLUMNS ? 8f : 9f;

            PdfDocument pdf = new PdfDocument(new PdfWriter(baos));
            // false: las paginas quedan en memoria hasta el final, para poder volver a escribir "Página x de y"
            Document document = new Document(pdf, pageSize, false);
            document.setMargins(36, 36, 44, 36);

            document.add(new Paragraph(config.getSportsComplexName())
                    .setFont(bold).setFontSize(14).setMarginBottom(0));
            document.add(new Paragraph(report.title())
                    .setFont(bold).setFontSize(12).setMarginBottom(0));
            document.add(new Paragraph("Generado: " + LocalDateTime.now()
                    .format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")))
                    .setFont(normal).setFontSize(9).setMarginBottom(0));
            document.add(new Paragraph("Filtros: " + report.filters())
                    .setFont(normal).setFontSize(9).setMarginBottom(2));
            document.add(new Paragraph("Total de registros: " + report.rows().size())
                    .setFont(normal).setFontSize(9).setMarginBottom(8));

            if (report.rows().isEmpty()) {
                document.add(new Paragraph("No hay registros para los filtros elegidos.")
                        .setFont(normal).setFontSize(10));
            } else {
                document.add(buildTable(report, bold, normal, fontSize));
            }

            int totalPages = pdf.getNumberOfPages();
            for (int page = 1; page <= totalPages; page++) {
                document.showTextAligned(
                        new Paragraph("Página " + page + " de " + totalPages)
                                .setFont(normal).setFontSize(8),
                        pageSize.getWidth() / 2, 20, page,
                        TextAlignment.CENTER, VerticalAlignment.BOTTOM, 0);
            }
            document.close();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Error generando el PDF");
        }
    }

    private Table buildTable(ReportTable report, PdfFont bold, PdfFont normal, float fontSize) {
        int columns = report.headers().size();
        float[] weights = columnWeights(report);
        boolean[] rightAligned = numericColumns(report);
        Table table = new Table(UnitValue.createPercentArray(weights)).useAllAvailableWidth();
        // Las celdas de encabezado se repiten solas en cada pagina
        for (int col = 0; col < columns; col++) {
            Cell header = new Cell()
                    .add(new Paragraph(report.headers().get(col)).setFont(bold).setFontSize(fontSize)
                            .setFontColor(ColorConstants.WHITE)
                            .setTextAlignment(rightAligned[col] ? TextAlignment.RIGHT : TextAlignment.LEFT))
                    .setBackgroundColor(ColorConstants.BLACK)
                    .setPadding(4);
            table.addHeaderCell(header);
        }
        for (int row = 0; row < report.rows().size(); row++) {
            List<String> values = report.rows().get(row);
            for (int col = 0; col < columns; col++) {
                Cell cell = new Cell()
                        .add(new Paragraph(values.get(col)).setFont(normal).setFontSize(fontSize)
                                .setTextAlignment(rightAligned[col] ? TextAlignment.RIGHT : TextAlignment.LEFT))
                        .setPadding(3);
                if (row % 2 == 1) {
                    cell.setBackgroundColor(ZEBRA);
                }
                table.addCell(cell);
            }
        }
        if (report.totalRow() != null) {
            for (int col = 0; col < columns; col++) {
                table.addCell(new Cell()
                        .add(new Paragraph(report.totalRow().get(col)).setFont(bold).setFontSize(fontSize)
                                .setTextAlignment(rightAligned[col] ? TextAlignment.RIGHT : TextAlignment.LEFT))
                        .setBackgroundColor(TOTAL_BG)
                        .setPadding(4));
            }
        }
        return table;
    }

    // El ancho de cada columna sigue el largo de su contenido (acotado), asi no se aprietan los textos largos
    private float[] columnWeights(ReportTable report) {
        int columns = report.headers().size();
        float[] weights = new float[columns];
        for (int col = 0; col < columns; col++) {
            int longest = report.headers().get(col).length();
            int limit = Math.min(report.rows().size(), 300);
            for (int row = 0; row < limit; row++) {
                longest = Math.max(longest, report.rows().get(row).get(col).length());
            }
            weights[col] = Math.max(5, Math.min(longest, 36));
        }
        return weights;
    }

    // Una columna se alinea a la derecha si todo su contenido son numeros o montos
    private boolean[] numericColumns(ReportTable report) {
        int columns = report.headers().size();
        boolean[] numeric = new boolean[columns];
        for (int col = 0; col < columns; col++) {
            boolean any = false;
            boolean all = true;
            for (List<String> row : report.rows()) {
                String value = row.get(col);
                if (value.isBlank() || "-".equals(value)) {
                    continue;
                }
                any = true;
                if (!NUMERIC.matcher(value).matches()) {
                    all = false;
                    break;
                }
            }
            numeric[col] = any && all;
        }
        return numeric;
    }
}
