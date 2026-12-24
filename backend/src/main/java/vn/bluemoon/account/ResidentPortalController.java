package vn.bluemoon.account;

import java.security.Principal;
import java.math.BigDecimal;
import java.util.List;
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
        var links = jdbc.query("""
            SELECT h.id,h.code,a.apartment_number FROM resident_account_households l
            JOIN users u ON u.id=l.user_id JOIN households h ON h.id=l.household_id JOIN apartments a ON a.id=h.apartment_id
            WHERE u.username=? AND u.status='ACTIVE' AND h.status='ACTIVE'
            """, (rs,n) -> new Object[] {rs.getLong(1), rs.getString(2),rs.getString(3)}, principal.getName());
        if (links.size() != 1) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Tài khoản chưa liên kết với hộ đang hoạt động.");
        long household = (long) links.getFirst()[0];
        var invoices = jdbc.query("""
            SELECT hf.id,f.name,t.name,cp.period_month,f.due_date,hf.amount,COALESCE(p.paid,0) AS paid,p.last_paid
            FROM household_fees hf JOIN fees f ON f.id=hf.fee_id
            JOIN fee_types t ON t.id=f.fee_type_id JOIN collection_periods cp ON cp.id=f.collection_period_id
            LEFT JOIN (SELECT p.household_fee_id,SUM(p.amount) AS paid,MAX(COALESCE(c.submitted_at,p.recorded_at)) AS last_paid
                       FROM payments p LEFT JOIN payment_claims c ON c.payment_id=p.id AND c.status='APPROVED'
                       WHERE p.status<>'CANCELLED' GROUP BY p.household_fee_id) p ON p.household_fee_id=hf.id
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
        return new Portal((String) links.getFirst()[1], (String) links.getFirst()[2], invoices, receipts);
    }
}
