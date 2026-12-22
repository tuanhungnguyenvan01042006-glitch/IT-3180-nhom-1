package vn.bluemoon.resident;

import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class AdminAccountCreationTests extends ResidentWorkflowTestSupport {
    Map<String,Object> credentials() {
        String name = "created_" + UUID.randomUUID().toString().replace("-", "");
        return Map.of("username", name, "fullName", "Tài khoản kiểm thử", "phoneNumber", String.format("%015d", Integer.toUnsignedLong(name.hashCode())), "password", "Account@Test123");
    }
    @Test void adminCreatesActiveManagerWithHashedPasswordAndLogin() throws Exception {
        var admin = ApartmentTestSupport.account(port, "ACTIVE", "ADMIN");
        var input = credentials();
        String body = json.writeValueAsString(Map.of("account", input, "role", "MANAGER"));
        assertEquals(403, ApartmentTestSupport.request(manager(), port, "POST", "/api/admin/users", body, true).statusCode());
        var created = ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", body, true);
        assertEquals(201, created.statusCode(), created.body());
        long id = json.readTree(created.body()).get("id").asLong();
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM users WHERE id=?", String.class, id));
        assertTrue(new org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder().matches((String) input.get("password"), jdbc.queryForObject("SELECT password_hash FROM users WHERE id=?", String.class, id)));
        assertFalse(created.body().contains("Account@Test123"));
        assertEquals(200, ApartmentTestSupport.request(ApartmentTestSupport.client(), port, "POST", "/api/auth/login", json.writeValueAsString(Map.of("phoneNumber", input.get("phoneNumber"), "password", input.get("password"))), true).statusCode());
        assertEquals(409, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", body, true).statusCode());
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", credentials(), "role", "ADMIN")), true).statusCode());
        assertEquals(410, ApartmentTestSupport.request(ApartmentTestSupport.client(), port, "POST", "/api/accounts/register", json.writeValueAsString(credentials()), true).statusCode());
    }
    @Test void residentRequiresActiveUnclaimedHouseholdAndFailedCreationLeavesNoAccount() throws Exception {
        var admin = ApartmentTestSupport.account(port, "ACTIVE", "ADMIN");
        var family = activeHousehold(1);
        var home = family[0];
        var input = credentials();
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", input, "role", "RESIDENT")), true).statusCode());
        assertEquals(201, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", input, "role", "RESIDENT", "householdId", Long.parseLong(home), "residentId", Long.parseLong(family[1]))), true).statusCode());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_account_households rah JOIN users u ON u.id=rah.user_id JOIN user_roles ur ON ur.user_id=u.id JOIN roles r ON r.id=ur.role_id WHERE rah.household_id=? AND u.username=? AND r.name='RESIDENT'", Integer.class, home, input.get("username")));
        assertEquals("Workflow resident", jdbc.queryForObject("SELECT full_name FROM users WHERE username=?", String.class, input.get("username")));
        var other = credentials();
        assertEquals(409, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", other, "role", "RESIDENT", "householdId", Long.parseLong(home), "residentId", Long.parseLong(family[1]))), true).statusCode());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username=?", Integer.class, other.get("username")));
        String inactive = draft(apartment());
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", other, "role", "RESIDENT", "householdId", Long.parseLong(inactive))), true).statusCode());
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", other, "role", "MANAGER", "householdId", Long.parseLong(home), "residentId", Long.parseLong(family[1]))), true).statusCode());
    }
    @Test void validationCsrfAndConcurrentHouseholdCreationAreEnforced() throws Exception {
        var admin = ApartmentTestSupport.account(port, "ACTIVE", "ADMIN");
        String valid = json.writeValueAsString(Map.of("account", credentials(), "role", "MANAGER"));
        assertEquals(401, ApartmentTestSupport.request(ApartmentTestSupport.client(), port, "POST", "/api/admin/users", valid, true).statusCode());
        assertEquals(403, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", valid, false).statusCode());
        var invalid = new java.util.HashMap<>(credentials());
        invalid.put("password", "é".repeat(40));
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", invalid, "role", "MANAGER")), true).statusCode());
        invalid.put("password", "short");
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", invalid, "role", "MANAGER")), true).statusCode());
        var family = activeHousehold(1);
        long home = Long.parseLong(family[0]);
        java.util.function.Supplier<Integer> create = () -> {
            try { return ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(Map.of("account", credentials(), "role", "RESIDENT", "householdId", home, "residentId", Long.parseLong(family[1]))), true).statusCode(); }
            catch (Exception e) { throw new RuntimeException(e); }
        };
        var first = java.util.concurrent.CompletableFuture.supplyAsync(create);
        var second = java.util.concurrent.CompletableFuture.supplyAsync(create);
        assertEquals(610, first.get() + second.get());
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_account_households WHERE household_id=?", Integer.class, home));
    }
    @Test void residentSelectionIsRequiredAndMustBelongToSelectedHousehold() throws Exception {
        var admin = ApartmentTestSupport.account(port, "ACTIVE", "ADMIN");
        var first = activeHousehold(1);
        var second = activeHousehold(1);
        var input = credentials();
        var body = new java.util.HashMap<String,Object>();
        body.put("account", input); body.put("role", "RESIDENT"); body.put("householdId", Long.parseLong(first[0]));
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(body), true).statusCode());
        body.put("residentId", Long.parseLong(second[1]));
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(body), true).statusCode());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE username=?", Integer.class, input.get("username")));
        String path = "/api/admin/resident-households/" + first[0] + "/members";
        assertEquals(403, ApartmentTestSupport.request(manager(), port, "GET", path, null, false).statusCode());
        var listed = ApartmentTestSupport.request(admin, port, "GET", path, null, false);
        assertEquals(200, listed.statusCode());
        assertEquals(Long.parseLong(first[1]), json.readTree(listed.body()).get(0).get("id").asLong());
        jdbc.update("UPDATE residents SET status='INACTIVE' WHERE id=?", first[1]);
        body.put("residentId", Long.parseLong(first[1]));
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(body), true).statusCode());
        assertEquals(0, json.readTree(ApartmentTestSupport.request(admin, port, "GET", path, null, false).body()).size());
    }

    @Test void disabledRepresentativeCanBeReplacedWithoutDeletingOldAccount() throws Exception {
        var admin = ApartmentTestSupport.account(port, "ACTIVE", "ADMIN");
        var family = activeHousehold(1);
        var body = new java.util.HashMap<String,Object>();
        body.put("account", credentials()); body.put("role", "RESIDENT");
        body.put("householdId", Long.parseLong(family[0])); body.put("residentId", Long.parseLong(family[1]));
        var created = ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(body), true);
        assertEquals(201, created.statusCode(), created.body());
        long oldId = json.readTree(created.body()).get("id").asLong();
        assertEquals(200, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users/" + oldId + "/deactivate", null, true).statusCode());
        body.put("account", credentials());
        // A failed replacement must keep the old link (transaction rollback).
        body.put("residentId", -1);
        assertEquals(400, ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(body), true).statusCode());
        assertEquals(oldId, jdbc.queryForObject("SELECT user_id FROM resident_account_households WHERE household_id=?", Long.class, family[0]));
        body.put("residentId", Long.parseLong(family[1]));
        var replacement = ApartmentTestSupport.request(admin, port, "POST", "/api/admin/users", json.writeValueAsString(body), true);
        assertEquals(201, replacement.statusCode(), replacement.body());
        long newId = json.readTree(replacement.body()).get("id").asLong();
        assertEquals(newId, jdbc.queryForObject("SELECT user_id FROM resident_account_households WHERE household_id=?", Long.class, family[0]));
        assertEquals("LOCKED", jdbc.queryForObject("SELECT status FROM users WHERE id=?", String.class, oldId));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM user_roles WHERE user_id=?", Integer.class, oldId));
    }

}
