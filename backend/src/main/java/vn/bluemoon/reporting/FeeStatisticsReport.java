package vn.bluemoon.reporting;

import java.util.List;

public record FeeStatisticsReport(List<FeeStatisticsItem> items, FeeStatisticsTotals totals) {
}
