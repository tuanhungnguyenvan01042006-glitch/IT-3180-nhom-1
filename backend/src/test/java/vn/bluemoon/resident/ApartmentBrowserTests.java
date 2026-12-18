package vn.bluemoon.resident;

import java.nio.file.Path;
import java.nio.file.Files;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "APARTMENTS_UI_DIST", matches = ".+")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("apartments")
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}"
})
class ApartmentBrowserTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;

    private Map<String, String> account(String role, String status) {
        String username = "browser" + UUID.randomUUID().toString().replace("-", "");
        String password = UUID.randomUUID().toString();
        String phoneNumber = String.format("%010d", Integer.toUnsignedLong(username.hashCode()));
        jdbc.update("INSERT INTO users(username,full_name,password_hash,status,phone_number) VALUES (?,?,?,?,?)",
                username, "Browser integration test", new BCryptPasswordEncoder().encode(password), status, phoneNumber);
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username=? AND r.name=?", username, role);
        return Map.of("phoneNumber", phoneNumber, "password", password);
    }

    @Test void browserCrudAgainstRealBackendAndDatabase() throws Exception {
        jdbc.update("INSERT INTO roles(name) SELECT 'VIEWER' WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'VIEWER')");
        Path log = Path.of("target/integration-browser/browser.log");
        Files.createDirectories(log.getParent());
        var processBuilder = new ProcessBuilder("node", "../frontend/tests/browser-smoke.mjs", "http://127.0.0.1:"+port,
                System.getenv("APARTMENTS_UI_DIST"), log.getParent().toAbsolutePath().toString())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        processBuilder.environment().put("BLUEMOON_BROWSER_ACCOUNTS", JsonMapper.builder().build().writeValueAsString(Map.of(
                "manager", account("MANAGER", "ACTIVE"), "admin", account("ADMIN", "ACTIVE"),
                "viewer", account("VIEWER", "ACTIVE"), "pending", account("MANAGER", "PENDING"),
                "locked", account("MANAGER", "LOCKED"))));
        var process = processBuilder.start();
        try {
            assertTrue(process.waitFor(120, TimeUnit.SECONDS), "Browser test timeout");
            assertEquals(0, process.exitValue(), Files.readString(log));
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }

    @Test void browserStoredAndReflectedXssRemainInert() throws Exception {
        Path log = Path.of("target/xss-browser/browser.log");
        Files.createDirectories(log.getParent());
        var processBuilder = new ProcessBuilder("node", "../frontend/tests/browser-smoke.mjs", "http://127.0.0.1:" + port,
                System.getenv("APARTMENTS_UI_DIST"), log.getParent().toAbsolutePath().toString())
                .redirectErrorStream(true).redirectOutput(log.toFile());
        processBuilder.environment().put("BLUEMOON_BROWSER_ACCOUNTS", JsonMapper.builder().build()
                .writeValueAsString(Map.of("manager", account("MANAGER", "ACTIVE"))));
        processBuilder.environment().put("BLUEMOON_XSS_ONLY", "true");
        var process = processBuilder.start();
        try {
            assertTrue(process.waitFor(120, TimeUnit.SECONDS), "Browser XSS test timeout");
            assertEquals(0, process.exitValue(), Files.readString(log));
        } finally { if (process.isAlive()) process.destroyForcibly(); }
    }
}