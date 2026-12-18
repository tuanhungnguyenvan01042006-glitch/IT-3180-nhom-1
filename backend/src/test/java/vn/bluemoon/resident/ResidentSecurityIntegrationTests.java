package vn.bluemoon.resident;

import java.net.http.HttpClient;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import vn.bluemoon.resident.repository.ResidentRepository;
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
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdRepository households;
    @Autowired ResidentRepository residents;
    private final JsonMapper json = JsonMapper.builder().build();

    @Test void realRolesProtectEveryResidentRouteBeforeBindingAndLeaveDataUnchanged() throws Exception {
        var manager = account(port, "ACTIVE", "MANAGER");
        var admin = account(port, "ACTIVE", "ADMIN");
        var viewer = account(port, "ACTIVE", "VIEWER");
        var anonymous = client();
        String suffix = UUID.randomUUID().toString().replace("-", "");
        var apartment = apartments.saveAndFlush(new Apartment("SEC-" + suffix.substring(0, 8), null, (short) 6,
                new java.math.BigDecimal("75.50")));
        var household = households.saveAndFlush(new Household("SH" + suffix.substring(0, 8), apartment.getId(), null));
        var resident = residents.saveAndFlush(new Resident(household.getId(), "Security Resident",
                LocalDate.of(1990, 1, 1), Resident.Gender.OTHER, null, Resident.Relationship.OTHER));
        String residentPath = "/api/residents/" + resident.getId();
        var residentBeforeDeniedMutation = jdbc.queryForMap(
                "SELECT full_name, household_id, relationship, status, version FROM residents WHERE id = ?",
                resident.getId());
        var householdBeforeDeniedMutation = jdbc.queryForMap(
                "SELECT status, head_resident_id, version FROM households WHERE id = ?", household.getId());
        String residentUpdate = "{\"fullName\":\"Unauthorized Change\",\"dateOfBirth\":\"1990-01-01\","
                + "\"gender\":\"OTHER\",\"version\":0}";
        String activateHousehold = "{\"headResidentId\":\"" + resident.getId()
                + "\",\"startedOn\":\"2026-01-01\",\"version\":0}";
        assertEquals(403, request(viewer, port, "PUT", residentPath, residentUpdate, true).statusCode());
        assertEquals(401, request(anonymous, port, "PUT", residentPath, residentUpdate, true).statusCode());
        assertEquals(403, request(viewer, port, "DELETE", residentPath + "?expectedVersion=0", null, true).statusCode());
        assertEquals(401, request(anonymous, port, "DELETE", residentPath + "?expectedVersion=0", null, true).statusCode());
        assertEquals(403, request(viewer, port, "POST", "/api/households/" + household.getId() + "/activate",
                activateHousehold, true).statusCode());
        assertEquals(residentBeforeDeniedMutation, jdbc.queryForMap(
                "SELECT full_name, household_id, relationship, status, version FROM residents WHERE id = ?",
                resident.getId()));
        assertEquals(householdBeforeDeniedMutation, jdbc.queryForMap(
                "SELECT status, head_resident_id, version FROM households WHERE id = ?", household.getId()));

        var tableCountsBefore = List.of(
                jdbc.queryForObject("SELECT COUNT(*) FROM apartments", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM households", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM residents", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM residence_records", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes", Long.class));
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
                assertEquals(403, request(viewer, port, method, path, "{", true).statusCode(), method + path);
                assertEquals(401, request(anonymous, port, method, path, "{", true).statusCode(), method + path);
            }
        }
        assertEquals(403, request(viewer, port, "POST", "/api/households/1/activate", "{", true).statusCode());
        var tableCountsAfter = List.of(
                jdbc.queryForObject("SELECT COUNT(*) FROM apartments", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM households", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM residents", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM residence_records", Long.class),
                jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes", Long.class));
        assertEquals(tableCountsBefore, tableCountsAfter);
    }

    @Test void lockedPendingRoleRevocationAndLogoutCannotReuseResidentAccess() throws Exception {
        for (String state : List.of("PENDING", "LOCKED")) {
            var rejected = account(port, state, "MANAGER");
            assertEquals(401, request(rejected, port, "GET", "/api/apartments", null, true).statusCode());
        }
        var administrator = account(port, "ACTIVE", "ADMIN");
        for (String update : List.of("{\"status\":\"LOCKED\",\"roles\":[\"MANAGER\"]}",
                "{\"status\":\"PENDING\",\"roles\":[]}",
                "{\"status\":\"ACTIVE\",\"roles\":[\"ADMIN\"]}")) {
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
