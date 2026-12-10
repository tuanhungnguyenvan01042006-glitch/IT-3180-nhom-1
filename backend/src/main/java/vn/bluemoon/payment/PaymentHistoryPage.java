package vn.bluemoon.payment;

import java.util.List;

public record PaymentHistoryPage(
        List<PaymentHistoryView> items,
        int page,
        int size,
        long totalElements,
        int totalPages) {
}
