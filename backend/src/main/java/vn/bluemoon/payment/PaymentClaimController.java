package vn.bluemoon.payment;

import java.security.Principal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
public class PaymentClaimController {
    private final PaymentClaimService claims;
    private final org.springframework.jdbc.core.JdbcTemplate db;
    public PaymentClaimController(PaymentClaimService claims, org.springframework.jdbc.core.JdbcTemplate db) { this.claims=claims; this.db=db; }
    @PostMapping("/api/resident-portal/payment-claims")
    public Map<String,Long> submit(Principal principal, @RequestBody PaymentClaimService.Submission input) {
        return Map.of("id", claims.submit(principal.getName(),input));
    }
    @PostMapping("/api/resident-portal/voluntary-claims")
    public Map<String,Long> submitVoluntary(Principal principal, @RequestBody PaymentClaimService.VoluntarySubmission input) {
        return Map.of("id",claims.submitVoluntary(principal.getName(),input));
    }
    @GetMapping("/api/resident-portal/voluntary")
    public Map<String,Object> voluntary(Principal principal) { return claims.voluntaryCampaigns(principal.getName()); }
    @GetMapping("/api/resident-portal/payment-claims")
    public List<Map<String,Object>> mine(Principal principal) { return claims.residentList(principal.getName()); }
    @GetMapping("/api/payments/claims")
    public List<Map<String,Object>> list() { return claims.staffList(); }
    @GetMapping("/api/payments/claims/{id}/image")
    public ResponseEntity<byte[]> image(@PathVariable long id) {
        var image=claims.storedImage(id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff")
            .contentType(MediaType.parseMediaType(image.type())).body(image.bytes());
    }
    @PostMapping("/api/payments/claims/{id}/approve")
    public void approve(@PathVariable long id, Principal principal) { claims.review(id,principal.getName(),true,null); }
    @PostMapping("/api/payments/claims/{id}/reject")
    public void reject(@PathVariable long id, Principal principal, @RequestBody PaymentClaimService.Review input) {
        claims.review(id,principal.getName(),false,input);
    }
    @GetMapping("/api/payments/claims/status")
    public List<Map<String,Object>> status(@RequestParam String month) {
        LocalDate period;
        try { period=YearMonth.parse(month).atDay(1); }
        catch (RuntimeException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Kỳ thu không hợp lệ."); }
        LocalDate today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        return db.query("""
            SELECT hf.id,h.id AS household_id,h.code,f.id AS fee_id,f.name,f.due_date,hf.amount,COALESCE(p.paid,0) AS paid,p.last_paid
            FROM household_fees hf JOIN households h ON h.id=hf.household_id JOIN fees f ON f.id=hf.fee_id
            JOIN fee_types t ON t.id=f.fee_type_id JOIN collection_periods cp ON cp.id=f.collection_period_id
            LEFT JOIN (SELECT p.household_fee_id,SUM(p.amount) paid,MAX(COALESCE(c.submitted_at,p.recorded_at)) last_paid
                       FROM payments p LEFT JOIN payment_claims c ON c.payment_id=p.id AND c.status='APPROVED'
                       WHERE p.status<>'CANCELLED' GROUP BY p.household_fee_id) p ON p.household_fee_id=hf.id
            WHERE f.published=TRUE AND t.mandatory=TRUE AND cp.period_month=? ORDER BY f.name,h.code
            """, (rs,n) -> {
                var row=new java.util.LinkedHashMap<String,Object>();
                var amount=rs.getBigDecimal("amount"); var paid=rs.getBigDecimal("paid");
                var due=rs.getObject("due_date",LocalDate.class);
                var last=rs.getObject("last_paid",java.time.LocalDateTime.class);
                LocalDate paidDate=last == null ? null : last.plusHours(7).toLocalDate();
                String state=paid.compareTo(amount)>=0 ? (paidDate != null && due != null && paidDate.isAfter(due) ? "PAID_LATE" : "PAID_ON_TIME")
                    : due != null && due.isBefore(today) ? "OVERDUE" : paid.signum()>0 ? "PARTIAL" : "UNPAID";
                row.put("id",rs.getLong("id")); row.put("householdId",rs.getLong("household_id")); row.put("householdCode",rs.getString("code")); row.put("feeId",rs.getLong("fee_id"));
                row.put("name",rs.getString("name")); row.put("dueDate",due); row.put("amount",amount); row.put("paid",paid); row.put("status",state);
                return row;
            },period);
    }
}
