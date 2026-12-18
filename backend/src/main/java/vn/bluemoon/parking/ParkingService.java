package vn.bluemoon.parking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class ParkingService {
    private final JdbcTemplate db;
    public ParkingService(JdbcTemplate db) { this.db = db; }
    public record Vehicle(Long householdId, String plate, String type, LocalDate startsOn, LocalDate endsOn) {}
    public record Request(String month, LocalDate cutoff, LocalDate dueDate) {}
    public record Line(String householdId, String householdCode, int bikes, int cars,
                       String bikeRate, String carRate, String amount) {}
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    public List<Map<String,Object>> vehicles(String plate, Long household, String type) {
        return db.query("""
            SELECT v.id,v.household_id,h.code,v.plate,v.vehicle_type,v.starts_on,v.ends_on,v.version
            FROM parking_vehicles v JOIN households h ON h.id=v.household_id
            WHERE v.plate LIKE ? AND (? IS NULL OR v.household_id=?) AND (? IS NULL OR v.vehicle_type=?)
            ORDER BY v.id DESC
            """, (rs,n) -> {
                Map<String,Object> m = new LinkedHashMap<>();
                m.put("id",rs.getLong(1)); m.put("householdId",rs.getLong(2)); m.put("householdCode",rs.getString(3));
                m.put("plate",rs.getString(4)); m.put("type",rs.getString(5)); m.put("startsOn",rs.getString(6));
                m.put("endsOn",rs.getString(7)); m.put("version",rs.getLong(8)); return m;
            }, "%"+(plate == null ? "" : plate.trim().toUpperCase(Locale.ROOT))+"%", household,household,type,type);
    }
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void save(Long id, Vehicle v) {
        if (v == null || v.householdId == null || v.plate == null || v.startsOn == null
            || !Set.of("MOTORBIKE","CAR").contains(Objects.toString(v.type,""))) throw bad("Thông tin xe không hợp lệ.");
        String plate = v.plate.toUpperCase(Locale.ROOT).replaceAll("[ .-]", "");
        if (!plate.matches("[A-Z0-9]{5,20}") || (v.endsOn != null && v.endsOn.isBefore(v.startsOn)))
            throw bad("Biển số hoặc ngày hiệu lực không hợp lệ.");
        if (db.queryForList("SELECT id FROM households WHERE id=? AND status='ACTIVE' FOR UPDATE",Long.class,v.householdId).isEmpty())
            throw bad("Hộ gia đình không tồn tại hoặc đã ngừng hoạt động.");
        if (id != null && db.queryForList("SELECT id FROM parking_vehicles WHERE id=? FOR UPDATE",Long.class,id).isEmpty())
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy xe.");
        if (!db.queryForList("""
            SELECT id FROM parking_vehicles WHERE plate=? AND (? IS NULL OR id<>?)
            AND (ends_on IS NULL OR ends_on>=?) AND (? IS NULL OR starts_on<=?) FOR UPDATE
            """,Long.class,plate,id,id,v.startsOn,v.endsOn,v.endsOn).isEmpty())
            throw conflict("Biển số đã được đăng ký trong khoảng thời gian này.");
        // Serialize competing registrations for the same plate using the unique active_plate key.
        String active = v.endsOn == null ? plate : null;
        try {
            if (id == null) db.update("INSERT INTO parking_vehicles(household_id,plate,vehicle_type,starts_on,ends_on,active_plate) VALUES (?,?,?,?,?,?)",
                v.householdId,plate,v.type,v.startsOn,v.endsOn,active);
            else db.update("UPDATE parking_vehicles SET household_id=?,plate=?,vehicle_type=?,starts_on=?,ends_on=?,active_plate=?,version=version+1 WHERE id=?",
                v.householdId,plate,v.type,v.startsOn,v.endsOn,active,id);
        } catch (DataIntegrityViolationException e) { throw conflict("Biển số đang được đăng ký."); }
    }
    public List<Line> preview(Request r) {
        YearMonth month;
        try { month = YearMonth.parse(r.month); } catch (RuntimeException e) { throw bad("Kỳ thu không hợp lệ."); }
        if (r.cutoff == null || !YearMonth.from(r.cutoff).equals(month) || r.dueDate == null)
            throw bad("Ngày chốt phải thuộc kỳ thu và cần có hạn đóng.");
        var rates = db.queryForList("SELECT vehicle_type,amount FROM parking_rates");
        Map<String,BigDecimal> prices = new HashMap<>();
        for (var row : rates) prices.put((String)row.get("vehicle_type"),(BigDecimal)row.get("amount"));
        var bike = prices.get("MOTORBIKE"); var car = prices.get("CAR");
        return db.query("""
            SELECT h.id,h.code,SUM(CASE WHEN v.vehicle_type='MOTORBIKE' THEN 1 ELSE 0 END),
            SUM(CASE WHEN v.vehicle_type='CAR' THEN 1 ELSE 0 END)
            FROM parking_vehicles v JOIN households h ON h.id=v.household_id
            JOIN apartments a ON a.id=h.apartment_id
            WHERE h.status='ACTIVE' AND a.status='ACTIVE' AND v.starts_on<=?
            AND (v.ends_on IS NULL OR v.ends_on>=?) GROUP BY h.id,h.code ORDER BY h.id
            """,(rs,n) -> {
                int b=rs.getInt(3), c=rs.getInt(4);
                return new Line(rs.getString(1),rs.getString(2),b,c,bike.toPlainString(),car.toPlainString(),
                    bike.multiply(BigDecimal.valueOf(b)).add(car.multiply(BigDecimal.valueOf(c))).toPlainString());
            },r.cutoff,r.cutoff);
    }
    public record Publish(Request request, List<Line> expected) {}
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void publish(Publish input) {
        if (input == null || input.request == null) throw bad("Thiếu thông tin kỳ.");
        var r=input.request;
        var actual=preview(r);
        if (actual.isEmpty() || !actual.equals(input.expected)) throw conflict("Dữ liệu đã đổi hoặc không có xe. Hãy xem trước lại.");
        LocalDate month=YearMonth.parse(r.month).atDay(1);
        try { db.update("INSERT INTO parking_batches(period_month,cutoff_date) VALUES (?,?)",month,r.cutoff); }
        catch (DataIntegrityViolationException e) { throw conflict("Kỳ gửi xe đã phát hành."); }
        var types=db.queryForList("SELECT id FROM fee_types WHERE code='PARKING_V2'",Long.class);
        if (types.isEmpty()) throw conflict("Thiếu cấu hình phí gửi xe.");
        long period=insert("INSERT INTO collection_periods(period_month) VALUES (?)",month);
        long fee=insert("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,published) VALUES (?,?,?,?,TRUE)",
            types.getFirst(),period,"Phí gửi xe "+r.month,r.dueDate);
        db.update("INSERT INTO mandatory_fee_months(fee_type_id,period_month,fee_id) VALUES (?,?,?)",types.getFirst(),month,fee);
        for (Line line : actual) {
            // Legacy area columns are zero for non-area charges. Detailed basis lives in parking_snapshots.
            long hf=insert("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,?)",
                fee,Long.valueOf(line.householdId),new BigDecimal(line.amount));
            db.update("INSERT INTO parking_snapshots VALUES (?,?,?,?)",hf,"MOTORBIKE",line.bikes,new BigDecimal(line.bikeRate));
            db.update("INSERT INTO parking_snapshots VALUES (?,?,?,?)",hf,"CAR",line.cars,new BigDecimal(line.carRate));
        }
        db.update("UPDATE parking_batches SET fee_id=? WHERE period_month=?",fee,month);
    }
    private long insert(String sql,Object... args) {
        var key=new GeneratedKeyHolder();
        db.update(connection -> {
            var statement=connection.prepareStatement(sql,java.sql.Statement.RETURN_GENERATED_KEYS);
            for(int i=0;i<args.length;i++) statement.setObject(i+1,args[i]);
            return statement;
        },key);
        return Objects.requireNonNull(key.getKey()).longValue();
    }
}
