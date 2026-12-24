package vn.bluemoon.fee;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.math.RoundingMode;

@Service
public class FeeCalculationService {
    private final JdbcTemplate jdbc;
    public FeeCalculationService(JdbcTemplate jdbc) { this.jdbc = jdbc; }

    @Transactional(readOnly = true)
    public List<Map<String,Object>> preview(long feeId) {
        var fees = jdbc.query("SELECT t.mandatory,f.unit_price FROM fees f JOIN fee_types t ON t.id=f.fee_type_id WHERE f.id=?", (rs,n) -> new Object[]{rs.getBoolean(1), rs.getBigDecimal(2)},feeId);
        if (fees.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khoản thu.");
        if (!(Boolean)fees.getFirst()[0]) return List.of();
        BigDecimal price=(BigDecimal)fees.getFirst()[1];
        return jdbc.query("SELECT h.id,h.code,o.area_snapshot FROM apartment_occupancies o JOIN households h ON h.id=o.household_id JOIN fees f ON f.id=? JOIN collection_periods p ON p.id=f.collection_period_id WHERE o.start_month IS NOT NULL AND o.start_month<=p.period_month AND (o.end_month IS NULL OR o.end_month>p.period_month) ORDER BY h.id",
                (rs,n) -> Map.of("householdId",Long.toString(rs.getLong(1)),"householdCode",rs.getString(2),"area",rs.getBigDecimal(3).toPlainString(),"unitPrice",price.toPlainString(),"amount",rs.getBigDecimal(3).multiply(price).setScale(2,RoundingMode.HALF_UP).toPlainString()),feeId);
    }

    @Transactional(isolation = org.springframework.transaction.annotation.Isolation.SERIALIZABLE)
    public void publish(long feeId, List<Map<String,String>> expected) {
        var fees=jdbc.query("SELECT published FROM fees WHERE id=? FOR UPDATE",(rs,n)->rs.getBoolean(1),feeId);
        if(fees.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khoản thu.");
        if(fees.getFirst()) throw new ResponseStatusException(HttpStatus.CONFLICT,"Khoản thu đã được phát hành.");
        Boolean mandatory = jdbc.queryForObject("SELECT t.mandatory FROM fees f JOIN fee_types t ON t.id=f.fee_type_id WHERE f.id=?", Boolean.class, feeId);
        if (Boolean.FALSE.equals(mandatory)) {
            if (expected == null || !expected.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Khoản tự nguyện không có nghĩa vụ bắt buộc.");
            jdbc.update("UPDATE fees SET published=TRUE WHERE id=?",feeId);
            return;
        }
        Integer invalidDates = jdbc.queryForObject("SELECT COUNT(*) FROM fees f JOIN collection_periods p ON p.id=f.collection_period_id WHERE f.id=? AND (f.due_date IS NULL OR p.period_month IS NULL OR f.due_date<p.period_month)", Integer.class, feeId);
        if (!Integer.valueOf(0).equals(invalidDates)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Hạn đóng không được trước tháng thu. Hãy sửa bản nháp trước khi phát hành.");
        if(expected==null || expected.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Cần xem trước danh sách hộ theo tháng thu.");
        var actual=preview(feeId);
        if(!actual.equals(expected)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Dữ liệu đã thay đổi; hãy xem trước lại.");
        for(var row:actual) jdbc.update("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,?,?,?)",
                feeId,Long.parseLong((String)row.get("householdId")),new BigDecimal((String)row.get("area")),new BigDecimal((String)row.get("unitPrice")),new BigDecimal((String)row.get("amount")));
        jdbc.update("UPDATE fees SET published=TRUE WHERE id=?",feeId);
    }

    public List<Map<String,Object>> notices(long feeId) {
        var fees=jdbc.queryForList("SELECT id FROM fees WHERE id=?",feeId);
        if(fees.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy khoản thu.");
        return jdbc.query("SELECT h.code,a.apartment_number,hf.area_snapshot,hf.unit_price_snapshot,hf.amount,f.name,f.due_date FROM household_fees hf JOIN households h ON h.id=hf.household_id JOIN apartments a ON a.id=h.apartment_id JOIN fees f ON f.id=hf.fee_id WHERE hf.fee_id=? ORDER BY h.code",
          (rs,n)-> { var m=new java.util.LinkedHashMap<String,Object>(); m.put("householdCode",rs.getString(1)); m.put("apartmentNumber",rs.getString(2)); m.put("area",rs.getBigDecimal(3).toPlainString()); m.put("unitPrice",rs.getBigDecimal(4).toPlainString()); m.put("amount",rs.getBigDecimal(5).toPlainString()); m.put("feeName",rs.getString(6)); m.put("dueDate",rs.getString(7)); return m; },feeId);
    }
}
