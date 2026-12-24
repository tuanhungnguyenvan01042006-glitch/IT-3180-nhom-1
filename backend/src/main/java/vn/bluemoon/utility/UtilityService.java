package vn.bluemoon.utility;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class UtilityService {
    private final JdbcTemplate db;
    public UtilityService(JdbcTemplate db) { this.db=db; }
    public record Invoice(String type, String month, String reference, LocalDate issuedOn,
                          LocalDate dueOn, BigDecimal total, String note, List<Line> lines) {}
    public record Line(Long householdId, BigDecimal amount) {}
    public record Adjustment(BigDecimal amount, String reason) {}
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT,message); }
    private LocalDate month(String value) {
        try { return YearMonth.parse(value).atDay(1); } catch(RuntimeException e) { throw bad("Kỳ thu không hợp lệ."); }
    }
    private BigDecimal money(BigDecimal value) {
        if(value == null || value.signum()<0 || value.scale()>2 || value.compareTo(new BigDecimal("99999999999999999.99"))>0)
            throw bad("Số tiền không hợp lệ.");
        return value;
    }
    private String required(String value,int max) {
        if(value == null || value.isBlank() || value.trim().length()>max) throw bad("Thiếu thông tin bắt buộc.");
        return value.trim();
    }
    public List<Map<String,Object>> list(String type,String period) {
        return db.queryForList("""
            SELECT id,service_type AS type,period_month AS month,reference_code AS reference,
            issued_on AS issuedOn,due_on AS dueOn,
            CASE WHEN fee_id IS NULL THEN (SELECT COALESCE(SUM(l.amount),0) FROM utility_lines l WHERE l.invoice_id=i.id)
            ELSE (SELECT COALESCE(SUM(hf.amount),0) FROM household_fees hf WHERE hf.fee_id=i.fee_id) END AS total,note,fee_id AS feeId
            FROM utility_invoices i WHERE (? IS NULL OR service_type=?) AND (? IS NULL OR period_month=?)
            ORDER BY period_month DESC, id DESC
            """,type,type,period,period == null ? null : month(period)).stream().map(this::normalizeDates).toList();
    }
    private Map<String,Object> normalizeDates(Map<String,Object> row) {
        Map<String,Object> result=new LinkedHashMap<>();
        row.forEach((key,value) -> result.put(key,value instanceof java.sql.Date d ? d.toLocalDate().toString() : value instanceof BigDecimal amount ? amount.toPlainString() : value));
        return result;
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Map<String,Object> detail(long id) {
        var rows=db.queryForList("SELECT * FROM utility_invoices WHERE id=?",id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn.");
        var result=new LinkedHashMap<String,Object>(normalizeDates(rows.getFirst()));
        Object feeId=rows.getFirst().get("fee_id");
        BigDecimal effectiveTotal=feeId == null ? db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM utility_lines WHERE invoice_id=?",BigDecimal.class,id)
            : db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM household_fees WHERE fee_id=?",BigDecimal.class,feeId);
        result.put("total_amount",effectiveTotal.toPlainString());
        result.put("lines",db.queryForList("""
            SELECT l.household_id AS household_id,h.code,l.amount,
            CASE WHEN hf.id IS NULL THEN l.amount ELSE hf.amount END AS effective_amount
            FROM utility_lines l JOIN households h ON h.id=l.household_id
            LEFT JOIN utility_invoices i ON i.id=l.invoice_id
            LEFT JOIN household_fees hf ON hf.fee_id=i.fee_id AND hf.household_id=l.household_id
            WHERE l.invoice_id=? ORDER BY h.code
            """,id).stream().map(this::normalizeDates).toList());
        result.put("adjustments",db.queryForList("SELECT * FROM utility_adjustments WHERE invoice_id=? ORDER BY id",id).stream().map(this::normalizeDates).toList());
        result.put("draftVersion",feeId == null ? previewToken(rows.getFirst(),savedLines(id)) : null);
        return result;
    }
    private List<Line> savedLines(long id) {
        return db.query("SELECT household_id,amount FROM utility_lines WHERE invoice_id=? ORDER BY household_id",(rs,n) -> new Line(rs.getLong(1),rs.getBigDecimal(2)),id);
    }
    public record Issue(String draftVersion) {}
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void issue(long id,Issue input) {
        var in=invoice(id);
        if(in.get("fee_id") != null) throw conflict("Khoản thu đã phát hành.");
        if(input == null || input.draftVersion == null || input.draftVersion.isBlank()) throw bad("Hãy mở lại danh sách khoản thu trước khi phát hành.");
        var lines=savedLines(id);
        if(lines.isEmpty()) throw bad("Bản nháp chưa có số tiền của hộ. Hãy sửa bản nháp và nhập tiền trước khi phát hành.");
        if(!input.draftVersion.equals(previewToken(in,lines))) throw conflict("Bản nháp đã thay đổi. Hãy kiểm tra lại danh sách rồi phát hành lại.");
        publish(id,lines,input.draftVersion);
    }
    @Transactional
    public long save(Long id, Invoice in) {
        if(in == null || !Set.of("ELECTRICITY","WATER","INTERNET").contains(Objects.toString(in.type,""))
            || in.issuedOn == null || in.dueOn == null || in.dueOn.isBefore(in.issuedOn)
            || (in.note != null && in.note.length()>500)) throw bad("Thông tin hóa đơn không hợp lệ.");
        var period=month(in.month);
        String ref=in.reference == null || in.reference.isBlank() ? in.type+"-"+YearMonth.from(period) : required(in.reference,100);
        if (in.dueOn.isBefore(period)) throw bad("Hạn đóng không được trước tháng thu.");
        BigDecimal total=BigDecimal.ZERO;
        if(id != null) {
            var rows=db.queryForList("SELECT fee_id,service_type,period_month,reference_code FROM utility_invoices WHERE id=? FOR UPDATE",id);
            if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn.");
            if(rows.getFirst().get("fee_id") != null) throw conflict("Hóa đơn đã phát hành. Hãy lập điều chỉnh.");
            if(in.reference == null || in.reference.isBlank()) ref=rows.getFirst().get("reference_code").toString();
            if(!in.type.equals(rows.getFirst().get("service_type")) || !period.equals(((java.sql.Date)rows.getFirst().get("period_month")).toLocalDate()))
                db.update("DELETE FROM utility_lines WHERE invoice_id=?",id);
            total=db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM utility_lines WHERE invoice_id=?",BigDecimal.class,id);
        }
        try {
            if(id == null) {
                long created=insert("INSERT INTO utility_invoices(service_type,period_month,reference_code,issued_on,due_on,total_amount,note) VALUES (?,?,?,?,?,?,?)",in.type,period,ref,in.issuedOn,in.dueOn,total,in.note);
                if(in.lines != null) saveAllocations(created,in.lines);
                return created;
            }
            db.update("UPDATE utility_invoices SET service_type=?,period_month=?,reference_code=?,issued_on=?,due_on=?,total_amount=?,note=? WHERE id=?",
                in.type,period,ref,in.issuedOn,in.dueOn,total,in.note,id);
            if(in.lines != null) saveAllocations(id,in.lines);
            return id;
        } catch(org.springframework.dao.DataIntegrityViolationException e) { throw conflict("Dịch vụ và kỳ đã có hóa đơn."); }
    }
    @Transactional
    public void delete(long id) {
        var in=invoice(id);
        if(in.get("fee_id") != null) throw conflict("Không thể xóa khoản thu tiện ích đã phát hành.");
        db.update("DELETE FROM utility_lines WHERE invoice_id=?",id);
        db.update("DELETE FROM utility_invoices WHERE id=?",id);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void saveAllocations(long id,List<Line> lines) {
        var in=invoice(id);
        if(in.get("fee_id") != null) throw conflict("Khoản thu đã phát hành; không thể sửa phân bổ bản nháp.");
        if(lines == null) throw bad("Thiếu danh sách phân bổ.");
        if(!lines.isEmpty()) preview(id,lines);
        db.update("DELETE FROM utility_lines WHERE invoice_id=?",id);
        for(var line:lines) db.update("INSERT INTO utility_lines(invoice_id,household_id,amount) VALUES (?,?,?)",id,line.householdId,line.amount);
        var total=lines.stream().map(Line::amount).reduce(BigDecimal.ZERO,BigDecimal::add);
        money(total);
        db.update("UPDATE utility_invoices SET total_amount=? WHERE id=?",total,id);
    }
    public record PreviewLine(Long householdId, String amount) {}
    public record Preview(List<PreviewLine> lines, String allocated, String token) {}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public Preview preview(long id,List<Line> lines) {
        var invoice=invoice(id);
        if(invoice.get("fee_id") != null) throw conflict("Khoản thu đã phát hành.");
        LocalDate due=((java.sql.Date)invoice.get("due_on")).toLocalDate();
        if(due.isBefore(((java.sql.Date)invoice.get("period_month")).toLocalDate()) || due.isBefore(((java.sql.Date)invoice.get("issued_on")).toLocalDate()))
            throw bad("Hạn đóng không hợp lệ. Hãy sửa bản nháp trước khi phát hành.");
        if(lines == null || lines.isEmpty()) throw bad("Cần nhập ít nhất một hộ.");
        Set<Long> seen=new HashSet<>(); BigDecimal sum=BigDecimal.ZERO;
        for(var line:lines) {
            if(line == null || line.householdId == null || !seen.add(line.householdId)) throw bad("Hộ bị trùng hoặc không hợp lệ.");
            money(line.amount);
            if(db.queryForList("SELECT id FROM households WHERE id=? AND status='ACTIVE'",Long.class,line.householdId).isEmpty())
                throw bad("Hộ không hoạt động.");
            sum=sum.add(line.amount);
        }
        money(sum);
        return new Preview(lines.stream().map(line -> new PreviewLine(line.householdId,line.amount.toPlainString())).toList(),sum.toPlainString(),previewToken(invoice,lines));
    }
    private String previewToken(Map<String,Object> invoice,List<Line> lines) {
        // A version fingerprint for preview consistency, never an authorization credential.
        var fields=new ArrayList<String>();
        for(String key:List.of("id","service_type","period_month","reference_code","issued_on","due_on","total_amount","note")) {
            Object value=invoice.get(key);
            String text=value instanceof BigDecimal amount ? amount.stripTrailingZeros().toPlainString() : Objects.toString(value,"");
            fields.add(text.length()+":"+text);
        }
        lines.stream().sorted(Comparator.comparing(Line::householdId)).forEach(line -> fields.add(line.householdId+":"+line.amount.stripTrailingZeros().toPlainString()));
        db.query("SELECT household_id,amount FROM utility_lines WHERE invoice_id=? ORDER BY household_id",(rs,n) ->
            "saved:"+rs.getLong(1)+":"+rs.getBigDecimal(2).stripTrailingZeros().toPlainString(),invoice.get("id")).forEach(fields::add);
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(String.join("|",fields).getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch(java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    private Map<String,Object> invoice(long id) {
        var rows=db.queryForList("SELECT * FROM utility_invoices WHERE id=? FOR UPDATE",id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn.");
        return rows.getFirst();
    }
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void publish(long id,List<Line> lines,String expectedPreview) {
        var in=invoice(id);
        if(in.get("fee_id") != null) throw conflict("Hóa đơn đã phát hành.");
        if(expectedPreview == null || expectedPreview.isBlank()) throw bad("Cần xem trước khoản thu trước khi xác nhận phát hành.");
        var preview=preview(id,lines);
        if(!expectedPreview.equals(preview.token())) throw conflict("Dữ liệu khoản thu đã thay đổi; hãy xem trước lại trước khi phát hành.");
        var type=db.queryForObject("SELECT id FROM fee_types WHERE code=?",Long.class,in.get("service_type")+"_V2");
        long period=insert("INSERT INTO collection_periods(period_month) VALUES (?)",in.get("period_month"));
        long fee=insert("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,description,published) VALUES (?,?,?,?,?,TRUE)",
            type,period,"Phí "+switch(in.get("service_type").toString()) { case "ELECTRICITY" -> "điện"; case "WATER" -> "nước"; default -> "Internet"; }+" "+in.get("period_month").toString().substring(0,7),in.get("due_on"),in.get("note"));
        db.update("INSERT INTO mandatory_fee_months VALUES (?,?,?)",type,in.get("period_month"),fee);
        db.update("DELETE FROM utility_lines WHERE invoice_id=?",id);
        for(var line:lines) {
            db.update("INSERT INTO utility_lines VALUES (?,?,?)",id,line.householdId,line.amount);
            db.update("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,?)",
                fee,line.householdId,line.amount);
        }
        db.update("UPDATE utility_invoices SET fee_id=?,total_amount=? WHERE id=?",fee,new BigDecimal(preview.allocated()),id);
    }
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void adjust(long id,long household,Adjustment input,String username) {
        var in=invoice(id);
        if(in.get("fee_id") == null) throw conflict("Hóa đơn chưa phát hành.");
        if(input == null) throw bad("Thiếu điều chỉnh.");
        var amount=money(input.amount); var reason=required(input.reason,500);
        var rows=db.queryForList("SELECT id,amount FROM household_fees WHERE fee_id=? AND household_id=? FOR UPDATE",in.get("fee_id"),household);
        if(rows.isEmpty()) throw bad("Không tìm thấy khoản thu của hộ.");
        var row=rows.getFirst();
        var paid=db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM payments WHERE household_fee_id=? AND status<>'CANCELLED'",BigDecimal.class,row.get("id"));
        if(amount.compareTo(paid)<0) throw conflict("Số tiền mới nhỏ hơn số đã đóng.");
        var actor=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,username);
        db.update("INSERT INTO utility_adjustments(invoice_id,household_id,old_amount,new_amount,reason,actor_id) VALUES (?,?,?,?,?,?)",
            id,household,row.get("amount"),amount,reason,actor);
        db.update("UPDATE household_fees SET amount=? WHERE id=?",amount,row.get("id"));
        db.update("UPDATE utility_invoices SET total_amount=(SELECT COALESCE(SUM(amount),0) FROM household_fees WHERE fee_id=?) WHERE id=?",in.get("fee_id"),id);
    }
    private long insert(String sql,Object... args) {
        var key=new GeneratedKeyHolder();
        db.update(c -> {
            var ps=c.prepareStatement(sql,java.sql.Statement.RETURN_GENERATED_KEYS);
            for(int i=0;i<args.length;i++) ps.setObject(i+1,args[i]);
            return ps;
        },key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
}
