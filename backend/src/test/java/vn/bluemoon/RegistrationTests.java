package vn.bluemoon;

import java.net.URI;
import java.net.CookieManager;
import java.net.http.*;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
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

    @Test void registrationStoresPendingWithoutRolesAndHashesPassword() throws Exception {
        String name = username();
        var response = post(body(name));
        assertEquals(201, response.statusCode());
        assertTrue(response.body().contains("PENDING"));
        assertFalse(response.body().contains("password123"));
        var row = jdbc.queryForMap("select id, password_hash, status, phone_number from users where username = ?", name);
        assertEquals("PENDING", row.get("status"));
        assertEquals(phone(name), row.get("phone_number"));
        assertTrue(new BCryptPasswordEncoder().matches("password123", (String) row.get("password_hash")));
        assertEquals(0, jdbc.queryForObject("select count(*) from user_roles where user_id = ?", Integer.class, row.get("id")));
        assertEquals(409, post(body(name.toUpperCase())).statusCode());
    }
    @Test void invalidInputsAreRejected() throws Exception {
        assertEquals(400, post("{} ").statusCode());
        assertEquals(400, post("{\"username\":\"bad name\",\"fullName\":\"A\",\"password\":\"password123\"}").statusCode());
        assertEquals(400, post("{\"username\":\"validname\",\"fullName\":\"   \",\"password\":\"short\"}").statusCode());
        assertEquals(400, post("{\"username\":\"validname\",\"fullName\":\"A\",\"password\":\"" + "\u00e9".repeat(40) + "\"}").statusCode());
    }
    @Test void phoneNumberIsRequiredValidAndUnique() throws Exception {
        String first = username(), second = username();
        assertEquals(400, post(body(first).replace(phone(first), "123")).statusCode());
        assertEquals(400, post(body(first).replace(phone(first), "012345678x")).statusCode());
        assertEquals(400, post(body(first).replace("\"phoneNumber\":\"" + phone(first) + "\",", "")).statusCode());
        assertEquals(201, post(body(first)).statusCode());
        assertEquals(409, post(body(second).replace(phone(second), phone(first))).statusCode());
    }
    @Test void concurrentRegistrationsCannotCreateDuplicatePhone() throws Exception {
        String first = username(), second = username();
        String number = phone(first);
        client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/csrf")).build(), HttpResponse.BodyHandlers.ofString());
        var a = CompletableFuture.supplyAsync(() -> { try { return post(body(first)).statusCode(); } catch (Exception e) { throw new RuntimeException(e); } });
        var b = CompletableFuture.supplyAsync(() -> { try { return post(body(second).replace(phone(second), number)).statusCode(); } catch (Exception e) { throw new RuntimeException(e); } });
        assertEquals(610, a.get() + b.get());
        assertEquals(1, jdbc.queryForObject("select count(*) from users where phone_number = ?", Integer.class, number));
    }
    @Test void concurrentRegistrationsCannotCreateDuplicate() throws Exception {
        String name = username();
        client.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/auth/csrf")).build(), HttpResponse.BodyHandlers.ofString());
        var a = CompletableFuture.supplyAsync(() -> { try { return post(body(name)).statusCode(); } catch (Exception e) { throw new RuntimeException(e); } });
        var b = CompletableFuture.supplyAsync(() -> { try { return post(body(name)).statusCode(); } catch (Exception e) { throw new RuntimeException(e); } });
        assertEquals(610, a.get() + b.get());
        assertEquals(1, jdbc.queryForObject("select count(*) from users where username = ?", Integer.class, name));
    }
}
