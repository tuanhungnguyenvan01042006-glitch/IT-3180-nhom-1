package vn.bluemoon.reporting;

import java.time.LocalDate;

public record FeeStatisticsItem(
        String feeTypeId,
        String feeTypeName,
        boolean mandatory,
        String feeId,
        String feeName,
        String collectionPeriodId,
        LocalDate periodMonth,
        LocalDate startsOn,
        LocalDate endsOn,
        String amountDue,
        String amountCollected,
        String amountOutstanding,
        Long householdObligations,
        Long householdsPaid,
        Long householdsPartiallyPaid,
        Long householdsUnpaid,
        String collectionTrackingStatus) {
}
