package vn.bluemoon.payment;

import java.time.LocalDate;

public record PaymentHistoryView(
        String id,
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
        String amount,
        String recordedAt,
        String recordedBy,
        String recorderName,
        String originalAmount,
        String status,
        String adjustedAt,
        String adjustedBy,
        String adjusterName) {
}
