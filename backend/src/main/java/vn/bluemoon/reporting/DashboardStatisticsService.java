package vn.bluemoon.reporting;

import java.time.LocalDate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class DashboardStatisticsService {
    private final FeeStatisticsService feeStatisticsService;
    private final TimeStatisticsService timeStatisticsService;
    private final ResidentStatisticsService residentStatisticsService;

    public DashboardStatisticsService(
            FeeStatisticsService feeStatisticsService,
            TimeStatisticsService timeStatisticsService,
            ResidentStatisticsService residentStatisticsService) {
        this.feeStatisticsService = feeStatisticsService;
        this.timeStatisticsService = timeStatisticsService;
        this.residentStatisticsService = residentStatisticsService;
    }

    @Transactional(readOnly = true)
    public DashboardStatisticsReport report(
            LocalDate from, LocalDate to, TimeStatisticsGroupBy groupBy) {
        FeeStatisticsTotals feeTotals = feeStatisticsService.report(null, null, true).totals();
        TimeStatisticsReport timeReport = timeStatisticsService.report(from, to, groupBy);
        ResidentStatisticsReport residentReport = residentStatisticsService.report(from, to);

        return new DashboardStatisticsReport(
                from,
                to,
                groupBy,
                new DashboardStatisticsReport.FinancialSummary(
                        feeTotals.amountDue(),
                        feeTotals.amountCollected(),
                        feeTotals.amountOutstanding()),
                new DashboardStatisticsReport.PaymentStatus(
                        feeTotals.householdObligations(),
                        feeTotals.householdsPaid(),
                        feeTotals.householdsPartiallyPaid(),
                        feeTotals.householdsUnpaid()),
                timeReport.points(),
                residentReport);
    }
}
