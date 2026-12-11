package vn.bluemoon.reporting;

import java.util.List;

public record HouseholdStatisticsItem(
        String householdFeeId,
        String feeId,
        String feeName,
        String feeTypeName,
        String periodLabel,
        String amountDue,
        String amountCollected,
        String amountOutstanding,
        String paymentStatus,
        List<Payment> payments) {
    public record Payment(String id, String amount, String recordedAt, String status) {}
}
