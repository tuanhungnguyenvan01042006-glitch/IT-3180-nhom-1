package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.List;

public record ResidentStatisticsReport(
        LocalDate asOfDate,
        ChangePeriod changePeriod,
        Summary totals,
        List<Distribution> genderDistribution,
        List<Distribution> ageDistribution,
        ResidenceCounts residence,
        List<ChangeTypeCount> changesByType,
        long totalChanges) {
    public record ChangePeriod(LocalDate fromDate, LocalDate toDate) {}

    public record Summary(long households, long residents) {}

    public record Distribution(String category, String label, long count) {}

    public record ResidenceCounts(long temporaryStay, long temporaryAbsence) {}

    public record ChangeTypeCount(String type, String label, long count) {}
}
