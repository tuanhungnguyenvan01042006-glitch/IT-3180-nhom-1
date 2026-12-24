package vn.bluemoon.parking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ParkingBillingService {
    private final JdbcTemplate db;
    private final ParkingService parking;
    public ParkingBillingService(JdbcTemplate db,ParkingService parking) { this.db=db;this.parking=parking; }
    public record Draft(String month,String name,LocalDate dueDate,String description) {}
    public record Issue(String draftVersion) {}
    public record Batch(String month,String name,LocalDate dueDate,String description,Long feeId,String total) {}
    public record Detail(Batch batch,List<ParkingService.Line> lines,String draftVersion) {}
    private ResponseStatusException bad(String text) { return new ResponseStatusException(HttpStatus.BAD_REQUEST,text); }
    private ResponseStatusException conflict(String text) { return new ResponseStatusException(HttpStatus.CONFLICT,text); }
    private LocalDate month(String text) { try { return YearMonth.parse(text).atDay(1); } catch(RuntimeException e) { throw bad("Tháng thu không hợp lệ."); } }
    private void validate(Draft in) {
        if(in==null) throw bad("Thiếu thông tin bản nháp.");
        var period=month(in.month);
        if(in.name==null || in.name.isBlank() || in.name.trim().length()>160 || (in.description!=null&&in.description.length()>500)) throw bad("Tên khoản thu hoặc mô tả không hợp lệ.");
        if(in.dueDate==null || in.dueDate.isBefore(period)) throw bad("Hạn đóng không được trước tháng thu.");
    }
    public List<Map<String,Object>> rates() {
        return db.query("SELECT vehicle_type,amount FROM parking_rates ORDER BY vehicle_type",(rs,n)->Map.of("type",rs.getString(1),"amount",rs.getBigDecimal(2).toPlainString()));
    }
    private Batch batch(LocalDate period,boolean lock) {
        var rows=db.query("SELECT b.period_month,COALESCE(b.name,f.name),COALESCE(b.due_date,f.due_date),b.description,b.fee_id FROM parking_batches b LEFT JOIN fees f ON f.id=b.fee_id WHERE b.period_month=?"+(lock?" FOR UPDATE":""),
            (rs,n)->new Batch(rs.getObject(1,LocalDate.class).toString().substring(0,7),rs.getString(2),rs.getObject(3,LocalDate.class),rs.getString(4),rs.getObject(5,Long.class),"0"),period);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khoản thu gửi xe.");
        return rows.getFirst();
    }
    private List<ParkingService.Line> lines(Batch batch) {
        if(batch.feeId==null) return parking.preview(new ParkingService.Request(batch.month,month(batch.month),batch.dueDate));
        return db.query("""
            SELECT h.id,h.code,COALESCE(b.vehicle_count,0),COALESCE(c.vehicle_count,0),COALESCE(b.unit_price,0),COALESCE(c.unit_price,0),hf.amount
            FROM household_fees hf JOIN households h ON h.id=hf.household_id
            LEFT JOIN parking_snapshots b ON b.household_fee_id=hf.id AND b.vehicle_type='MOTORBIKE'
            LEFT JOIN parking_snapshots c ON c.household_fee_id=hf.id AND c.vehicle_type='CAR'
            WHERE hf.fee_id=? ORDER BY h.id
            """,(rs,n)->new ParkingService.Line(rs.getString(1),rs.getString(2),rs.getInt(3),rs.getInt(4),rs.getBigDecimal(5).toPlainString(),rs.getBigDecimal(6).toPlainString(),rs.getBigDecimal(7).toPlainString()),batch.feeId);
    }
    private Batch withTotal(Batch b,List<ParkingService.Line> lines) {
        String total=lines.stream().map(l->new BigDecimal(l.amount())).reduce(BigDecimal.ZERO,BigDecimal::add).toPlainString();
        return new Batch(b.month,b.name,b.dueDate,b.description,b.feeId,total);
    }
    private String version(Batch batch,List<ParkingService.Line> lines) {
        String source=batch.toString()+"\n"+lines.toString();
        try { return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(source.getBytes(java.nio.charset.StandardCharsets.UTF_8))); }
        catch(java.security.NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public List<Batch> list() {
        return db.queryForList("SELECT period_month FROM parking_batches ORDER BY period_month DESC",LocalDate.class).stream().map(period -> { var b=batch(period,false); return withTotal(b,lines(b)); }).toList();
    }
    @Transactional(readOnly=true,isolation=Isolation.REPEATABLE_READ)
    public Detail detail(String period) {
        var b=batch(month(period),false); var lines=lines(b);
        return new Detail(withTotal(b,lines),lines,b.feeId==null?version(b,lines):null);
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void save(String original,Draft in) {
        validate(in); parking.lockParking();
        if(original!=null && batch(month(original),true).feeId!=null) throw conflict("Không thể sửa khoản thu gửi xe đã phát hành.");
        try {
            if(original==null) db.update("INSERT INTO parking_batches(period_month,cutoff_date,due_date,name,description) VALUES (?,?,?,?,?)",month(in.month),month(in.month),in.dueDate,in.name.trim(),in.description);
            else db.update("UPDATE parking_batches SET period_month=?,cutoff_date=?,due_date=?,name=?,description=? WHERE period_month=?",month(in.month),month(in.month),in.dueDate,in.name.trim(),in.description,month(original));
        } catch(DataIntegrityViolationException e) { throw conflict("Tháng này đã có khoản thu gửi xe. Hãy mở lại danh sách để sửa bản nháp."); }
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void delete(String period) {
        parking.lockParking(); var date=month(period);
        if(batch(date,true).feeId!=null) throw conflict("Không thể xóa khoản thu gửi xe đã phát hành.");
        db.update("DELETE FROM parking_batches WHERE period_month=?",date);
    }
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void issue(String period,Issue input) {
        parking.lockParking(); var b=batch(month(period),true);
        if(b.feeId!=null) throw conflict("Khoản thu gửi xe đã phát hành.");
        validate(new Draft(b.month,b.name,b.dueDate,b.description));
        var lines=lines(b);
        if(lines.isEmpty()) throw bad("Chưa có hộ có xe đăng ký cho tháng thu. Hãy sửa hoặc giữ lại bản nháp.");
        if(input==null || input.draftVersion==null || !input.draftVersion.equals(version(b,lines))) throw conflict("Dữ liệu xe, đơn giá hoặc bản nháp đã thay đổi. Hãy kiểm tra lại danh sách rồi phát hành lại.");
        parking.publishLocked(new ParkingService.Request(b.month,month(b.month),b.dueDate),lines,true,b.name,b.description);
    }
}
