package vn.bluemoon.parking;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.ApartmentTestSupport;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("apartments")
@Import(ApartmentTestSupport.class)
@TestPropertySource(properties={"spring.datasource.url=${APARTMENTS_TEST_DB_URL}","spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME}","spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD}"})
class ParkingBillingIntegrationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    final JsonMapper json=JsonMapper.builder().build();
    static final AtomicInteger sequence=new AtomicInteger();
    HttpClient manager; long home; String month;
    long id(String sql,Object... args) { return db.queryForObject(sql,Long.class,args); }
    int status(String method,String path,Object body) throws Exception {
        return ApartmentTestSupport.request(manager,port,method,path,body==null?null:json.writeValueAsString(body),!method.equals("GET"),Map.of("Idempotency-Key",UUID.randomUUID().toString())).statusCode();
    }
    JsonNode call(int expected,String method,String path,Object body) throws Exception {
        var result=ApartmentTestSupport.request(manager,port,method,path,body==null?null:json.writeValueAsString(body),!method.equals("GET"),Map.of("Idempotency-Key",UUID.randomUUID().toString()));
        assertEquals(expected,result.statusCode(),result.body()); return result.body().isBlank()?null:json.readTree(result.body());
    }
    Map<String,Object> draft(String m) { var start=YearMonth.parse(m).atDay(1); return Map.of("month",m,"name","Phí xe "+m,"dueDate",start.plusDays(19).toString(),"description","Parking draft test"); }
    String path() { return "/api/parking/batches/"+month; }
    long vehicle(String type) {
        String plate="PB"+UUID.randomUUID().toString().replace("-","").substring(0,12).toUpperCase();
        var start=YearMonth.parse(month).atDay(1);
        db.update("INSERT INTO parking_vehicles(household_id,plate,vehicle_type,starts_on,ends_on,active_plate) VALUES (?,?,?,?,?,?)",home,plate,type,start,start.plusMonths(1),plate);
        return id("SELECT id FROM parking_vehicles WHERE plate=?",plate);
    }
    @BeforeEach void fixture() throws Exception {
        manager=ApartmentTestSupport.account(port,"ACTIVE","MANAGER");
        month=YearMonth.of(2040,1).plusMonths(sequence.getAndIncrement()).toString();
        String code=UUID.randomUUID().toString().replace("-","").substring(0,12);
        db.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES (?,?,6,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",code,code);
        db.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES (?,?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",code,id("SELECT id FROM apartments WHERE code=?",code));
        home=id("SELECT id FROM households WHERE code=?",code);
        db.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Parking resident','1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",home);
        db.update("UPDATE households SET status='ACTIVE',head_resident_id=?,started_on='2026-01-01' WHERE id=?",id("SELECT id FROM residents WHERE household_id=?",home),home);
    }
    JsonNode ownLine(JsonNode detail) { for(var l:detail.get("lines")) if(l.get("householdId").asLong()==home) return l; throw new AssertionError("Missing household"); }
    @Test void createsDraftThenIssuesVehicleAmountsAndSeparatesDebtAndHistory() throws Exception {
        vehicle("MOTORBIKE"); vehicle("CAR");
        call(201,"POST","/api/parking/batches",draft(month));
        var detail=call(200,"GET",path(),null);
        assertTrue(detail.get("batch").get("feeId").isNull());
        assertEquals(0,new BigDecimal("1270000").compareTo(new BigDecimal(ownLine(detail).get("amount").asString())));
        assertEquals(0,id("SELECT COUNT(*) FROM household_fees WHERE household_id=?",home));
        call(204,"POST",path()+"/issue",Map.of("draftVersion",detail.get("draftVersion").asString()));
        long fee=call(200,"GET",path(),null).get("batch").get("feeId").asLong();
        long hf=id("SELECT id FROM household_fees WHERE household_id=? AND fee_id=?",home,fee);
        assertEquals(2,id("SELECT COUNT(*) FROM parking_snapshots WHERE household_fee_id=?",hf));
        assertEquals(1,call(200,"GET","/api/payments/receivables?scope=ALL&feeCategory=PARKING&householdId="+home,null).get("totalElements").asInt());
        for(String category:List.of("STANDARD","UTILITY")) assertEquals(0,call(200,"GET","/api/payments/receivables?scope=ALL&feeCategory="+category+"&householdId="+home,null).get("totalElements").asInt());
        call(201,"POST","/api/payments",Map.of("householdFeeId",Long.toString(hf),"amount","1000"));
        assertEquals(1,call(200,"GET","/api/payments/history?source=MANDATORY&feeCategory=PARKING&householdId="+home,null).get("totalElements").asInt());
        assertEquals(0,call(200,"GET","/api/payments/history?source=MANDATORY&feeCategory=UTILITY&householdId="+home,null).get("totalElements").asInt());
        call(409,"DELETE",path(),null); call(409,"PUT",path(),draft(month));
    }
    @Test void editsMonthDeletesDraftAndRejectsDatesOrDuplicateDestinationAtomically() throws Exception {
        var invalid=new HashMap<>(draft(month)); invalid.put("dueDate",YearMonth.parse(month).minusMonths(1).atEndOfMonth().toString());
        call(400,"POST","/api/parking/batches",invalid);
        call(201,"POST","/api/parking/batches",draft(month));
        String other=YearMonth.parse(month).plusYears(10).toString(); call(201,"POST","/api/parking/batches",draft(other));
        call(409,"POST","/api/parking/batches",draft(month)); call(409,"PUT",path(),draft(other));
        assertEquals(month,call(200,"GET",path(),null).get("batch").get("month").asString());
        String moved=YearMonth.parse(month).plusYears(11).toString(); var edited=new HashMap<>(draft(moved)); edited.put("name","Updated name"); edited.put("description","Updated description");
        call(204,"PUT",path(),edited); call(404,"GET",path(),null);
        assertEquals("Updated name",call(200,"GET","/api/parking/batches/"+moved,null).get("batch").get("name").asString());
        call(204,"DELETE","/api/parking/batches/"+moved,null); call(204,"DELETE","/api/parking/batches/"+other,null);
        call(201,"POST","/api/parking/batches",draft(month)); call(204,"DELETE",path(),null);
    }
    @Test void vehicleChangesInvalidateConfirmationAndConcurrentIssueDoesNotDuplicate() throws Exception {
        vehicle("MOTORBIKE"); call(201,"POST","/api/parking/batches",draft(month));
        String stale=call(200,"GET",path(),null).get("draftVersion").asString();
        vehicle("MOTORBIKE"); call(409,"POST",path()+"/issue",Map.of("draftVersion",stale));
        assertTrue(call(200,"GET",path(),null).get("batch").get("feeId").isNull());
        String version=call(200,"GET",path(),null).get("draftVersion").asString();
        var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var a=pool.submit(()->{gate.await();return status("POST",path()+"/issue",Map.of("draftVersion",version));});
            var b=pool.submit(()->{gate.await();return status("POST",path()+"/issue",Map.of("draftVersion",version));});
            gate.countDown(); assertEquals(Set.of(204,409),Set.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS)));
        }
        long fee=id("SELECT fee_id FROM parking_batches WHERE period_month=?",month+"-01");
        assertEquals(1,id("SELECT COUNT(*) FROM household_fees WHERE household_id=? AND fee_id=?",home,fee));
    }
    @Test void emptyParkingPeriodStaysEditableAndCannotIssue() throws Exception {
        month="2001-01"; call(201,"POST","/api/parking/batches",draft(month));
        var detail=call(200,"GET",path(),null); assertEquals(0,detail.get("lines").size());
        call(400,"POST",path()+"/issue",Map.of("draftVersion",detail.get("draftVersion").asString()));
        call(204,"DELETE",path(),null);
    }
}
