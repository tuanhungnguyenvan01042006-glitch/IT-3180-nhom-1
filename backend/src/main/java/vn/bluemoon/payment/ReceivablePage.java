package vn.bluemoon.payment;

import java.util.List;

public record ReceivablePage(
        List<ReceivableView> items,
        int page,
        int size,
        long totalElements,
        int totalPages,
        long incompleteCount) {
}
