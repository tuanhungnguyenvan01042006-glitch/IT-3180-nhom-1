package vn.bluemoon.reporting;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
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
        jdbc.update("INSERT INTO collection_periods(starts_on,ends_on) VALUES ('2026-01-01','2026-12-31')");
        long p=id("SELECT MAX(id) FROM collection_periods");
        jdbc.update("INSERT INTO fees(fee_type_id,collection_period_id,name,published) VALUES (?,?,?,?)",t,p,"Đóng góp "+tag,published);
        return id("SELECT id FROM fees WHERE fee_type_id=?",t);
    }
    Map<String,Object> contribution(long f,String amount) { return Map.of("feeId",Long.toString(f),"householdId",Long.toString(household[0]),"amount",amount); }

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
            assertEquals(200,call(admin,"GET",path,null,null,false).statusCode(),path);
        }
        for(String path:List.of("/api/statistics/fees?feeTypeId=-1","/api/statistics/fees?mandatory=yes","/api/statistics/fees?mandatory=true&mandatory=false",
                "/api/statistics/time?from=2033-02-01&to=2033-01-01","/api/statistics/time?from=bad&to=2033-01-01",
                "/api/statistics/time?from=2033-01-01&to=2033-01-01&groupBy=BOGUS",
                "/api/statistics/residents?fromDate=2033-02-01&toDate=2033-01-01","/api/statistics/reports/residents.xlsx?status=bad"))
            assertEquals(400,call(manager,"GET",path,null,null,false).statusCode(),path);
        long v=voluntary(true);
        assertEquals(403,call(manager,"POST","/api/payments/contributions",contribution(v,"1"),UUID.randomUUID().toString(),false).statusCode());
        var adminProfile=json.readTree(call(admin,"GET","/api/account/me",null,null,false).body());
        jdbc.update("DELETE FROM user_roles WHERE user_id=?",adminProfile.get("id").asLong());
        assertEquals(401,call(admin,"GET","/api/statistics/fees",null,null,false).statusCode());
        assertEquals(403,call(manager,"GET","/api/admin/users",null,null,false).statusCode());
    }

    @Test void receivablesUseDeadlinesAndSortBeforePagination() throws Exception {
        var today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("UPDATE fees SET due_date=? WHERE id=?", today, fee);
        String query = "/api/payments/receivables?collectionPeriodId="+period;
        var active = ok(200,"GET",query,null,null);
        assertEquals(3,active.get("totalElements").asInt());
        assertEquals("UNPAID",active.get("items").get(0).get("status").asString());
        assertEquals("PARTIALLY_PAID",active.get("items").get(1).get("status").asString());
        assertEquals("PAID",active.get("items").get(2).get("status").asString());
        var second = ok(200,"GET",query+"&size=1&page=1",null,null);
        assertEquals(3,second.get("totalElements").asInt());
        assertEquals("PARTIALLY_PAID",second.get("items").get(0).get("status").asString());
        assertEquals(0,ok(200,"GET",query+"&scope=OVERDUE",null,null).get("totalElements").asInt());
        // The collection month does not determine whether payment is overdue.
        jdbc.update("UPDATE collection_periods SET period_month='2020-01-01' WHERE id=?",period);
        assertEquals(3,ok(200,"GET",query,null,null).get("totalElements").asInt());
        jdbc.update("UPDATE fees SET due_date=? WHERE id=?",today.minusDays(1),fee);
        assertEquals(0,ok(200,"GET",query,null,null).get("totalElements").asInt());
        assertEquals(2,ok(200,"GET",query+"&scope=OVERDUE",null,null).get("totalElements").asInt());
        assertEquals(3,ok(200,"GET",query+"&scope=ALL",null,null).get("totalElements").asInt());
        jdbc.update("UPDATE fees SET due_date=? WHERE id=?",today.plusDays(1),fee);
        assertEquals(3,ok(200,"GET",query,null,null).get("totalElements").asInt());
        var listed=ok(200,"GET","/api/fees",null,null);
        for (var f:listed) if (f.get("id").asLong()==fee) assertEquals(today.plusDays(1).toString(),f.get("due_date").asString());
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

    @Test void voluntaryReceiptsHaveNoDebtAndPreserveAdjustmentHistory() throws Exception {
        long v=ok(201,"POST","/api/fees",Map.of("voluntary",true,"name","Đóng góp tích hợp","startsOn","2033-01-01","endsOn","2033-01-31"),null).get("id").asLong();
        ok(400,"POST","/api/payments/contributions",contribution(v,"25.10"),UUID.randomUUID().toString());
        ok(204,"POST","/api/fees/"+v+"/publish",List.of(),null);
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
        var history=ok(200,"GET","/api/payments/history?householdId="+household[0]+"&fromDate=2093-01-02&toDate=2093-01-02",null,null);
        assertEquals(1,history.get("items").size()); money("20",history.get("items").get(0).get("amount").asString());
        var empty=ok(200,"GET","/api/statistics/time?from=2199-01-01&to=2199-01-31",null,null);
        money("0",empty.get("totals").get("amountCollected").asString()); assertEquals(0,empty.get("points").size());
    }

    @Test void excelPreservesPrecisionFiltersAndSafeUnicodeText() throws Exception {
        jdbc.update("UPDATE residents SET full_name='=SUM(1,2)%_needle' WHERE id=?",resident[0]);
        jdbc.update("UPDATE household_fees SET amount=9007199254740993.01 WHERE id=?",obligation[0]);
        var response=call(manager,"GET","/api/statistics/reports/debts.xlsx?householdId="+household[0]+"&feeId="+fee,null,null,false);
        assertEquals(200,response.statusCode()); assertTrue(response.headers().firstValue("Content-Disposition").orElse("").contains("attachment"));
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(response.body()))) {
            var sheet=book.getSheetAt(0); assertEquals(2,sheet.getLastRowNum());
            assertEquals("9007199254740993.01",sheet.getRow(2).getCell(7).getStringCellValue());
            assertEquals("'=SUM(1,2)%_needle",sheet.getRow(2).getCell(1).getStringCellValue()); assertTrue(book.getNumCellStyles()<20);
        }
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(exports.debtReport("%_needle",household[0],fee,null,null,null,null)))) { assertEquals(2,book.getSheetAt(0).getLastRowNum()); }
        try(var book=new XSSFWorkbook(new ByteArrayInputStream(exports.debtReport(null,null,null,type,null,"UNPAID",null)))) { assertEquals(2,book.getSheetAt(0).getLastRowNum()); }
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
        long v=voluntary(true);
        jdbc.update("UPDATE payments SET recorded_at=UTC_TIMESTAMP(6) WHERE household_fee_id IN (?,?,?)",obligation[0],obligation[1],obligation[2]);
        String phone=jdbc.queryForObject("SELECT phone_number FROM users WHERE id=?",String.class,actor);
        var folder=java.nio.file.Path.of("target/statistics-browser").toAbsolutePath();
        java.nio.file.Files.createDirectories(folder);
        var log=folder.resolve("browser.log");
        var pb=new ProcessBuilder("node","../frontend/tests/statistics-browser.mjs","http://127.0.0.1:"+port,
                System.getenv("APARTMENTS_UI_DIST"),folder.toString()).redirectErrorStream(true).redirectOutput(log.toFile());
        pb.environment().put("BLUEMOON_BROWSER_ACCOUNTS",json.writeValueAsString(Map.of("manager",Map.of("phoneNumber",phone,"password","test-password"))));
        pb.environment().put("BLUEMOON_STATISTICS_FIXTURE",json.writeValueAsString(Map.of("householdId",Long.toString(household[0]),"feeTypeId",Long.toString(type),"voluntaryFeeId",Long.toString(v))));
        var process=pb.start();
        try {
            assertTrue(process.waitFor(120,TimeUnit.SECONDS),"Browser timeout");
            assertEquals(0,process.exitValue(),java.nio.file.Files.readString(log));
        } finally { if(process.isAlive()) process.destroyForcibly(); }
    }
}
