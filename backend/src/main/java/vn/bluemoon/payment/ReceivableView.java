package vn.bluemoon.payment;

import java.time.LocalDate;

public record ReceivableView(
        String householdFeeId,
        String householdId,
        String householdCode,
        String headName,
        String apartmentNumber,
        String feeId,
        String feeName,
        String feeTypeName,
        String collectionPeriodId,
        LocalDate periodMonth,
        LocalDate dueDate,
        String amountDue,
        String paidAmount,
        String remainingAmount,
        String status) {
}
