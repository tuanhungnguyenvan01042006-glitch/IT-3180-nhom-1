package vn.bluemoon.reporting;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class FeeStatisticsRepository {
    private final JdbcTemplate jdbc;

    public FeeStatisticsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<FeeStatisticsAggregate> findPublishedFees(Long feeTypeId, Long collectionPeriodId, Boolean mandatory) {
        StringBuilder where = new StringBuilder(" WHERE f.published = TRUE");
        List<Object> parameters = new ArrayList<>();
        if (feeTypeId != null) {
            where.append(" AND ft.id = ?");
            parameters.add(feeTypeId);
        }
        if (collectionPeriodId != null) {
            where.append(" AND cp.id = ?");
            parameters.add(collectionPeriodId);
        }
        if (mandatory != null) {
            where.append(" AND ft.mandatory = ?");
            parameters.add(mandatory);
        }

        return jdbc.query(
                """
                        SELECT ft.id, ft.name, ft.mandatory, f.id, f.name, cp.id,
                               cp.period_month, cp.starts_on, cp.ends_on,
                               COALESCE(SUM(hf.amount), 0),
                               CASE WHEN ft.mandatory THEN COALESCE(SUM(pt.paid_amount), 0) ELSE COALESCE(vc.amount, 0) END,
                               COALESCE(SUM(CASE WHEN hf.id IS NOT NULL
                                   THEN GREATEST(hf.amount - COALESCE(pt.paid_amount, 0), 0)
                                   ELSE 0 END), 0),
                               COUNT(hf.id),
                               CASE WHEN ft.mandatory THEN COUNT(CASE WHEN hf.id IS NOT NULL AND COALESCE(pt.paid_amount, 0) >= hf.amount THEN 1 END) ELSE COALESCE(vc.households, 0) END,
                               COUNT(CASE WHEN hf.id IS NOT NULL
                                   AND COALESCE(pt.paid_amount, 0) > 0
                                   AND COALESCE(pt.paid_amount, 0) < hf.amount THEN 1 END),
                               COUNT(CASE WHEN hf.id IS NOT NULL
                                   AND COALESCE(pt.paid_amount, 0) = 0 THEN 1 END)
                        FROM fees f
                        JOIN fee_types ft ON ft.id = f.fee_type_id
                        JOIN collection_periods cp ON cp.id = f.collection_period_id
                        LEFT JOIN household_fees hf ON hf.fee_id = f.id AND ft.mandatory = TRUE
                        LEFT JOIN (
                            SELECT household_fee_id, SUM(amount) AS paid_amount
                            FROM payments
                            WHERE status <> 'CANCELLED'
                            GROUP BY household_fee_id
                        ) pt ON pt.household_fee_id = hf.id
                        LEFT JOIN (SELECT voluntary_fee_id, SUM(amount) AS amount,
                            COUNT(DISTINCT voluntary_household_id) AS households
                            FROM payments WHERE status <> 'CANCELLED' AND voluntary_fee_id IS NOT NULL
                            GROUP BY voluntary_fee_id) vc ON vc.voluntary_fee_id = f.id
                        """ + where + "\n"
                        + """
                        GROUP BY ft.id, ft.name, ft.mandatory, f.id, f.name,
                                 cp.id, cp.period_month, cp.starts_on, cp.ends_on, vc.amount, vc.households
                        ORDER BY cp.period_month DESC, cp.starts_on DESC, f.id DESC
                        """,
                (rs, row) -> new FeeStatisticsAggregate(
                        rs.getLong(1),
                        rs.getString(2),
                        rs.getBoolean(3),
                        rs.getLong(4),
                        rs.getString(5),
                        rs.getLong(6),
                        rs.getObject(7, LocalDate.class),
                        rs.getObject(8, LocalDate.class),
                        rs.getObject(9, LocalDate.class),
                        rs.getBigDecimal(10),
                        rs.getBigDecimal(11),
                        rs.getBigDecimal(12),
                        rs.getLong(13),
                        rs.getLong(14),
                        rs.getLong(15),
                        rs.getLong(16)),
                parameters.toArray());
    }

    public FeeStatisticsOptions options() {
        List<FeeStatisticsOptions.FeeTypeOption> feeTypes = jdbc.query(
                """
                        SELECT DISTINCT ft.id, ft.name, ft.mandatory
                        FROM fees f
                        JOIN fee_types ft ON ft.id = f.fee_type_id
                        WHERE f.published = TRUE
                        ORDER BY ft.name, ft.id
                        """,
                (rs, row) -> new FeeStatisticsOptions.FeeTypeOption(
                        Long.toString(rs.getLong(1)), rs.getString(2), rs.getBoolean(3)));
        List<FeeStatisticsOptions.CollectionPeriodOption> collectionPeriods = jdbc.query(
                """
                        SELECT DISTINCT cp.id, cp.period_month, cp.starts_on, cp.ends_on
                        FROM fees f
                        JOIN collection_periods cp ON cp.id = f.collection_period_id
                        WHERE f.published = TRUE
                        ORDER BY cp.period_month DESC, cp.starts_on DESC, cp.id DESC
                        """,
                (rs, row) -> new FeeStatisticsOptions.CollectionPeriodOption(
                        Long.toString(rs.getLong(1)),
                        rs.getObject(2, LocalDate.class),
                        rs.getObject(3, LocalDate.class),
                        rs.getObject(4, LocalDate.class)));
        return new FeeStatisticsOptions(feeTypes, collectionPeriods);
    }
}

record FeeStatisticsAggregate(
        long feeTypeId,
        String feeTypeName,
        boolean mandatory,
        long feeId,
        String feeName,
        long collectionPeriodId,
        LocalDate periodMonth,
        LocalDate startsOn,
        LocalDate endsOn,
        BigDecimal amountDue,
        BigDecimal amountCollected,
        BigDecimal amountOutstanding,
        long householdObligations,
        long householdsPaid,
        long householdsPartiallyPaid,
        long householdsUnpaid) {
}
