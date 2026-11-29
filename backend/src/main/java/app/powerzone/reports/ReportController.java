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
import java.util.List;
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
        String csv;
        String filename;
        switch (type) {
            case "revenue" -> {
                filename = "reporte-ingresos." + ext(format);
                csv = csvRevenue(repo.revenue(SecurityUtils.currentGymId(), r.from, r.to));
            }
            case "users" -> {
                filename = "reporte-usuarios." + ext(format);
                csv = csvUsers(repo.newUsers(SecurityUtils.currentGymId(), r.from, r.to));
            }
            case "routines" -> {
                filename = "reporte-rutinas." + ext(format);
                csv = csvRoutines(repo.routineUsage(SecurityUtils.currentGymId()));
            }
            default -> throw ApiException.badRequest("INVALID_REPORT_TYPE", "Tipo de reporte invalido.");
        }
        byte[] body = "pdf".equalsIgnoreCase(format) ? pdf(csv, filename) : csv.getBytes(StandardCharsets.UTF_8);
        MediaType media = "pdf".equalsIgnoreCase(format) ? MediaType.APPLICATION_PDF : MediaType.parseMediaType("text/csv; charset=utf-8");
        return ResponseEntity.ok()
                .contentType(media)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                .body(body);
    }

    private static String csvRevenue(List<RevenueReportRow> rows) {
        StringBuilder sb = new StringBuilder("periodo,pagos,monto_centavos\n");
        for (RevenueReportRow r : rows) sb.append(r.period()).append(',').append(r.payments()).append(',').append(r.amountCents()).append('\n');
        return sb.toString();
    }
    private static String csvUsers(List<UserReportRow> rows) {
        StringBuilder sb = new StringBuilder("periodo,usuarios_nuevos,usuarios_activos\n");
        for (UserReportRow r : rows) sb.append(r.period()).append(',').append(r.newUsers()).append(',').append(r.activeUsers()).append('\n');
        return sb.toString();
    }
    private static String csvRoutines(List<RoutineUsageRow> rows) {
        StringBuilder sb = new StringBuilder("rutina,asignaciones,asignaciones_activas\n");
        for (RoutineUsageRow r : rows) sb.append(escape(r.routineName())).append(',').append(r.assignments()).append(',').append(r.activeAssignments()).append('\n');
        return sb.toString();
    }
    private static String escape(String s) { return '"' + (s == null ? "" : s.replace("\"", "\"\"")) + '"'; }
    private static String ext(String format) { return "pdf".equalsIgnoreCase(format) ? "pdf" : "csv"; }

    private static byte[] pdf(String text, String title) {
        // PDF mínimo válido con contenido de texto para descarga; el frontend también usa CSV/Excel.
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
}
