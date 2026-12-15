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

    public List<TimeStatisticsBucket> findObligations(LocalDate from, LocalDate to, TimeStatisticsGroupBy groupBy, Boolean mandatory, Long feeTypeId, Long periodId, Long householdId) {
        if (Boolean.FALSE.equals(mandatory)) return List.of();
        String bucket = bucketExpression("cp.period_month", groupBy);
        var params = new java.util.ArrayList<Object>(); params.add(from); params.add(to);
        String extra = filters(params, feeTypeId, periodId, householdId, "hf.household_id");
        return jdbc.query("SELECT " + bucket + " AS bucket, COALESCE(SUM(hf.amount),0), COUNT(*) FROM household_fees hf JOIN fees f ON f.id=hf.fee_id JOIN fee_types ft ON ft.id=f.fee_type_id JOIN collection_periods cp ON cp.id=f.collection_period_id WHERE f.published=TRUE AND ft.mandatory=TRUE AND cp.period_month BETWEEN ? AND ?" + extra + " GROUP BY bucket ORDER BY bucket",
            (rs,n) -> new TimeStatisticsBucket(LocalDate.parse(rs.getString(1)),rs.getBigDecimal(2),rs.getLong(3)), params.toArray());
    }

    public List<TimeStatisticsBucket> findPayments(LocalDate from, LocalDate to, TimeStatisticsGroupBy groupBy, Boolean mandatory, Long feeTypeId, Long periodId, Long householdId) {
        String bucket = bucketExpression("DATE(DATE_ADD(p.recorded_at, INTERVAL 7 HOUR))", groupBy);
        var params = new java.util.ArrayList<Object>(); params.add(from.atStartOfDay().minusHours(7)); params.add(to.plusDays(1).atStartOfDay().minusHours(7));
        String extra = mandatory == null ? "" : " AND ft.mandatory=" + (mandatory ? "TRUE" : "FALSE");
        extra += filters(params,feeTypeId,periodId,householdId,"COALESCE(hf.household_id,p.voluntary_household_id)");
        return jdbc.query("SELECT " + bucket + " AS bucket, COALESCE(SUM(p.amount),0), COUNT(*) FROM payments p LEFT JOIN household_fees hf ON hf.id=p.household_fee_id JOIN fees f ON f.id=COALESCE(hf.fee_id,p.voluntary_fee_id) JOIN fee_types ft ON ft.id=f.fee_type_id WHERE f.published=TRUE AND p.status<>'CANCELLED' AND p.recorded_at>=? AND p.recorded_at<?" + extra + " GROUP BY bucket ORDER BY bucket",
            (rs,n) -> new TimeStatisticsBucket(LocalDate.parse(rs.getString(1)),rs.getBigDecimal(2),rs.getLong(3)),params.toArray());
    }
    private String filters(java.util.List<Object> params, Long type, Long period, Long household, String householdColumn) {
        String result="";
        if (type != null) { result+=" AND f.fee_type_id=?"; params.add(type); }
        if (period != null) { result+=" AND f.collection_period_id=?"; params.add(period); }
        if (household != null) { result+=" AND " + householdColumn + "=?"; params.add(household); }
        return result;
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
