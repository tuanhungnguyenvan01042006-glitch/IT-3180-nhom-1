package vn.bluemoon;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Set;
import java.util.UUID;
import jakarta.servlet.ServletContext;
import jakarta.servlet.SessionTrackingMode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles({"production", "local-demo"})
@TestPropertySource(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:session-security;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${TEST_DB_PASSWORD:}",
    "server.servlet.session.timeout=1m"
})
class SessionSecurityTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired ApplicationContext context;
    @Autowired ServletContext servletContext;
    private final JsonMapper json = JsonMapper.builder().build();

    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
    }

    private String sessionCookie(HttpResponse<?> response) {
        String header = response.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("JSESSIONID=")).findFirst().orElseThrow();
        return header.substring("JSESSIONID=".length(), header.indexOf(';'));
    }

    @Test
    void productionDisablesDocumentationAndDemoBootstrap() throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        for (String path : new String[]{"/v3/api-docs", "/swagger-ui.html", "/swagger-ui/index.html"}) {
            var response = client.send(request(path).GET().build(), HttpResponse.BodyHandlers.discarding());
            assertEquals(404, response.statusCode(), path);
        }
        assertFalse(context.containsBean("createLocalDemoAccounts"));
        assertEquals(0, jdbc.queryForObject(
                "SELECT COUNT(*) FROM users WHERE username IN ('demo_admin', 'demo_manager')", Integer.class));
        assertEquals(Set.of(SessionTrackingMode.COOKIE), servletContext.getEffectiveSessionTrackingModes());
    }

    @Test
    void secureCookieSessionFixationReplayAndTimeout() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String username = "session" + suffix;
        String phone = String.format("%010d", Integer.toUnsignedLong(username.hashCode()));
        jdbc.update("INSERT INTO users (username, full_name, password_hash, status, phone_number) VALUES (?, ?, ?, 'ACTIVE', ?)",
                username, "Session test", new BCryptPasswordEncoder().encode("password123"), phone);
        long userId = jdbc.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, username);
        jdbc.update("INSERT INTO user_roles (user_id, role_id) SELECT ?, id FROM roles WHERE name = 'MANAGER'", userId);

        HttpClient client = HttpClient.newHttpClient();
        var csrfResponse = client.send(request("/api/auth/csrf").GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, csrfResponse.statusCode());
        String oldSession = sessionCookie(csrfResponse);
        String token = json.readTree(csrfResponse.body()).get("token").asString();
        var login = client.send(request("/api/auth/login").header("Cookie", "JSESSIONID=" + oldSession)
                .header("Content-Type", "application/json").header("X-CSRF-TOKEN", token)
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"phoneNumber\":\"" + phone + "\",\"password\":\"password123\"}"))
                .build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(200, login.statusCode(), login.body());
        String secureCookie = login.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("JSESSIONID=")).findFirst().orElseThrow();
        assertTrue(secureCookie.contains("HttpOnly"), secureCookie);
        assertTrue(secureCookie.contains("SameSite=Lax"), secureCookie);
        assertTrue(secureCookie.toLowerCase(java.util.Locale.ROOT).contains("; secure"), secureCookie);
        String authenticatedSession = sessionCookie(login);
        assertNotEquals(oldSession, authenticatedSession);

        var oldSessionReplay = client.send(request("/api/account/me")
                .header("Cookie", "JSESSIONID=" + oldSession).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, oldSessionReplay.statusCode());

        Thread.sleep(62000);
        var expiredSession = client.send(request("/api/account/me")
                .header("Cookie", "JSESSIONID=" + authenticatedSession).GET().build(),
                HttpResponse.BodyHandlers.ofString());
        assertEquals(401, expiredSession.statusCode());
    }
}
