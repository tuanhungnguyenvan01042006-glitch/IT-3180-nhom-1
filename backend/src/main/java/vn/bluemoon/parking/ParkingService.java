package vn.bluemoon.parking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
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
    public record Registration(String plate, String type, String startMonth) {}
    public record Space(String type, int capacity, int occupied, int available, int householdCount, int householdLimit) {}
    public record Request(String month, LocalDate cutoff, LocalDate dueDate) {}
    public record Line(String householdId, String householdCode, int bikes, int cars,
                       String bikeRate, String carRate, String amount) {}
    private ResponseStatusException bad(String message) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, message); }
    private ResponseStatusException conflict(String message) { return new ResponseStatusException(HttpStatus.CONFLICT, message); }
    public List<Map<String,Object>> vehicles(String plate, Long household, String type) {
        return db.query("""
            SELECT v.id,v.household_id,h.code,v.plate,v.vehicle_type,v.starts_on,v.ends_on,v.version,a.apartment_number
            FROM parking_vehicles v JOIN households h ON h.id=v.household_id JOIN apartments a ON a.id=h.apartment_id
            WHERE v.plate LIKE ? AND (? IS NULL OR v.household_id=?) AND (? IS NULL OR v.vehicle_type=?)
            ORDER BY v.id DESC
            """, (rs,n) -> {
                Map<String,Object> m = new LinkedHashMap<>();
                m.put("id",rs.getLong(1)); m.put("householdId",rs.getLong(2)); m.put("householdCode",rs.getString(3));
                m.put("plate",rs.getString(4)); m.put("type",rs.getString(5)); m.put("startsOn",rs.getString(6));
                m.put("endsOn",rs.getString(7)); m.put("version",rs.getLong(8)); m.put("apartmentNumber",rs.getString(9)); return m;
            }, "%"+(plate == null ? "" : plate.trim().toUpperCase(Locale.ROOT))+"%", household,household,type,type);
    }
    private LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")); }
    void lockParking() {
        // All registrations and publications take these locks in the same order.
        db.queryForList("SELECT vehicle_type FROM parking_rates ORDER BY vehicle_type FOR UPDATE", String.class);
    }
    private long household(String username) {
        var ids = db.queryForList("""
            SELECT h.id FROM resident_account_households l JOIN users u ON u.id=l.user_id
            JOIN households h ON h.id=l.household_id JOIN apartments a ON a.id=h.apartment_id
            WHERE u.username=? AND u.status='ACTIVE' AND h.status='ACTIVE' AND a.status='ACTIVE'
            """, Long.class, username);
        if (ids.size()!=1) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Tài khoản chưa liên kết với hộ đang hoạt động.");
        return ids.getFirst();
    }
    public List<Space> spaces(String username) {
        Long home = username == null ? null : household(username);
        var day=today();
        return List.of(space("MOTORBIKE",1000,4,home,day),space("CAR",50,2,home,day));
    }
    private Space space(String type,int capacity,int limit,Long home,LocalDate day) {
        int count=db.queryForObject("""
            SELECT COUNT(*) FROM parking_vehicles WHERE vehicle_type=? AND starts_on<=?
            AND (ends_on IS NULL OR ends_on>?)
            """,Integer.class,type,day,day);
        int own=home==null ? 0 : db.queryForObject("""
            SELECT COUNT(*) FROM parking_vehicles WHERE vehicle_type=? AND household_id=? AND starts_on<=?
            AND (ends_on IS NULL OR ends_on>?)
            """,Integer.class,type,home,day,day);
        return new Space(type,capacity,count,Math.max(0,capacity-count),own,limit);
    }
    public Map<String,Object> residentVehicles(String username) {
        long home=household(username);
        return Map.of("vehicles",vehicles(null,home,null),"spaces",spaces(username),"requests",registrationRequests(home));
    }
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void register(String username, Registration v) {
        if (v == null || v.plate == null
            || !Set.of("MOTORBIKE","CAR").contains(Objects.toString(v.type,""))) throw bad("Thông tin xe không hợp lệ.");
        String plate = v.plate.toUpperCase(Locale.ROOT).replaceAll("[ .-]", "");
        if (!plate.matches("[A-Z0-9]{5,20}")) throw bad("Biển số không hợp lệ.");
        lockParking();
        long home=household(username);
        LocalDate start;
        try { start=YearMonth.parse(v.startMonth()).atDay(1); } catch(RuntimeException e) { throw bad("Chọn tháng bắt đầu hợp lệ."); }
        if(start.isBefore(today().withDayOfMonth(1).plusMonths(1))) throw bad("Tháng bắt đầu phải từ tháng kế tiếp.");
        if(!db.queryForList("SELECT id FROM parking_registration_requests WHERE plate=? AND status='PENDING'",Long.class,plate).isEmpty()) throw conflict("Biển số đang chờ xét duyệt.");
        if(!db.queryForList("SELECT id FROM parking_vehicles WHERE plate=? AND (ends_on IS NULL OR ends_on>?)",Long.class,plate,start).isEmpty()) throw conflict("Biển số đã được đăng ký.");
        long actor=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,username);
        db.update("""
            INSERT INTO parking_registration_requests(household_id,requested_by,plate,vehicle_type,start_month,household_code,apartment_number)
            SELECT h.id,?,?,?,?,h.code,a.apartment_number FROM households h JOIN apartments a ON a.id=h.apartment_id WHERE h.id=?
            """,actor,plate,v.type,start,home);
    }
    public List<Map<String,Object>> registrationRequests(Long home) {
        return db.query("""
            SELECT r.*,u.full_name AS requester_name FROM parking_registration_requests r JOIN users u ON u.id=r.requested_by
            WHERE (? IS NULL OR r.household_id=?) ORDER BY r.id DESC
            """,(rs,n)-> {
                Map<String,Object> m=new LinkedHashMap<>();
                for(String key:List.of("household_code","apartment_number","requester_name","plate","vehicle_type","status","reason","request_kind")) m.put(key,rs.getString(key));
                m.put("id",rs.getLong("id")); m.put("start_month",rs.getString("start_month").substring(0,7));
                m.put("created_at",rs.getTimestamp("created_at").toInstant().toString()); return m;
            },home,home);
    }
    public void requireAdmin(String username) {
        Integer count=db.queryForObject("SELECT COUNT(*) FROM users u JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE u.username=? AND u.status='ACTIVE' AND r.name IN ('ADMIN','PARKING_MANAGER')",Integer.class,username);
        if(count==null || count==0) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Chỉ Admin hoặc Quản lý nhà xe được duyệt yêu cầu xe.");
    }
    public record Decision(boolean approve,String reason) {}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void decide(String username,long id,Decision decision) {
        requireAdmin(username);
        lockParking();
        var rows=db.queryForList("SELECT * FROM parking_registration_requests WHERE id=? FOR UPDATE",id);
        if(rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy yêu cầu.");
        var row=rows.getFirst();
        if(!"PENDING".equals(row.get("status"))) throw conflict("Yêu cầu đã được xử lý.");
        if(decision==null) throw bad("Thiếu quyết định duyệt.");
        String reason=decision.reason()==null?"":decision.reason().trim();
        if(reason.length()>500 || (!decision.approve() && reason.isEmpty())) throw bad("Nhập lý do từ chối, tối đa 500 ký tự.");
        long actor=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,username);
        if(decision.approve() && "CANCEL".equals(row.get("request_kind"))) {
            LocalDate end=((java.sql.Date)row.get("start_month")).toLocalDate();
            if(end.isBefore(today().withDayOfMonth(1).plusMonths(1))) throw conflict("Tháng hủy đã đến. Hãy từ chối và yêu cầu cư dân lập đơn mới cho tháng sau.");
            cancelVehicle(((Number)row.get("household_id")).longValue(), ((Number)row.get("vehicle_id")).longValue(), end, actor);
        } else if(decision.approve()) {
            long home=((Number)row.get("household_id")).longValue();
            LocalDate start=((java.sql.Date)row.get("start_month")).toLocalDate();
            if(start.isBefore(today().withDayOfMonth(1))) throw conflict("Tháng đăng ký đã qua. Vui lòng yêu cầu cư dân gửi lại.");
            int valid=db.queryForObject("SELECT COUNT(*) FROM households h JOIN apartments a ON a.id=h.apartment_id WHERE h.id=? AND h.status='ACTIVE' AND a.status='ACTIVE'",Integer.class,home);
            if(valid!=1) throw conflict("Hộ không còn hoạt động.");
            String type=(String)row.get("vehicle_type"),plate=(String)row.get("plate");
            int total=db.queryForObject("SELECT COUNT(*) FROM parking_vehicles WHERE vehicle_type=? AND (ends_on IS NULL OR ends_on>?)",Integer.class,type,start);
            int own=db.queryForObject("SELECT COUNT(*) FROM parking_vehicles WHERE vehicle_type=? AND household_id=? AND (ends_on IS NULL OR ends_on>?)",Integer.class,type,home,start);
            if(total>=(type.equals("CAR")?50:1000) || own>=(type.equals("CAR")?2:4)) throw conflict("Đã hết chỗ hoặc hộ đã đạt giới hạn xe.");
            if(!db.queryForList("SELECT id FROM parking_vehicles WHERE plate=? AND (ends_on IS NULL OR ends_on>?)",Long.class,plate,start).isEmpty()) throw conflict("Biển số đã được đăng ký.");
            long vehicle=insert("INSERT INTO parking_vehicles(household_id,plate,vehicle_type,starts_on,active_plate) VALUES (?,?,?,?,?)",home,plate,type,start,plate);
            adjustRegistration(home,vehicle,type,start,actor);
            db.update("UPDATE parking_registration_requests SET vehicle_id=? WHERE id=?",vehicle,id);
        }
        db.update("UPDATE parking_registration_requests SET status=?,reason=?,reviewed_by=?,reviewed_at=CURRENT_TIMESTAMP WHERE id=?",decision.approve()?"APPROVED":"REJECTED",reason,actor,id);
    }
    private record Batch(LocalDate month, LocalDate due, long fee) {}
    @Transactional(isolation=Isolation.READ_COMMITTED)
    public void stop(String username,long vehicle) {
        lockParking();
        long home=household(username);
        var vehicles=db.queryForList("SELECT * FROM parking_vehicles WHERE id=? AND household_id=? FOR UPDATE",vehicle,home);
        if(vehicles.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy xe của hộ.");
        if(vehicles.getFirst().get("ends_on")!=null) throw conflict("Xe đã có lịch hủy đăng ký.");
        if(!db.queryForList("SELECT id FROM parking_registration_requests WHERE vehicle_id=? AND request_kind='CANCEL' AND status='PENDING'",vehicle).isEmpty()) throw conflict("Xe đã có yêu cầu hủy đang chờ duyệt.");
        long actor=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,username);
        var v=vehicles.getFirst();
        db.update("""
            INSERT INTO parking_registration_requests(household_id,requested_by,plate,vehicle_type,start_month,household_code,apartment_number,vehicle_id,request_kind)
            SELECT h.id,?,?,?,?,h.code,a.apartment_number,?,'CANCEL' FROM households h JOIN apartments a ON a.id=h.apartment_id WHERE h.id=?
            """,actor,v.get("plate"),v.get("vehicle_type"),today().withDayOfMonth(1).plusMonths(1),vehicle,home);
    }
    private void cancelVehicle(long home,long vehicle,LocalDate end,long actor) {
        var rows=db.query("""
            SELECT vehicle_type,starts_on,ends_on FROM parking_vehicles WHERE id=? AND household_id=? FOR UPDATE
            """,(rs,n)->new Object[]{rs.getString(1),rs.getObject(2,LocalDate.class),rs.getObject(3,LocalDate.class)},vehicle,home);
        if (rows.isEmpty()) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy xe của hộ.");
        var row=rows.getFirst();
        if (row[2]!=null) throw conflict("Xe đã có lịch hủy đăng ký.");
        String type=(String)row[0];
        // The current month's charge stays unchanged. Correct any already published future months.
        for (var batch : batches(end)) {
            var cutoff=db.queryForObject("""
                SELECT LEAST(b.cutoff_date,COALESCE(f.due_date,b.cutoff_date))
                FROM parking_batches b JOIN fees f ON f.id=b.fee_id WHERE b.fee_id=?
                """,LocalDate.class,batch.fee);
            boolean included=!((LocalDate)row[1]).isAfter(cutoff) || !db.queryForList("""
                SELECT id FROM parking_fee_adjustments WHERE vehicle_id=? AND action='REGISTER'
                AND household_fee_id IN (SELECT id FROM household_fees WHERE fee_id=?)
                """,Long.class,vehicle,batch.fee).isEmpty();
            if (!included) continue;
            var fees=db.queryForList("SELECT id,amount FROM household_fees WHERE fee_id=? AND household_id=? FOR UPDATE",batch.fee,home);
            if (fees.isEmpty()) continue;
            long hf=((Number)fees.getFirst().get("id")).longValue();
            var old=(BigDecimal)fees.getFirst().get("amount");
            var snapshots=db.queryForList("SELECT vehicle_count,unit_price FROM parking_snapshots WHERE household_fee_id=? AND vehicle_type=?",hf,type);
            if (snapshots.isEmpty() || ((Number)snapshots.getFirst().get("vehicle_count")).intValue()<=0) continue;
            var next=old.subtract((BigDecimal)snapshots.getFirst().get("unit_price"));
            var paid=db.queryForObject("SELECT COALESCE(SUM(amount),0) FROM payments WHERE household_fee_id=? AND status<>'CANCELLED'",BigDecimal.class,hf);
            if (!db.queryForList("SELECT id FROM payment_claims WHERE household_fee_id=? AND status='PENDING'",Long.class,hf).isEmpty()) throw conflict("Hóa đơn có yêu cầu thanh toán chờ duyệt. Quản lý cần xử lý trước khi duyệt hủy.");
            if (next.signum()<0 || paid.signum()>0) throw conflict("Kỳ thu tương lai đã được thanh toán. Vui lòng liên hệ quản lý để điều chỉnh.");
            db.update("UPDATE parking_snapshots SET vehicle_count=vehicle_count-1 WHERE household_fee_id=? AND vehicle_type=?",hf,type);
            db.update("UPDATE household_fees SET amount=? WHERE id=?",next,hf);
            db.update("""
                INSERT INTO parking_fee_adjustments(household_fee_id,vehicle_id,actor_id,action,previous_amount,new_amount)
                VALUES (?,?,?,'STOP',?,?)
                """,hf,vehicle,actor,old,next);
        }
        db.update("UPDATE parking_vehicles SET ends_on=?,active_plate=NULL,version=version+1 WHERE id=?",end,vehicle);
    }
    private List<Batch> batches(LocalDate from) {
        return db.query("""
            SELECT b.period_month,f.due_date,b.fee_id FROM parking_batches b JOIN fees f ON f.id=b.fee_id
            WHERE b.period_month>=? AND f.published=TRUE ORDER BY b.period_month
            """,(rs,n)->new Batch(rs.getObject(1,LocalDate.class),rs.getObject(2,LocalDate.class),rs.getLong(3)),from);
    }
    private void adjustRegistration(long home,long vehicle,String type,LocalDate day,long actor) {
        var month=day.withDayOfMonth(1);
        var effective=month;
        for (var batch : batches(effective)) {
            var rows=db.queryForList("SELECT id,amount FROM household_fees WHERE fee_id=? AND household_id=? FOR UPDATE",batch.fee,home);
            long hf;
            BigDecimal old;
            if (rows.isEmpty()) {
                hf=insert("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,0)",batch.fee,home);
                for (var rate : db.queryForList("SELECT vehicle_type,amount FROM parking_rates"))
                    db.update("INSERT INTO parking_snapshots VALUES (?,?,0,?)",hf,rate.get("vehicle_type"),rate.get("amount"));
                old=BigDecimal.ZERO;
            } else {
                hf=((Number)rows.getFirst().get("id")).longValue();
                old=(BigDecimal)rows.getFirst().get("amount");
            }
            var rate=db.queryForObject("SELECT unit_price FROM parking_snapshots WHERE household_fee_id=? AND vehicle_type=?",BigDecimal.class,hf,type);
            if (rate==null) throw conflict("Thiếu đơn giá phí gửi xe.");
            var next=old.add(rate);
            db.update("UPDATE parking_snapshots SET vehicle_count=vehicle_count+1 WHERE household_fee_id=? AND vehicle_type=?",hf,type);
            db.update("UPDATE household_fees SET amount=? WHERE id=?",next,hf);
            db.update("""
                INSERT INTO parking_fee_adjustments(household_fee_id,vehicle_id,actor_id,action,previous_amount,new_amount)
                VALUES (?,?,?,'REGISTER',?,?)
                """,hf,vehicle,actor,old,next);
        }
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
            WHERE h.status='ACTIVE' AND a.status='ACTIVE' AND v.starts_on<=? AND v.starts_on<=?
            AND (v.ends_on IS NULL OR v.ends_on>?) GROUP BY h.id,h.code ORDER BY h.id
            """,(rs,n) -> {
                int b=rs.getInt(3), c=rs.getInt(4);
                return new Line(rs.getString(1),rs.getString(2),b,c,bike.toPlainString(),car.toPlainString(),
                    bike.multiply(BigDecimal.valueOf(b)).add(car.multiply(BigDecimal.valueOf(c))).toPlainString());
            },r.cutoff,r.dueDate,r.cutoff);
    }
    public record Publish(Request request, List<Line> expected) {}
    @Transactional(isolation=Isolation.SERIALIZABLE)
    public void publish(Publish input) {
        if (input == null || input.request == null) throw bad("Thiếu thông tin kỳ.");
        lockParking();
        var r=input.request;
        var actual=preview(r);
        if (actual.isEmpty() || !actual.equals(input.expected)) throw conflict("Dữ liệu đã đổi hoặc không có xe. Hãy xem trước lại.");
        publishLocked(r,actual,false,"Phí gửi xe "+r.month,null);
    }
    // Caller holds the parking rate locks and source batch lock in the publication transaction.
    void publishLocked(Request r,List<Line> actual,boolean reserved,String name,String description) {
        LocalDate month=YearMonth.parse(r.month).atDay(1);
        if(!reserved) {
            try { db.update("INSERT INTO parking_batches(period_month,cutoff_date,due_date,name,description) VALUES (?,?,?,?,?)",month,r.cutoff,r.dueDate,name,description); }
            catch (DataIntegrityViolationException e) { throw conflict("Kỳ gửi xe đã có bản nháp hoặc đã phát hành."); }
        }
        var types=db.queryForList("SELECT id FROM fee_types WHERE code='PARKING_V2'",Long.class);
        if (types.isEmpty()) throw conflict("Thiếu cấu hình phí gửi xe.");
        long period=insert("INSERT INTO collection_periods(period_month) VALUES (?)",month);
        long fee=insert("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,description,published) VALUES (?,?,?,?,?,TRUE)",
            types.getFirst(),period,name,r.dueDate,description);
        db.update("INSERT INTO mandatory_fee_months(fee_type_id,period_month,fee_id) VALUES (?,?,?)",types.getFirst(),month,fee);
        for (Line line : actual) {
            // Legacy area columns are zero for non-area charges. Detailed basis lives in parking_snapshots.
            long hf=insert("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,?)",
                fee,Long.valueOf(line.householdId),new BigDecimal(line.amount));
            db.update("INSERT INTO parking_snapshots VALUES (?,?,?,?)",hf,"MOTORBIKE",line.bikes,new BigDecimal(line.bikeRate));
            db.update("INSERT INTO parking_snapshots VALUES (?,?,?,?)",hf,"CAR",line.cars,new BigDecimal(line.carRate));
        }
        db.update("UPDATE parking_batches SET fee_id=?,cutoff_date=? WHERE period_month=?",fee,r.cutoff,month);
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
