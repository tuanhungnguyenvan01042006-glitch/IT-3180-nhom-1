package vn.bluemoon.payment;

import java.time.LocalDate;
import java.util.List;

public record ReceivableFilterOptions(
        List<HouseholdOption> households,
        List<PeriodOption> collectionPeriods) {
    public record HouseholdOption(String id, String code, String headName, String apartmentNumber) {}
    public record PeriodOption(String id, LocalDate periodMonth) {}
}
