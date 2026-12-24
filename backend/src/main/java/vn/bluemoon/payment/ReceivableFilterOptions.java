package vn.bluemoon.payment;

import java.time.LocalDate;
import java.util.List;

public record ReceivableFilterOptions(
        List<HouseholdOption> households,
        List<PeriodOption> collectionPeriods,
        List<TypeOption> feeTypes) {
    public record TypeOption(String id, String name) {}
    public record HouseholdOption(String id, String code, String headName, String apartmentNumber) {}
    public record PeriodOption(String id, LocalDate periodMonth, String feeName, String feeTypeName) {}
}
