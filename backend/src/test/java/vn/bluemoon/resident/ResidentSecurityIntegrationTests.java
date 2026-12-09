package vn.bluemoon.resident;

import java.net.http.HttpClient;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("apartments")
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}"
})
@Import(ApartmentTestSupport.class)
class ResidentSecurityIntegrationTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    private final JsonMapper json = JsonMapper.builder().build();

    @Test void realRolesProtectEveryResidentRouteBeforeBindingAndLeaveDataUnchanged() throws Exception {
        var manager = account(port, "ACTIVE", "MANAGER");
        var admin = account(port, "ACTIVE", "ADMIN");
        var accountant = account(port, "ACTIVE", "ACCOUNTANT");
        var anonymous = client();
        long before = jdbc.queryForObject("SELECT COUNT(*) FROM apartments", Long.class);
        for (String root : List.of("/api/apartments", "/api/households", "/api/residents")) {
            String list = root.equals("/api/residents") ? root + "?householdId=9223372036854775807" : root;
            for (HttpClient allowed : List.of(manager, admin)) {
                int status = request(allowed, port, "GET", list, null, true).statusCode();
                assertEquals(root.equals("/api/residents") ? 404 : 200, status);
                assertEquals(400, request(allowed, port, "POST", root, "{", true).statusCode());
                assertEquals(400, request(allowed, port, "PUT", root + "/9223372036854775807", "{", true).statusCode());
                assertEquals(404, request(allowed, port, "DELETE", root + "/9223372036854775807?expectedVersion=0", null, true).statusCode());
                assertEquals(403, request(allowed, port, "POST", root, "{}", false).statusCode());
            }
            for (String method : List.of("GET", "POST", "PUT", "DELETE")) {
                String path = method.equals("PUT") || method.equals("DELETE") ? root + "/9223372036854775807" : list;
                assertEquals(403, request(accountant, port, method, path, "{", true).statusCode(), method + path);
                assertEquals(401, request(anonymous, port, method, path, "{", true).statusCode(), method + path);
            }
        }
        assertEquals(403, request(accountant, port, "POST", "/api/households/1/activate", "{", true).statusCode());
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM apartments", Long.class));
    }

    @Test void lockedPendingRoleRevocationAndLogoutCannotReuseResidentAccess() throws Exception {
        for (String state : List.of("PENDING", "LOCKED")) {
            var rejected = account(port, state, "MANAGER");
            assertEquals(401, request(rejected, port, "GET", "/api/apartments", null, true).statusCode());
        }
        var administrator = account(port, "ACTIVE", "ADMIN");
        for (String update : List.of("{\"status\":\"LOCKED\",\"roles\":[\"MANAGER\"]}",
                "{\"status\":\"PENDING\",\"roles\":[]}",
                "{\"status\":\"ACTIVE\",\"roles\":[\"ACCOUNTANT\"]}")) {
            var manager = account(port, "ACTIVE", "MANAGER");
            var profile = json.readTree(request(manager, port, "GET", "/api/account/me", null, true).body());
            String id = profile.get("id").asString();
            assertEquals(200, request(administrator, port, "PUT", "/api/admin/users/" + id, update, true).statusCode());
            assertEquals(401, request(manager, port, "GET", "/api/apartments", null, true).statusCode());
            assertEquals(401, request(manager, port, "POST", "/api/households", "{", true).statusCode());
        }
        var manager = account(port, "ACTIVE", "MANAGER");
        assertEquals(200, request(manager, port, "POST", "/api/auth/logout", "{}", true).statusCode());
        assertEquals(401, request(manager, port, "GET", "/api/apartments", null, true).statusCode());
    }
}
