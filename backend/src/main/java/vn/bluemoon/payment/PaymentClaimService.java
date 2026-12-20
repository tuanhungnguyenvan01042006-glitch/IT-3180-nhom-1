package vn.bluemoon.payment;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.imageio.ImageIO;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class PaymentClaimService {
    private final JdbcTemplate db;
    private final PaymentService payments;
    public PaymentClaimService(JdbcTemplate db, PaymentService payments) { this.db = db; this.payments = payments; }
    public record Submission(String householdFeeId, BigDecimal amount, String image) {}
    public record VoluntarySubmission(String feeId, BigDecimal amount, String image) {}
    private record Source(Long householdFee, Long voluntaryFee, Long household) {}
    public record Review(String note) {}
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    private long userId(String username) {
        var ids = db.query("SELECT id FROM users WHERE username=? AND status='ACTIVE'", (r,n) -> r.getLong(1), username);
        if (ids.size() != 1) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return ids.getFirst();
    }
    private long parseId(String id) {
        try { if (id == null || !id.matches("[1-9][0-9]{0,18}")) throw new NumberFormatException(); return Long.parseLong(id); }
        catch (NumberFormatException e) { throw bad("Khoản thu không hợp lệ."); }
    }
    private record Image(String type, byte[] bytes) {}
    private Image image(String value) {
        if (value == null || value.length() > 2_796_204) throw bad("Ảnh phải là PNG hoặc JPEG, tối đa 2 MB.");
        try {
            byte[] bytes = Base64.getDecoder().decode(value);
            if (bytes.length == 0 || bytes.length > 2_097_152) throw bad("Ảnh tối đa 2 MB.");
            try (var stream = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
                var readers = ImageIO.getImageReaders(stream);
                if (!readers.hasNext()) throw bad("Ảnh phải là PNG hoặc JPEG.");
                var reader = readers.next();
                try {
                    String format = reader.getFormatName().toLowerCase(java.util.Locale.ROOT);
                    if (!List.of("png", "jpeg", "jpg").contains(format)) throw bad("Ảnh phải là PNG hoặc JPEG.");
                    reader.setInput(stream);
                    if ((long) reader.getWidth(0) * reader.getHeight(0) > 16_000_000L) throw bad("Kích thước ảnh quá lớn.");
                    reader.read(0);
                    return new Image(format.equals("png") ? "image/png" : "image/jpeg", bytes);
                } finally { reader.dispose(); }
            }
        } catch (ResponseStatusException e) { throw e; }
        catch (Exception e) { throw bad("Không đọc được ảnh. Hãy chọn ảnh PNG hoặc JPEG."); }
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long submit(String username, Submission input) {
        if (input == null || input.amount() == null || input.amount().signum() <= 0 || input.amount().scale() > 2 || input.amount().precision() - input.amount().scale() > 17)
            throw bad("Số tiền xác nhận phải lớn hơn 0 và có tối đa hai số thập phân.");
        long fee = parseId(input.householdFeeId()), user = userId(username);
        var picture = image(input.image());
        var amounts = db.query("""
            SELECT hf.amount FROM household_fees hf JOIN resident_account_households l ON l.household_id=hf.household_id
            JOIN households h ON h.id=hf.household_id JOIN fees f ON f.id=hf.fee_id JOIN fee_types t ON t.id=f.fee_type_id
            WHERE hf.id=? AND l.user_id=? AND h.status='ACTIVE' AND f.published=TRUE AND t.mandatory=TRUE FOR UPDATE
            """, (r,n) -> r.getBigDecimal(1), fee, user);
        if (amounts.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Không tìm thấy khoản thu của hộ.");
        if (db.queryForObject("SELECT COUNT(*) FROM payment_claims WHERE household_fee_id=? AND status='PENDING'", Integer.class, fee) > 0)
            throw conflict("Khoản thu đang có minh chứng chờ duyệt.");
        BigDecimal paid = db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM payments WHERE household_fee_id=? AND status<>'CANCELLED'", BigDecimal.class, fee);
        if (input.amount().compareTo(amounts.getFirst().subtract(paid)) > 0) throw bad("Số tiền vượt quá khoản còn phải đóng.");
        var key = new GeneratedKeyHolder();
        db.update(c -> {
            var s = c.prepareStatement("INSERT INTO payment_claims(household_fee_id,submitted_by,amount,image_type,image_data,submitted_at) VALUES (?,?,?,?,?,UTC_TIMESTAMP(6))", java.sql.Statement.RETURN_GENERATED_KEYS);
            s.setLong(1,fee); s.setLong(2,user); s.setBigDecimal(3,input.amount()); s.setString(4,picture.type()); s.setBytes(5,picture.bytes()); return s;
        }, key);
        return java.util.Objects.requireNonNull(key.getKey()).longValue();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public long submitVoluntary(String username, VoluntarySubmission input) {
        if (input == null || input.amount() == null || input.amount().signum() <= 0 || input.amount().scale() > 2 || input.amount().precision() - input.amount().scale() > 17)
            throw bad("Số tiền đóng góp phải lớn hơn 0 và có tối đa hai số thập phân.");
        long fee=parseId(input.feeId()), user=userId(username);
        var picture=image(input.image());
        var homes=db.query("SELECT l.household_id FROM resident_account_households l JOIN households h ON h.id=l.household_id WHERE l.user_id=? AND h.status='ACTIVE'", (r,n)->r.getLong(1),user);
        if (homes.size()!=1) throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        long home=homes.getFirst();
        var campaigns=db.query("""
            SELECT cp.starts_on,cp.ends_on FROM fees f JOIN fee_types t ON t.id=f.fee_type_id
            JOIN collection_periods cp ON cp.id=f.collection_period_id
            WHERE f.id=? AND f.published=TRUE AND t.mandatory=FALSE FOR UPDATE
            """, (r,n)->new java.time.LocalDate[]{r.getObject(1,java.time.LocalDate.class),r.getObject(2,java.time.LocalDate.class)},fee);
        if (campaigns.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy đợt đóng góp.");
        var dates=campaigns.getFirst(); var today=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        if (dates[0]==null || dates[1]==null || today.isBefore(dates[0]) || today.isAfter(dates[1])) throw bad("Đợt đóng góp chưa bắt đầu hoặc đã kết thúc.");
        if (db.queryForObject("SELECT COUNT(*) FROM payment_claims WHERE voluntary_fee_id=? AND voluntary_household_id=? AND status='PENDING'",Integer.class,fee,home)>0)
            throw conflict("Hộ đang có minh chứng chờ duyệt cho đợt này.");
        var key=new GeneratedKeyHolder();
        db.update(c -> {
            var s=c.prepareStatement("INSERT INTO payment_claims(voluntary_fee_id,voluntary_household_id,submitted_by,amount,image_type,image_data,submitted_at) VALUES (?,?,?,?,?,?,UTC_TIMESTAMP(6))",java.sql.Statement.RETURN_GENERATED_KEYS);
            s.setLong(1,fee); s.setLong(2,home); s.setLong(3,user); s.setBigDecimal(4,input.amount()); s.setString(5,picture.type()); s.setBytes(6,picture.bytes()); return s;
        },key);
        return java.util.Objects.requireNonNull(key.getKey()).longValue();
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void review(long id, String username, boolean approve, Review input) {
        if (!approve && (input == null || input.note() == null || input.note().isBlank())) throw bad("Cần nhập lý do từ chối.");
        String note = input == null || input.note() == null ? null : input.note().trim();
        if (note != null && note.length() > 500) throw bad("Ghi chú tối đa 500 ký tự.");
        var sources = db.query("SELECT household_fee_id,voluntary_fee_id,voluntary_household_id FROM payment_claims WHERE id=?", (r,n) -> new Source(r.getObject(1,Long.class),r.getObject(2,Long.class),r.getObject(3,Long.class)), id);
        if (sources.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        var source=sources.getFirst();
        if (source.householdFee()!=null) db.queryForObject("SELECT id FROM household_fees WHERE id=? FOR UPDATE",Long.class,source.householdFee());
        else db.queryForObject("SELECT id FROM fees WHERE id=? FOR UPDATE",Long.class,source.voluntaryFee());
        var claims = db.query("SELECT amount,status,submitted_at FROM payment_claims WHERE id=? FOR UPDATE", (r,n) -> new Object[]{r.getBigDecimal(1),r.getString(2),r.getObject(3,java.time.LocalDateTime.class)}, id);
        if (!"PENDING".equals(claims.getFirst()[1])) throw conflict("Minh chứng đã được xử lý.");
        Long payment = null;
        if (approve) {
            var key=UUID.nameUUIDFromBytes(("claim:" + id).getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (source.householdFee()!=null) {
                var result=payments.record(new PaymentRequest(source.householdFee().toString(),(BigDecimal)claims.getFirst()[0]),key,username);
                payment=Long.valueOf(result.id());
            } else {
                var submittedDate=((java.time.LocalDateTime)claims.getFirst()[2]).plusHours(7).toLocalDate();
                var result=payments.recordContributionAt(new ContributionRequest(source.voluntaryFee().toString(),source.household().toString(),(BigDecimal)claims.getFirst()[0]),key,username,submittedDate);
                payment=Long.valueOf(result.id());
            }
        }
        db.update("UPDATE payment_claims SET status=?,reviewed_by=?,reviewed_at=UTC_TIMESTAMP(6),review_note=?,payment_id=? WHERE id=?",
            approve ? "APPROVED" : "REJECTED", userId(username), note, payment, id);
    }

    public List<Map<String,Object>> staffList() {
        return db.queryForList("""
            SELECT c.id,c.amount,c.status,c.submitted_at,c.review_note,h.code AS household_code,f.name AS fee_name,
                   CASE WHEN c.voluntary_fee_id IS NULL THEN 'MANDATORY' ELSE 'VOLUNTARY' END AS source_type
            FROM payment_claims c LEFT JOIN household_fees hf ON hf.id=c.household_fee_id
            JOIN households h ON h.id=COALESCE(hf.household_id,c.voluntary_household_id) JOIN fees f ON f.id=COALESCE(hf.fee_id,c.voluntary_fee_id)
            ORDER BY CASE WHEN c.status='PENDING' THEN 0 ELSE 1 END,c.id DESC LIMIT 200
            """);
    }
    public List<Map<String,Object>> residentList(String username) {
        return db.queryForList("""
            SELECT c.id,c.household_fee_id,c.voluntary_fee_id,c.amount,c.status,c.submitted_at,c.review_note
            FROM payment_claims c LEFT JOIN household_fees hf ON hf.id=c.household_fee_id
            JOIN resident_account_households l ON l.household_id=COALESCE(hf.household_id,c.voluntary_household_id)
            WHERE l.user_id=? ORDER BY c.id DESC
            """, userId(username));
    }
    @Transactional(readOnly = true)
    public Map<String,Object> voluntaryCampaigns(String username) {
        long user=userId(username);
        var homes=db.query("SELECT h.id,h.code FROM resident_account_households l JOIN households h ON h.id=l.household_id WHERE l.user_id=? AND h.status='ACTIVE'", (r,n)->new Object[]{r.getLong(1),r.getString(2)},user);
        if (homes.size()!=1) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Tài khoản chưa liên kết hộ đang hoạt động.");
        long home=(long)homes.getFirst()[0];
        var today=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        var campaigns=db.query("""
            SELECT f.id,f.name,cp.starts_on,cp.ends_on,COALESCE(p.total,0) AS contributed
            FROM fees f JOIN fee_types t ON t.id=f.fee_type_id JOIN collection_periods cp ON cp.id=f.collection_period_id
            LEFT JOIN (SELECT voluntary_fee_id,SUM(amount) total FROM payments WHERE voluntary_household_id=? AND status<>'CANCELLED' GROUP BY voluntary_fee_id) p ON p.voluntary_fee_id=f.id
            WHERE f.published=TRUE AND t.mandatory=FALSE AND
              ((cp.starts_on<=? AND cp.ends_on>=?) OR p.total IS NOT NULL OR EXISTS
                (SELECT 1 FROM payment_claims c WHERE c.voluntary_fee_id=f.id AND c.voluntary_household_id=?))
            ORDER BY cp.ends_on DESC,f.id DESC
            """, (r,n)-> {
                var row=new java.util.LinkedHashMap<String,Object>();
                var start=r.getObject("starts_on",java.time.LocalDate.class); var end=r.getObject("ends_on",java.time.LocalDate.class);
                row.put("id",r.getLong("id")); row.put("name",r.getString("name")); row.put("startsOn",start); row.put("endsOn",end);
                row.put("open",start!=null && end!=null && !today.isBefore(start) && !today.isAfter(end));
                row.put("contributed",r.getBigDecimal("contributed").toPlainString()); return row;
            },home,today,today,home);
        var receipts=db.queryForList("""
            SELECT p.id,p.voluntary_fee_id,p.amount,p.recorded_at,p.status FROM payments p
            WHERE p.voluntary_household_id=? ORDER BY p.recorded_at DESC,p.id DESC
            """,home);
        return Map.of("householdCode",homes.getFirst()[1],"campaigns",campaigns,"receipts",receipts);
    }
    public record StoredImage(String type, byte[] bytes) {}
    public StoredImage storedImage(long id) {
        var rows = db.query("SELECT image_type,image_data FROM payment_claims WHERE id=?", (r,n) -> new StoredImage(r.getString(1),r.getBytes(2)), id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        return rows.getFirst();
    }
}
