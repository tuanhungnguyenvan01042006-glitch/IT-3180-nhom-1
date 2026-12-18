package vn.bluemoon.fee;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties={"spring.datasource.url=${FEE_TEST_DB_URL:jdbc:h2:mem:feetests;MODE=MySQL;DB_CLOSE_DELAY=-1}","spring.datasource.username=${FEE_TEST_DB_USER:sa}","spring.datasource.password=${FEE_TEST_DB_PASSWORD:}"})
class FeeIntegrationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired FeeCalculationService calculation;
    @Autowired org.springframework.transaction.PlatformTransactionManager transactions;
    final JsonMapper json=JsonMapper.builder().build();
    HttpClient client() { return HttpClient.newBuilder().cookieHandler(new CookieManager()).build(); }
    HttpResponse<String> req(HttpClient c,String method,String path,String body,boolean csrf) throws Exception {
        var b=HttpRequest.newBuilder(URI.create("http://localhost:"+port+path));
        if(csrf) { var token=json.readTree(req(c,"GET","/api/auth/csrf",null,false).body()); b.header(token.get("headerName").asString(),token.get("token").asString()); }
        if(body!=null)b.header("Content-Type","application/json");
        return c.send(b.method(method,body==null?HttpRequest.BodyPublishers.noBody():HttpRequest.BodyPublishers.ofString(body)).build(),HttpResponse.BodyHandlers.ofString());
    }
    HttpClient login(String role) throws Exception {
        String suffix=UUID.randomUUID().toString().replace("-","");
        String phone=String.format("%010d",Integer.toUnsignedLong(suffix.hashCode()));
        jdbc.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,?,?,?)",suffix,"Test",new BCryptPasswordEncoder().encode("password123"),"ACTIVE",phone);
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username=? AND r.name=?",suffix,role);
        var c=client(); assertEquals(200,req(c,"POST","/api/auth/login",json.writeValueAsString(java.util.Map.of("phoneNumber",phone,"password","password123")),true).statusCode()); return c;
    }
    @Test void typesAndCollectionsEnforceRolesAndSeparateVoluntaryContributions() throws Exception {
        var anonymous=client(); assertEquals(401,req(anonymous,"GET","/api/fees/types",null,false).statusCode());
        var manager=login("MANAGER");
        var admin=login("ADMIN");
        assertEquals(200,req(admin,"GET","/api/fees/types",null,false).statusCode());
        long management=jdbc.queryForObject("SELECT id FROM fee_types WHERE code='MANAGEMENT'",Long.class);
        assertEquals(0,new java.math.BigDecimal("7000.00").compareTo(jdbc.queryForObject("SELECT unit_price FROM fee_types WHERE id=?",java.math.BigDecimal.class,management)));
        assertEquals(200,req(manager,"PUT","/api/fees/types/"+management,"{\"code\":\"MANAGEMENT\",\"name\":\"Quản lý\",\"mandatory\":true,\"calculationMethod\":\"AREA\",\"unitPrice\":6500,\"active\":true}",true).statusCode());
        String type="{\"name\":\"Phí mới\",\"unitPrice\":5000}";
        var created=req(manager,"POST","/api/fees/types",type,true); assertEquals(201,created.statusCode(),created.body());
        var created2=req(manager,"POST","/api/fees/types",type,true); assertEquals(201,created2.statusCode(),created2.body());
        String code=json.readTree(created.body()).get("code").asString();
        assertTrue(code.matches("FEE_[A-F0-9]{32}"));
        assertNotEquals(code,json.readTree(created2.body()).get("code").asString());
        assertEquals(400,req(manager,"POST","/api/fees/types","{\"name\":\"Quỹ\",\"mandatory\":false,\"calculationMethod\":\"VOLUNTARY\",\"active\":true}",true).statusCode());
        assertEquals(400,req(manager,"POST","/api/fees/types","{\"code\":\"CUSTOM\",\"name\":\"Phí\",\"unitPrice\":5000}",true).statusCode());
        String endDate=java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).plusDays(1).toString();
        String contribution=json.writeValueAsString(java.util.Map.of("voluntary",true,"name","Đợt 1","endsOn",endDate));
        assertEquals(400,req(manager,"POST","/api/fees","{\"name\":\"Thiếu loại\"}",true).statusCode());
        assertEquals(400,req(manager,"POST","/api/fees","{\"voluntary\":true,\"name\":\"Thiếu ngày\",\"startsOn\":\"2026-01-01\"}",true).statusCode());
        var nameOnly=req(manager,"POST","/api/fees","{\"voluntary\":true,\"name\":\"Đợt không ngày\"}",true);
        assertEquals(400,nameOnly.statusCode(),nameOnly.body());
        var voluntary = req(manager,"POST","/api/fees",contribution,true);
        assertEquals(201,voluntary.statusCode());
        long voluntaryId=json.readTree(voluntary.body()).get("id").asLong();
        assertEquals("[]",req(manager,"GET","/api/fees/"+voluntaryId+"/preview",null,false).body());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM household_fees WHERE fee_id=?",Integer.class,voluntaryId));
        assertEquals(400,req(manager,"POST","/api/fees",contribution.replace(endDate,"2025-01-01"),true).statusCode());
        long service=jdbc.queryForObject("SELECT id FROM fee_types WHERE code='SERVICE'",Long.class);
        String fee="{\"feeTypeId\":"+service+",\"name\":\"Tháng 1\",\"month\":\"2026-01\",\"dueDate\":\"2026-01-31\",\"unitPrice\":2500}";
        assertEquals(400,req(manager,"POST","/api/fees","{\"feeTypeId\":"+service+",\"name\":\"Thiếu tháng\"}",true).statusCode());
        var createdFee=req(manager,"POST","/api/fees",fee,true);
        assertEquals(201,createdFee.statusCode());
        long feeId=json.readTree(createdFee.body()).get("id").asLong();
        jdbc.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES ('FEE_A','FEE101',6,80.50,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
        long apartment=jdbc.queryForObject("SELECT id FROM apartments WHERE code='FEE_A'",Long.class);
        jdbc.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES ('FEE_H',?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",apartment);
        long household=jdbc.queryForObject("SELECT id FROM households WHERE code='FEE_H'",Long.class);
        jdbc.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Test','1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",household);
        long resident=jdbc.queryForObject("SELECT id FROM residents WHERE household_id=?",Long.class,household);
        jdbc.update("UPDATE households SET status='ACTIVE',head_resident_id=?,started_on='2026-01-01' WHERE id=?",resident,household);
        var preview=req(manager,"GET","/api/fees/"+feeId+"/preview",null,false);
        assertEquals(200,preview.statusCode());
        assertEquals("201250.00",json.readTree(preview.body()).get(0).get("amount").asString());
        assertEquals(409,req(manager,"POST","/api/fees/"+feeId+"/publish",preview.body().replace("80.50","81.50"),true).statusCode());
        assertEquals(0,jdbc.queryForObject("SELECT count(*) FROM household_fees",Integer.class));
        // Force a failure after the writes, before commit, and verify that every write rolls back.
        var tx = new org.springframework.transaction.support.TransactionTemplate(transactions);
        tx.setIsolationLevel(org.springframework.transaction.TransactionDefinition.ISOLATION_SERIALIZABLE);
        var expected = calculation.preview(feeId).stream().map(row -> {
            var strings = new java.util.LinkedHashMap<String,String>();
            row.forEach((key, value) -> strings.put(key, (String)value));
            return (java.util.Map<String,String>)strings;
        }).toList();
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            calculation.publish(feeId, expected);
            throw new IllegalStateException("forced failure before commit");
        }));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM household_fees WHERE fee_id=?", Integer.class, feeId));
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM fees WHERE id=? AND published=TRUE", Integer.class, feeId));

        // Independent sessions issue the same confirmation concurrently.
        var manager2 = login("MANAGER");
        var gate = new java.util.concurrent.CountDownLatch(1);
        try (var pool = java.util.concurrent.Executors.newFixedThreadPool(2)) {
            var first = pool.submit(() -> { gate.await(); return req(manager,"POST","/api/fees/"+feeId+"/publish",preview.body(),true).statusCode(); });
            var second = pool.submit(() -> { gate.await(); return req(manager2,"POST","/api/fees/"+feeId+"/publish",preview.body(),true).statusCode(); });
            gate.countDown();
            assertEquals(java.util.Set.of(204,409), java.util.Set.of(first.get(30,java.util.concurrent.TimeUnit.SECONDS), second.get(30,java.util.concurrent.TimeUnit.SECONDS)));
        }
        assertEquals(409,req(manager,"POST","/api/fees/"+feeId+"/publish",preview.body(),true).statusCode());
        assertEquals(409,req(manager,"DELETE","/api/fees/"+feeId,null,true).statusCode());
        assertEquals(409,req(manager,"PUT","/api/fees/"+feeId,"{\"name\":\"Changed\"}",true).statusCode());
        assertEquals(200,req(manager,"GET","/api/fees/"+feeId+"/notices",null,false).statusCode());
        assertEquals(1,jdbc.queryForObject("SELECT count(*) FROM household_fees",Integer.class));
        jdbc.update("UPDATE apartments SET area=90.00 WHERE id=?",apartment);
        assertEquals(0,new java.math.BigDecimal("201250.00").compareTo(jdbc.queryForObject("SELECT amount FROM household_fees WHERE fee_id=?",java.math.BigDecimal.class,feeId)));
        assertEquals(0,new java.math.BigDecimal("80.50").compareTo(jdbc.queryForObject("SELECT area_snapshot FROM household_fees WHERE fee_id=?",java.math.BigDecimal.class,feeId)));
        assertEquals(409,req(manager,"POST","/api/fees",fee,true).statusCode());
        assertEquals(400,req(manager,"POST","/api/fees",fee.replace("2500","-1"),true).statusCode());
        assertEquals(403,req(manager,"POST","/api/fees",fee,false).statusCode());
        // Only the valid contribution and mandatory fee above create rows; the missing-date request is rejected.
        assertEquals(java.util.Set.of(voluntaryId, feeId),
                java.util.Set.copyOf(jdbc.queryForList("SELECT id FROM fees", Long.class)));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(*) FROM collection_periods",Integer.class));
        assertEquals(2,jdbc.queryForObject("SELECT COUNT(DISTINCT collection_period_id) FROM fees",Integer.class));
    }
}
