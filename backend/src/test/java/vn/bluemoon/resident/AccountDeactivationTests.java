package vn.bluemoon.resident;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AccountDeactivationTests extends ResidentWorkflowTestSupport {
    @Test void adminCanOnlyStopOtherAccountsWithoutChangingRolesAndRevokesSession() throws Exception {
        var admin = ApartmentTestSupport.account(port, "ACTIVE", "ADMIN");
        var target = ApartmentTestSupport.account(port, "ACTIVE", "MANAGER");
        var profile = ApartmentTestSupport.request(target, port, "GET", "/api/account/me", null, false, Map.of());
        long id = json.readTree(profile.body()).get("id").asLong();
        String path = "/api/admin/users/" + id + "/deactivate";
        assertEquals(403, ApartmentTestSupport.request(target, port, "POST", path, null, true, Map.of()).statusCode());
        long before = jdbc.queryForObject("SELECT auth_version FROM users WHERE id=?", Long.class, id);
        assertEquals(200, ApartmentTestSupport.request(admin, port, "POST", path, null, true, Map.of()).statusCode());
        assertEquals("LOCKED", jdbc.queryForObject("SELECT status FROM users WHERE id=?", String.class, id));
        assertEquals(before + 1, jdbc.queryForObject("SELECT auth_version FROM users WHERE id=?", Long.class, id));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE ur.user_id=? AND r.name='MANAGER'", Integer.class, id));
        assertEquals(401, ApartmentTestSupport.request(target, port, "GET", "/api/account/me", null, false, Map.of()).statusCode());
        assertEquals(200, ApartmentTestSupport.request(admin, port, "POST", path, null, true, Map.of()).statusCode());
        assertEquals(before + 1, jdbc.queryForObject("SELECT auth_version FROM users WHERE id=?", Long.class, id));
        var own = json.readTree(ApartmentTestSupport.request(admin, port, "GET", "/api/account/me", null, false, Map.of()).body()).get("id").asLong();
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users/" + own + "/deactivate", null, true, Map.of()).statusCode());
    }
}
