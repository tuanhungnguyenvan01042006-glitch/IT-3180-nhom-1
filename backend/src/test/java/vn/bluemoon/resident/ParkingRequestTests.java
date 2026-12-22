package vn.bluemoon.resident;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.server.ResponseStatusException;
import vn.bluemoon.parking.ParkingService;
import static org.junit.jupiter.api.Assertions.*;

class ParkingRequestTests extends ResidentWorkflowTestSupport {
    @Autowired ParkingService parking;
    String user(String role) {
        String name="pr"+UUID.randomUUID().toString().replace("-", "");
        jdbc.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,'unused','ACTIVE',?)",name,name,String.format("%015d",Math.abs(new Random().nextLong()%1000000000000000L)));
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u,roles r WHERE u.username=? AND r.name=?",name,role);
        return name;
    }
    @Test void requestsRequireApprovalAndMonthAndCannotBeApprovedTwice() throws Exception {
        var h=activeHousehold(1); String resident=user("RESIDENT"),admin=user("ADMIN"),manager=user("MANAGER");
        jdbc.update("INSERT INTO resident_account_households(user_id,household_id) SELECT id,? FROM users WHERE username=?",h[0],resident);
        String month=YearMonth.now(ZoneId.of("Asia/Ho_Chi_Minh")).plusMonths(1).toString();
        assertThrows(ResponseStatusException.class,()->parking.register(resident,new ParkingService.Registration("29APR001","CAR",YearMonth.now().toString())));
        parking.register(resident,new ParkingService.Registration("29APR001","CAR",month));
        long id=jdbc.queryForObject("SELECT id FROM parking_registration_requests WHERE plate='29APR001'",Long.class);
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM parking_vehicles WHERE plate='29APR001'",Integer.class));
        assertThrows(ResponseStatusException.class,()->parking.decide(manager,id,new ParkingService.Decision(true,"")));
        parking.decide(admin,id,new ParkingService.Decision(true,""));
        assertEquals(LocalDate.parse(month+"-01"),jdbc.queryForObject("SELECT starts_on FROM parking_vehicles WHERE plate='29APR001'",LocalDate.class));
        assertEquals("APPROVED",jdbc.queryForObject("SELECT status FROM parking_registration_requests WHERE id=?",String.class,id));
        LocalDate start=LocalDate.parse(month+"-01");
        assertTrue(parking.preview(new ParkingService.Request(start.minusMonths(1).toString().substring(0,7),start.minusMonths(1),start.minusMonths(1).plusDays(5))).stream().noneMatch(line -> line.householdId().equals(h[0])));
        assertTrue(parking.preview(new ParkingService.Request(month,start,start.plusDays(5))).stream().anyMatch(line -> line.householdId().equals(h[0]) && line.cars()==1));
        assertThrows(ResponseStatusException.class,()->parking.decide(admin,id,new ParkingService.Decision(true,"")));
        parking.register(resident,new ParkingService.Registration("29APR002","MOTORBIKE",month));
        long rejected=jdbc.queryForObject("SELECT id FROM parking_registration_requests WHERE plate='29APR002'",Long.class);
        parking.decide(admin,rejected,new ParkingService.Decision(false,"Không hợp lệ"));
        assertEquals(0,jdbc.queryForObject("SELECT COUNT(*) FROM parking_vehicles WHERE plate='29APR002'",Integer.class));
    }
}
