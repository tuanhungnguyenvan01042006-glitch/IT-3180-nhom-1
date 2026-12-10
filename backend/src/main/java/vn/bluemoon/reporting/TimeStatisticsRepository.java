package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class TimeStatisticsRepository {
    private final JdbcTemplate jdbc;

    public TimeStatisticsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<TimeStatisticsBucket> findObligations(
            LocalDate from, LocalDate to, TimeStatisticsGroupBy groupBy) {
        String bucket = bucketExpression("cp.period_month", groupBy);
        return jdbc.query(
                """
                        SELECT %s AS bucket, COALESCE(SUM(hf.amount), 0), COUNT(*)
                        FROM household_fees hf
                        JOIN fees f ON f.id = hf.fee_id
                        JOIN fee_types ft ON ft.id = f.fee_type_id
                        JOIN collection_periods cp ON cp.id = f.collection_period_id
                        WHERE f.published = TRUE AND ft.mandatory = TRUE
                          AND cp.period_month IS NOT NULL AND cp.period_month BETWEEN ? AND ?
                        GROUP BY bucket
                        ORDER BY bucket
                        """.formatted(bucket),
                (rs, row) -> new TimeStatisticsBucket(
                        LocalDate.parse(rs.getString(1)), rs.getBigDecimal(2), rs.getLong(3)),
                from,
                to);
    }

    public List<TimeStatisticsBucket> findPayments(
            LocalDate from, LocalDate to, TimeStatisticsGroupBy groupBy) {
        String bucket = bucketExpression("DATE(DATE_ADD(p.recorded_at, INTERVAL 7 HOUR))", groupBy);
        return jdbc.query(
                """
                        SELECT %s AS bucket, COALESCE(SUM(p.amount), 0), COUNT(*)
                        FROM payments p
                        JOIN household_fees hf ON hf.id = p.household_fee_id
                        JOIN fees f ON f.id = hf.fee_id
                        JOIN fee_types ft ON ft.id = f.fee_type_id
                        WHERE f.published = TRUE AND ft.mandatory = TRUE
                          AND p.status <> 'CANCELLED'
                          AND p.recorded_at >= ? AND p.recorded_at < ?
                        GROUP BY bucket
                        ORDER BY bucket
                        """.formatted(bucket),
                (rs, row) -> new TimeStatisticsBucket(
                        LocalDate.parse(rs.getString(1)), rs.getBigDecimal(2), rs.getLong(3)),
                from.atStartOfDay().minusHours(7),
                to.plusDays(1).atStartOfDay().minusHours(7));
    }

    private String bucketExpression(String column, TimeStatisticsGroupBy groupBy) {
        return switch (groupBy) {
            case DAY -> "DATE_FORMAT(" + column + ", '%Y-%m-%d')";
            case MONTH -> "DATE_FORMAT(" + column + ", '%Y-%m-01')";
            case YEAR -> "DATE_FORMAT(" + column + ", '%Y-01-01')";
        };
    }
}

record TimeStatisticsBucket(LocalDate bucket, java.math.BigDecimal amount, long count) {}
