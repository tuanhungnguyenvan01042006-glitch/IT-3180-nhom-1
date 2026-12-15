package vn.bluemoon.reporting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;

@Service
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class TimeStatisticsService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final TimeStatisticsRepository repository;

    public TimeStatisticsService(TimeStatisticsRepository repository) {
        this.repository = repository;
    }

    public TimeStatisticsReport report(LocalDate from, LocalDate to, TimeStatisticsGroupBy groupBy) {
        return report(from,to,groupBy,true,null,null,null);
    }

    public TimeStatisticsReport report(LocalDate from, LocalDate to, TimeStatisticsGroupBy groupBy, Boolean mandatory, Long feeTypeId, Long periodId, Long householdId) {
        Map<LocalDate, BucketTotals> buckets = new TreeMap<>();
        for (TimeStatisticsBucket bucket : repository.findObligations(from, to, groupBy, mandatory, feeTypeId, periodId, householdId)) {
            buckets.computeIfAbsent(bucket.bucket(), ignored -> new BucketTotals()).addObligations(bucket);
        }
        for (TimeStatisticsBucket bucket : repository.findPayments(from, to, groupBy, mandatory, feeTypeId, periodId, householdId)) {
            buckets.computeIfAbsent(bucket.bucket(), ignored -> new BucketTotals()).addPayments(bucket);
        }

        BigDecimal amountDue = ZERO;
        BigDecimal amountCollected = ZERO;
        long obligations = 0;
        long payments = 0;
        var points = new java.util.ArrayList<TimeStatisticsPoint>();
        for (Map.Entry<LocalDate, BucketTotals> entry : buckets.entrySet()) {
            BucketTotals totals = entry.getValue();
            amountDue = amountDue.add(totals.amountDue);
            amountCollected = amountCollected.add(totals.amountCollected);
            obligations += totals.obligations;
            payments += totals.payments;
            points.add(new TimeStatisticsPoint(
                    entry.getKey().toString(),
                    totals.amountDue.toPlainString(),
                    totals.obligations,
                    totals.amountCollected.toPlainString(),
                    totals.payments));
        }

        return new TimeStatisticsReport(
                from,
                to,
                groupBy,
                points,
                new TimeStatisticsReport.Totals(
                        amountDue.toPlainString(),
                        obligations,
                        amountCollected.toPlainString(),
                        payments));
    }

    private static final class BucketTotals {
        private BigDecimal amountDue = ZERO;
        private BigDecimal amountCollected = ZERO;
        private long obligations;
        private long payments;

        private void addObligations(TimeStatisticsBucket bucket) {
            amountDue = amountDue.add(bucket.amount());
            obligations += bucket.count();
        }

        private void addPayments(TimeStatisticsBucket bucket) {
            amountCollected = amountCollected.add(bucket.amount());
            payments += bucket.count();
        }
    }
}
