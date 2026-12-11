package vn.bluemoon.reporting;

import java.util.List;

public record HouseholdStatisticsOptions(List<HouseholdOption> households, List<FeeOption> fees) {
    public record HouseholdOption(String id, String code, String apartmentNumber) {}

    public record FeeOption(String id, String name, String feeTypeName, boolean mandatory, String periodLabel) {}
}
