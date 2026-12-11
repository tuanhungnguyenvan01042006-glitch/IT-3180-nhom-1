package vn.bluemoon.payment;

public record PaymentAdjustmentView(
        String id,
        String householdFeeId,
        String originalAmount,
        String amount,
        String status,
        String amountDue,
        String paidAmount,
        String remainingAmount,
        String paymentStatus) {
}
