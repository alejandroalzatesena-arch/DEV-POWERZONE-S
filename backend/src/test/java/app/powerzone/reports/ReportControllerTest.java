package app.powerzone.reports;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import app.powerzone.common.ApiException;
import app.powerzone.common.TenantContext;
import app.powerzone.reports.dto.RevenueReportRow;
import app.powerzone.reports.dto.RoutineUsageRow;
import app.powerzone.reports.dto.UserReportRow;
import java.io.ByteArrayInputStream;
import java.time.LocalDate;
import java.util.List;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class ReportControllerTest {

    @Mock ReportRepository repo;
    @InjectMocks ReportController controller;

    @AfterEach void clear() { TenantContext.clear(); }

    @Test
    void revenueUsesTenantAndRange() {
        TenantContext.setGymId(5L);
        when(repo.revenue(eq(5L), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(new RevenueReportRow("2026-12", 2, 5000)));
        var rows = controller.revenue(LocalDate.parse("2026-12-01"), LocalDate.parse("2026-12-31"));
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).amountCents()).isEqualTo(5000);
    }

    @Test
    void exportCsvReturnsAttachment() {
        TenantContext.setGymId(5L);
        when(repo.routineUsage(5L)).thenReturn(List.of(new RoutineUsageRow("Fuerza", 3, 2)));
        var resp = controller.export("routines", "csv", null, null);
        assertThat(resp.getHeaders().getFirst("Content-Disposition")).contains("reporte-rutinas.csv");
        assertThat(new String(resp.getBody())).contains("Fuerza");
    }

    @Test
    void exportXlsxReturnsWorkbook() throws Exception {
        TenantContext.setGymId(5L);
        when(repo.routineUsage(5L)).thenReturn(List.of(new RoutineUsageRow("Fuerza", 3, 2)));

        var resp = controller.export("routines", "xlsx", null, null);

        assertThat(resp.getHeaders().getFirst("Content-Disposition")).contains("reporte-rutinas.xlsx");
        assertThat(resp.getHeaders().getContentType().toString())
                .isEqualTo("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
        try (var workbook = new XSSFWorkbook(new ByteArrayInputStream(resp.getBody()))) {
            var sheet = workbook.getSheetAt(0);
            assertThat(sheet.getRow(0).getCell(0).getStringCellValue()).isEqualTo("rutina");
            assertThat(sheet.getRow(1).getCell(0).getStringCellValue()).isEqualTo("Fuerza");
            assertThat(sheet.getRow(1).getCell(1).getNumericCellValue()).isEqualTo(3d);
        }
    }

    @Test
    void rejectsUnknownExportFormat() {
        TenantContext.setGymId(5L);

        assertThatThrownBy(() -> controller.export("routines", "xml", null, null))
                .isInstanceOf(ApiException.class)
                .satisfies(error -> assertThat(((ApiException) error).code())
                        .isEqualTo("INVALID_REPORT_FORMAT"));
    }
}
