package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentStatisticsRepository {
    private final JdbcTemplate jdbc;

    public ResidentStatisticsRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long countActiveHouseholds() {
        Long count = jdbc.queryForObject(
                "SELECT COUNT(*) FROM households WHERE status = 'ACTIVE'",
                Long.class);
        return count == null ? 0 : count;
    }

    public long countCurrentResidents() {
        Long count = jdbc.queryForObject(
                """
                        SELECT COUNT(DISTINCT r.id)
                        FROM residents r
                        JOIN households h ON h.id = r.household_id
                        WHERE r.status = 'ACTIVE' AND h.status = 'ACTIVE'
                        """,
                Long.class);
        return count == null ? 0 : count;
    }

    public List<ResidentCategoryCount> findCurrentGenderCounts() {
        return jdbc.query(
                """
                        SELECT r.gender, COUNT(DISTINCT r.id)
                        FROM residents r
                        JOIN households h ON h.id = r.household_id
                        WHERE r.status = 'ACTIVE' AND h.status = 'ACTIVE'
                        GROUP BY r.gender
                        """,
                (rs, row) -> new ResidentCategoryCount(rs.getString(1), rs.getLong(2)));
    }

    public List<ResidentAgeCount> findCurrentAgeCounts(LocalDate asOfDate) {
        return jdbc.query(
                """
                        SELECT TIMESTAMPDIFF(YEAR, r.date_of_birth, ?) AS age, COUNT(DISTINCT r.id)
                        FROM residents r
                        JOIN households h ON h.id = r.household_id
                        WHERE r.status = 'ACTIVE' AND h.status = 'ACTIVE'
                        GROUP BY age
                        """,
                (rs, row) -> new ResidentAgeCount(rs.getInt(1), rs.getLong(2)),
                asOfDate);
    }

    public ResidentResidenceCounts findCurrentResidenceCounts(LocalDate asOfDate) {
        return jdbc.queryForObject(
                """
                        SELECT
                            COUNT(DISTINCT CASE WHEN rr.type = 'TEMPORARY_STAY' THEN r.id END),
                            COUNT(DISTINCT CASE WHEN rr.type = 'TEMPORARY_ABSENCE' THEN r.id END)
                        FROM residence_records rr
                        JOIN residents r ON r.id = rr.resident_id
                        JOIN households h ON h.id = r.household_id
                        WHERE r.status = 'ACTIVE'
                          AND h.status = 'ACTIVE'
                          AND rr.cancelled_at IS NULL
                          AND rr.start_date <= ?
                          AND (rr.end_date IS NULL OR rr.end_date >= ?)
                        """,
                (rs, row) -> new ResidentResidenceCounts(rs.getLong(1), rs.getLong(2)),
                asOfDate,
                asOfDate);
    }

    public List<ResidentCategoryCount> findChangeCounts(LocalDate fromDate, LocalDate toDate) {
        StringBuilder where = new StringBuilder();
        List<Object> parameters = new ArrayList<>();
        if (fromDate != null) {
            where.append(" WHERE effective_on >= ?");
            parameters.add(fromDate);
        }
        if (toDate != null) {
            where.append(where.isEmpty() ? " WHERE " : " AND ");
            where.append("effective_on <= ?");
            parameters.add(toDate);
        }
        return jdbc.query(
                """
                        SELECT change_type, COUNT(*)
                        FROM resident_changes
                        """ + where + "\n"
                        + """
                        GROUP BY change_type
                        """,
                (rs, row) -> new ResidentCategoryCount(rs.getString(1), rs.getLong(2)),
                parameters.toArray());
    }
}

record ResidentCategoryCount(String category, long count) {}

record ResidentAgeCount(int age, long count) {}

record ResidentResidenceCounts(long temporaryStay, long temporaryAbsence) {}
