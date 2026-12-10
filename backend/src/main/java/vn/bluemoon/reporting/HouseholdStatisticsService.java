package vn.bluemoon.reporting;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@org.springframework.transaction.annotation.Transactional(readOnly = true)
public class HouseholdStatisticsService {
    private static final BigDecimal ZERO = new BigDecimal("0.00");

    private final HouseholdStatisticsRepository repository;

    public HouseholdStatisticsService(HouseholdStatisticsRepository repository) {
        this.repository = repository;
    }

    public HouseholdStatisticsOptions options() {
        return repository.options();
    }

    public HouseholdStatisticsReport report(long householdId, Long feeId) {
        HouseholdStatisticsOptions.HouseholdOption household = repository.findHousehold(householdId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy hộ gia đình."));
        Map<String, Obligation> obligations = new LinkedHashMap<>();
        for (HouseholdStatisticsRow row : repository.findHouseholdRows(householdId, feeId)) {
            Obligation obligation = obligations.computeIfAbsent(
                    Long.toString(row.householdFeeId()),
                    ignored -> new Obligation(row));
            if (row.paymentId() != null) {
                obligation.payments.add(new HouseholdStatisticsItem.Payment(
                        Long.toString(row.paymentId()),
                        row.paymentAmount().toPlainString(),
                        row.recordedAt().toString() + "Z",
                        row.paymentStatus()));
                if (!"CANCELLED".equals(row.paymentStatus())) {
                    obligation.amountCollected = obligation.amountCollected.add(row.paymentAmount());
                }
            }
        }

        List<HouseholdStatisticsItem> items = obligations.values().stream().map(Obligation::toItem).toList();
        BigDecimal amountDue = ZERO;
        BigDecimal amountCollected = ZERO;
        BigDecimal amountOutstanding = ZERO;
        long paid = 0;
        long partiallyPaid = 0;
        long unpaid = 0;
        for (HouseholdStatisticsItem item : items) {
            amountDue = amountDue.add(new BigDecimal(item.amountDue()));
            amountCollected = amountCollected.add(new BigDecimal(item.amountCollected()));
            amountOutstanding = amountOutstanding.add(new BigDecimal(item.amountOutstanding()));
            switch (item.paymentStatus()) {
                case "PAID" -> paid++;
                case "PARTIALLY_PAID" -> partiallyPaid++;
                default -> unpaid++;
            }
        }

        var contributions = repository.contributions(householdId, feeId);
        BigDecimal contributionTotal = contributions.stream().filter(c -> !"CANCELLED".equals(c.status()))
                .map(c -> new BigDecimal(c.amount())).reduce(ZERO, BigDecimal::add);
        return new HouseholdStatisticsReport(
                household,
                items,
                new HouseholdStatisticsReport.Totals(
                        amountDue.toPlainString(),
                        amountCollected.toPlainString(),
                        amountOutstanding.toPlainString(),
                        items.size(),
                        paid,
                        partiallyPaid,
                        unpaid),
                0, contributions, contributionTotal.toPlainString());
    }

    private static final class Obligation {
        private final HouseholdStatisticsRow row;
        private final List<HouseholdStatisticsItem.Payment> payments = new ArrayList<>();
        private BigDecimal amountCollected = ZERO;

        private Obligation(HouseholdStatisticsRow row) {
            this.row = row;
        }

        private HouseholdStatisticsItem toItem() {
            BigDecimal amountOutstanding = row.amountDue().subtract(amountCollected).max(ZERO);
            String status = amountCollected.compareTo(row.amountDue()) >= 0
                    ? "PAID"
                    : amountCollected.signum() > 0 ? "PARTIALLY_PAID" : "UNPAID";
            return new HouseholdStatisticsItem(
                    Long.toString(row.householdFeeId()),
                    Long.toString(row.feeId()),
                    row.feeName(),
                    row.feeTypeName(),
                    row.periodLabel(),
                    row.amountDue().toPlainString(),
                    amountCollected.toPlainString(),
                    amountOutstanding.toPlainString(),
                    status,
                    List.copyOf(payments));
        }
    }
}
