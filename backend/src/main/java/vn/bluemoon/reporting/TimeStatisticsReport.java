package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.List;

public record TimeStatisticsReport(
        LocalDate from,
        LocalDate to,
        TimeStatisticsGroupBy groupBy,
        List<TimeStatisticsPoint> points,
        Totals totals) {
    public record Totals(
            String amountDue,
            long obligations,
            String amountCollected,
            long payments) {}
}
