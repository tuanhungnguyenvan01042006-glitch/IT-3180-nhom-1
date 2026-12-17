package vn.bluemoon.fee;

import java.nio.file.*;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="APARTMENTS_UI_DIST", matches=".+")
@org.springframework.test.context.ActiveProfiles("apartments")
@SpringBootTest(webEnvironment=SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties={"spring.datasource.url=${FEE_BROWSER_DB_URL:jdbc:h2:mem:feebrowser;MODE=MySQL;DB_CLOSE_DELAY=-1}","spring.datasource.username=${FEE_BROWSER_DB_USER:sa}","spring.datasource.password=${FEE_BROWSER_DB_PASSWORD:}"})
class FeeBrowserTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Test void feeWorkflowInBrowser() throws Exception {
        String password=UUID.randomUUID().toString();
        String username="fee_browser_"+UUID.randomUUID().toString().replace("-", "");
        String phone=String.format("%010d",Integer.toUnsignedLong(username.hashCode()));
        jdbc.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,?,?,?)",username,"Kiểm thử",new BCryptPasswordEncoder().encode(password),"ACTIVE",phone);
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username=? AND r.name='MANAGER'",username);
        jdbc.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES ('FEE_BROWSER','FEE601',6,80.50,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
        long apartment=jdbc.queryForObject("SELECT id FROM apartments WHERE code='FEE_BROWSER'",Long.class);
        jdbc.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES ('FEE_BROWSER_H',?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",apartment);
        long household=jdbc.queryForObject("SELECT id FROM households WHERE code='FEE_BROWSER_H'",Long.class);
        jdbc.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Kiểm thử','1990-01-01','OTHER','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)",household);
        long resident=jdbc.queryForObject("SELECT id FROM residents WHERE household_id=?",Long.class,household);
        jdbc.update("UPDATE households SET status='ACTIVE',head_resident_id=?,started_on='2026-01-01' WHERE id=?",resident,household);
        Path log=Path.of("target/fee-browser/browser.log"); Files.createDirectories(log.getParent());
        var pb=new ProcessBuilder("node","../frontend/tests/fee-browser.mjs","http://127.0.0.1:"+port,System.getenv("APARTMENTS_UI_DIST"),log.getParent().toAbsolutePath().toString()).redirectErrorStream(true).redirectOutput(log.toFile());
        pb.environment().put("BLUEMOON_BROWSER_ACCOUNTS",JsonMapper.builder().build().writeValueAsString(Map.of("manager",Map.of("phoneNumber",phone,"password",password))));
        var process=pb.start();
        try { assertTrue(process.waitFor(90,TimeUnit.SECONDS),"Browser test timeout"); assertEquals(0,process.exitValue(),Files.readString(log)); }
        finally { if(process.isAlive()) process.destroyForcibly(); }
        assertEquals(1, jdbc.queryForObject("""
                SELECT COUNT(*) FROM payments p JOIN household_fees hf ON hf.id=p.household_fee_id
                WHERE hf.household_id=? AND p.status='CANCELLED' AND p.amount=0 AND p.original_amount=50000.25
                """, Integer.class, household));
        assertEquals(java.util.Set.of("ADJUST", "CANCEL"), java.util.Set.copyOf(jdbc.queryForList("""
                SELECT pa.action FROM payment_adjustments pa JOIN payments p ON p.id=pa.payment_id
                JOIN household_fees hf ON hf.id=p.household_fee_id WHERE hf.household_id=?
                """, String.class, household)));
    }
}
