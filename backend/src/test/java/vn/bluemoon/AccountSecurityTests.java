package vn.bluemoon;

import java.net.CookieManager;
import java.net.URI;
import java.net.http.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {"spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:bluemoon;MODE=MySQL;DB_CLOSE_DELAY=-1}", "spring.datasource.username=${TEST_DB_USERNAME:sa}", "spring.datasource.password=${TEST_DB_PASSWORD:}"})
class AccountSecurityTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    String path(String endpoint) { return "http://localhost:" + port + endpoint; }
    HttpClient client() { return HttpClient.newBuilder().cookieHandler(new CookieManager()).build(); }
    HttpResponse<String> get(HttpClient client, String endpoint) throws Exception { return client.send(HttpRequest.newBuilder(URI.create(path(endpoint))).build(), HttpResponse.BodyHandlers.ofString()); }
    HttpResponse<String> change(HttpClient client, String endpoint, String method, String body) throws Exception {
        String token = get(client, "/api/auth/csrf").body().replaceAll(".*\\\"token\\\":\\\"([^\\\"]+)\\\".*", "$1");
        return client.send(HttpRequest.newBuilder(URI.create(path(endpoint))).header("Content-Type", "application/json").header("X-CSRF-TOKEN", token).method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
    }
    long create(String username, String status, String role) {
        jdbc.update("INSERT INTO users (username, full_name, password_hash, status, phone_number) VALUES (?, ?, ?, ?, ?)", username, "Test", new BCryptPasswordEncoder().encode("password123"), status, phone(username));
        long id = jdbc.queryForObject("SELECT id FROM users WHERE username = ?", Long.class, username);
        if (role != null) jdbc.update("INSERT INTO user_roles (user_id, role_id) SELECT ?, id FROM roles WHERE name = ?", id, role);
        return id;
    }
    String phone(String name) { return String.format("%010d", Integer.toUnsignedLong(name.hashCode())); }
    String login(String name, String password) { return "{\"phoneNumber\":\"" + (name.equals("' OR 1=1 --") ? name : phone(name)) + "\",\"password\":\"" + password + "\"}"; }
    long household(String code) {
        jdbc.update("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES (?,6,50,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", code);
        long apartment = jdbc.queryForObject("SELECT id FROM apartments WHERE code=?", Long.class, code);
        jdbc.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES (?,?,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", code, apartment);
        long home = jdbc.queryForObject("SELECT id FROM households WHERE code=?", Long.class, code);
        jdbc.update("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?,'Test','1990-01-01','UNSPECIFIED','HEAD','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)", home);
        long head = jdbc.queryForObject("SELECT id FROM residents WHERE household_id=?", Long.class, home);
        jdbc.update("UPDATE households SET head_resident_id=?,status='ACTIVE',started_on='2025-01-01' WHERE id=?", head, home);
        return home;
    }
    long insertKey(String sql, Object... args) {
        var key = new org.springframework.jdbc.support.GeneratedKeyHolder();
        jdbc.update(connection -> {
            var statement = connection.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS);
            for (int i = 0; i < args.length; i++) statement.setObject(i + 1, args[i]);
            return statement;
        }, key);
        return key.getKey().longValue();
    }
    @Test void residentPortalIsScopedAndCannotManageOtherHouseholds() throws Exception {
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String admin = "admin" + suffix, resident = "resident" + suffix, other = "other" + suffix;
        long adminId = create(admin, "ACTIVE", "ADMIN");
        long residentId = create(resident, "PENDING", null), otherId = create(other, "PENDING", null);
        long home = household("A" + suffix), second = household("B" + suffix);
        long period = insertKey("INSERT INTO collection_periods(period_month) VALUES ('2026-01-01')");
        long type = jdbc.queryForObject("SELECT id FROM fee_types WHERE code='SERVICE'", Long.class);
        long fee = insertKey("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,published) VALUES (?,?,?,'2026-01-20',TRUE)", type, period, "Fee" + suffix);
        long obligation = insertKey("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,100000)", fee, home);
        jdbc.update("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) VALUES (?,?,0,0,999999)", fee, second);
        jdbc.update("INSERT INTO payments(household_fee_id,amount,original_amount,recorded_at,recorded_by,idempotency_key,request_hash) VALUES (?,25000,25000,CURRENT_TIMESTAMP,?,?,?)", obligation, adminId, UUID.randomUUID().toString(), "a".repeat(64));
        var administrator = client(); var viewer = client();
        assertEquals(200, change(administrator, "/api/auth/login", "POST", login(admin, "password123")).statusCode());
        String assignment = "{\"status\":\"ACTIVE\",\"roles\":[\"RESIDENT\"],\"householdId\":" + home + "}";
        assertEquals(200, change(administrator, "/api/admin/users/" + residentId, "PUT", assignment).statusCode());
        assertEquals(409, change(administrator, "/api/admin/users/" + otherId, "PUT", assignment).statusCode());
        assertEquals(400, change(administrator, "/api/admin/users/" + otherId, "PUT", "{\"status\":\"ACTIVE\",\"roles\":[\"RESIDENT\"]}").statusCode());
        assertEquals(200, change(viewer, "/api/auth/login", "POST", login(resident, "password123")).statusCode());
        var billing = get(viewer, "/api/resident-portal/billing?householdId=" + second);
        assertEquals(200, billing.statusCode());
        assertTrue(billing.body().contains("A" + suffix));
        assertFalse(billing.body().contains("B" + suffix));
        assertTrue(billing.body().contains("75000"));
        assertFalse(billing.body().contains("999999"));
        for (String endpoint : new String[]{"/api/households", "/api/admin/users", "/api/fees", "/api/payments", "/api/utilities"})
            assertEquals(403, get(viewer, endpoint).statusCode(), endpoint);
        assertEquals(403, change(viewer, "/api/resident-portal/billing", "POST", "{}").statusCode());
    }
    @Test void passwordRejectionsExplainTheProblemWithoutChangingCredentials() throws Exception {
        String name = "pw" + UUID.randomUUID().toString().replace("-", "");
        long id = create(name, "ACTIVE", "MANAGER");
        var session = client();
        assertEquals(200, change(session, "/api/auth/login", "POST", login(name, "password123")).statusCode());
        long version = jdbc.queryForObject("SELECT auth_version FROM users WHERE id = ?", Long.class, id);

        var incorrect = change(session, "/api/account/password", "POST",
                "{\"currentPassword\":\"incorrect-secret\",\"newPassword\":\"new-secret123\"}");
        assertEquals(400, incorrect.statusCode());
        assertTrue(incorrect.body().contains("Mật khẩu hiện tại không đúng."), incorrect.body());
        assertFalse(incorrect.body().contains("incorrect-secret"));
        assertFalse(incorrect.body().contains("new-secret123"));

        var tooShort = change(session, "/api/account/password", "POST",
                "{\"currentPassword\":\"password123\",\"newPassword\":\"short\"}");
        assertEquals(400, tooShort.statusCode());
        assertTrue(tooShort.body().contains("8"), tooShort.body());
        assertFalse(tooShort.body().contains("password123"));
        assertFalse(tooShort.body().contains("short"));

        assertEquals(version, jdbc.queryForObject("SELECT auth_version FROM users WHERE id = ?", Long.class, id));
        assertEquals(200, get(session, "/api/account/me").statusCode());
        assertEquals(200, change(client(), "/api/auth/login", "POST", login(name, "password123")).statusCode());
    }
    @Test void authenticationAuthorizationCsrfAndPasswordChange() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String admin = "a" + suffix, member = "m" + suffix, pending = "p" + suffix, noRole = "n" + suffix;
        long adminId = create(admin, "ACTIVE", "ADMIN"); long memberId = create(member, "ACTIVE", "MANAGER"); create(pending, "PENDING", null); create(noRole, "ACTIVE", null);
        HttpClient anonymous = client(), manager = client(), secondSession = client(), administrator = client();
        assertEquals(401, get(anonymous, "/api/account/me").statusCode());
        assertEquals(403, anonymous.send(HttpRequest.newBuilder(URI.create(path("/api/auth/login"))).header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(login(admin, "password123"))).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(401, change(anonymous, "/api/auth/login", "POST", login(pending, "password123")).statusCode());
        assertEquals(401, change(anonymous, "/api/auth/login", "POST", login(noRole, "password123")).statusCode());
        assertEquals(401, change(manager, "/api/auth/login", "POST", login(member, "wrongpass")).statusCode());
        assertEquals(400, change(manager, "/api/auth/login", "POST", "{\"username\":\"" + member + "\",\"password\":\"password123\"}").statusCode());
        assertEquals(401, change(manager, "/api/auth/login", "POST", login("' OR 1=1 --", "password123")).statusCode());
        String oldSession = ((CookieManager) manager.cookieHandler().orElseThrow()).getCookieStore().getCookies().stream().filter(c -> c.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        assertEquals(200, change(manager, "/api/auth/login", "POST", login(member, "password123")).statusCode());
        assertTrue(get(manager, "/api/account/me").body().contains("\"phone_number\":\"" + phone(member) + "\""));
        assertFalse(get(manager, "/api/account/me").body().contains(phone(admin)));
        String newSession = ((CookieManager) manager.cookieHandler().orElseThrow()).getCookieStore().getCookies().stream().filter(c -> c.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        assertNotEquals(oldSession, newSession);
        assertEquals(200, change(secondSession, "/api/auth/login", "POST", login(member, "password123")).statusCode());
        assertEquals(403, get(manager, "/api/admin/users").statusCode());
        assertEquals(403, change(manager, "/api/admin/users/" + memberId, "PUT", "{\"status\":\"ACTIVE\",\"roles\":[\"ADMIN\"]}").statusCode());
        assertEquals(403, manager.send(HttpRequest.newBuilder(URI.create(path("/api/account/me"))).header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString("{\"fullName\":\"CSRF\"}")).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        var updatedProfile = change(manager, "/api/account/me", "PUT", "{\"fullName\":\"New Name\"}");
        assertEquals(200, updatedProfile.statusCode());
        assertTrue(updatedProfile.body().contains("\"phone_number\":\"" + phone(member) + "\""));
        assertTrue(get(manager, "/api/account/me").body().contains("New Name"));
        assertFalse(get(manager, "/api/account/me").body().contains("password"));
        assertEquals(400, change(manager, "/api/account/password", "POST", "{\"currentPassword\":\"incorrect\",\"newPassword\":\"newpassword123\"}").statusCode());
        assertEquals(200, change(administrator, "/api/auth/login", "POST", login(admin, "password123")).statusCode());
        assertEquals(400, change(administrator, "/api/admin/users/" + memberId, "PUT", "{\"status\":\"ACTIVE\",\"roles\":[\"ACCOUNTANT\"]}").statusCode());
        assertEquals(200, get(administrator, "/api/admin/users").statusCode());
        assertFalse(get(administrator, "/api/admin/users").body().contains("password"));
        assertEquals(400, change(administrator, "/api/admin/users/" + adminId, "PUT", "{\"status\":\"LOCKED\",\"roles\":[\"ADMIN\"]}").statusCode());
        assertEquals(200, change(administrator, "/api/admin/users/" + memberId, "PUT", "{\"status\":\"LOCKED\",\"roles\":[\"MANAGER\"]}").statusCode());
        assertEquals(401, get(manager, "/api/account/me").statusCode());
        assertEquals(401, change(manager, "/api/auth/login", "POST", login(member, "password123")).statusCode());
        assertEquals(200, change(administrator, "/api/admin/users/" + memberId, "PUT", "{\"status\":\"ACTIVE\",\"roles\":[\"MANAGER\"]}").statusCode());
        assertEquals(200, change(manager, "/api/auth/login", "POST", login(member, "password123")).statusCode());
        assertEquals(200, change(secondSession, "/api/auth/login", "POST", login(member, "password123")).statusCode());
        assertEquals(200, change(manager, "/api/account/password", "POST", "{\"currentPassword\":\"password123\",\"newPassword\":\"newpassword123\"}").statusCode());
        assertEquals(401, get(manager, "/api/account/me").statusCode());
        assertEquals(401, get(secondSession, "/api/account/me").statusCode());
        assertEquals(200, change(manager, "/api/auth/login", "POST", login(member, "newpassword123")).statusCode());
        assertEquals(200, change(manager, "/api/auth/logout", "POST", "{}").statusCode());
        assertEquals(401, get(manager, "/api/account/me").statusCode());
    }
}
