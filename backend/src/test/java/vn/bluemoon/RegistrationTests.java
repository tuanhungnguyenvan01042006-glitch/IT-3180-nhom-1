package vn.bluemoon;

import java.net.URI;
import java.net.CookieManager;
import java.net.http.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:bluemoon;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${TEST_DB_PASSWORD:}"
})
class RegistrationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    private String username() { return "u" + UUID.randomUUID().toString().replace("-", ""); }
    private HttpResponse<String> post(String json) throws Exception {
        var csrfRequest = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/csrf")).build();
        String csrfBody = client.send(csrfRequest, HttpResponse.BodyHandlers.ofString()).body();
        String token = csrfBody.replaceAll(".*\\\"token\\\":\\\"([^\\\"]+)\\\".*", "$1");
        var req = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/accounts/register"))
            .header("Content-Type", "application/json").header("X-CSRF-TOKEN", token).POST(HttpRequest.BodyPublishers.ofString(json)).build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }
    private String phone(String name) { return String.format("%010d", Integer.toUnsignedLong(name.toLowerCase().hashCode())); }
    private String body(String name) { return "{\"username\":\"" + name + "\",\"fullName\":\"Test User\",\"phoneNumber\":\"" + phone(name) + "\",\"password\":\"password123\",\"status\":\"ACTIVE\",\"roles\":[\"ADMIN\"]}"; }

    @Test void selfRegistrationIsRetiredAndDoesNotCreateAccount() throws Exception {
        String name = username();
        var response = post(body(name));
        assertEquals(410, response.statusCode());
        assertTrue(response.body().contains("message"));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username=?", Integer.class, name));
    }
    @Test void retiredEndpointDoesNotAcceptLegacyOrEmptyRequests() throws Exception {
        assertEquals(410, post("{}").statusCode());
        assertEquals(410, post(body(username())).statusCode());
    }
}
