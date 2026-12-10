package vn.bluemoon.payment;

public record PaymentView(
        String id,
        String householdFeeId,
        String paymentAmount,
        String recordedAt,
        String amountDue,
        String paidAmount,
        String remainingAmount,
        String status) {
}
