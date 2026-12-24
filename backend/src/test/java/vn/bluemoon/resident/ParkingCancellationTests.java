package vn.bluemoon.resident;

import java.time.*;
import java.util.*;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;
import vn.bluemoon.parking.ParkingService;
import static org.junit.jupiter.api.Assertions.*;

class ParkingCancellationTests extends ResidentWorkflowTestSupport {
    @Autowired ParkingService parking;
    String user(String role) {
        String name="cancel"+UUID.randomUUID().toString().replace("-", "");
        jdbc.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,'unused','ACTIVE',?)",name,name,String.format("%015d",Integer.toUnsignedLong(name.hashCode())));
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u,roles r WHERE u.username=? AND r.name=?",name,role);
        return name;
    }
    LocalDate month() { return LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh")).withDayOfMonth(1); }
    long vehicle(String home,LocalDate start) {
        String plate="29A"+UUID.randomUUID().toString().replace("-", "").substring(0,12).toUpperCase();
        jdbc.update("INSERT INTO parking_vehicles(household_id,plate,vehicle_type,starts_on,active_plate) VALUES (?,?,'MOTORBIKE',?,?)",home,plate,start,plate);
        return jdbc.queryForObject("SELECT id FROM parking_vehicles WHERE plate=?",Long.class,plate);
    }
    void publish(LocalDate date) {
        var request=new ParkingService.Request(YearMonth.from(date).toString(),date.plusDays(10),date.plusDays(20));
        parking.publish(new ParkingService.Publish(request,parking.preview(request)));
    }
    long request(long vehicle) { return jdbc.queryForObject("SELECT id FROM parking_registration_requests WHERE vehicle_id=? AND request_kind='CANCEL' ORDER BY id DESC LIMIT 1",Long.class,vehicle); }
    @Test void approvedCancellationCorrectsFutureBillKeepsCurrentAndPreventsFutureBilling() throws Exception {
        var family=activeHousehold(1);
        var residentClient=ApartmentTestSupport.account(port,"ACTIVE","RESIDENT");
        String resident=json.readTree(ApartmentTestSupport.request(residentClient,port,"GET","/api/account/me",null,false).body()).get("username").asString();
        String admin=user("ADMIN"),manager=user("MANAGER");
        jdbc.update("INSERT INTO resident_account_households(user_id,household_id) SELECT id,? FROM users WHERE username=?",family[0],resident);
        long vehicle=vehicle(family[0],month());
        publish(month()); publish(month().plusMonths(1));
        parking.stop(resident,vehicle);
        assertNull(jdbc.queryForObject("SELECT ends_on FROM parking_vehicles WHERE id=?",LocalDate.class,vehicle));
        assertThrows(ResponseStatusException.class,()->parking.stop(resident,vehicle));
        long id=request(vehicle);
        assertThrows(ResponseStatusException.class,()->parking.decide(manager,id,new ParkingService.Decision(true,"")));
        parking.decide(admin,id,new ParkingService.Decision(true,"Đồng ý hủy"));
        assertEquals(month().plusMonths(1),jdbc.queryForObject("SELECT ends_on FROM parking_vehicles WHERE id=?",LocalDate.class,vehicle));
        assertEquals(0,new BigDecimal("70000").compareTo(jdbc.queryForObject("SELECT hf.amount FROM household_fees hf JOIN parking_batches b ON b.fee_id=hf.fee_id WHERE hf.household_id=? AND b.period_month=?",BigDecimal.class,family[0],month())));
        assertEquals(0,jdbc.queryForObject("SELECT hf.amount FROM household_fees hf JOIN parking_batches b ON b.fee_id=hf.fee_id WHERE hf.household_id=? AND b.period_month=?",BigDecimal.class,family[0],month().plusMonths(1)).signum());
        assertTrue(parking.preview(new ParkingService.Request(YearMonth.from(month().plusMonths(2)).toString(),month().plusMonths(2),month().plusMonths(2).plusDays(5))).stream().noneMatch(line->line.householdId().equals(family[0])));
        assertEquals(1,jdbc.queryForObject("SELECT COUNT(*) FROM parking_fee_adjustments WHERE vehicle_id=? AND action='STOP'",Integer.class,vehicle));
        assertThrows(ResponseStatusException.class,()->parking.decide(admin,id,new ParkingService.Decision(true,"")));
        var billing=ApartmentTestSupport.request(residentClient,port,"GET","/api/resident-portal/billing",null,false);
        assertEquals(200,billing.statusCode(),billing.body());
        assertEquals(1,json.readTree(billing.body()).get("invoices").size());
    }
    @Test void futureRegistrationCanBeCancelledAndPaidFutureInvoiceBlocksApproval() throws Exception {
        var family=activeHousehold(1); String resident=user("RESIDENT"),other=user("RESIDENT"),admin=user("ADMIN");
        jdbc.update("INSERT INTO resident_account_households(user_id,household_id) SELECT id,? FROM users WHERE username=?",family[0],resident);
        var otherHome=activeHousehold(1);
        jdbc.update("INSERT INTO resident_account_households(user_id,household_id) SELECT id,? FROM users WHERE username=?",otherHome[0],other);
        long vehicle=vehicle(family[0],month().plusMonths(2));
        assertThrows(ResponseStatusException.class,()->parking.stop(other,vehicle));
        publish(month().plusMonths(2));
        long hf=jdbc.queryForObject("SELECT hf.id FROM household_fees hf JOIN parking_batches b ON b.fee_id=hf.fee_id WHERE hf.household_id=? AND b.period_month=?",Long.class,family[0],month().plusMonths(2));
        long actor=jdbc.queryForObject("SELECT id FROM users WHERE username=?",Long.class,admin);
        jdbc.update("INSERT INTO payments(household_fee_id,amount,original_amount,recorded_at,recorded_by,idempotency_key,request_hash) VALUES (?,10000,10000,CURRENT_TIMESTAMP,?,?,?)",hf,actor,UUID.randomUUID().toString(),"a".repeat(64));
        parking.stop(resident,vehicle); long id=request(vehicle);
        assertThrows(ResponseStatusException.class,()->parking.decide(admin,id,new ParkingService.Decision(true,"")));
        assertNull(jdbc.queryForObject("SELECT ends_on FROM parking_vehicles WHERE id=?",LocalDate.class,vehicle));
        assertEquals("PENDING",jdbc.queryForObject("SELECT status FROM parking_registration_requests WHERE id=?",String.class,id));
        jdbc.update("UPDATE payments SET status='CANCELLED' WHERE household_fee_id=?",hf);
        jdbc.update("INSERT INTO payment_claims(household_fee_id,submitted_by,amount,image_type,image_data) VALUES (?,?,10000,'image/png',?)",hf,actor,new byte[]{1});
        assertThrows(ResponseStatusException.class,()->parking.decide(admin,id,new ParkingService.Decision(true,"")));
        jdbc.update("UPDATE payment_claims SET status='REJECTED' WHERE household_fee_id=?",hf);
        parking.decide(admin,id,new ParkingService.Decision(true,""));
        assertEquals(month().plusMonths(1),jdbc.queryForObject("SELECT ends_on FROM parking_vehicles WHERE id=?",LocalDate.class,vehicle));
    }
    @Test void concurrentRequestsAreDeduplicatedAndRejectedOrExpiredRequestsDoNotCancelVehicle() throws Exception {
        var family=activeHousehold(1); String resident=user("RESIDENT"),admin=user("ADMIN");
        jdbc.update("INSERT INTO resident_account_households(user_id,household_id) SELECT id,? FROM users WHERE username=?",family[0],resident);
        long vehicle=vehicle(family[0],month().plusMonths(1));
        java.util.function.Supplier<Integer> submit=()->{ try { parking.stop(resident,vehicle); return 204; } catch(ResponseStatusException e) { return e.getStatusCode().value(); } };
        var a=java.util.concurrent.CompletableFuture.supplyAsync(submit);
        var b=java.util.concurrent.CompletableFuture.supplyAsync(submit);
        assertEquals(613,a.get()+b.get());
        long id=request(vehicle);
        assertEquals("CANCEL",parking.registrationRequests(Long.parseLong(family[0])).getFirst().get("request_kind"));
        assertNotNull(parking.registrationRequests(Long.parseLong(family[0])).getFirst().get("created_at"));
        jdbc.update("UPDATE parking_registration_requests SET start_month=? WHERE id=?",month(),id);
        assertThrows(ResponseStatusException.class,()->parking.decide(admin,id,new ParkingService.Decision(true,"")));
        parking.decide(admin,id,new ParkingService.Decision(false,"Quá tháng hiệu lực"));
        assertNull(jdbc.queryForObject("SELECT ends_on FROM parking_vehicles WHERE id=?",LocalDate.class,vehicle));
        parking.stop(resident,vehicle);
        assertNotEquals(id,request(vehicle));
    }

}
