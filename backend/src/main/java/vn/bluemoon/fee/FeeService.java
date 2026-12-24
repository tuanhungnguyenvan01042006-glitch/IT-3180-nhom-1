package vn.bluemoon.fee;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@org.springframework.stereotype.Service
public class FeeService {
    private final JdbcTemplate jdbc;
    public FeeService(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    record TypeInput(String code, String name, Boolean mandatory, String calculationMethod, BigDecimal unitPrice, Boolean active) {}
    record FeeInput(Long feeTypeId, Boolean voluntary, String name, String month, LocalDate dueDate, BigDecimal unitPrice, LocalDate startsOn, LocalDate endsOn, String description) {}
    private ResponseStatusException invalid(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private String required(String value, int max) {
        if (value == null || value.isBlank() || value.trim().length() > max) throw invalid("Thông tin bắt buộc không hợp lệ.");
        return value.trim();
    }
    private BigDecimal price(BigDecimal value) {
        if (value == null || value.signum() < 0 || value.scale() > 2 || value.compareTo(new BigDecimal("9999999999999.99")) > 0)
            throw invalid("Đơn giá không hợp lệ.");
        return value;
    }
    private Map<String,Object> normalize(Map<String,Object> row) {
        Map<String,Object> result=new java.util.LinkedHashMap<>();
        row.forEach((key,value) -> result.put(key.toLowerCase(Locale.ROOT), value instanceof java.sql.Date date ? date.toLocalDate().toString() : value));
        return result;
    }
    private boolean bool(Object value) { return value instanceof Boolean b ? b : ((Number)value).intValue()!=0; }
    private void validateType(TypeInput in) {
        String code = required(in.code(),50);
        if (!code.matches("[A-Z0-9_]+") || in.mandatory() == null || in.active() == null) throw invalid("Mã hoặc trạng thái không hợp lệ.");
        required(in.name(),120);
        if (in.mandatory()) {
            if (!"AREA".equals(in.calculationMethod())) throw invalid("Phí bắt buộc dùng phương thức theo diện tích.");
            BigDecimal p = price(in.unitPrice());
            if (code.equals("SERVICE") && (p.compareTo(new BigDecimal("2500")) < 0 || p.compareTo(new BigDecimal("16500")) > 0)) throw invalid("Đơn giá dịch vụ phải từ 2.500 đến 16.500 đồng/m².");
        } else if (!"VOLUNTARY".equals(in.calculationMethod()) || in.unitPrice() != null) throw invalid("Đóng góp tự nguyện không có đơn giá bắt buộc.");
    }
    public List<Map<String,Object>> types() {
        return jdbc.queryForList("SELECT id,code,name,mandatory,calculation_method,unit_price,active FROM fee_types ORDER BY id").stream().map(this::normalize).map(row -> { row.put("mandatory",bool(row.get("mandatory"))); row.put("active",bool(row.get("active"))); return row; }).toList();
    }
    @Transactional
    public Map<String,Object> createType(TypeInput in) {
        if (in.code() != null || Boolean.FALSE.equals(in.mandatory()) || (in.calculationMethod() != null && !"AREA".equals(in.calculationMethod())))
            throw invalid("Loại phí mới chỉ áp dụng cho khoản bắt buộc; mã do hệ thống tạo.");
        String code="FEE_"+java.util.UUID.randomUUID().toString().replace("-", "").toUpperCase(Locale.ROOT);
        var normalized=new TypeInput(code,in.name(),true,"AREA",in.unitPrice(),in.active() == null ? true : in.active());
        validateType(normalized);
        jdbc.update("INSERT INTO fee_types(code,name,mandatory,calculation_method,unit_price,active) VALUES (?,?,?,?,?,?)", code, normalized.name().trim(), true, "AREA", normalized.unitPrice(), normalized.active());
        return normalize(jdbc.queryForMap("SELECT id,code,name,mandatory,calculation_method,unit_price,active FROM fee_types WHERE code=?",code));
    }
    @Transactional
    public Map<String,Object> updateType(long id, TypeInput in) {
        validateType(in);
        if ("SYSTEM_VOLUNTARY_8F1A3B2C".equals(in.code())) throw invalid("Không thể sửa loại nội bộ của đợt đóng góp.");
        var rows=jdbc.queryForList("SELECT code,mandatory,calculation_method FROM fee_types WHERE id=?",id);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy loại phí.");
        var old=normalize(rows.getFirst());
        if (!old.get("code").equals(in.code()) || bool(old.get("mandatory")) != in.mandatory() || !old.get("calculation_method").equals(in.calculationMethod())) throw invalid("Không thể đổi mã, tính bắt buộc hoặc phương thức tính.");
        jdbc.update("UPDATE fee_types SET name=?,unit_price=?,active=? WHERE id=?",in.name().trim(),in.unitPrice(),in.active(),id);
        return normalize(jdbc.queryForMap("SELECT id,code,name,mandatory,calculation_method,unit_price,active FROM fee_types WHERE id=?",id));
    }
    public List<Map<String,Object>> fees() {
        return jdbc.queryForList("SELECT f.id,f.name,f.fee_type_id,t.name AS type_name,t.mandatory,f.published,p.period_month,p.starts_on,p.ends_on,f.due_date,f.unit_price,f.description FROM fees f JOIN fee_types t ON t.id=f.fee_type_id JOIN collection_periods p ON p.id=f.collection_period_id ORDER BY f.id DESC").stream().map(this::normalize).map(row -> { row.put("mandatory",bool(row.get("mandatory"))); row.put("published",bool(row.get("published"))); return row; }).toList();
    }
    record EditFee(String name, String description, LocalDate dueDate, BigDecimal unitPrice, Long feeTypeId, String month) {}
    static void validateDueDate(LocalDate dueDate, LocalDate month) {
        if (dueDate == null || month == null || dueDate.isBefore(month))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Hạn đóng không được trước tháng thu.");
    }
    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.READ_COMMITTED)
    public void editFee(long id, EditFee input) {
        String name=required(input.name(),160);
        if(input.description()!=null && input.description().length()>500) throw invalid("Mô tả quá dài.");
        var originalTypes = jdbc.queryForList("SELECT fee_type_id FROM fees WHERE id=?", Long.class, id);
        if (originalTypes.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khoản thu.");
        long originalType = originalTypes.getFirst();
        long targetType = input.feeTypeId() == null ? originalType : input.feeTypeId();
        // Match creation's type-before-fee lock order; order both types for simultaneous edits.
        var lockedTypes = jdbc.queryForList("SELECT id,code,mandatory,active,calculation_method FROM fee_types WHERE id IN (?,?) ORDER BY id FOR UPDATE", originalType, targetType);
        var rows=jdbc.query("SELECT published,due_date,unit_price,fee_type_id,collection_period_id FROM fees WHERE id=? FOR UPDATE",(rs,n)->new Object[]{rs.getBoolean(1),rs.getObject(2,LocalDate.class),rs.getBigDecimal(3),rs.getLong(4),rs.getLong(5)},id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khoản thu.");
        var row=rows.getFirst();
        if((Boolean)row[0]) throw new ResponseStatusException(HttpStatus.CONFLICT,"Không thể sửa khoản đã phát hành.");
        if ((Long)row[3] != originalType) throw new ResponseStatusException(HttpStatus.CONFLICT,"Bản nháp đã thay đổi; hãy mở lại trước khi sửa.");
        var oldType = lockedTypes.stream().map(this::normalize).filter(t -> ((Number)t.get("id")).longValue() == originalType).findFirst().orElseThrow();
        var type = lockedTypes.stream().map(this::normalize).filter(t -> ((Number)t.get("id")).longValue() == targetType).findFirst().orElseThrow(() -> invalid("Loại phí không tồn tại."));
        LocalDate due=input.dueDate()!=null ? input.dueDate() : (LocalDate)row[1];
        BigDecimal unit=input.unitPrice()!=null ? price(input.unitPrice()) : (BigDecimal)row[2];
        if(bool(oldType.get("mandatory"))) {
            if (!"AREA".equals(oldType.get("calculation_method")) || !bool(type.get("mandatory")) || !"AREA".equals(type.get("calculation_method")) || !bool(type.get("active")))
                throw invalid("Chọn loại phí nội bộ theo diện tích đang sử dụng.");
            LocalDate month;
            if (input.month() == null) month = jdbc.queryForObject("SELECT period_month FROM collection_periods WHERE id=?",LocalDate.class,row[4]);
            else try { month = YearMonth.parse(input.month()).atDay(1); } catch (RuntimeException ex) { throw invalid("Tháng thu không hợp lệ."); }
            validateDueDate(due, month);
            price(unit);
            if ("SERVICE".equals(type.get("code")) && (unit.compareTo(new BigDecimal("2500"))<0 || unit.compareTo(new BigDecimal("16500"))>0)) throw invalid("Đơn giá dịch vụ không hợp lệ.");
            try {
                int reserved = jdbc.update("UPDATE mandatory_fee_months SET fee_type_id=?,period_month=? WHERE fee_id=?",targetType,month,id);
                if (reserved == 0) jdbc.update("INSERT INTO mandatory_fee_months(fee_type_id,period_month,fee_id) VALUES (?,?,?)",targetType,month,id);
            } catch (DataIntegrityViolationException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT,"Loại phí này đã có khoản thu trong tháng đã chọn. Hãy chọn loại phí hoặc tháng khác."); }
            jdbc.update("UPDATE collection_periods SET period_month=? WHERE id=?",month,row[4]);
        } else if(input.unitPrice()!=null || input.dueDate()!=null || input.feeTypeId()!=null || input.month()!=null) throw invalid("Đóng góp tự nguyện không có loại phí, tháng thu, đơn giá hoặc hạn bắt buộc.");
        jdbc.update("UPDATE fees SET name=?,description=?,due_date=?,unit_price=?,fee_type_id=? WHERE id=?",name,input.description(),due,unit,targetType,id);
    }
    @Transactional
    public void deleteFee(long id) {
        var rows=jdbc.query("SELECT published,collection_period_id FROM fees WHERE id=? FOR UPDATE",(rs,n)->new Object[]{rs.getBoolean(1),rs.getLong(2)},id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khoản thu.");
        if((Boolean)rows.getFirst()[0]) throw new ResponseStatusException(HttpStatus.CONFLICT,"Không thể xóa khoản đã phát hành.");
        jdbc.update("DELETE FROM mandatory_fee_months WHERE fee_id=?",id);
        jdbc.update("DELETE FROM fees WHERE id=?",id);
        jdbc.update("DELETE FROM collection_periods WHERE id=?",rows.getFirst()[1]);
    }
    @Transactional
    public Map<String,Object> createFee(FeeInput in) {
        Long typeId=in.feeTypeId();
        if (Boolean.TRUE.equals(in.voluntary()) && typeId != null) throw invalid("Đợt tự nguyện không chọn loại phí.");
        if (typeId == null && !Boolean.TRUE.equals(in.voluntary())) throw invalid("Chọn loại phí hoặc đợt đóng góp tự nguyện.");
        if (typeId == null) typeId=jdbc.queryForObject("SELECT id FROM fee_types WHERE code=?",Long.class,"SYSTEM_VOLUNTARY_8F1A3B2C");
        final long feeTypeId=typeId;
        String name=required(in.name(),160);
        if (in.description()!=null && in.description().length()>500) throw invalid("Mô tả quá dài.");
        var types=jdbc.queryForList("SELECT code,mandatory,active,calculation_method FROM fee_types WHERE id=? FOR UPDATE",feeTypeId);
        if(types.isEmpty()) throw invalid("Loại phí không tồn tại.");
        var type=normalize(types.getFirst());
        if (!List.of("AREA","VOLUNTARY").contains(type.get("calculation_method")))
            throw invalid("Loại phí này phải được lập từ chức năng chuyên dụng.");
        if (!bool(type.get("active"))) throw invalid("Loại phí đã ngừng sử dụng.");
        boolean mandatory=bool(type.get("mandatory"));
        LocalDate month=null; BigDecimal unit=null;
        final LocalDate today=LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        if(mandatory) {
            try { month=YearMonth.parse(in.month()).atDay(1); } catch (RuntimeException ex) { throw invalid("Tháng thu không hợp lệ."); }
            if(in.dueDate()==null || in.startsOn()!=null || in.endsOn()!=null) throw invalid("Hạn đóng hoặc thông tin kỳ thu không hợp lệ.");
            validateDueDate(in.dueDate(), month);
            unit=price(in.unitPrice());
            String code=type.get("code").toString().toUpperCase(Locale.ROOT);
            if(code.equals("SERVICE") && (unit.compareTo(new BigDecimal("2500"))<0 || unit.compareTo(new BigDecimal("16500"))>0)) throw invalid("Đơn giá dịch vụ không hợp lệ.");
        } else {
            if(in.month()!=null || in.unitPrice()!=null || in.dueDate()!=null || in.startsOn()!=null || in.endsOn()==null || !in.endsOn().isAfter(today)) throw invalid("Đợt đóng góp bắt đầu ngay; ngày kết thúc phải sau ngày hiện tại.");
        }
        var periodKey=new org.springframework.jdbc.support.GeneratedKeyHolder();
        final LocalDate savedMonth=month;
        jdbc.update(conn -> { var ps=conn.prepareStatement("INSERT INTO collection_periods(period_month,starts_on,ends_on) VALUES (?,?,?)",java.sql.Statement.RETURN_GENERATED_KEYS); ps.setObject(1,savedMonth); ps.setObject(2,mandatory ? null : today); ps.setObject(3,in.endsOn()); return ps; },periodKey);
        var feeKey=new org.springframework.jdbc.support.GeneratedKeyHolder();
        final BigDecimal savedUnit=unit;
        jdbc.update(conn -> { var ps=conn.prepareStatement("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,unit_price,description,published) VALUES (?,?,?,?,?,?,?)",java.sql.Statement.RETURN_GENERATED_KEYS); ps.setLong(1,feeTypeId); ps.setLong(2,periodKey.getKey().longValue()); ps.setString(3,name); ps.setObject(4,in.dueDate()); ps.setBigDecimal(5,savedUnit); ps.setString(6,in.description()); ps.setBoolean(7,!mandatory); return ps; },feeKey);
        long id=feeKey.getKey().longValue();
        if(mandatory) try { jdbc.update("INSERT INTO mandatory_fee_months(fee_type_id,period_month,fee_id) VALUES (?,?,?)",feeTypeId,month,id); }
        catch(DataIntegrityViolationException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT,"Khoản thu loại này đã tồn tại trong tháng. Mở Danh sách khoản thu để tiếp tục hoặc xóa bản nháp."); }
        return normalize(jdbc.queryForMap("SELECT id,name,fee_type_id,collection_period_id,due_date,unit_price,description,published FROM fees WHERE id=?",id));
    }
}
