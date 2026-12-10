package vn.bluemoon.reporting;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class HouseholdStatisticsRepository {
    private final JdbcTemplate jdbc;

    public HouseholdStatisticsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public HouseholdStatisticsOptions options() {
        List<HouseholdStatisticsOptions.HouseholdOption> households = jdbc.query(
                """
                        SELECT h.id, h.code, a.apartment_number
                        FROM households h
                        JOIN apartments a ON a.id = h.apartment_id
                        ORDER BY h.code, h.id
                        """,
                (rs, row) -> new HouseholdStatisticsOptions.HouseholdOption(
                        Long.toString(rs.getLong(1)), rs.getString(2), rs.getString(3)));
        List<HouseholdStatisticsOptions.FeeOption> fees = jdbc.query(
                """
                        SELECT f.id, f.name, ft.name, ft.mandatory,
                               COALESCE(DATE_FORMAT(cp.period_month, '%m/%Y'),
                                        CONCAT(DATE_FORMAT(cp.starts_on, '%d/%m/%Y'), ' – ',
                                               DATE_FORMAT(cp.ends_on, '%d/%m/%Y')),
                                        'Chưa xác định')
                        FROM fees f
                        JOIN fee_types ft ON ft.id = f.fee_type_id
                        JOIN collection_periods cp ON cp.id = f.collection_period_id
                        WHERE f.published = TRUE
                        ORDER BY cp.period_month DESC, cp.starts_on DESC, f.id DESC
                        """,
                (rs, row) -> new HouseholdStatisticsOptions.FeeOption(
                        Long.toString(rs.getLong(1)),
                        rs.getString(2),
                        rs.getString(3),
                        rs.getBoolean(4),
                        rs.getString(5)));
        return new HouseholdStatisticsOptions(households, fees);
    }

    public Optional<HouseholdStatisticsOptions.HouseholdOption> findHousehold(long householdId) {
        List<HouseholdStatisticsOptions.HouseholdOption> result = jdbc.query(
                """
                        SELECT h.id, h.code, a.apartment_number
                        FROM households h
                        JOIN apartments a ON a.id = h.apartment_id
                        WHERE h.id = ?
                        """,
                (rs, row) -> new HouseholdStatisticsOptions.HouseholdOption(
                        Long.toString(rs.getLong(1)), rs.getString(2), rs.getString(3)),
                householdId);
        return result.stream().findFirst();
    }

    public List<HouseholdStatisticsRow> findHouseholdRows(long householdId, Long feeId) {
        StringBuilder filter = new StringBuilder(" WHERE h.id = ? AND f.published = TRUE AND ft.mandatory = TRUE");
        List<Object> parameters = new ArrayList<>();
        parameters.add(householdId);
        if (feeId != null) {
            filter.append(" AND f.id = ?");
            parameters.add(feeId);
        }
        return jdbc.query(
                """
                        SELECT hf.id, f.id, f.name, ft.name,
                               COALESCE(DATE_FORMAT(cp.period_month, '%m/%Y'),
                                        CONCAT(DATE_FORMAT(cp.starts_on, '%d/%m/%Y'), ' – ',
                                               DATE_FORMAT(cp.ends_on, '%d/%m/%Y')),
                                        'Chưa xác định'),
                               hf.amount, p.id, p.amount, p.recorded_at, p.status
                        FROM household_fees hf
                        JOIN households h ON h.id = hf.household_id
                        JOIN apartments a ON a.id = h.apartment_id
                        JOIN fees f ON f.id = hf.fee_id
                        JOIN fee_types ft ON ft.id = f.fee_type_id
                        JOIN collection_periods cp ON cp.id = f.collection_period_id
                        LEFT JOIN payments p ON p.household_fee_id = hf.id
                        """ + filter + "\n"
                        + """
                        ORDER BY cp.period_month DESC, cp.starts_on DESC, f.id DESC,
                                 p.recorded_at DESC, p.id DESC
                        """,
                (rs, row) -> {
                    Timestamp timestamp = rs.getTimestamp(9);
                    return new HouseholdStatisticsRow(
                            rs.getLong(1),
                            rs.getLong(2),
                            rs.getString(3),
                            rs.getString(4),
                            rs.getString(5),
                            rs.getBigDecimal(6),
                            rs.getObject(7) == null ? null : rs.getLong(7),
                            rs.getBigDecimal(8),
                            timestamp == null ? null : timestamp.toLocalDateTime(),
                            rs.getString(10));
                },
                parameters.toArray());
    }

    public List<HouseholdStatisticsReport.Contribution> contributions(long householdId, Long feeId) {
        List<Object> parameters = new ArrayList<>();
        parameters.add(householdId);
        if (feeId != null) parameters.add(feeId);
        return jdbc.query("""
                SELECT p.id, f.id, f.name, p.amount, p.recorded_at, p.status
                FROM payments p JOIN fees f ON f.id=p.voluntary_fee_id
                WHERE p.voluntary_household_id=? AND f.published=TRUE
                """ + (feeId == null ? "" : " AND f.id=?") + " ORDER BY p.recorded_at DESC,p.id DESC",
                (rs,n)->new HouseholdStatisticsReport.Contribution(rs.getString(1),rs.getString(2),rs.getString(3),
                    rs.getBigDecimal(4).toPlainString(),rs.getObject(5,java.time.LocalDateTime.class).toString()+"Z",rs.getString(6)),
                parameters.toArray());
    }

}

record HouseholdStatisticsRow(
        long householdFeeId,
        long feeId,
        String feeName,
        String feeTypeName,
        String periodLabel,
        java.math.BigDecimal amountDue,
        Long paymentId,
        java.math.BigDecimal paymentAmount,
        java.time.LocalDateTime recordedAt,
        String paymentStatus) {}
