package vn.bluemoon.reporting;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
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

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("apartments")
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:reporting;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}"
})
class ReportingIntegrationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired FeeStatisticsService fees;
    @Autowired HouseholdStatisticsService households;
    @Autowired ResidentStatisticsService residents;
    @Autowired ExcelReportService exports;
    final JsonMapper json = JsonMapper.builder().build();
    String tag;
    long type, fee, period, actor;
    long[] household = new long[3], resident = new long[3], obligation = new long[3];
    HttpClient manager;

    long id(String sql, Object... args) { return jdbc.queryForObject(sql,Long.class,args); }
    void money(String expected, String actual) { assertEquals(0,new BigDecimal(expected).compareTo(new BigDecimal(actual))); }
    HttpClient client() { return HttpClient.newBuilder().cookieHandler(new CookieManager()).build(); }
    HttpResponse<byte[]> call(HttpClient c, String method, String path, Object body, String key, boolean csrf) throws Exception {
        var b = HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+path)).timeout(Duration.ofSeconds(20));
        if (csrf) {
            JsonNode token = json.readTree(call(c,"GET","/api/auth/csrf",null,null,false).body());
            b.header(token.get("headerName").asString(),token.get("token").asString());
        }
        if (key != null) b.header("Idempotency-Key",key);
        b.header("Content-Type","application/json");
        return c.send(b.method(method,body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(body))).build(),HttpResponse.BodyHandlers.ofByteArray());
    }
    JsonNode ok(int status, String method, String path, Object body, String key) throws Exception {
        var response=call(manager,method,path,body,key,!method.equals("GET"));
        assertEquals(status,response.statusCode(),new String(response.body(),java.nio.charset.StandardCharsets.UTF_8));
        return response.body().length == 0 ? null : json.readTree(response.body());
    }
    HttpClient account(String role) throws Exception {
        String user="rpt_"+UUID.randomUUID().toString().replace("-","");
        String phone="09"+String.format("%08d",Integer.toUnsignedLong(user.hashCode()) % 100000000);
        jdbc.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,?,'ACTIVE',?)",
                user,"Reporting test",new BCryptPasswordEncoder().encode("test-password"),phone);
        if (role != null) jdbc.update("INSERT INTO user_roles SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username=? AND r.name=?",user,role);
        var c=client();
        assertEquals(role == null ? 401 : 200,call(c,"POST","/api/auth/login",Map.of("phoneNumber",phone,"password","test-password"),null,true).statusCode());
        if ("MANAGER".equals(role)) actor=id("SELECT id FROM users WHERE username=?",user);
        return c;
    }
    @BeforeEach void fixture() throws Exception {
        tag=UUID.randomUUID().toString().replace("-","").substring(0,12);
        manager=account("MANAGER");
        jdbc.update("INSERT INTO fee_types(code,name,mandatory,calculation_method,unit_price) VALUES (?, ?,TRUE,'AREA',2500)",tag,"Phí "+tag);
        type=id("SELECT id FROM fee_types WHERE code=?",tag);
        jdbc.update("INSERT INTO collection_periods(period_month) VALUES ('2033-01-01')"); period=id("SELECT MAX(id) FROM collection_periods");
        jdbc.update("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,unit_price,published) VALUES (?, ?,?,'2033-01-31',2500,TRUE)",type,period,"Khoản "+tag);
        fee=id("SELECT MAX(id) FROM fees");
        for(int i=0;i<3;i++) {
            String code=tag+i;
            jdbc.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES (?,?,6,80,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",code,code);
            long apartment=id("SELECT id FROM apartments WHERE code=?",code);
            jdbc.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES (?,?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",code,apartment);
            household[i]=id("SELECT id FROM households WHERE code=?",code);
            jdbc.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,?,'1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",household[i],"Cư dân "+code);
            resident[i]=id("SELECT id FROM residents WHERE household_id=?",household[i]);
            jdbc.update("UPDATE households SET status='ACTIVE',head_resident_id=?,started_on='2026-01-01' WHERE id=?",resident[i],household[i]);
            jdbc.update("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,80,2500,100)",fee,household[i]);
            obligation[i]=id("SELECT id FROM household_fees WHERE fee_id=? AND household_id=?",fee,household[i]);
        }
        payment(obligation[0],"20","ACTIVE"); payment(obligation[0],"30","ADJUSTED");
        payment(obligation[1],"100","ACTIVE"); payment(obligation[2],"0","CANCELLED");
    }
    void payment(long source,String amount,String status) {
        jdbc.update("INSERT INTO payments(household_fee_id,amount,original_amount,recorded_at,recorded_by,idempotency_key,request_hash,status) VALUES (?,?,100,'2032-12-15 12:00:00',?,?,?,?)",
                source,new BigDecimal(amount),actor,UUID.randomUUID().toString(),"a".repeat(64),status);
    }
    long voluntary(boolean published) {
        String code="V"+tag;
        jdbc.update("INSERT INTO fee_types(code,name,mandatory,calculation_method) VALUES (?, ?,FALSE,'VOLUNTARY')",code,"Tự nguyện "+tag);
        long t=id("SELECT id FROM fee_types WHERE code=?",code);
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("INSERT INTO collection_periods(starts_on,ends_on) VALUES (?,?)",today.minusDays(1),today.plusDays(1));
        long p=id("SELECT MAX(id) FROM collection_periods");
        jdbc.update("INSERT INTO fees(fee_type_id,collection_period_id,name,published) VALUES (?,?,?,?)",t,p,"Đóng góp "+tag,published);
        return id("SELECT id FROM fees WHERE fee_type_id=?",t);
    }
    Map<String,Object> contribution(long f,String amount) { return Map.of("feeId",Long.toString(f),"householdId",Long.toString(household[0]),"amount",amount); }

    long campaign(String name, LocalDate start, LocalDate end, boolean publish) throws Exception {
        // Historic campaigns are legacy fixtures, not accepted by the new create contract.
        long typeId=id("SELECT id FROM fee_types WHERE code='SYSTEM_VOLUNTARY_8F1A3B2C'");
        jdbc.update("INSERT INTO collection_periods(starts_on,ends_on) VALUES (?,?)",start,end);
        long periodId=id("SELECT MAX(id) FROM collection_periods");
        jdbc.update("INSERT INTO fees(fee_type_id,collection_period_id,name,published) VALUES (?,?,?,?)",typeId,periodId,name+tag,publish);
        long result=id("SELECT id FROM fees WHERE collection_period_id=?",periodId);
        return result;
    }

    @Test void newContributionsArePublishedAtomicallyAndEndInTheFuture() throws Exception {
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        long periods=id("SELECT COUNT(*) FROM collection_periods");
        for(var input:List.of(Map.of("voluntary",true,"name","Thiếu hạn"),
                Map.of("voluntary",true,"name","Hôm nay","endsOn",today.toString()),
                Map.of("voluntary",true,"name","Quá khứ","endsOn",today.minusDays(1).toString()),
                Map.of("voluntary",true,"name","Tự chọn bắt đầu","startsOn",today.plusDays(1).toString(),"endsOn",today.plusDays(2).toString())))
            ok(400,"POST","/api/fees",input,null);
        assertEquals(periods,id("SELECT COUNT(*) FROM collection_periods"));
        var input=Map.of("voluntary",true,"name","Phát hành ngay "+tag,"endsOn",today.plusDays(1).toString());
        assertEquals(401,call(client(),"POST","/api/fees",input,null,true).statusCode());
        assertEquals(403,call(manager,"POST","/api/fees",input,null,false).statusCode());
        long v=ok(201,"POST","/api/fees",input,null).get("id").asLong();
        assertEquals(1,id("SELECT COUNT(*) FROM fees f JOIN collection_periods p ON p.id=f.collection_period_id WHERE f.id=? AND f.published=TRUE AND p.starts_on=? AND p.ends_on=?",v,today,today.plusDays(1)));
        assertEquals(0,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=?",v));
        assertTrue(ok(200,"GET","/api/payments/contributions/options",null,null).get("campaigns").valueStream().anyMatch(c->c.get("id").asLong()==v));
        ok(201,"POST","/api/payments/contributions",contribution(v,"12.34"),UUID.randomUUID().toString());
        ok(409,"POST","/api/fees/"+v+"/publish",List.of(),null);
        ok(409,"DELETE","/api/fees/"+v,null,null);
        var admin=account("ADMIN");
        assertEquals(201,call(admin,"POST","/api/fees",Map.of("voluntary",true,"name","Admin "+tag,"endsOn",today.plusDays(2).toString()),null,true).statusCode());
    }

    @Test void contributionWindowsHistoryTotalsAndReplayAreConsistent() throws Exception {
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        ok(400,"POST","/api/fees",Map.of("voluntary",true,"name","Thiếu ngày"),null);
        ok(400,"POST","/api/fees",Map.of("voluntary",true,"name","Ngày ngược","startsOn",today.toString(),"endsOn",today.minusDays(1).toString()),null);
        long current=campaign("Đang diễn ra",today,today,true);
        long empty=campaign("Chưa nhận tiền",today.minusDays(1),today.plusDays(1),true);
        long future=campaign("Sắp diễn ra",today.plusDays(1),today.plusDays(2),true);
        long expired=campaign("Đã kết thúc",today.minusDays(2),today.minusDays(1),true);
        long draft=campaign("Bản nháp",today,today,false);
        var options=ok(200,"GET","/api/payments/contributions/options",null,null);
        var visible=new HashSet<Long>();
        for(var c:options.get("campaigns")) { visible.add(c.get("id").asLong()); if(c.get("id").asLong()==current || c.get("id").asLong()==empty) money("0",c.get("amountCollected").asString()); }
        assertTrue(visible.containsAll(List.of(current,empty))); assertFalse(visible.contains(future)); assertFalse(visible.contains(expired)); assertFalse(visible.contains(draft));
        for(long f:List.of(future,expired,draft,fee)) ok(400,"POST","/api/payments/contributions",contribution(f,"1"),UUID.randomUUID().toString());
        String key=UUID.randomUUID().toString();
        var first=ok(201,"POST","/api/payments/contributions",contribution(current,"25.10"),key);
        ok(201,"POST","/api/payments/contributions",contribution(current,"24.90"),UUID.randomUUID().toString());
        var cancelled=ok(201,"POST","/api/payments/contributions",contribution(current,"9.99"),UUID.randomUUID().toString());
        ok(200,"POST","/api/payments/history/"+cancelled.get("id").asString()+"/cancel",Map.of("reason","Đối chiếu tổng"),null);
        for(var c:ok(200,"GET","/api/payments/contributions/options",null,null).get("campaigns")) if(c.get("id").asLong()==current) money("50",c.get("amountCollected").asString());
        String history="/api/payments/history?source=VOLUNTARY&feeId="+current;
        var page=ok(200,"GET",history+"&size=1&page=1",null,null);
        assertEquals(3,page.get("totalElements").asInt()); assertEquals(1,page.get("items").size());
        assertEquals(current,page.get("items").get(0).get("feeId").asLong());
        assertEquals(0,ok(200,"GET","/api/payments/history?source=MANDATORY&feeId="+current,null,null).get("totalElements").asInt());
        assertEquals(0,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=?",current));
        long cp=id("SELECT collection_period_id FROM fees WHERE id=?",current);
        jdbc.update("UPDATE collection_periods SET starts_on=?,ends_on=? WHERE id=?",today.minusDays(2),today.minusDays(1),cp);
        ok(400,"POST","/api/payments/contributions",contribution(current,"1"),UUID.randomUUID().toString());
        assertEquals(first.get("id").asString(),ok(201,"POST","/api/payments/contributions",contribution(current,"25.10"),key).get("id").asString());
        assertEquals(0,ok(200,"GET",history,null,null).get("totalElements").asInt());
        assertEquals(3,ok(200,"GET","/api/payments/history?feeId="+current,null,null).get("totalElements").asInt());
        assertEquals(401,call(client(),"GET","/api/payments/contributions/options",null,null,false).statusCode());
        assertEquals(403,call(manager,"POST","/api/payments/contributions",contribution(empty,"1"),UUID.randomUUID().toString(),false).statusCode());
        assertEquals(200,call(account("ADMIN"),"GET","/api/payments/contributions/options",null,null,false).statusCode());
        assertEquals(401,call(account(null),"GET",history,null,null,false).statusCode());
    }

    @Test void totalsMatchSourceWithoutRepeatingObligations() throws Exception {
        var report=fees.report(type,null,null); assertEquals(1,report.items().size());
        var totals=report.totals(); money("300",totals.amountDue()); money("150",totals.amountCollected()); money("150",totals.amountOutstanding());
        assertEquals(3,totals.householdObligations()); assertEquals(1,totals.householdsPaid());
        assertEquals(1,totals.householdsPartiallyPaid()); assertEquals(1,totals.householdsUnpaid());
        var h=households.report(household[0],fee); money("100",h.totals().amountDue()); money("50",h.totals().amountCollected());
        assertEquals(2,h.items().getFirst().payments().size()); assertTrue(fees.report(type,Long.MAX_VALUE,true).items().isEmpty());
        assertTrue(h.items().getFirst().payments().getFirst().recordedAt().endsWith("Z"));
        var dashboard=ok(200,"GET","/api/statistics/dashboard?from=2033-01-01&to=2033-01-31",null,null);
        money(fees.report(null,null,true).totals().amountCollected(),dashboard.get("financial").get("amountCollected").asString());
    }

    @Test void validationAndPermissionsAreEnforcedAtBackend() throws Exception {
        var anonymous=client(); var admin=account("ADMIN"); var noRole=account(null);
        for(String path:List.of("/api/statistics/fees","/api/statistics/households/options","/api/statistics/time?from=2033-01-01&to=2033-01-01",
                "/api/statistics/residents","/api/statistics/dashboard?from=2033-01-01&to=2033-01-01",
                "/api/statistics/reports/debts.xlsx","/api/statistics/reports/contributions.xlsx","/api/statistics/reports/residents.xlsx")) {
            assertEquals(401,call(anonymous,"GET",path,null,null,false).statusCode(),path);
            assertEquals(401,call(noRole,"GET",path,null,null,false).statusCode(),path);
            for (HttpClient authorized : List.of(admin, manager)) {
                var report = call(authorized, "GET", path, null, null, false);
                assertEquals(200, report.statusCode(), path);
                if (path.contains("/reports/")) {
                    assertEquals("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                            report.headers().firstValue("Content-Type").orElse(""), path);
                    assertArrayEquals(new byte[] {'P', 'K'},
                            java.util.Arrays.copyOf(report.body(), 2), path);
                }
            }
        }
        for(String path:List.of("/api/statistics/fees?feeTypeId=-1","/api/statistics/fees?mandatory=yes","/api/statistics/fees?mandatory=true&mandatory=false",
                "/api/statistics/time?from=2033-02-01&to=2033-01-01","/api/statistics/time?from=bad&to=2033-01-01",
                "/api/statistics/time?from=2033-01-01&to=2033-01-01&groupBy=BOGUS",
                "/api/statistics/residents?fromDate=2033-02-01&toDate=2033-01-01","/api/statistics/reports/residents.xlsx?status=bad"))
            assertEquals(400,call(manager,"GET",path,null,null,false).statusCode(),path);
        long v=voluntary(true);
        assertEquals(403,call(manager,"POST","/api/payments/contributions",contribution(v,"1"),UUID.randomUUID().toString(),false).statusCode());
        long paymentsBeforeBadCsrf = id("SELECT COUNT(*) FROM payments");
        var invalidCsrf = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/payments/contributions"))
                .header("Content-Type", "application/json")
                .header("X-CSRF-TOKEN", "forged-token")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(contribution(v, "1"))))
                .build();
        assertEquals(403, manager.send(invalidCsrf, HttpResponse.BodyHandlers.ofByteArray()).statusCode());
        assertEquals(paymentsBeforeBadCsrf, id("SELECT COUNT(*) FROM payments"));
        var adminProfile=json.readTree(call(admin,"GET","/api/account/me",null,null,false).body());
        jdbc.update("DELETE FROM user_roles WHERE user_id=?",adminProfile.get("id").asLong());
        assertEquals(401,call(admin,"GET","/api/statistics/fees",null,null,false).statusCode());
        assertEquals(403,call(manager,"GET","/api/admin/users",null,null,false).statusCode());
    }

    @Test void draftsRemainEditableDeletableAndReleaseTheirCollectionMonth() throws Exception {
        long before = id("SELECT COUNT(*) FROM collection_periods");
        Map<String,Object> input = new HashMap<>(Map.of("feeTypeId",type,"name","Draft "+tag,
                "month","2037-03","dueDate","2037-01-31","unitPrice","2500"));
        ok(400,"POST","/api/fees",input,null);
        assertEquals(before,id("SELECT COUNT(*) FROM collection_periods"));
        input.put("dueDate","2037-03-31");
        var created = ok(201,"POST","/api/fees",input,null);
        long draft = created.get("id").asLong();
        assertFalse(created.get("published").asBoolean());
        assertEquals(0,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=?",draft));
        var listed = ok(200,"GET","/api/fees",null,null);
        boolean found = false;
        for (var item : listed) if (item.get("id").asLong() == draft) found = true;
        assertTrue(found);
        ok(409,"POST","/api/fees",input,null);
        ok(400,"PUT","/api/fees/"+draft,Map.of("name","Updated","dueDate","2037-01-31"),null);
        ok(204,"PUT","/api/fees/"+draft,Map.of("name","Updated","dueDate","2037-04-10","unitPrice","2600"),null);
        assertEquals(LocalDate.of(2037,4,10),jdbc.queryForObject("SELECT due_date FROM fees WHERE id=?",LocalDate.class,draft));
        // A legacy draft with an invalid deadline must be repairable or removable.
        jdbc.update("UPDATE fees SET due_date='2037-01-31' WHERE id=?",draft);
        ok(400,"POST","/api/fees/"+draft+"/publish",List.of(),null);
        ok(204,"DELETE","/api/fees/"+draft,null,null);
        assertEquals(0,id("SELECT COUNT(*) FROM mandatory_fee_months WHERE fee_id=?",draft));
        assertEquals(before,id("SELECT COUNT(*) FROM collection_periods"));
        long replacement = ok(201,"POST","/api/fees",input,null).get("id").asLong();
        ok(204,"DELETE","/api/fees/"+replacement,null,null);
    }

    @Test void draftEditsMoveTypeAndMonthAtomicallyAndProtectPublishedFees() throws Exception {
        var target = ok(201,"POST","/api/fees/types",Map.of("name","New type "+tag,"unitPrice","5000"),null);
        long targetType = target.get("id").asLong();
        var original = Map.of("feeTypeId",type,"name","Original draft "+tag,"month","2037-03","dueDate","2037-03-31","unitPrice","2500");
        long draft = ok(201,"POST","/api/fees",original,null).get("id").asLong();
        long occupied = ok(201,"POST","/api/fees",Map.of("feeTypeId",targetType,"name","Occupied","month","2037-05","dueDate","2037-05-31","unitPrice","5000"),null).get("id").asLong();
        var edit = new HashMap<String,Object>(Map.of("feeTypeId",targetType,"name","Edited draft","month","2037-05","dueDate","2037-05-31","unitPrice","5200","description","Changed description"));
        ok(409,"PUT","/api/fees/"+draft,edit,null);
        assertEquals(type,id("SELECT fee_type_id FROM fees WHERE id=?",draft));
        assertEquals(LocalDate.of(2037,3,1),jdbc.queryForObject("SELECT p.period_month FROM fees f JOIN collection_periods p ON p.id=f.collection_period_id WHERE f.id=?",LocalDate.class,draft));
        assertEquals(type,id("SELECT fee_type_id FROM mandatory_fee_months WHERE fee_id=?",draft));
        edit.put("month","2037-04"); edit.put("dueDate","2037-03-31");
        ok(400,"PUT","/api/fees/"+draft,edit,null);
        assertEquals(type,id("SELECT fee_type_id FROM fees WHERE id=?",draft));
        edit.put("dueDate","2037-04-30");
        ok(204,"PUT","/api/fees/"+draft,edit,null);
        ok(204,"PUT","/api/fees/"+draft,edit,null);
        assertEquals(targetType,id("SELECT fee_type_id FROM fees WHERE id=?",draft));
        assertEquals(targetType,id("SELECT fee_type_id FROM mandatory_fee_months WHERE fee_id=?",draft));
        assertEquals(LocalDate.of(2037,4,1),jdbc.queryForObject("SELECT period_month FROM mandatory_fee_months WHERE fee_id=?",LocalDate.class,draft));
        assertEquals(LocalDate.of(2037,4,1),jdbc.queryForObject("SELECT p.period_month FROM fees f JOIN collection_periods p ON p.id=f.collection_period_id WHERE f.id=?",LocalDate.class,draft));
        assertEquals("Changed description",jdbc.queryForObject("SELECT description FROM fees WHERE id=?",String.class,draft));
        assertEquals("Edited draft",jdbc.queryForObject("SELECT name FROM fees WHERE id=?",String.class,draft));
        assertEquals(0,new BigDecimal("5200").compareTo(jdbc.queryForObject("SELECT unit_price FROM fees WHERE id=?",BigDecimal.class,draft)));
        // Moving a draft frees its original type/month and preserves the occupied destination.
        long recreated = ok(201,"POST","/api/fees",original,null).get("id").asLong();
        assertEquals(1,id("SELECT COUNT(*) FROM fees WHERE id=?",occupied));
        long serviceType = id("SELECT id FROM fee_types WHERE code='SERVICE'");
        edit.put("feeTypeId",serviceType); edit.put("unitPrice","1");
        ok(400,"PUT","/api/fees/"+draft,edit,null);
        assertEquals(targetType,id("SELECT fee_type_id FROM fees WHERE id=?",draft));
        ok(409,"DELETE","/api/fees/"+fee,null,null);
        ok(409,"PUT","/api/fees/"+fee,Map.of("name","Cannot edit","month","2038-01"),null);
        assertEquals(3,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=?",fee));
        for (long cleanup : List.of(draft,occupied,recreated)) ok(204,"DELETE","/api/fees/"+cleanup,null,null);
    }

    @Test void simultaneousDraftEditsCannotReserveTheSameTypeAndMonth() throws Exception {
        long first = ok(201,"POST","/api/fees",Map.of("feeTypeId",type,"name","First","month","2038-01","dueDate","2038-01-31","unitPrice","2500"),null).get("id").asLong();
        long second = ok(201,"POST","/api/fees",Map.of("feeTypeId",type,"name","Second","month","2038-02","dueDate","2038-02-28","unitPrice","2500"),null).get("id").asLong();
        var edit = Map.of("feeTypeId",type,"name","Concurrent edit","month","2038-03","dueDate","2038-03-31","unitPrice","2500");
        var gate = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var a = pool.submit(() -> { gate.await(); return call(manager,"PUT","/api/fees/"+first,edit,null,true).statusCode(); });
            var b = pool.submit(() -> { gate.await(); return call(manager,"PUT","/api/fees/"+second,edit,null,true).statusCode(); });
            gate.countDown();
            assertEquals(Set.of(204,409),Set.of(a.get(20,TimeUnit.SECONDS),b.get(20,TimeUnit.SECONDS)));
        }
        assertEquals(1,id("SELECT COUNT(*) FROM mandatory_fee_months WHERE fee_type_id=? AND period_month='2038-03-01'",type));
        assertEquals(2,id("SELECT COUNT(*) FROM mandatory_fee_months WHERE fee_id IN (?,?)",first,second));
        assertEquals(0,id("SELECT COUNT(*) FROM household_fees WHERE fee_id IN (?,?)",first,second));
        for (long cleanup : List.of(first,second)) ok(204,"DELETE","/api/fees/"+cleanup,null,null);
    }

    @Test void receivablesUseDeadlinesAndSortBeforePagination() throws Exception {
        var today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("UPDATE fees SET due_date=? WHERE id=?", today, fee);
        String query = "/api/payments/receivables?collectionPeriodId="+period;
        long feeType = id("SELECT fee_type_id FROM fees WHERE id=?",fee);
        assertEquals(3,ok(200,"GET",query+"&feeTypeId="+feeType,null,null).get("totalElements").asInt());
        assertEquals(0,ok(200,"GET",query+"&feeTypeId=999999999",null,null).get("totalElements").asInt());
        ok(400,"GET",query+"&feeTypeId=-1",null,null);
        var active = ok(200,"GET",query,null,null);
        assertEquals(3,active.get("totalElements").asInt());
        assertEquals(2,active.get("incompleteCount").asInt());
        assertEquals("UNPAID",active.get("items").get(0).get("status").asString());
        assertEquals("PARTIALLY_PAID",active.get("items").get(1).get("status").asString());
        assertEquals("PAID",active.get("items").get(2).get("status").asString());
        var second = ok(200,"GET",query+"&size=1&page=1",null,null);
        assertEquals(3,second.get("totalElements").asInt());
        assertEquals(2,second.get("incompleteCount").asInt());
        var paidPage=ok(200,"GET",query+"&size=1&page=2",null,null);
        assertEquals("PAID",paidPage.get("items").get(0).get("status").asString());
        assertEquals(2,paidPage.get("incompleteCount").asInt());
        assertEquals(0,ok(200,"GET",query+"&status=PAID",null,null).get("incompleteCount").asInt());
        assertEquals(1,ok(200,"GET",query+"&status=UNPAID",null,null).get("incompleteCount").asInt());
        assertEquals(1,ok(200,"GET",query+"&status=PARTIALLY_PAID",null,null).get("incompleteCount").asInt());
        var outstanding = ok(200,"GET",query+"&status=OUTSTANDING&size=1",null,null);
        assertEquals(2,outstanding.get("totalElements").asInt());
        assertEquals(2,outstanding.get("incompleteCount").asInt());
        var filterOptions = ok(200,"GET","/api/payments/receivables/options",null,null);
        boolean foundPeriod = false;
        for (var option : filterOptions.get("collectionPeriods")) if (option.get("id").asLong() == period) {
            foundPeriod = true;
            assertEquals("Khoản "+tag, option.get("feeName").asString());
            assertEquals("Phí "+tag, option.get("feeTypeName").asString());
        }
        assertTrue(foundPeriod);
        var noResults=ok(200,"GET",query+"&search=NO_MATCH_FOR_RECEIVABLES",null,null);
        assertEquals(0,noResults.get("totalElements").asInt());
        assertEquals(0,noResults.get("incompleteCount").asInt());
        assertEquals("PARTIALLY_PAID",second.get("items").get(0).get("status").asString());
        assertEquals(0,ok(200,"GET",query+"&scope=OVERDUE",null,null).get("totalElements").asInt());
        // The collection month does not determine whether payment is overdue.
        jdbc.update("UPDATE collection_periods SET period_month='2020-01-01' WHERE id=?",period);
        assertEquals(3,ok(200,"GET",query,null,null).get("totalElements").asInt());
        jdbc.update("UPDATE fees SET due_date=? WHERE id=?",today.minusDays(1),fee);
        assertEquals(0,ok(200,"GET",query,null,null).get("totalElements").asInt());
        assertEquals(2,ok(200,"GET",query+"&scope=OVERDUE",null,null).get("totalElements").asInt());
        assertEquals(2,ok(200,"GET",query+"&scope=OVERDUE&status=OUTSTANDING",null,null).get("incompleteCount").asInt());
        assertEquals(3,ok(200,"GET",query+"&scope=ALL",null,null).get("totalElements").asInt());
        jdbc.update("UPDATE fees SET due_date=? WHERE id=?",today.plusDays(1),fee);
        assertEquals(3,ok(200,"GET",query,null,null).get("totalElements").asInt());
        var listed=ok(200,"GET","/api/fees",null,null);
        for (var f:listed) if (f.get("id").asLong()==fee) assertEquals(today.plusDays(1).toString(),f.get("due_date").asString());
        var unpaid=active.get("items").get(0);
        var paid=ok(201,"POST","/api/payments",Map.of("householdFeeId",unpaid.get("householdFeeId").asString(),"amount",unpaid.get("remainingAmount").asString()),UUID.randomUUID().toString());
        assertEquals(1,ok(200,"GET",query,null,null).get("incompleteCount").asInt());
        ok(200,"POST","/api/payments/history/"+paid.get("id").asString()+"/cancel",Map.of("reason","Kiểm tra số khoản chưa hoàn thành"),null);
        assertEquals(2,ok(200,"GET",query,null,null).get("incompleteCount").asInt());
        long v=voluntary(true);
        ok(201,"POST","/api/payments/contributions",contribution(v,"5"),UUID.randomUUID().toString());
        var history=ok(200,"GET","/api/payments/history?source=MANDATORY&householdId="+household[0],null,null);
        for (var payment:history.get("items")) assertFalse(payment.get("householdFeeId").isNull());
        var options=ok(200,"GET","/api/payments/history/options?source=MANDATORY",null,null);
        for (var f:options.get("fees")) assertNotEquals(v,f.get("id").asLong());
        ok(400,"GET",query+"&scope=BAD",null,null);
        ok(400,"GET",query+"&scope=ACTIVE&scope=OVERDUE",null,null);
        ok(400,"GET","/api/payments/history?source=BAD",null,null);
        assertEquals(401,call(client(),"GET",query,null,null,false).statusCode());
    }

    @Test void mandatoryPaymentsAndAdjustmentsStillRespectOutstandingDebt() throws Exception {
        long paymentsBeforeUnknownObligation = id("SELECT COUNT(*) FROM payments");
        long adjustmentsBeforeUnknownObligation = id("SELECT COUNT(*) FROM payment_adjustments");
        var unknownObligation = call(manager, "POST", "/api/payments",
                Map.of("householdFeeId", Long.toString(Long.MAX_VALUE), "amount", "25"),
                UUID.randomUUID().toString(), true);
        assertEquals(404, unknownObligation.statusCode());
        assertEquals(paymentsBeforeUnknownObligation, id("SELECT COUNT(*) FROM payments"));
        assertEquals(adjustmentsBeforeUnknownObligation, id("SELECT COUNT(*) FROM payment_adjustments"));

        String key=UUID.randomUUID().toString();
        var body=Map.of("householdFeeId",Long.toString(obligation[0]),"amount","25");
        var payment=ok(201,"POST","/api/payments",body,key);
        assertEquals(payment.get("id").asString(),ok(201,"POST","/api/payments",body,key).get("id").asString());
        ok(200,"PATCH","/api/payments/history/"+payment.get("id").asString(),Map.of("amount","35","reason","Đối chiếu"),null);
        money("85",households.report(household[0],fee).totals().amountCollected());
        ok(409,"PATCH","/api/payments/history/"+payment.get("id").asString(),Map.of("amount","51","reason","Vượt mức"),null);
        ok(200,"POST","/api/payments/history/"+payment.get("id").asString()+"/cancel",Map.of("reason","Hủy đối chiếu"),null);
        money("50",households.report(household[0],fee).totals().amountCollected());
        assertEquals(2,id("SELECT COUNT(*) FROM payment_adjustments WHERE payment_id=?",payment.get("id").asLong()));
    }

    @Test void concurrentMandatoryPaymentsCannotExceedRemainingDebt() throws Exception {
        var token = json.readTree(call(manager, "GET", "/api/auth/csrf", null, null, false).body());
        var body = json.writeValueAsString(Map.of("householdFeeId", Long.toString(obligation[0]), "amount", "40.00"));
        var endpoint = URI.create("http://127.0.0.1:" + port + "/api/payments");
        var requests = new ArrayList<java.util.concurrent.CompletableFuture<HttpResponse<String>>>();
        for (int i = 0; i < 2; i++) {
            var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(20))
                    .header(token.get("headerName").asString(), token.get("token").asString())
                    .header("Idempotency-Key", UUID.randomUUID().toString())
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body)).build();
            requests.add(manager.sendAsync(request, HttpResponse.BodyHandlers.ofString()));
        }
        var first = requests.get(0).get(30, TimeUnit.SECONDS);
        var second = requests.get(1).get(30, TimeUnit.SECONDS);
        assertEquals(List.of(201, 409), java.util.stream.Stream.of(first, second)
                .map(HttpResponse::statusCode).sorted().toList(), () -> first.body() + "\n" + second.body());
        assertEquals(1, id("SELECT COUNT(*) FROM payments WHERE household_fee_id=? AND amount=40.00", obligation[0]));
        var totals = households.report(household[0], fee).totals();
        money("90.00", totals.amountCollected());
        money("10.00", totals.amountOutstanding());
    }

    @Test void voluntaryReceiptsHaveNoDebtAndPreserveAdjustmentHistory() throws Exception {
        var today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        long v=ok(201,"POST","/api/fees",Map.of("voluntary",true,"name","Đóng góp tích hợp","endsOn",today.plusDays(1).toString()),null).get("id").asLong();

        ok(409,"POST","/api/fees/"+v+"/publish",List.of(),null);
        String key=UUID.randomUUID().toString();
        var first=ok(201,"POST","/api/payments/contributions",contribution(v,"25.10"),key);
        assertEquals(first.get("id").asString(),ok(201,"POST","/api/payments/contributions",contribution(v,"25.10"),key).get("id").asString());
        ok(409,"POST","/api/payments/contributions",contribution(v,"26"),key);
        for(String bad:List.of("0","-1","0.001","100000000000000000")) ok(400,"POST","/api/payments/contributions",contribution(v,bad),UUID.randomUUID().toString());
        ok(400,"POST","/api/payments/contributions",contribution(fee,"1"),UUID.randomUUID().toString());
        var second=ok(201,"POST","/api/payments/contributions",contribution(v,"24.90"),UUID.randomUUID().toString());
        long vt=id("SELECT fee_type_id FROM fees WHERE id=?",v);
        var report=fees.report(vt,null,false); money("50",report.totals().amountCollected()); money("0",report.totals().amountOutstanding());
        assertEquals(1,report.items().getFirst().householdsPaid()); assertEquals(0,id("SELECT COUNT(*) FROM household_fees WHERE fee_id=?",v));
        money("50",households.report(household[0],v).contributionTotal());
        ok(200,"PATCH","/api/payments/history/"+first.get("id").asString(),Map.of("amount","30","reason","Sửa số tiền"),null);
        ok(200,"POST","/api/payments/history/"+second.get("id").asString()+"/cancel",Map.of("reason","Ghi nhầm"),null);
        ok(409,"POST","/api/payments/history/"+second.get("id").asString()+"/cancel",Map.of("reason","Lặp"),null);
        money("30",fees.report(vt,null,false).totals().amountCollected()); assertEquals(2,households.report(household[0],v).contributions().size());
        assertTrue(ok(200,"GET","/api/payments/history/"+first.get("id").asString(),null,null).get("householdFeeId").isNull());
        assertEquals(2,id("SELECT COUNT(*) FROM payment_adjustments WHERE payment_id IN (?,?)",first.get("id").asLong(),second.get("id").asLong()));
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(exports.contributionReport(vt,null,false)))) {
            assertEquals(2,book.getSheetAt(0).getLastRowNum()); money("30",book.getSheetAt(0).getRow(2).getCell(4).getStringCellValue());
        }
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(exports.contributionReport(vt,Long.MAX_VALUE,false)))) { assertEquals(1,book.getSheetAt(0).getLastRowNum()); }
        ok(201,"POST","/api/payments/contributions",Map.of("feeId",Long.toString(v),"householdId",Long.toString(household[1]),"amount","11.99"),UUID.randomUUID().toString());
        long campaignPeriod=id("SELECT collection_period_id FROM fees WHERE id=?",v);
        String exportPath="/api/statistics/reports/contributions.xlsx?mandatory=false&collectionPeriodId="+campaignPeriod+"&householdId=";
        var download=call(manager,"GET",exportPath+household[0],null,null,false);
        assertEquals(200,download.statusCode());
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(download.body()))) {
            var sheet=book.getSheetAt(0);
            assertEquals(2,sheet.getLastRowNum());
            assertEquals(tag+"0",sheet.getRow(2).getCell(0).getStringCellValue());
            money("30",sheet.getRow(2).getCell(4).getStringCellValue());
        }
        ok(400,"GET",exportPath+"0",null,null);
    }

    @Test void concurrentDuplicateContributionRecordsOnePayment() throws Exception {
        long v=voluntary(true); String key=UUID.randomUUID().toString();
        var token=json.readTree(call(manager,"GET","/api/auth/csrf",null,null,false).body());
        var request=HttpRequest.newBuilder(URI.create("http://127.0.0.1:"+port+"/api/payments/contributions"))
                .header(token.get("headerName").asString(),token.get("token").asString()).header("Idempotency-Key",key)
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(contribution(v,"12.34")))).build();
        var a=manager.sendAsync(request,HttpResponse.BodyHandlers.ofString()); var b=manager.sendAsync(request,HttpResponse.BodyHandlers.ofString());
        assertEquals(201,a.get(30,TimeUnit.SECONDS).statusCode()); assertEquals(201,b.get(30,TimeUnit.SECONDS).statusCode());
        assertEquals(1,id("SELECT COUNT(*) FROM payments WHERE recorded_by=? AND idempotency_key=?",actor,key));
    }

    @Test void timeBucketsUseVietnamCalendarAndExcludeCancelledPayments() throws Exception {
        // Isolate the future day from fixtures created by other methods.
        jdbc.update("UPDATE payments SET recorded_at='2093-01-01 17:00:00' WHERE household_fee_id=? AND amount=20",obligation[0]);
        jdbc.update("UPDATE payments SET recorded_at='2093-01-01 16:59:59' WHERE household_fee_id=? AND amount=30",obligation[0]);
        var day=ok(200,"GET","/api/statistics/time?from=2093-01-02&to=2093-01-02&groupBy=DAY",null,null);
        money("20",day.get("totals").get("amountCollected").asString()); assertEquals("2093-01-02",day.get("points").get(0).get("bucket").asString());
        String timed="/api/statistics/time?from=2093-01-02&to=2093-01-02&groupBy=DAY";
        money("20",ok(200,"GET",timed+"&mandatory=true&feeTypeId="+type+"&collectionPeriodId="+period+"&householdId="+household[0],null,null).get("totals").get("amountCollected").asString());
        money("0",ok(200,"GET",timed+"&mandatory=true&householdId="+household[1],null,null).get("totals").get("amountCollected").asString());
        long voluntaryFee=voluntary(true);
        var donation=ok(201,"POST","/api/payments/contributions",contribution(voluntaryFee,"17.50"),UUID.randomUUID().toString());
        jdbc.update("UPDATE payments SET recorded_at='2093-01-01 17:00:00' WHERE id=?",donation.get("id").asLong());
        long voluntaryPeriod=id("SELECT collection_period_id FROM fees WHERE id=?",voluntaryFee);
        money("17.50",ok(200,"GET",timed+"&mandatory=false&collectionPeriodId="+voluntaryPeriod+"&householdId="+household[0],null,null).get("totals").get("amountCollected").asString());
        money("0",ok(200,"GET",timed+"&mandatory=false&householdId="+household[1],null,null).get("totals").get("amountCollected").asString());
        ok(400,"GET",timed+"&mandatory=invalid",null,null);
        var history=ok(200,"GET","/api/payments/history?source=MANDATORY&householdId="+household[0]+"&fromDate=2093-01-02&toDate=2093-01-02",null,null);
        assertEquals(1,history.get("items").size()); money("20",history.get("items").get(0).get("amount").asString());
        var empty=ok(200,"GET","/api/statistics/time?from=2199-01-01&to=2199-01-31",null,null);
        money("0",empty.get("totals").get("amountCollected").asString()); assertEquals(0,empty.get("points").size());
    }

    @Test void excelPreservesPrecisionFiltersAndSafeUnicodeText() throws Exception {
        jdbc.update("UPDATE residents SET full_name='=SUM(1,2)%_needle' WHERE id=?",resident[0]);
        jdbc.update("UPDATE household_fees SET amount=9007199254740993.01 WHERE id=?",obligation[0]);
        var response=call(manager,"GET","/api/statistics/reports/debts.xlsx?householdId="+household[0]+"&feeId="+fee,null,null,false);
        assertEquals(200,response.statusCode()); assertTrue(response.headers().firstValue("Content-Disposition").orElse("").contains("attachment"));
        assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(response.body()))) {
            var sheet=book.getSheetAt(0); assertEquals(2,sheet.getLastRowNum());
            assertEquals("9007199254740993.01",sheet.getRow(2).getCell(7).getStringCellValue());
            assertEquals("'=SUM(1,2)%_needle",sheet.getRow(2).getCell(1).getStringCellValue()); assertTrue(book.getNumCellStyles()<20);
        }
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(exports.debtReport("%_needle",household[0],fee,null,null,null,null)))) { assertEquals(2,book.getSheetAt(0).getLastRowNum()); }
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(exports.debtReport(null,null,null,type,null,"UNPAID",null)))) { assertEquals(2,book.getSheetAt(0).getLastRowNum()); }
    }

    @Test void searchAndExportFiltersTreatSqlPayloadAsLiteral() throws Exception {
        long obligationsBefore = id("SELECT COUNT(*) FROM household_fees");
        long paymentsBefore = id("SELECT COUNT(*) FROM payments");
        for (String payload : List.of("' OR 1=1 --", "%' OR 1=1 --")) {
            String search = URLEncoder.encode(payload, StandardCharsets.UTF_8);
            var debts = call(manager, "GET", "/api/statistics/reports/debts.xlsx?search=" + search,
                    null, null, false);
            assertEquals(200, debts.statusCode());
            try (var book = new XSSFWorkbook(new ByteArrayInputStream(debts.body()))) {
                assertEquals(1, book.getSheetAt(0).getLastRowNum(), "Search must remain a literal filter");
            }

            var residentsReport = call(manager, "GET", "/api/statistics/reports/residents.xlsx?search=" + search,
                    null, null, false);
            assertEquals(200, residentsReport.statusCode());
            try (var book = new XSSFWorkbook(new ByteArrayInputStream(residentsReport.body()))) {
                for (var sheet : book) assertEquals(1, sheet.getLastRowNum(), "Search must remain a literal filter");
            }

            var receivables = ok(200, "GET", "/api/payments/receivables?collectionPeriodId=" + period
                    + "&search=" + search, null, null);
            assertEquals(0, receivables.get("totalElements").asInt());
        }
        assertEquals(400, call(manager, "GET", "/api/statistics/reports/debts.xlsx?feeId=1%20OR%201%3D1",
                null, null, false).statusCode());
        assertEquals(400, call(manager, "GET", "/api/statistics/reports/residents.xlsx?householdId=1%20OR%201%3D1",
                null, null, false).statusCode());
        assertEquals(obligationsBefore, id("SELECT COUNT(*) FROM household_fees"));
        assertEquals(paymentsBefore, id("SELECT COUNT(*) FROM payments"));
    }

    @Test void excelFormulaInjectionIsNeutralizedAcrossAllExports() throws Exception {
        long campaign = voluntary(true);
        ok(201, "POST", "/api/payments/contributions", contribution(campaign, "1"),
                UUID.randomUUID().toString());
        long campaignPeriod = id("SELECT collection_period_id FROM fees WHERE id=?", campaign);
        var formulaInputs = List.of(
                Map.entry("=1+1", "'=1+1"),
                Map.entry("+1+1", "'+1+1"),
                Map.entry("-1+1", "'-1+1"),
                Map.entry("@SUM(A1:A2)", "'@SUM(A1:A2)"),
                Map.entry("\t=2+2", "'=2+2"),
                Map.entry("=3\r\n+3", "'=3  +3"));
        for (var input : formulaInputs) {
            jdbc.update("UPDATE residents SET full_name=? WHERE id=?", input.getKey(), resident[0]);
            String suffix = "householdId=" + household[0];
            var debt = call(manager, "GET", "/api/statistics/reports/debts.xlsx?" + suffix + "&feeId=" + fee,
                    null, null, false);
            var contributionReport = call(manager, "GET", "/api/statistics/reports/contributions.xlsx?mandatory=false"
                    + "&collectionPeriodId=" + campaignPeriod + "&householdId=" + household[0], null, null, false);
            var residentReport = call(manager, "GET", "/api/statistics/reports/residents.xlsx?" + suffix,
                    null, null, false);
            for (var response : List.of(debt, contributionReport, residentReport)) assertEquals(200, response.statusCode());

            try (var book = new XSSFWorkbook(new ByteArrayInputStream(debt.body()))) {
                var cell = book.getSheetAt(0).getRow(2).getCell(1);
                assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, cell.getCellType());
                assertEquals(input.getValue(), cell.getStringCellValue());
            }
            try (var book = new XSSFWorkbook(new ByteArrayInputStream(contributionReport.body()))) {
                var cell = book.getSheetAt(0).getRow(2).getCell(2);
                assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, cell.getCellType());
                assertEquals(input.getValue(), cell.getStringCellValue());
            }
            try (var book = new XSSFWorkbook(new ByteArrayInputStream(residentReport.body()))) {
                var cell = book.getSheetAt(0).getRow(2).getCell(2);
                assertEquals(org.apache.poi.ss.usermodel.CellType.STRING, cell.getCellType());
                assertEquals(input.getValue(), cell.getStringCellValue());
            }
        }
    }

    @Test void residentExportUsesOneCurrentRecordAndOmitsIdentityNumbers() throws Exception {
        LocalDate today=LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("UPDATE residents SET identity_number='123456789012' WHERE id=?",resident[0]);
        for(LocalDate start:List.of(today.minusYears(2),today.minusDays(1),today.plusDays(10)))
            jdbc.update("INSERT INTO residence_records(resident_id,household_id,type,start_date,end_date,created_at,updated_at) VALUES (?,?,'TEMPORARY_STAY',?,?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",
                    resident[0],household[0],start,start.equals(today.minusDays(1))?today.plusDays(1):start.plusDays(1));
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(exports.residentReport(household[0],"ACTIVE",null,today,today)))) {
            assertEquals(2,book.getSheetAt(0).getLastRowNum()); assertEquals("Tạm trú",book.getSheetAt(0).getRow(2).getCell(7).getStringCellValue());
            for(var sheet:book) for(var row:sheet) for(var cell:row) assertFalse(cell.toString().contains("123456789012"));
        }
        var report=residents.report(today,today);
        assertEquals(id("SELECT COUNT(*) FROM residents r JOIN households h ON h.id=r.household_id WHERE r.status='ACTIVE' AND h.status='ACTIVE'"),report.totals().residents());
        assertEquals(report.totals().residents(),report.ageDistribution().stream().mapToLong(ResidentStatisticsReport.Distribution::count).sum());
        assertEquals(report.totals().residents(),report.genderDistribution().stream().mapToLong(ResidentStatisticsReport.Distribution::count).sum());
    }

    @Test
    @org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable(named="APARTMENTS_UI_DIST",matches=".+")
    void browserStatisticsAndContributionWorkflow() throws Exception {
        // Other reporting tests leave published fees in January 2033 in the shared test schema.
        String mandatoryMonth = "2097-07";
        jdbc.update("UPDATE collection_periods SET period_month=? WHERE id=?", mandatoryMonth + "-01", period);
        jdbc.update("UPDATE fees SET due_date=? WHERE id=?", mandatoryMonth + "-31", fee);
        long v=voluntary(true);
        long voluntaryPeriod=id("SELECT collection_period_id FROM fees WHERE id=?",v);
        var contribution = ok(201,"POST","/api/payments/contributions",contribution(v,"123.45"),UUID.randomUUID().toString());
        String cashFlowDay = "2033-01-15";
        assertEquals(1, jdbc.update("UPDATE payments SET recorded_at=? WHERE id=?",
                cashFlowDay + " 05:00:00", contribution.get("id").asLong()));
        String phone=jdbc.queryForObject("SELECT phone_number FROM users WHERE id=?",String.class,actor);
        var folder=java.nio.file.Path.of("target/statistics-browser").toAbsolutePath();
        java.nio.file.Files.createDirectories(folder);
        java.nio.file.Files.deleteIfExists(folder.resolve("blue-moon-cong-no.xlsx"));
        java.nio.file.Files.deleteIfExists(folder.resolve("blue-moon-dong-gop.xlsx"));
        java.nio.file.Files.deleteIfExists(folder.resolve("blue-moon-nhan-khau.xlsx"));
        var log=folder.resolve("browser.log");
        var pb=new ProcessBuilder("node","../frontend/tests/statistics-browser.mjs","http://127.0.0.1:"+port,
                System.getenv("APARTMENTS_UI_DIST"),folder.toString()).redirectErrorStream(true).redirectOutput(log.toFile());
        pb.environment().put("BLUEMOON_BROWSER_ACCOUNTS",json.writeValueAsString(Map.of("manager",Map.of("phoneNumber",phone,"password","test-password"))));
        pb.environment().put("BLUEMOON_STATISTICS_FIXTURE",json.writeValueAsString(Map.of(
                "householdId", Long.toString(household[0]), "householdCode", tag + "0",
                "feeTypeId", Long.toString(type), "mandatoryPeriodId", Long.toString(period),
                "mandatoryMonth", mandatoryMonth, "voluntaryPeriodId", Long.toString(voluntaryPeriod),
                "cashFlowDay", cashFlowDay)));
        var process=pb.start();
        try {
            assertTrue(process.waitFor(120,TimeUnit.SECONDS),"Browser timeout");
            assertEquals(0,process.exitValue(),java.nio.file.Files.readString(log));
        } finally { if(process.isAlive()) process.destroyForcibly(); }
        try (var book = new XSSFWorkbook(folder.resolve("blue-moon-cong-no.xlsx").toFile())) {
            var sheet = book.getSheetAt(0);
            assertEquals(4, sheet.getLastRowNum(), "The selected month and fee type contain three household obligations");
            assertEquals(tag + "0", sheet.getRow(2).getCell(0).getStringCellValue());
            assertEquals("Khoản " + tag, sheet.getRow(2).getCell(3).getStringCellValue());
            money("100", sheet.getRow(2).getCell(7).getStringCellValue());
            money("50", sheet.getRow(2).getCell(8).getStringCellValue());
            money("50", sheet.getRow(2).getCell(9).getStringCellValue());
            assertEquals("Thanh toán một phần", sheet.getRow(2).getCell(10).getStringCellValue());
            assertEquals(tag + "1", sheet.getRow(3).getCell(0).getStringCellValue());
            money("100", sheet.getRow(3).getCell(7).getStringCellValue());
            money("100", sheet.getRow(3).getCell(8).getStringCellValue());
            assertEquals("Đã thanh toán đủ", sheet.getRow(3).getCell(10).getStringCellValue());
            assertEquals(tag + "2", sheet.getRow(4).getCell(0).getStringCellValue());
            money("100", sheet.getRow(4).getCell(7).getStringCellValue());
            money("0", sheet.getRow(4).getCell(8).getStringCellValue());
            assertEquals("Chưa thanh toán", sheet.getRow(4).getCell(10).getStringCellValue());
        }
        try (var book = new XSSFWorkbook(folder.resolve("blue-moon-dong-gop.xlsx").toFile())) {
            var sheet = book.getSheetAt(0);
            assertEquals(2, sheet.getLastRowNum(), "The filtered report contains only the selected household");
            assertEquals(tag + "0", sheet.getRow(2).getCell(0).getStringCellValue());
            money("123.45", sheet.getRow(2).getCell(4).getStringCellValue());
        }
        try (var book = new XSSFWorkbook(folder.resolve("blue-moon-nhan-khau.xlsx").toFile())) {
            var formatter = new org.apache.poi.ss.usermodel.DataFormatter();
            var cells = java.util.stream.StreamSupport.stream(book.getSheetAt(0).spliterator(), false)
                    .flatMap(row -> java.util.stream.StreamSupport.stream(row.spliterator(), false))
                    .map(formatter::formatCellValue).toList();
            assertTrue(cells.contains("Cư dân " + tag + "0"), "The downloaded workbook includes the fixture resident");
            assertFalse(cells.stream().anyMatch(cell -> cell.contains("CCCD")), "The workbook must not expose identity numbers");
        }
    }
}
