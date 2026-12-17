package vn.bluemoon.account;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:login-capacity;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${TEST_DB_PASSWORD:}",
    "server.servlet.session.cookie.secure=false"
})
class LoginCapacityIntegrationTests {
    private static final String PASSWORD = "fixture-password";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired LoginAttemptLimiter limiter;
    @Autowired AccountLoginAttempts accountAttempts;
    @Autowired TransactionTemplate transactions;

    @Test
    @DirtiesContext(methodMode = DirtiesContext.MethodMode.AFTER_METHOD)
    void registeredUserCanSignInWhenUnknownNumberStoreIsFull() throws Exception {
        String phone = createAccount();
        for (int index = 0; index < 10_000; index++) {
            String unknown = String.format(Locale.ROOT, "70000%05d", index);
            assertTrue(limiter.reserve(unknown));
        }
        assertFalse(limiter.reserve("8000000000"));
        assertEquals(429, signIn("8000000000", "incorrect"));
        assertEquals(429, signIn(phone, "incorrect"));
        assertEquals(1, attemptsFor(phone));

        assertEquals(200, signIn(phone, PASSWORD));
        assertEquals(0, attemptsFor(phone));
        for (int attempt = 0; attempt < 5; attempt++) assertEquals(429, signIn(phone, "incorrect"));
        assertEquals(5, attemptsFor(phone));
        assertEquals(429, signIn(phone, PASSWORD));
        assertEquals(200, signIn(createAccount(), PASSWORD));
    }

    @Test
    void registeredAccountSharesBudgetAcrossConcurrentSessionsAndRecoversAfterExpiry() throws Exception {
        String phone = createAccount();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var responses = executor.<Integer>invokeAll(Collections.nCopies(8, () -> signIn(phone, "incorrect")));
            var statuses = new ArrayList<Integer>();
            for (var response : responses) statuses.add(response.get());
            assertEquals(5, Collections.frequency(statuses, 401));
            assertEquals(3, Collections.frequency(statuses, 429));
            assertEquals(5, attemptsFor(phone));
        }
        long accountId = jdbc.queryForObject("SELECT id FROM users WHERE phone_number = ?", Long.class, phone);
        assertNull(transactions.execute(status -> new AccountLoginAttempts(jdbc).reserve(accountId)));
        Timestamp expiry = expiresAt(accountId);
        assertEquals(429, signIn(phone, PASSWORD));
        assertEquals(expiry, expiresAt(accountId), "Denied requests must not extend the current window");
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM users WHERE id = ?", String.class, accountId));

        jdbc.update("UPDATE users SET login_window_expires_at = ? WHERE id = ?", Timestamp.valueOf("2000-01-01 00:00:00"), accountId);
        assertEquals(200, signIn(phone, PASSWORD));
        assertEquals(0, attemptsFor(phone));
    }

    @Test
    void staleSuccessDoesNotClearNewerAccountWindow() {
        String phone = createAccount();
        long accountId = jdbc.queryForObject("SELECT id FROM users WHERE phone_number = ?", Long.class, phone);
        long first = accountAttempts.reserve(accountId);
        jdbc.update("UPDATE users SET login_window_expires_at = ? WHERE id = ?", Timestamp.valueOf("2000-01-01 00:00:00"), accountId);
        long current = accountAttempts.reserve(accountId);
        assertNotEquals(first, current);
        accountAttempts.succeeded(accountId, first);
        assertEquals(1, attemptsFor(phone));
        accountAttempts.succeeded(accountId, current);
        assertEquals(0, attemptsFor(phone));
    }

    private int attemptsFor(String phone) {
        return jdbc.queryForObject("SELECT login_attempt_count FROM users WHERE phone_number = ?", Integer.class, phone);
    }

    private Timestamp expiresAt(long accountId) {
        return jdbc.queryForObject("SELECT login_window_expires_at FROM users WHERE id = ?", Timestamp.class, accountId);
    }

    private String createAccount() {
        String username = "capacity" + UUID.randomUUID().toString().replace("-", "");
        String phone = "61" + String.format(Locale.ROOT, "%010d", Integer.toUnsignedLong(username.hashCode()));
        jdbc.update("INSERT INTO users(username, full_name, password_hash, phone_number, status) VALUES (?, ?, ?, ?, 'ACTIVE')",
                username, "Capacity fixture", new BCryptPasswordEncoder().encode(PASSWORD), phone);
        jdbc.update("INSERT INTO user_roles(user_id, role_id) SELECT u.id, r.id FROM users u CROSS JOIN roles r WHERE u.username=? AND r.name='MANAGER'",
                username);
        return phone;
    }

    private int signIn(String phone, String password) throws Exception {
        try (var client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build()) {
            var csrf = client.send(HttpRequest.newBuilder(endpoint("/api/auth/csrf")).GET().build(),
                    HttpResponse.BodyHandlers.ofString());
            assertEquals(200, csrf.statusCode());
            var token = JSON.readTree(csrf.body());
            var login = HttpRequest.newBuilder(endpoint("/api/auth/login"))
                    .header("Content-Type", "application/json").header(token.get("headerName").asString(), token.get("token").asString())
                    .POST(HttpRequest.BodyPublishers.ofString(JSON.writeValueAsString(Map.of("phoneNumber", phone, "password", password))))
                    .build();
            return client.send(login, HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }

    private URI endpoint(String path) {
        return URI.create("http://localhost:" + port + path);
    }
}
