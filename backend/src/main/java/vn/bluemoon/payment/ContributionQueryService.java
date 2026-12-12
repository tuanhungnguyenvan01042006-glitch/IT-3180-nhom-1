package vn.bluemoon.payment;

import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ContributionQueryService {
    private final JdbcTemplate jdbc;
    public ContributionQueryService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public ContributionOptions options() {
        var today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        var campaigns = jdbc.query("""
            SELECT f.id, f.name, cp.starts_on, cp.ends_on, COALESCE(p.collected, 0)
            FROM fees f JOIN fee_types ft ON ft.id=f.fee_type_id
            JOIN collection_periods cp ON cp.id=f.collection_period_id
            LEFT JOIN (SELECT voluntary_fee_id, SUM(amount) AS collected FROM payments
                       WHERE status <> 'CANCELLED' AND voluntary_fee_id IS NOT NULL
                       GROUP BY voluntary_fee_id) p ON p.voluntary_fee_id=f.id
            WHERE ft.mandatory=FALSE AND f.published=TRUE AND cp.starts_on<=? AND cp.ends_on>=?
            ORDER BY cp.ends_on, f.id
            """, (rs,n) -> new ContributionOptions.Campaign(rs.getString(1), rs.getString(2),
                rs.getObject(3,LocalDate.class), rs.getObject(4,LocalDate.class),rs.getBigDecimal(5).toPlainString()),today,today);
        var households = jdbc.query("""
            SELECT h.id, h.code, a.apartment_number FROM households h
            JOIN apartments a ON a.id=h.apartment_id WHERE h.status='ACTIVE' ORDER BY h.code
            """, (rs,n) -> new ContributionOptions.Household(rs.getString(1),rs.getString(2),rs.getString(3)));
        return new ContributionOptions(campaigns, households);
    }
}
