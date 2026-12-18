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
                          LocalDate dueOn, BigDecimal total, String note) {}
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
            issued_on AS issuedOn,due_on AS dueOn,total_amount AS total,note,fee_id AS feeId
            FROM utility_invoices WHERE (? IS NULL OR service_type=?) AND (? IS NULL OR period_month=?)
            ORDER BY period_month DESC, id DESC
            """,type,type,period,period == null ? null : month(period)).stream().map(this::normalizeDates).toList();
    }
    private Map<String,Object> normalizeDates(Map<String,Object> row) {
        Map<String,Object> result=new LinkedHashMap<>();
        row.forEach((key,value) -> result.put(key,value instanceof java.sql.Date d ? d.toLocalDate().toString() : value));
        return result;
    }
    public Map<String,Object> detail(long id) {
        var rows=db.queryForList("SELECT * FROM utility_invoices WHERE id=?",id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn.");
        var result=new LinkedHashMap<String,Object>(rows.getFirst());
        result.put("lines",db.queryForList("""
            SELECT l.household_id AS household_id,h.code,l.amount,
            CASE WHEN hf.id IS NULL THEN l.amount ELSE hf.amount END AS effective_amount
            FROM utility_lines l JOIN households h ON h.id=l.household_id
            LEFT JOIN utility_invoices i ON i.id=l.invoice_id
            LEFT JOIN household_fees hf ON hf.fee_id=i.fee_id AND hf.household_id=l.household_id
            WHERE l.invoice_id=? ORDER BY h.code
            """,id));
        result.put("adjustments",db.queryForList("SELECT * FROM utility_adjustments WHERE invoice_id=? ORDER BY id",id));
        return result;
    }
    @Transactional
    public long save(Long id, Invoice in) {
        if(in == null || !Set.of("ELECTRICITY","WATER","INTERNET").contains(Objects.toString(in.type,""))
            || in.issuedOn == null || in.dueOn == null || in.dueOn.isBefore(in.issuedOn)
            || (in.note != null && in.note.length()>500)) throw bad("Thông tin hóa đơn không hợp lệ.");
        var period=month(in.month); var ref=required(in.reference,100); money(in.total);
        if(id != null) {
            var rows=db.queryForList("SELECT fee_id FROM utility_invoices WHERE id=? FOR UPDATE",id);
            if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn.");
            if(rows.getFirst().get("fee_id") != null) throw conflict("Hóa đơn đã phát hành. Hãy lập điều chỉnh.");
        }
        try {
            if(id == null) return insert("INSERT INTO utility_invoices(service_type,period_month,reference_code,issued_on,due_on,total_amount,note) VALUES (?,?,?,?,?,?,?)",
                in.type,period,ref,in.issuedOn,in.dueOn,in.total,in.note);
            db.update("UPDATE utility_invoices SET service_type=?,period_month=?,reference_code=?,issued_on=?,due_on=?,total_amount=?,note=? WHERE id=?",
                in.type,period,ref,in.issuedOn,in.dueOn,in.total,in.note,id);
            return id;
        } catch(org.springframework.dao.DataIntegrityViolationException e) { throw conflict("Dịch vụ và kỳ đã có hóa đơn."); }
    }
    public record Preview(List<Line> lines, BigDecimal allocated, BigDecimal difference) {}
    public Preview preview(long id,List<Line> lines) {
        var invoice=invoice(id);
        if(lines == null || lines.isEmpty()) throw bad("Cần nhập ít nhất một hộ.");
        Set<Long> seen=new HashSet<>(); BigDecimal sum=BigDecimal.ZERO;
        for(var line:lines) {
            if(line == null || line.householdId == null || !seen.add(line.householdId)) throw bad("Hộ bị trùng hoặc không hợp lệ.");
            money(line.amount);
            if(db.queryForList("SELECT id FROM households WHERE id=? AND status='ACTIVE'",Long.class,line.householdId).isEmpty())
                throw bad("Hộ không hoạt động.");
            sum=sum.add(line.amount);
        }
        return new Preview(lines,sum,((BigDecimal)invoice.get("total_amount")).subtract(sum));
    }
    private Map<String,Object> invoice(long id) {
        var rows=db.queryForList("SELECT * FROM utility_invoices WHERE id=? FOR UPDATE",id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy hóa đơn.");
        return rows.getFirst();
    }
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void publish(long id,List<Line> lines) {
        var in=invoice(id);
        if(in.get("fee_id") != null) throw conflict("Hóa đơn đã phát hành.");
        preview(id,lines);
        var type=db.queryForObject("SELECT id FROM fee_types WHERE code=?",Long.class,in.get("service_type")+"_V2");
        long period=insert("INSERT INTO collection_periods(period_month) VALUES (?)",in.get("period_month"));
        long fee=insert("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,published) VALUES (?,?,?,?,TRUE)",
            type,period,"Phí "+in.get("service_type")+" "+in.get("period_month"),in.get("due_on"));
        db.update("INSERT INTO mandatory_fee_months VALUES (?,?,?)",type,in.get("period_month"),fee);
        for(var line:lines) {
            db.update("INSERT INTO utility_lines VALUES (?,?,?)",id,line.householdId,line.amount);
            db.update("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,?)",
                fee,line.householdId,line.amount);
        }
        db.update("UPDATE utility_invoices SET fee_id=? WHERE id=?",fee,id);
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
