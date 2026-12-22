package vn.bluemoon.parking;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

// Requires an explicitly supplied disposable MySQL database.
@EnabledIfEnvironmentVariable(named="PARKING_TEST_DB_URL", matches=".+")
@SpringBootTest
@TestPropertySource(properties={
    "spring.datasource.url=${PARKING_TEST_DB_URL}",
    "spring.datasource.username=${PARKING_TEST_DB_USERNAME}",
    "spring.datasource.password=${PARKING_TEST_DB_PASSWORD}"
})
@Transactional
class ParkingIntegrationTests {
    @Autowired ParkingService parking;
    @Autowired JdbcTemplate db;

    private record Fixture(String username,long user,long home) {}
    private Fixture fixture() {
        String key=UUID.randomUUID().toString().substring(0,8);
        String username="park_"+key;
        String phone=String.format("%010d",Integer.toUnsignedLong(key.hashCode()));
        db.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,?,'ACTIVE',?)",
            username,"Parking test","unused",phone);
        long user=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,username);
        db.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES (?,?,6,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",key,key);
        long apartment=db.queryForObject("SELECT id FROM apartments WHERE code=?",Long.class,key);
        db.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES (?,?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",key,apartment);
        long home=db.queryForObject("SELECT id FROM households WHERE code=?",Long.class,key);
        db.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Parking test','1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",home);
        long resident=db.queryForObject("SELECT id FROM residents WHERE household_id=?",Long.class,home);
        db.update("UPDATE households SET status='ACTIVE',head_resident_id=?,started_on='2020-01-01' WHERE id=?",resident,home);
        db.update("INSERT INTO resident_account_households VALUES (?,?)",user,home);
        return new Fixture(username,user,home);
    }
    private LocalDate today() { return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")); }
    private void add(Fixture f,String plate,String type) {
        parking.register(f.username,new ParkingService.Registration(plate,type,java.time.YearMonth.now().plusMonths(1).toString()));
    }
    private void publish(LocalDate due) {
        var day=today();
        var req=new ParkingService.Request(day.toString().substring(0,7),day,due);
        parking.publish(new ParkingService.Publish(req,parking.preview(req)));
    }
    private BigDecimal amount(Fixture f) {
        return db.queryForObject("SELECT hf.amount FROM household_fees hf JOIN parking_batches b ON b.fee_id=hf.fee_id WHERE hf.household_id=? AND b.period_month=?",
            BigDecimal.class,f.home,today().withDayOfMonth(1));
    }
    private void equalMoney(String expected,BigDecimal actual) { assertEquals(0,new BigDecimal(expected).compareTo(actual)); }
    @Test void registrationUpdatesPaidInvoiceAndStopKeepsCurrentCharge() {
        var f=fixture();
        add(f,"29A112345","MOTORBIKE");
        publish(today().plusDays(5));
        long hf=db.queryForObject("SELECT id FROM household_fees WHERE household_id=?",Long.class,f.home);
        db.update("""
            INSERT INTO payments(household_fee_id,amount,original_amount,recorded_at,recorded_by,idempotency_key,request_hash)
            VALUES (?,70000,70000,UTC_TIMESTAMP(6),?,?,?)
            """,hf,f.user,UUID.randomUUID().toString(),"0".repeat(64));
        add(f,"29A112346","MOTORBIKE");
        equalMoney("140000",amount(f));
        equalMoney("70000",db.queryForObject("SELECT SUM(amount) FROM payments WHERE household_fee_id=?",BigDecimal.class,hf));
        long vehicle=db.queryForObject("SELECT id FROM parking_vehicles WHERE plate='29A112346'",Long.class);
        parking.stop(f.username,vehicle);
        equalMoney("140000",amount(f));
        assertEquals(1,parking.spaces(f.username).getFirst().householdCount());
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM parking_fee_adjustments WHERE household_fee_id=?",Integer.class,hf));
    }
    @Test void afterDueDateDefersAndLimitsAreEnforced() {
        var f=fixture();
        add(f,"29A122222","MOTORBIKE");
        db.update("UPDATE parking_vehicles SET starts_on=? WHERE household_id=?",today().minusDays(2),f.home);
        publish(today().minusDays(1));
        add(f,"29A133333","MOTORBIKE");
        equalMoney("70000",amount(f));
        add(f,"29A144444","MOTORBIKE");
        add(f,"29A155555","MOTORBIKE");
        assertThrows(ResponseStatusException.class,()->add(f,"29A166666","MOTORBIKE"));
        add(f,"30A111111","CAR"); add(f,"30A122222","CAR");
        assertThrows(ResponseStatusException.class,()->add(f,"30A133333","CAR"));
        assertThrows(ResponseStatusException.class,()->add(f,"29A122222","CAR"));
    }
    @Test void cannotStopAnotherHouseholdsVehicle() {
        var first=fixture(); var second=fixture();
        add(first,"29A177777","MOTORBIKE");
        long id=db.queryForObject("SELECT id FROM parking_vehicles WHERE plate='29A177777'",Long.class);
        assertThrows(ResponseStatusException.class,()->parking.stop(second.username,id));
    }
    @Test void fullGarageRejectsRegistration() {
        var f=fixture();
        var rows=new java.util.ArrayList<Object[]>();
        for (int i=0;i<1000;i++) {
            String plate=String.format("TEST%06d",i);
            rows.add(new Object[]{f.home,plate,"MOTORBIKE",today(),plate});
        }
        for (int i=0;i<50;i++) {
            String plate=String.format("CAR%06d",i);
            rows.add(new Object[]{f.home,plate,"CAR",today(),plate});
        }
        db.batchUpdate("INSERT INTO parking_vehicles(household_id,plate,vehicle_type,starts_on,active_plate) VALUES (?,?,?,?,?)",rows);
        var other=fixture();
        assertEquals(0,parking.spaces(other.username).getFirst().available());
        assertEquals(0,parking.spaces(other.username).getLast().available());
        assertThrows(ResponseStatusException.class,()->add(other,"NEW12345","MOTORBIKE"));
        assertThrows(ResponseStatusException.class,()->add(other,"NEW67890","CAR"));
    }
    @Test void futurePublishedPeriodIsAdjustedAfterDueDateAndStop() {
        var f=fixture();
        add(f,"29A188888","MOTORBIKE");
        db.update("UPDATE parking_vehicles SET starts_on=? WHERE household_id=?",today().minusDays(2),f.home);
        publish(today().minusDays(1));
        var next=today().plusMonths(1).withDayOfMonth(1);
        var req=new ParkingService.Request(next.toString().substring(0,7),next,next.plusDays(15));
        parking.publish(new ParkingService.Publish(req,parking.preview(req)));
        add(f,"29A199999","MOTORBIKE");
        equalMoney("70000",amount(f));
        long hf=db.queryForObject("""
            SELECT hf.id FROM household_fees hf JOIN parking_batches b ON b.fee_id=hf.fee_id
            WHERE hf.household_id=? AND b.period_month=?
            """,Long.class,f.home,next);
        equalMoney("140000",db.queryForObject("SELECT amount FROM household_fees WHERE id=?",BigDecimal.class,hf));
        long vehicle=db.queryForObject("SELECT id FROM parking_vehicles WHERE plate='29A199999'",Long.class);
        parking.stop(f.username,vehicle);
        equalMoney("70000",db.queryForObject("SELECT amount FROM household_fees WHERE id=?",BigDecimal.class,hf));
        equalMoney("70000",amount(f));
        assertEquals(2,db.queryForObject("SELECT COUNT(*) FROM parking_fee_adjustments WHERE household_fee_id=?",Integer.class,hf));
    }
}
