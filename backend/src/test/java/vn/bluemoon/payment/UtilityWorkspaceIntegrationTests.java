package vn.bluemoon.payment;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="UTILITY_TEST_DB_URL", matches=".+")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties={
    "spring.datasource.url=${UTILITY_TEST_DB_URL}",
    "spring.datasource.username=${UTILITY_TEST_DB_USERNAME}",
    "spring.datasource.password=${UTILITY_TEST_DB_PASSWORD}"
})
class UtilityWorkspaceIntegrationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    private final JsonMapper json=JsonMapper.builder().build();
    private final HttpClient client=HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    private long home;
    private LocalDate today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
    private long id(String sql,Object... args) { return db.queryForObject(sql,Long.class,args); }
    private JsonNode call(int expected,String method,String path,Object body) throws Exception {
        return call(expected,method,path,body,null);
    }
    private JsonNode call(int expected,String method,String path,Object body,String preview) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path));
        if (preview != null) builder.header("X-Utility-Preview",preview);
        if (!method.equals("GET")) {
            var csrf=call(200,"GET","/api/auth/csrf",null);
            builder.header(csrf.get("headerName").asString(),csrf.get("token").asString());
            builder.header("Content-Type","application/json");
            builder.header("Idempotency-Key",UUID.randomUUID().toString());
        }
        var response=client.send(builder.method(method,body==null ? HttpRequest.BodyPublishers.noBody()
            : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(expected,response.statusCode(),response.body());
        return response.body().isBlank() ? null : json.readTree(response.body());
    }
    private void fixture() throws Exception {
        String key=UUID.randomUUID().toString().substring(0,8);
        String phone="09"+String.format("%08d",Integer.toUnsignedLong(key.hashCode())%100000000);
        db.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,?,'ACTIVE',?)",
            key,"Utility test",new BCryptPasswordEncoder().encode("test-password"),phone);
        db.update("INSERT INTO user_roles SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username=? AND r.name='MANAGER'",key);
        db.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES (?,?,6,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",key,key);
        db.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES (?,?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",key,id("SELECT id FROM apartments WHERE code=?",key));
        home=id("SELECT id FROM households WHERE code=?",key);
        db.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Utility test','1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",home);
        db.update("UPDATE households SET status='ACTIVE',head_resident_id=?,started_on='2020-01-01' WHERE id=?",id("SELECT id FROM residents WHERE household_id=?",home),home);
        call(200,"POST","/api/auth/login",Map.of("phoneNumber",phone,"password","test-password"));
    }
    private long standard(String code,String amount) {
        db.update("INSERT INTO collection_periods(period_month) VALUES (?)",today.withDayOfMonth(1));
        long period=id("SELECT MAX(id) FROM collection_periods");
        db.update("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,published) VALUES (?,?,?,?,TRUE)",
            id("SELECT id FROM fee_types WHERE code=?",code),period,code,today.plusDays(10));
        long fee=id("SELECT MAX(id) FROM fees");
        db.update("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,?)",fee,home,amount);
        return id("SELECT id FROM household_fees WHERE fee_id=?",fee);
    }
    private long utility(String type,int monthsAgo,String amount,boolean overdue) throws Exception {
        var created=call(201,"POST","/api/utilities",Map.of("type",type,"month",YearMonth.from(today).minusMonths(monthsAgo).toString(),
            "reference",type+monthsAgo,"issuedOn",today.minusDays(30).toString(),
            "dueOn",(overdue?today.minusDays(1):today.plusDays(10)).toString(),"total",amount));
        long invoice=created.get("id").asLong();
        var lines=List.of(Map.of("householdId",home,"amount",amount));
        var preview=call(200,"POST","/api/utilities/"+invoice+"/preview",lines);
        call(204,"POST","/api/utilities/"+invoice+"/publish",lines,preview.get("token").asString());
        return id("SELECT hf.id FROM household_fees hf JOIN utility_invoices i ON i.fee_id=hf.fee_id WHERE i.id=? AND hf.household_id=?",invoice,home);
    }
    private JsonNode list(String query) throws Exception {
        return call(200,"GET","/api/payments/receivables?householdId="+home+"&"+query,null);
    }
    @Test void utilitiesHaveIndependentDebtCountsFiltersAndPaymentHistory() throws Exception {
        fixture();
        long service=standard("SERVICE","100000");
        standard("PARKING_V2","70000");
        long electricity=utility("ELECTRICITY",0,"300000",false);
        utility("INTERNET",0,"200000",false);
        utility("WATER",0,"50000",true);
        for(int i=1;i<=4;i++) utility("ELECTRICITY",i,"10000",false);

        assertEquals(1,list("feeCategory=STANDARD&scope=ALL").get("totalElements").asInt());
        assertEquals(1,list("feeCategory=PARKING&scope=ALL").get("totalElements").asInt());
        var active=list("feeCategory=UTILITY&scope=ACTIVE&size=5");
        assertEquals(6,active.get("totalElements").asInt());
        assertEquals(6,active.get("incompleteCount").asInt());
        assertEquals(5,active.get("items").size());
        assertEquals(1,list("feeCategory=UTILITY&scope=ACTIVE&size=5&page=1").get("items").size());
        assertEquals(1,list("feeCategory=UTILITY&scope=OVERDUE").get("totalElements").asInt());
        assertEquals(9,list("scope=ALL").get("totalElements").asInt());
        long type=id("SELECT id FROM fee_types WHERE code='SERVICE'");
        assertEquals(0,list("feeCategory=UTILITY&scope=ALL&feeTypeId="+type).get("totalElements").asInt());
        var utilityOptions=call(200,"GET","/api/payments/receivables/options?feeCategory=UTILITY",null);
        var standardOptions=call(200,"GET","/api/payments/receivables/options?feeCategory=STANDARD",null);
        assertEquals(3,utilityOptions.get("feeTypes").size());
        assertEquals(1,standardOptions.get("feeTypes").size());
        assertEquals(7,utilityOptions.get("collectionPeriods").size());
        assertEquals(1,standardOptions.get("collectionPeriods").size());

        call(201,"POST","/api/payments",Map.of("householdFeeId",Long.toString(service),"amount","100000"));
        var payment=call(201,"POST","/api/payments",Map.of("householdFeeId",Long.toString(electricity),"amount","100000"));
        assertEquals("200000.00",payment.get("remainingAmount").asString());
        assertEquals(1,list("feeCategory=UTILITY&scope=ALL&status=PARTIALLY_PAID").get("totalElements").asInt());
        for(String category:List.of("STANDARD","UTILITY")) {
            assertEquals(1,call(200,"GET","/api/payments/history?source=MANDATORY&feeCategory="+category,null).get("totalElements").asInt());
            assertEquals(1,call(200,"GET","/api/payments/history/options?source=MANDATORY&feeCategory="+category,null).get("fees").size());
        }
        long serviceFee=id("SELECT fee_id FROM household_fees WHERE id=?",service);
        assertEquals(0,call(200,"GET","/api/payments/history?source=MANDATORY&feeCategory=UTILITY&feeId="+serviceFee,null).get("totalElements").asInt());
        call(200,"POST","/api/payments/history/"+payment.get("id").asString()+"/cancel",Map.of("reason","Test cancellation"));
        assertEquals(6,list("feeCategory=UTILITY&scope=ACTIVE").get("incompleteCount").asInt());
        assertEquals("CANCELLED",call(200,"GET","/api/payments/history?source=MANDATORY&feeCategory=UTILITY",null).get("items").get(0).get("status").asString());
        assertEquals(1,list("feeCategory=STANDARD&scope=ACTIVE").get("incompleteCount").asInt());
        call(400,"GET","/api/payments/receivables?feeCategory=INVALID",null);
        call(400,"GET","/api/payments/history/options?feeCategory=INVALID",null);
    }
}
