package vn.bluemoon.reporting;

public record FeeStatisticsTotals(
        String amountDue,
        String amountCollected,
        String amountOutstanding,
        long householdObligations,
        long householdsPaid,
        long householdsPartiallyPaid,
        long householdsUnpaid,
        long voluntaryFeesNotTracked) {
}
