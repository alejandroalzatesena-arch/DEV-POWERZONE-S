package app.powerzone.reports;

import app.powerzone.common.ApiException;
import app.powerzone.common.SecurityUtils;
import app.powerzone.reports.dto.RevenueReportRow;
import app.powerzone.reports.dto.RoutineUsageRow;
import app.powerzone.reports.dto.UserReportRow;
import java.io.ByteArrayOutputStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reports")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
public class ReportController {

    private static final MediaType XLSX = MediaType.parseMediaType(
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");

    private final ReportRepository repo;

    public ReportController(ReportRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/revenue")
    public List<RevenueReportRow> revenue(@RequestParam(required = false) LocalDate from,
                                          @RequestParam(required = false) LocalDate to) {
        Range r = range(from, to);
        return repo.revenue(SecurityUtils.currentGymId(), r.from, r.to);
    }

    @GetMapping("/users")
    public List<UserReportRow> users(@RequestParam(required = false) LocalDate from,
                                     @RequestParam(required = false) LocalDate to) {
        Range r = range(from, to);
        return repo.newUsers(SecurityUtils.currentGymId(), r.from, r.to);
    }

    @GetMapping("/routines")
    public List<RoutineUsageRow> routines() {
        return repo.routineUsage(SecurityUtils.currentGymId());
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> export(@RequestParam String type,
                                         @RequestParam(defaultValue = "csv") String format,
                                         @RequestParam(required = false) LocalDate from,
                                         @RequestParam(required = false) LocalDate to) {
        Range r = range(from, to);
        ReportData data = data(type, r);
        String normalized = format == null ? "csv" : format.trim().toLowerCase(Locale.ROOT);

        byte[] body;
        MediaType media;
        String extension;
        switch (normalized) {
            case "csv" -> {
                body = toCsv(data).getBytes(StandardCharsets.UTF_8);
                media = MediaType.parseMediaType("text/csv; charset=utf-8");
                extension = "csv";
            }
            case "pdf" -> {
                String filename = data.name() + ".pdf";
                body = pdf(toCsv(data), filename);
                media = MediaType.APPLICATION_PDF;
                extension = "pdf";
            }
            case "xlsx", "excel" -> {
                body = toXlsx(data);
                media = XLSX;
                extension = "xlsx";
            }
            default -> throw ApiException.badRequest(
                    "INVALID_REPORT_FORMAT", "Formato de exportacion invalido. Usa csv, pdf o xlsx.");
        }

        String filename = data.name() + "." + extension;
        return ResponseEntity.ok()
                .contentType(media)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(body);
    }

    private ReportData data(String type, Range r) {
        long gymId = SecurityUtils.currentGymId();
        return switch (type) {
            case "revenue" -> new ReportData(
                    "reporte-ingresos",
                    List.of("periodo", "pagos", "monto_centavos"),
                    repo.revenue(gymId, r.from, r.to).stream()
                            .map(row -> Arrays.<Object>asList(row.period(), row.payments(), row.amountCents()))
                            .toList());
            case "users" -> new ReportData(
                    "reporte-usuarios",
                    List.of("periodo", "usuarios_nuevos", "usuarios_activos"),
                    repo.newUsers(gymId, r.from, r.to).stream()
                            .map(row -> Arrays.<Object>asList(row.period(), row.newUsers(), row.activeUsers()))
                            .toList());
            case "routines" -> new ReportData(
                    "reporte-rutinas",
                    List.of("rutina", "asignaciones", "asignaciones_activas"),
                    repo.routineUsage(gymId).stream()
                            .map(row -> Arrays.<Object>asList(row.routineName(), row.assignments(), row.activeAssignments()))
                            .toList());
            default -> throw ApiException.badRequest("INVALID_REPORT_TYPE", "Tipo de reporte invalido.");
        };
    }

    private static String toCsv(ReportData data) {
        StringBuilder sb = new StringBuilder();
        sb.append(String.join(",", data.headers())).append('\n');
        for (List<Object> row : data.rows()) {
            for (int i = 0; i < row.size(); i++) {
                if (i > 0) sb.append(',');
                Object value = row.get(i);
                if (value instanceof Number number) {
                    sb.append(number);
                } else {
                    sb.append(quote(value == null ? "" : value.toString()));
                }
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private static byte[] toXlsx(ReportData data) {
        try (XSSFWorkbook workbook = new XSSFWorkbook();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet(data.name());
            Row header = sheet.createRow(0);
            for (int i = 0; i < data.headers().size(); i++) {
                header.createCell(i).setCellValue(data.headers().get(i));
            }
            int index = 1;
            for (List<Object> values : data.rows()) {
                Row row = sheet.createRow(index++);
                for (int i = 0; i < values.size(); i++) {
                    Object value = values.get(i);
                    if (value instanceof Number number) {
                        row.createCell(i).setCellValue(number.doubleValue());
                    } else {
                        row.createCell(i).setCellValue(value == null ? "" : value.toString());
                    }
                }
            }
            for (int i = 0; i < data.headers().size(); i++) {
                sheet.setColumnWidth(i, 22 * 256);
            }
            workbook.write(out);
            return out.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("No se pudo generar el archivo XLSX", ex);
        }
    }

    private static String quote(String s) {
        return '"' + (s == null ? "" : s.replace("\"", "\"\"")) + '"';
    }

    private static byte[] pdf(String text, String title) {
        // PDF minimo valido con contenido de texto para descarga; el frontend tambien usa CSV/Excel.
        String safe = text.replace("\\", "\\\\").replace("(", "\\(").replace(")", "\\)").replace("\r", "").replace("\n", "\\n");
        String content = "BT /F1 10 Tf 40 800 Td (" + title + ") Tj 0 -20 Td (" + safe.substring(0, Math.min(safe.length(), 1800)) + ") Tj ET";
        byte[] stream = content.getBytes(StandardCharsets.US_ASCII);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (PrintWriter w = new PrintWriter(out, true, StandardCharsets.ISO_8859_1)) {
            w.print("%PDF-1.4\n");
            int o1 = out.size(); w.print("1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n");
            int o2 = out.size(); w.print("2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n");
            int o3 = out.size(); w.print("3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R /Resources << /Font << /F1 5 0 R >> >> >> endobj\n");
            int o4 = out.size(); w.print("4 0 obj << /Length " + stream.length + " >> stream\n"); w.flush(); out.write(stream); w.print("\nendstream endobj\n");
            int o5 = out.size(); w.print("5 0 obj << /Type /Font /Subtype /Type1 /BaseFont /Helvetica >> endobj\n");
            int xref = out.size();
            w.print("xref\n0 6\n0000000000 65535 f \n");
            w.printf("%010d 00000 n \n%010d 00000 n \n%010d 00000 n \n%010d 00000 n \n%010d 00000 n \n", o1,o2,o3,o4,o5);
            w.print("trailer << /Root 1 0 R /Size 6 >>\nstartxref\n" + xref + "\n%%EOF");
        } catch (Exception e) { throw new IllegalStateException(e); }
        return out.toByteArray();
    }

    private static Range range(LocalDate from, LocalDate to) {
        LocalDate t = to == null ? LocalDate.now() : to;
        LocalDate f = from == null ? t.minusMonths(6).withDayOfMonth(1) : from;
        if (f.isAfter(t)) throw ApiException.badRequest("INVALID_DATE_RANGE", "Rango de fechas invalido.");
        return new Range(f, t);
    }

    private record Range(LocalDate from, LocalDate to) {}

    private record ReportData(String name, List<String> headers, List<List<Object>> rows) {}
}
