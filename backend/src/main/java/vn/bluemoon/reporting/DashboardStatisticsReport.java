package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.List;

public record DashboardStatisticsReport(
        LocalDate from,
        LocalDate to,
        TimeStatisticsGroupBy groupBy,
        FinancialSummary financial,
        PaymentStatus paymentStatus,
        List<TimeStatisticsPoint> collectionTrend,
        ResidentStatisticsReport residents) {
    public record FinancialSummary(String amountDue, String amountCollected, String amountOutstanding) {}

    public record PaymentStatus(long obligations, long paid, long partiallyPaid, long unpaid) {}
}
