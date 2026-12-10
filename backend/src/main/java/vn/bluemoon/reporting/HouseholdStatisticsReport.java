package vn.bluemoon.reporting;

import java.util.List;

public record HouseholdStatisticsReport(
        HouseholdStatisticsOptions.HouseholdOption household,
        List<HouseholdStatisticsItem> items,
        Totals totals,
        long voluntaryFeesNotTracked,
        List<Contribution> contributions,
        String contributionTotal) {
    public record Contribution(String id, String feeId, String feeName, String amount,
                               String recordedAt, String status) {}
    public record Totals(
            String amountDue,
            String amountCollected,
            String amountOutstanding,
            long obligations,
            long paid,
            long partiallyPaid,
            long unpaid) {}
}
