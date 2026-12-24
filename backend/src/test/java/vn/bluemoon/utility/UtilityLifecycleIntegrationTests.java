package vn.bluemoon.utility;

import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("apartments")
@TestPropertySource(properties={"spring.datasource.url=${APARTMENTS_TEST_DB_URL}","spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME}","spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD}"})
class UtilityLifecycleIntegrationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate db;
    final JsonMapper json=JsonMapper.builder().build();
    final HttpClient client=HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    static final AtomicInteger sequence=new AtomicInteger();
    long[] homes=new long[2];
    String period;
    long id(String sql,Object... args) { return db.queryForObject(sql,Long.class,args); }
    HttpResponse<String> send(String method,String path,Object body,String token) throws Exception {
        var builder=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).timeout(java.time.Duration.ofSeconds(20));
        if(!method.equals("GET")) {
            var csrf=json.readTree(send("GET","/api/auth/csrf",null,null).body());
            builder.header(csrf.get("headerName").asString(),csrf.get("token").asString()).header("Content-Type","application/json").header("Idempotency-Key",UUID.randomUUID().toString());
        }
        if(token!=null) builder.header("X-Utility-Preview",token);
        return client.send(builder.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofString());
    }
    JsonNode call(int expected,String method,String path,Object body) throws Exception { return call(expected,method,path,body,null); }
    JsonNode call(int expected,String method,String path,Object body,String token) throws Exception {
        var result=send(method,path,body,token); assertEquals(expected,result.statusCode(),result.body());
        return result.body().isBlank()?null:json.readTree(result.body());
    }
    Map<String,Object> draft(String type,String month) {
        return Map.of("type",type,"month",month,"reference","UTIL-"+UUID.randomUUID(),"issuedOn",month+"-01","dueOn",YearMonth.parse(month).atEndOfMonth().toString(),"note","Test utility");
    }
    long create(String type) throws Exception { return call(201,"POST","/api/utilities",draft(type,period)).get("id").asLong(); }
    List<Map<String,Object>> lines(String first,String second) { return List.of(Map.of("householdId",homes[0],"amount",first),Map.of("householdId",homes[1],"amount",second)); }
    String path(long invoice) { return "/api/utilities/"+invoice; }
    @BeforeEach void fixture() throws Exception {
        period=YearMonth.of(2045,1).plusMonths(sequence.getAndIncrement()).toString();
        String tag=UUID.randomUUID().toString().replace("-","").substring(0,12);
        String phone="09"+String.format("%08d",Integer.toUnsignedLong(tag.hashCode())%100000000);
        db.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,?,'ACTIVE',?)",tag,"Utility lifecycle",new BCryptPasswordEncoder().encode("test-password"),phone);
        db.update("INSERT INTO user_roles SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username=? AND r.name='MANAGER'",tag);
        for(int i=0;i<2;i++) {
            String code=tag+i;
            db.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES (?,?,6,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",code,code);
            db.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES (?,?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",code,id("SELECT id FROM apartments WHERE code=?",code));
            homes[i]=id("SELECT id FROM households WHERE code=?",code);
            db.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Utility resident','1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",homes[i]);
            db.update("UPDATE households SET status='ACTIVE',head_resident_id=?,started_on='2020-01-01' WHERE id=?",id("SELECT id FROM residents WHERE household_id=?",homes[i]),homes[i]);
        }
        call(200,"POST","/api/auth/login",Map.of("phoneNumber",phone,"password","test-password"));
    }
    @Test void draftsValidateDatesAndCanBeEditedDeletedAndRecreated() throws Exception {
        var input=new HashMap<>(draft("ELECTRICITY",period));
        input.put("issuedOn",YearMonth.parse(period).minusMonths(2).atDay(1).toString());
        input.put("dueOn",YearMonth.parse(period).minusMonths(1).atEndOfMonth().toString());
        call(400,"POST","/api/utilities",input);
        assertEquals(0,id("SELECT COUNT(*) FROM utility_invoices WHERE service_type='ELECTRICITY' AND period_month=?",period+"-01"));
        long invoice=create("ELECTRICITY");
        var detail=call(200,"GET",path(invoice),null);
        assertTrue(detail.get("fee_id").isNull()); assertEquals("0.00",detail.get("total_amount").asString());
        call(409,"POST","/api/utilities",draft("ELECTRICITY",period));
        call(204,"PUT",path(invoice)+"/allocations",lines("10.01","20.02"));
        assertEquals("30.03",call(200,"GET",path(invoice),null).get("total_amount").asString());
        var edit=new HashMap<>(draft("WATER",period)); edit.put("reference","Updated reference"); edit.put("note","Updated note");
        call(204,"PUT",path(invoice),edit);
        detail=call(200,"GET",path(invoice),null);
        assertEquals("WATER",detail.get("service_type").asString()); assertEquals("Updated note",detail.get("note").asString()); assertEquals(0,detail.get("lines").size());
        call(204,"PUT",path(invoice)+"/allocations",lines("10.01","20.02"));
        call(204,"DELETE",path(invoice),null);
        assertEquals(0,id("SELECT COUNT(*) FROM utility_lines WHERE invoice_id=?",invoice));
        long replacement=create("WATER"); assertNotEquals(invoice,replacement);
        call(204,"DELETE",path(replacement),null);
    }
    @Test void servicesPublishSeparateExactTotalsAndNeverUseAreaRates() throws Exception {
        for(String type:List.of("ELECTRICITY","WATER","INTERNET")) {
            long invoice=create(type);
            var allocations=lines("9007199254740993.01","0.02");
            call(204,"PUT",path(invoice)+"/allocations",allocations);
            var preview=call(200,"POST",path(invoice)+"/preview",allocations);
            assertEquals("9007199254740993.03",preview.get("allocated").asString());
            assertFalse(preview.has("difference"));
            assertEquals("9007199254740993.01",preview.get("lines").get(0).get("amount").asString());
            call(204,"POST",path(invoice)+"/publish",allocations,preview.get("token").asString());
            long fee=call(200,"GET",path(invoice),null).get("fee_id").asLong();
            assertTrue(db.queryForObject("SELECT name FROM fees WHERE id=?",String.class,fee).endsWith(period));
            assertEquals(type+"_V2",db.queryForObject("SELECT ft.code FROM fees f JOIN fee_types ft ON ft.id=f.fee_type_id WHERE f.id=?",String.class,fee));
            assertEquals(2,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=? AND area_snapshot=0 AND unit_price_snapshot=0",fee));
            assertEquals(0,new BigDecimal("9007199254740993.03").compareTo(db.queryForObject("SELECT SUM(amount) FROM household_fees WHERE fee_id=?",BigDecimal.class,fee)));
            call(409,"DELETE",path(invoice),null); call(409,"PUT",path(invoice),draft(type,period));
            call(409,"PUT",path(invoice)+"/allocations",allocations);
            call(409,"POST",path(invoice)+"/publish",allocations,preview.get("token").asString());
        }
    }
    @Test void invalidAllocationsRollbackAndStalePreviewCannotPublish() throws Exception {
        long invoice=create("WATER");
        var allocations=lines("100.01","20.02");
        call(204,"PUT",path(invoice)+"/allocations",allocations);
        call(400,"POST",path(invoice)+"/publish",allocations);
        call(400,"PUT",path(invoice)+"/allocations",lines("-1","20"));
        call(400,"PUT",path(invoice)+"/allocations",List.of(Map.of("householdId",homes[0],"amount","1"),Map.of("householdId",homes[0],"amount","2")));
        assertEquals("120.03",call(200,"GET",path(invoice),null).get("total_amount").asString());
        var preview=call(200,"POST",path(invoice)+"/preview",allocations);
        var edit=new HashMap<>(draft("WATER",period)); edit.put("reference","Changed after preview");
        call(204,"PUT",path(invoice),edit);
        call(409,"POST",path(invoice)+"/publish",allocations,preview.get("token").asString());
        assertTrue(call(200,"GET",path(invoice),null).get("fee_id").isNull());
        preview=call(200,"POST",path(invoice)+"/preview",allocations);
        call(204,"PUT",path(invoice)+"/allocations",lines("200","20"));
        call(409,"POST",path(invoice)+"/publish",allocations,preview.get("token").asString());
        call(204,"DELETE",path(invoice),null);
    }
    @Test void concurrentPublicationOnlyCreatesOneSetOfObligations() throws Exception {
        long invoice=create("INTERNET"); var allocations=lines("100","50");
        call(204,"PUT",path(invoice)+"/allocations",allocations);
        String token=call(200,"GET",path(invoice),null).get("draftVersion").asString();
        var gate=new CountDownLatch(1);
        try(var pool=Executors.newFixedThreadPool(2)) {
            var a=pool.submit(() -> { gate.await(); return send("POST",path(invoice)+"/issue",Map.of("draftVersion",token),null).statusCode(); });
            var b=pool.submit(() -> { gate.await(); return send("POST",path(invoice)+"/issue",Map.of("draftVersion",token),null).statusCode(); });
            gate.countDown(); assertEquals(Set.of(204,409),Set.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS)));
        }
        long fee=id("SELECT fee_id FROM utility_invoices WHERE id=?",invoice);
        assertEquals(2,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=?",fee));
        long source=id("SELECT id FROM household_fees WHERE fee_id=? AND household_id=?",fee,homes[0]);
        call(201,"POST","/api/payments",Map.of("householdFeeId",Long.toString(source),"amount","40"));
        call(409,"POST",path(invoice)+"/households/"+homes[0]+"/adjust",Map.of("amount","30","reason","Below paid"));
        call(204,"POST",path(invoice)+"/households/"+homes[0]+"/adjust",Map.of("amount","60","reason","Correction"));
        assertEquals("110.00",call(200,"GET",path(invoice),null).get("total_amount").asString());
    }
    @Test void duplicateDestinationRollsBackDraftAndMonthChangesClearAllocations() throws Exception {
        long a=create("ELECTRICITY"), b=create("WATER");
        var allocations=lines("10.01","20.02");
        call(204,"PUT",path(a)+"/allocations",allocations);
        call(409,"PUT",path(a),draft("WATER",period));
        var detail=call(200,"GET",path(a),null);
        assertEquals("ELECTRICITY",detail.get("service_type").asString());
        assertEquals(2,detail.get("lines").size()); assertEquals("30.03",detail.get("total_amount").asString());
        String next=YearMonth.parse(period).plusYears(10).toString();
        call(204,"PUT",path(a),draft("ELECTRICITY",next));
        detail=call(200,"GET",path(a),null);
        assertEquals(0,detail.get("lines").size()); assertEquals("0.00",detail.get("total_amount").asString());
        call(204,"DELETE",path(a),null); call(204,"DELETE",path(b),null);
    }
    @Test void amountsSaveWithDraftWithoutAReferenceAndFailuresRollbackEverything() throws Exception {
        var input=new HashMap<>(draft("ELECTRICITY",period));
        input.remove("reference"); input.put("lines",lines("-1","50"));
        call(400,"POST","/api/utilities",input);
        assertEquals(0,id("SELECT COUNT(*) FROM utility_invoices WHERE service_type='ELECTRICITY' AND period_month=?",period+"-01"));
        input.put("lines",lines("100000.01","50000.02"));
        long invoice=call(201,"POST","/api/utilities",input).get("id").asLong();
        var detail=call(200,"GET",path(invoice),null);
        assertEquals("150000.03",detail.get("total_amount").asString()); assertEquals(2,detail.get("lines").size());
        String generated=detail.get("reference_code").asString(); assertFalse(generated.isBlank());
        input.put("lines",lines("200000.01","10000.02")); input.put("note","Money updated");
        call(204,"PUT",path(invoice),input);
        detail=call(200,"GET",path(invoice),null);
        assertEquals("210000.03",detail.get("total_amount").asString()); assertEquals(generated,detail.get("reference_code").asString());
        input.put("note","Must roll back"); input.put("lines",lines("-1","5"));
        call(400,"PUT",path(invoice),input);
        detail=call(200,"GET",path(invoice),null);
        assertEquals("Money updated",detail.get("note").asString()); assertEquals("210000.03",detail.get("total_amount").asString());
        call(204,"DELETE",path(invoice),null);
    }
    @Test void electricityWithoutReferenceCanBeIssuedDirectlyFromSavedDraft() throws Exception {
        var input=new HashMap<>(draft("ELECTRICITY",period));
        input.remove("reference"); var amounts=lines("123456.00","50000.00"); input.put("lines",amounts);
        long invoice=call(201,"POST","/api/utilities",input).get("id").asLong();
        var saved=call(200,"GET",path(invoice),null);
        assertTrue(saved.get("fee_id").isNull()); assertEquals("173456.00",saved.get("total_amount").asString());
        call(204,"POST",path(invoice)+"/issue",Map.of("draftVersion",saved.get("draftVersion").asString()));
        long fee=call(200,"GET",path(invoice),null).get("fee_id").asLong();
        assertEquals(2,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=?",fee));
        long collection=id("SELECT collection_period_id FROM fees WHERE id=?",fee);
        var debt=call(200,"GET","/api/payments/receivables?feeCategory=UTILITY&scope=ALL&collectionPeriodId="+collection,null);
        assertEquals(2,debt.get("totalElements").asInt());
        assertEquals(2,debt.get("incompleteCount").asInt());
    }
    @Test void directIssueRejectsEmptyDraftAndChangedSavedData() throws Exception {
        long invoice=create("WATER");
        String version=call(200,"GET",path(invoice),null).get("draftVersion").asString();
        call(400,"POST",path(invoice)+"/issue",Map.of("draftVersion",version));
        call(204,"PUT",path(invoice)+"/allocations",lines("100","50"));
        version=call(200,"GET",path(invoice),null).get("draftVersion").asString();
        var edited=new HashMap<>(draft("WATER",period)); edited.put("note","Changed in another session");
        call(204,"PUT",path(invoice),edited);
        call(409,"POST",path(invoice)+"/issue",Map.of("draftVersion",version));
        assertTrue(call(200,"GET",path(invoice),null).get("fee_id").isNull());
        version=call(200,"GET",path(invoice),null).get("draftVersion").asString();
        call(204,"POST",path(invoice)+"/issue",Map.of("draftVersion",version));
        call(409,"POST",path(invoice)+"/issue",Map.of("draftVersion",version));
    }
}
