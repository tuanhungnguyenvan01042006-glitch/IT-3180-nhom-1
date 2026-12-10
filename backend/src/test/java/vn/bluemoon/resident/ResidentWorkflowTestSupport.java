package vn.bluemoon.resident;

import java.net.http.HttpResponse;
import java.util.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("apartments")
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}"
})
@Import(ApartmentTestSupport.class)
abstract class ResidentWorkflowTestSupport {
    private java.net.http.HttpClient workflowManager;
    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired vn.bluemoon.resident.repository.HouseholdRepository fixtureHouseholds;
    final JsonMapper json = JsonMapper.builder().build();
    synchronized java.net.http.HttpClient manager() throws Exception {
        if (workflowManager == null) workflowManager = ApartmentTestSupport.account(port, "ACTIVE", "MANAGER");
        return workflowManager;
    }
    HttpResponse<String> change(String path, Object body, String key) throws Exception {
        return ApartmentTestSupport.request(manager(), port, "POST", path, json.writeValueAsString(body), true,
                key == null ? Map.of() : Map.of("Idempotency-Key", key));
    }
    Map<String, Long> versions(Collection<String> householdIds, Collection<String> residentIds) {
        Map<String, Long> result = new TreeMap<>();
        householdIds.forEach(id -> result.put("household:" + id, jdbc.queryForObject("SELECT version FROM households WHERE id=?", Long.class, id)));
        residentIds.forEach(id -> result.put("resident:" + id, jdbc.queryForObject("SELECT version FROM residents WHERE id=?", Long.class, id)));
        return result;
    }
    Map<String, Object> command(Map<String, Long> versions) {
        Map<String, Object> result = new HashMap<>();
        result.put("effectiveOn", java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString());
        result.put("reason", "Kiểm thử biến động"); result.put("expectedVersions", versions); return result;
    }
    HttpResponse<String> call(String method, String path, Object body) throws Exception {
        return send(port, method, path, body == null ? null : json.writeValueAsString(body), "write");
    }
    JsonNode ok(int status, String method, String path, Object body) throws Exception {
        var response = call(method, path, body);
        assertEquals(status, response.statusCode(), response.body());
        return response.body().isEmpty() ? null : json.readTree(response.body());
    }
    String apartment() throws Exception {
        return ok(201, "POST", "/api/apartments", Map.of("apartmentNumber", "WF-" + UUID.randomUUID().toString().substring(0, 18), "floor", 6, "area", "75.50")).get("id").asString();
    }
    String draft(String apartmentId) throws Exception {
        return fixtureHouseholds.saveAndFlush(new vn.bluemoon.resident.entity.Household(
                "WF-" + UUID.randomUUID().toString().substring(0, 18), Long.parseLong(apartmentId), null)).getId().toString();
    }
    String resident(String householdId) throws Exception {
        return ok(201, "POST", "/api/residents", Map.of("householdId", householdId, "fullName", "Workflow resident", "dateOfBirth", "1990-01-01", "gender", "OTHER", "relationship", "OTHER")).get("id").asString();
    }
    String[] activeHousehold(int count) throws Exception {
        String householdId = draft(apartment());
        String[] result = new String[count + 1]; result[0] = householdId;
        for (int i = 1; i <= count; i++) result[i] = resident(householdId);
        ok(200, "POST", "/api/households/" + householdId + "/activate", Map.of("headResidentId", result[1], "startedOn", "2026-01-01", "version", 0));
        return result;
    }
}
