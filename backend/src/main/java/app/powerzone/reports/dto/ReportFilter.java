package app.powerzone.reports.dto;

import java.time.LocalDate;

public record ReportFilter(
        LocalDate from,
        LocalDate to) {
}
