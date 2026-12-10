package vn.bluemoon.payment;

import java.time.LocalDate;
import java.util.List;

public record PaymentHistoryOptions(
        List<HouseholdOption> households,
        List<FeeOption> fees) {
    public record HouseholdOption(String id, String code, String headName, String apartmentNumber) {}
    public record FeeOption(String id, String name, LocalDate periodMonth) {}
}
