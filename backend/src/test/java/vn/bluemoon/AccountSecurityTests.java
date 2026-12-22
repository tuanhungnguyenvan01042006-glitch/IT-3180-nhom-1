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
@TestPropertySource(properties = {
    "spring.datasource.url=${TEST_DB_URL:jdbc:h2:mem:bluemoon;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${TEST_DB_PASSWORD:}",
    "server.servlet.session.cookie.secure=false"
})
class AccountSecurityTests {
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    String path(String endpoint) { return "http://localhost:" + port + endpoint; }
    HttpClient client() { return HttpClient.newBuilder().cookieHandler(new CookieManager()).build(); }
    HttpResponse<String> get(HttpClient client, String endpoint) throws Exception { return client.send(HttpRequest.newBuilder(URI.create(path(endpoint))).build(), HttpResponse.BodyHandlers.ofString()); }
    String csrfToken(HttpClient client) throws Exception {
        return get(client, "/api/auth/csrf").body().replaceAll(".*\\\"token\\\":\\\"([^\\\"]+)\\\".*", "$1");
    }
    HttpResponse<String> change(HttpClient client, String endpoint, String method, String body) throws Exception {
        return changeWithToken(client, endpoint, method, body, csrfToken(client));
    }
    HttpResponse<String> changeWithToken(HttpClient client, String endpoint, String method, String body, String token) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(path(endpoint))).header("Content-Type", "application/json")
                .header("X-CSRF-TOKEN", token).method(method, HttpRequest.BodyPublishers.ofString(body)).build(),
                HttpResponse.BodyHandlers.ofString());
    }
    HttpResponse<String> changeWithoutToken(HttpClient client, String endpoint, String method, String body) throws Exception {
        return client.send(HttpRequest.newBuilder(URI.create(path(endpoint))).header("Content-Type", "application/json")
                .method(method, HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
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
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class, id);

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
        assertEquals(hash, jdbc.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class, id));
        assertEquals(200, get(session, "/api/account/me").statusCode());
        assertEquals(200, change(client(), "/api/auth/login", "POST", login(name, "password123")).statusCode());
    }

    @Test void loginErrorsDoNotRevealWhetherThePhoneNumberExists() throws Exception {
        String existing = "enum" + UUID.randomUUID().toString().replace("-", "");
        String missing = "missing" + UUID.randomUUID().toString().replace("-", "");
        create(existing, "ACTIVE", "MANAGER");
        String unknownPhone = phone(missing);
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM users WHERE phone_number = ?",
                Integer.class, unknownPhone));

        var wrongPassword = change(client(), "/api/auth/login", "POST", login(existing, "incorrect"));
        var unknownAccount = change(client(), "/api/auth/login", "POST",
                "{\"phoneNumber\":\"" + unknownPhone + "\",\"password\":\"password123\"}");
        assertEquals(401, wrongPassword.statusCode());
        assertEquals(401, unknownAccount.statusCode());
        assertEquals(wrongPassword.body(), unknownAccount.body());
    }

    @Test void repeatedFailedLoginsAreThrottledOrLockTheAccount() throws Exception {
        String name = "brute" + UUID.randomUUID().toString().replace("-", "");
        long id = create(name, "ACTIVE", "MANAGER");
        HttpClient session = client();
        var statuses = new java.util.ArrayList<Integer>();
        for (int attempt = 0; attempt < 10; attempt++) {
            statuses.add(change(session, "/api/auth/login", "POST", login(name, "incorrect")).statusCode());
        }

        boolean throttled = statuses.stream().anyMatch(status -> status == 429 || status == 423);
        boolean locked = "LOCKED".equals(jdbc.queryForObject(
                "SELECT status FROM users WHERE id = ?", String.class, id));
        assertTrue(throttled || locked,
                "No throttling or account lockout after 10 failed logins; HTTP statuses: " + statuses);
        assertEquals(java.util.List.of(401, 401, 401, 401, 401, 429, 429, 429, 429, 429), statuses);
        var freshSession = client();
        assertEquals(429, change(freshSession, "/api/auth/login", "POST", login(name, "password123")).statusCode());
        assertEquals(401, get(freshSession, "/api/account/me").statusCode());
        assertFalse(locked, "Temporary throttling must preserve the account's administrative status");
    }

    @Test void privateAccountResponsesAreNotCacheableAndDoNotReturnCredentials() throws Exception {
        String name = "private" + UUID.randomUUID().toString().replace("-", "");
        long id = create(name, "ACTIVE", "ADMIN");
        String hash = jdbc.queryForObject("SELECT password_hash FROM users WHERE id = ?", String.class, id);
        var session = client();
        var login = change(session, "/api/auth/login", "POST", login(name, "password123"));
        var profile = get(session, "/api/account/me");
        var accountList = get(session, "/api/admin/users");
        var csrf = get(session, "/api/auth/csrf");
        for (var response : java.util.List.of(login, profile, accountList, csrf)) {
            assertEquals(200, response.statusCode());
            assertTrue(response.headers().firstValue("Cache-Control").orElse("").contains("no-store"));
            assertFalse(response.body().contains(hash));
            assertFalse(response.body().contains("password123"));
            assertFalse(response.body().contains("password_hash"));
        }
        assertTrue(profile.body().contains(phone(name)));
        assertFalse(accountList.body().contains(phone(name)));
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
        var successfulLogin = change(manager, "/api/auth/login", "POST", login(member, "password123"));
        assertEquals(200, successfulLogin.statusCode());
        String developmentCookie = successfulLogin.headers().allValues("Set-Cookie").stream()
                .filter(value -> value.startsWith("JSESSIONID=")).findFirst().orElseThrow();
        assertTrue(developmentCookie.contains("HttpOnly"), developmentCookie);
        assertTrue(developmentCookie.contains("SameSite=Lax"), developmentCookie);
        assertFalse(developmentCookie.toLowerCase(java.util.Locale.ROOT).contains("; secure"), developmentCookie);
        assertTrue(get(manager, "/api/account/me").body().contains("\"phone_number\":\"" + phone(member) + "\""));
        assertFalse(get(manager, "/api/account/me").body().contains(phone(admin)));
        String newSession = ((CookieManager) manager.cookieHandler().orElseThrow()).getCookieStore().getCookies().stream().filter(c -> c.getName().equals("JSESSIONID")).findFirst().orElseThrow().getValue();
        assertNotEquals(oldSession, newSession);
        var replay = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(path("/api/account/me")))
                .header("Cookie", "JSESSIONID=" + oldSession).build(), HttpResponse.BodyHandlers.ofString());
        assertEquals(401, replay.statusCode());
        assertEquals(200, change(secondSession, "/api/auth/login", "POST", login(member, "password123")).statusCode());
        assertEquals(403, get(manager, "/api/admin/users").statusCode());
        var memberBeforeDeniedAdminWrite = jdbc.queryForMap(
                "SELECT status, auth_version, full_name FROM users WHERE id = ?", memberId);
        var memberRolesBeforeDeniedAdminWrite = jdbc.queryForList(
                "SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ? ORDER BY r.name",
                String.class, memberId);
        assertEquals(403, change(manager, "/api/admin/users/" + memberId, "PUT", "{\"status\":\"ACTIVE\",\"roles\":[\"ADMIN\"]}").statusCode());
        assertEquals(memberBeforeDeniedAdminWrite, jdbc.queryForMap(
                "SELECT status, auth_version, full_name FROM users WHERE id = ?", memberId));
        assertEquals(memberRolesBeforeDeniedAdminWrite, jdbc.queryForList(
                "SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ? ORDER BY r.name",
                String.class, memberId));
        String originalProfileName = jdbc.queryForObject(
                "SELECT full_name FROM users WHERE id = ?", String.class, memberId);
        String passwordHashBeforeCsrfTests = jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE id = ?", String.class, memberId);
        long authVersionBeforeCsrfTests = jdbc.queryForObject(
                "SELECT auth_version FROM users WHERE id = ?", Long.class, memberId);
        String secondSessionToken = csrfToken(secondSession);
        assertNotEquals(csrfToken(manager), secondSessionToken);
        assertEquals(403, changeWithToken(manager, "/api/account/me", "PUT",
                "{\"fullName\":\"Cross-session CSRF\"}", secondSessionToken).statusCode());
        assertEquals(403, changeWithToken(manager, "/api/account/me", "PUT",
                "{\"fullName\":\"Forged CSRF\"}", "not-a-valid-token").statusCode());
        assertEquals(originalProfileName, jdbc.queryForObject(
                "SELECT full_name FROM users WHERE id = ?", String.class, memberId));
        assertEquals(403, changeWithoutToken(manager, "/api/auth/logout", "POST", "{}").statusCode());
        assertEquals(403, changeWithToken(manager, "/api/auth/logout", "POST", "{}", "stale-token").statusCode());
        assertEquals(403, changeWithoutToken(manager, "/api/account/password", "POST",
                "{\"currentPassword\":\"password123\",\"newPassword\":\"newpassword123\"}").statusCode());
        assertEquals(403, changeWithToken(manager, "/api/account/password", "POST",
                "{\"currentPassword\":\"password123\",\"newPassword\":\"newpassword123\"}", "stale-token").statusCode());
        assertEquals(200, get(manager, "/api/account/me").statusCode());
        assertEquals(passwordHashBeforeCsrfTests, jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE id = ?", String.class, memberId));
        assertEquals(authVersionBeforeCsrfTests, jdbc.queryForObject(
                "SELECT auth_version FROM users WHERE id = ?", Long.class, memberId));
        String memberNameBeforeMissingCsrf = jdbc.queryForObject(
                "SELECT full_name FROM users WHERE id = ?", String.class, memberId);
        assertEquals(403, manager.send(HttpRequest.newBuilder(URI.create(path("/api/account/me"))).header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString("{\"fullName\":\"CSRF\"}")).build(), HttpResponse.BodyHandlers.ofString()).statusCode());
        assertEquals(memberNameBeforeMissingCsrf, jdbc.queryForObject(
                "SELECT full_name FROM users WHERE id = ?", String.class, memberId));
        var updatedProfile = change(manager, "/api/account/me", "PUT", "{\"fullName\":\"New Name\"}");
        assertEquals(200, updatedProfile.statusCode());
        assertTrue(updatedProfile.body().contains("\"phone_number\":\"" + phone(member) + "\""));
        assertTrue(get(manager, "/api/account/me").body().contains("New Name"));
        assertFalse(get(manager, "/api/account/me").body().contains("password"));
        String memberHashBeforeWrongPassword = jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE id = ?", String.class, memberId);
        long memberVersionBeforeWrongPassword = jdbc.queryForObject(
                "SELECT auth_version FROM users WHERE id = ?", Long.class, memberId);
        assertEquals(400, change(manager, "/api/account/password", "POST", "{\"currentPassword\":\"incorrect\",\"newPassword\":\"newpassword123\"}").statusCode());
        assertEquals(memberHashBeforeWrongPassword, jdbc.queryForObject(
                "SELECT password_hash FROM users WHERE id = ?", String.class, memberId));
        assertEquals(memberVersionBeforeWrongPassword, jdbc.queryForObject(
                "SELECT auth_version FROM users WHERE id = ?", Long.class, memberId));
        assertEquals(200, change(administrator, "/api/auth/login", "POST", login(admin, "password123")).statusCode());
        var memberBeforeInvalidRoleUpdate = jdbc.queryForMap(
                "SELECT status, auth_version, full_name FROM users WHERE id = ?", memberId);
        var memberRolesBeforeInvalidRoleUpdate = jdbc.queryForList(
                "SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ? ORDER BY r.name",
                String.class, memberId);
        assertEquals(400, change(administrator, "/api/admin/users/" + memberId, "PUT", "{\"status\":\"ACTIVE\",\"roles\":[\"ACCOUNTANT\"]}").statusCode());
        assertEquals(memberBeforeInvalidRoleUpdate, jdbc.queryForMap(
                "SELECT status, auth_version, full_name FROM users WHERE id = ?", memberId));
        assertEquals(memberRolesBeforeInvalidRoleUpdate, jdbc.queryForList(
                "SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ? ORDER BY r.name",
                String.class, memberId));
        assertEquals(200, get(administrator, "/api/admin/users").statusCode());
        assertFalse(get(administrator, "/api/admin/users").body().contains("password"));
        var adminBeforeSelfLock = jdbc.queryForMap(
                "SELECT status, auth_version, full_name FROM users WHERE id = ?", adminId);
        var adminRolesBeforeSelfLock = jdbc.queryForList(
                "SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ? ORDER BY r.name",
                String.class, adminId);
        assertEquals(400, change(administrator, "/api/admin/users/" + adminId, "PUT", "{\"status\":\"LOCKED\",\"roles\":[\"ADMIN\"]}").statusCode());
        assertEquals(adminBeforeSelfLock, jdbc.queryForMap(
                "SELECT status, auth_version, full_name FROM users WHERE id = ?", adminId));
        assertEquals(adminRolesBeforeSelfLock, jdbc.queryForList(
                "SELECT r.name FROM roles r JOIN user_roles ur ON ur.role_id = r.id WHERE ur.user_id = ? ORDER BY r.name",
                String.class, adminId));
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
