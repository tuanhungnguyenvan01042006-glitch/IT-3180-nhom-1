package vn.bluemoon.account;

import java.security.Principal;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Read-only view scoped to the representative's explicitly linked household. */
@RestController
@RequestMapping("/api/resident-portal")
class ResidentPortalController {
    private final JdbcTemplate jdbc;
    ResidentPortalController(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    record Invoice(long id, String name, String type, String period, String dueDate,
                   String amount, String paid, String remaining, String status) {}
    record Receipt(long invoiceId, String amount, String recordedAt, String status) {}
    record Portal(String householdCode, String apartmentNumber, List<Invoice> invoices, List<Receipt> receipts) {}

    @GetMapping("/billing") @Transactional(readOnly = true)
    Portal billing(Principal principal) {
        var link = linkedHousehold(principal.getName());
        long household = (long) link[0];
        var invoices = jdbc.query("""
            SELECT hf.id,f.name,t.name,cp.period_month,f.due_date,hf.amount,COALESCE(p.paid,0) AS paid,p.last_paid
            FROM household_fees hf JOIN fees f ON f.id=hf.fee_id
            JOIN fee_types t ON t.id=f.fee_type_id JOIN collection_periods cp ON cp.id=f.collection_period_id
            LEFT JOIN (SELECT household_fee_id,SUM(amount) AS paid,MAX(recorded_at) AS last_paid
                       FROM payments WHERE status<>'CANCELLED' GROUP BY household_fee_id) p ON p.household_fee_id=hf.id
            WHERE hf.household_id=? AND f.published=TRUE AND t.mandatory=TRUE AND (t.code<>'PARKING_V2' OR hf.amount>0)
            ORDER BY cp.period_month DESC,f.due_date DESC,hf.id DESC
            """, (rs,n) -> {
                BigDecimal amount = rs.getBigDecimal("amount"), paid = rs.getBigDecimal("paid");
                var due=rs.getObject("due_date",java.time.LocalDate.class);
                var last=rs.getObject("last_paid",java.time.LocalDateTime.class);
                var today=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
                String status=paid.compareTo(amount)>=0 ? (due != null && last != null && last.plusHours(7).toLocalDate().isAfter(due) ? "PAID_LATE" : "PAID_ON_TIME")
                    : due != null && due.isBefore(today) ? "OVERDUE" : paid.signum()>0 ? "PARTIAL" : "UNPAID";
                return new Invoice(rs.getLong("id"), rs.getString("name"), rs.getString(3), rs.getString("period_month"),
                    rs.getString("due_date"), amount.toPlainString(), paid.toPlainString(), amount.subtract(paid).max(BigDecimal.ZERO).toPlainString(), status);
            }, household);
        var receipts = jdbc.query("""
            SELECT hf.id,p.amount,p.recorded_at,p.status FROM payments p
            JOIN household_fees hf ON hf.id=p.household_fee_id JOIN fees f ON f.id=hf.fee_id
            WHERE hf.household_id=? AND f.published=TRUE ORDER BY p.recorded_at DESC,p.id DESC
            """, (rs,n) -> new Receipt(rs.getLong(1), rs.getBigDecimal(2).toPlainString(), rs.getString(3), rs.getString(4)), household);
        return new Portal((String) link[1], (String) link[2], invoices, receipts);
    }

    private Object[] linkedHousehold(String username) {
        var links = jdbc.query("""
            SELECT h.id,h.code,a.apartment_number FROM resident_account_households l
            JOIN users u ON u.id=l.user_id JOIN households h ON h.id=l.household_id JOIN apartments a ON a.id=h.apartment_id
            WHERE u.username=? AND u.status='ACTIVE' AND h.status='ACTIVE'
            """, (rs,n) -> new Object[] {rs.getLong(1), rs.getString(2),rs.getString(3)}, username);
        if (links.size() != 1) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản chưa liên kết với hộ đang hoạt động.");
        return links.getFirst();
    }

    @GetMapping("/voluntary") @Transactional(readOnly = true)
    Map<String,Object> voluntary(Principal principal) {
        var link = linkedHousehold(principal.getName());
        long home=(long)link[0];
        var today=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        var campaigns=jdbc.query("""
            SELECT f.id,f.name,cp.starts_on,cp.ends_on,COALESCE(p.total,0) AS contributed
            FROM fees f JOIN fee_types t ON t.id=f.fee_type_id JOIN collection_periods cp ON cp.id=f.collection_period_id
            LEFT JOIN (SELECT voluntary_fee_id,SUM(amount) total FROM payments WHERE voluntary_household_id=? AND status<>'CANCELLED' GROUP BY voluntary_fee_id) p ON p.voluntary_fee_id=f.id
            WHERE f.published=TRUE AND t.mandatory=FALSE AND
              ((cp.starts_on<=? AND cp.ends_on>=?) OR EXISTS
                (SELECT 1 FROM payments history WHERE history.voluntary_fee_id=f.id AND history.voluntary_household_id=?))
            ORDER BY cp.ends_on DESC,f.id DESC
            """, (r,n)-> {
                var row=new java.util.LinkedHashMap<String,Object>();
                var start=r.getObject("starts_on",java.time.LocalDate.class); var end=r.getObject("ends_on",java.time.LocalDate.class);
                row.put("id",r.getLong("id")); row.put("name",r.getString("name")); row.put("startsOn",start); row.put("endsOn",end);
                row.put("open",start!=null && end!=null && !today.isBefore(start) && !today.isAfter(end));
                row.put("contributed",r.getBigDecimal("contributed").toPlainString()); return row;
            },home,today,today,home);
        var receipts=jdbc.queryForList("""
            SELECT id,voluntary_fee_id,amount,recorded_at,status FROM payments
            WHERE voluntary_household_id=? ORDER BY recorded_at DESC,id DESC
            """,home);
        return Map.of("householdCode",link[1],"campaigns",campaigns,"receipts",receipts);
    }
}
