package vn.bluemoon.resident;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.api.ApartmentUsageGuard;

/** Test accounts use real database roles, BCrypt, session login and CSRF. No auth adapter. */
@TestConfiguration(proxyBeanMethods = false)
public class ApartmentTestSupport {
    public static final Set<Long> REFERENCED = ConcurrentHashMap.newKeySet();
    private static final ConcurrentHashMap<String, HttpClient> CLIENTS = new ConcurrentHashMap<>();
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static JdbcTemplate accounts;

    @Bean ApartmentUsageGuard testUsage() { return REFERENCED::contains; }
    @Bean org.springframework.beans.factory.InitializingBean testAccounts(JdbcTemplate jdbc) {
        return () -> {
            accounts = jdbc;
            jdbc.update("INSERT INTO roles(name) SELECT 'VIEWER' WHERE NOT EXISTS (SELECT 1 FROM roles WHERE name = 'VIEWER')");
        };
    }

    public static HttpClient client() {
        return HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    }

    public static HttpResponse<String> request(HttpClient client, int port, String method, String path,
                                                String body, boolean csrf) throws Exception {
        return request(client, port, method, path, body, csrf, java.util.Map.of());
    }

    public static HttpResponse<String> request(HttpClient client, int port, String method, String path,
            String body, boolean csrf, java.util.Map<String, String> headers) throws Exception {
        var builder = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path));
        headers.forEach(builder::header);
        if (csrf && !method.equals("GET") && !method.equals("HEAD")) {
            var token = request(client, port, "GET", "/api/auth/csrf", null, false);
            var value = JSON.readTree(token.body());
            builder.header(value.get("headerName").asString(), value.get("token").asString());
        }
        if (body != null) builder.header("Content-Type", "application/json");
        return client.send(builder.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }

    public static HttpClient account(int port, String status, String role) throws Exception {
        HttpClient client = client();
        String username = "i01" + UUID.randomUUID().toString().replace("-", "");
        String password = UUID.randomUUID().toString();
        String phoneNumber = String.format("%010d", Integer.toUnsignedLong(username.hashCode()));
        var registered = request(client, port, "POST", "/api/accounts/register",
                JSON.writeValueAsString(java.util.Map.of("username", username, "fullName", "Integration test", "phoneNumber", phoneNumber, "password", password)), true);
        if (registered.statusCode() != 201) throw new IllegalStateException("Test registration failed: " + registered.statusCode());
        long id = accounts.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, username);
        accounts.update("UPDATE users SET status = ? WHERE id = ?", status, id);
        if (role != null) accounts.update("INSERT INTO user_roles(user_id,role_id) SELECT ?,id FROM roles WHERE name = ?", id, role);
        var loggedIn = request(client, port, "POST", "/api/auth/login",
                JSON.writeValueAsString(java.util.Map.of("phoneNumber", phoneNumber, "password", password)), true);
        int expected = status.equals("ACTIVE") && role != null ? 200 : 401;
        if (loggedIn.statusCode() != expected) throw new IllegalStateException("Test login failed: " + loggedIn.statusCode());
        return client;
    }

    static HttpResponse<String> send(int port, String method, String path, String body, String access) throws Exception {
        HttpClient client;
        if (access == null) client = client();
        else {
            String key = port + ":" + access;
            synchronized (CLIENTS) {
                client = CLIENTS.get(key);
                if (client == null) {
                    String status = access.equals("locked") ? "LOCKED" : access.equals("pending") ? "PENDING" : "ACTIVE";
                    String role = access.equals("viewer") ? "VIEWER" : access.equals("admin") ? "ADMIN" : "MANAGER";
                    client = account(port, status, role);
                    CLIENTS.put(key, client);
                }
            }
        }
        return request(client, port, method, path, body, true);
    }
}
