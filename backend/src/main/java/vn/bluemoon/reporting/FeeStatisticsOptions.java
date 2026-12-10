package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.List;

public record FeeStatisticsOptions(
        List<FeeTypeOption> feeTypes,
        List<CollectionPeriodOption> collectionPeriods) {
    public record FeeTypeOption(String id, String name, boolean mandatory) {
    }

    public record CollectionPeriodOption(
            String id,
            LocalDate periodMonth,
            LocalDate startsOn,
            LocalDate endsOn) {
    }
}
