package vn.bluemoon.reporting;

import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class FeeStatisticsService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final FeeStatisticsRepository repository;

    public FeeStatisticsService(FeeStatisticsRepository repository) {
        this.repository = repository;
    }

    public FeeStatisticsReport report(Long feeTypeId, Long collectionPeriodId, Boolean mandatory) {
        List<FeeStatisticsItem> items = repository
                .findPublishedFees(feeTypeId, collectionPeriodId, mandatory)
                .stream()
                .map(this::item)
                .toList();

        BigDecimal amountDue = ZERO;
        BigDecimal amountCollected = ZERO;
        BigDecimal amountOutstanding = ZERO;
        long householdObligations = 0;
        long householdsPaid = 0;
        long householdsPartiallyPaid = 0;
        long householdsUnpaid = 0;
        long voluntaryFeesNotTracked = 0;
        for (FeeStatisticsItem item : items) {
            if (!item.mandatory()) {
                amountCollected = amountCollected.add(new BigDecimal(item.amountCollected()));
                continue;
            }
            amountDue = amountDue.add(new BigDecimal(item.amountDue()));
            amountCollected = amountCollected.add(new BigDecimal(item.amountCollected()));
            amountOutstanding = amountOutstanding.add(new BigDecimal(item.amountOutstanding()));
            householdObligations += item.householdObligations();
            householdsPaid += item.householdsPaid();
            householdsPartiallyPaid += item.householdsPartiallyPaid();
            householdsUnpaid += item.householdsUnpaid();
        }
        return new FeeStatisticsReport(
                items,
                new FeeStatisticsTotals(
                        amountDue.toPlainString(),
                        amountCollected.toPlainString(),
                        amountOutstanding.toPlainString(),
                        householdObligations,
                        householdsPaid,
                        householdsPartiallyPaid,
                        householdsUnpaid,
                        voluntaryFeesNotTracked));
    }

    public FeeStatisticsOptions options() {
        return repository.options();
    }

    private FeeStatisticsItem item(FeeStatisticsAggregate aggregate) {
        boolean mandatory = aggregate.mandatory();
        return new FeeStatisticsItem(
                Long.toString(aggregate.feeTypeId()),
                aggregate.feeTypeName(),
                mandatory,
                Long.toString(aggregate.feeId()),
                aggregate.feeName(),
                Long.toString(aggregate.collectionPeriodId()),
                aggregate.periodMonth(),
                aggregate.startsOn(),
                aggregate.endsOn(),
                aggregate.amountDue().toPlainString(),
                aggregate.amountCollected().toPlainString(),
                aggregate.amountOutstanding().toPlainString(),
                mandatory ? aggregate.householdObligations() : null,
                aggregate.householdsPaid(),
                mandatory ? aggregate.householdsPartiallyPaid() : null,
                mandatory ? aggregate.householdsUnpaid() : null,
                "TRACKED");
    }
}
