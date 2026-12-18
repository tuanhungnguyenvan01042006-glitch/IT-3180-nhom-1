package vn.bluemoon.resident;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import vn.bluemoon.resident.repository.ResidentRepository;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:officialhousehold;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}",
    "spring.flyway.locations=classpath:db/migration,classpath:db/apartments",
    "bluemoon.apartments.data-enabled=true", "bluemoon.apartments.api-enabled=true"
})
@Import(ApartmentTestSupport.class)
class OfficialHouseholdApiTests {
    @LocalServerPort int port;
    @Autowired ApartmentRepository apartments;
    @Autowired ResidentRepository residents;
    @Autowired HouseholdRepository households;
    private final JsonMapper json = JsonMapper.builder().build();

    @Test void createsHeadAndRejectsDuplicateOrMissingHead() throws Exception {
        Apartment apartment = apartments.saveAndFlush(new Apartment("OFFICIAL", null, (short) 6, new BigDecimal("75")));
        String base = "\"apartmentId\":\"" + apartment.getId() + "\"";
        assertEquals(400, send(port, "POST", "/api/households", "{" + base + "}", "write").statusCode());
        String withoutId = "\"head\":{\"fullName\":\"Chu ho\",\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\"}";
        assertEquals(400, send(port, "POST", "/api/households", "{" + base + "," + withoutId + "}", "write").statusCode());
        String identityNumber = String.format("%012d", Math.floorMod(System.nanoTime(), 1_000_000_000_000L));
        String head = "\"head\":{\"fullName\":\"Chu ho\",\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\",\"identityNumber\":\"" + identityNumber + "\"}";
        assertEquals(400, send(port, "POST", "/api/households", "{" + base + "," + head.replace(identityNumber, "123") + "}", "write").statusCode());
        var created = send(port, "POST", "/api/households", "{" + base + "," + head + "}", "write");
        assertEquals(201, created.statusCode(), created.body());
        var body = json.readTree(created.body());
        String generatedCode = body.get("code").asString();
        assertTrue(generatedCode.matches("H[0-9]{4,}"), generatedCode);
        assertEquals("ACTIVE", body.get("status").asString());
        assertEquals(Resident.Relationship.HEAD, residents.findById(Long.parseLong(body.get("headResidentId").asString())).orElseThrow().getRelationship());
        var conflict = send(port, "POST", "/api/households", "{" + base + "," + head + "}", "write");
        assertEquals(409, conflict.statusCode());
        assertTrue(conflict.body().contains(generatedCode), conflict.body());

        long householdId = Long.parseLong(body.get("id").asString());
        long headId = Long.parseLong(body.get("headResidentId").asString());
        Resident headResident = residents.findById(headId).orElseThrow();
        Resident child = residents.saveAndFlush(new Resident(householdId, "Thanh vien", java.time.LocalDate.of(2000, 1, 1),
                Resident.Gender.OTHER, null, Resident.Relationship.CHILD));
        var client = ApartmentTestSupport.account(port, "ACTIVE", "MANAGER");
        String date = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).toString();
        String payload = "{\"effectiveOn\":\"" + date + "\",\"reason\":\"Chuyen di\",\"expectedVersions\":{\"household:"
                + householdId + "\":" + households.findById(householdId).orElseThrow().getVersion() + ",\"resident:"
                + headId + "\":" + headResident.getVersion() + ",\"resident:" + child.getId() + "\":" + child.getVersion() + "}}";
        String key = java.util.UUID.randomUUID().toString();
        var viewer = ApartmentTestSupport.account(port, "ACTIVE", "VIEWER");
        assertEquals(403, ApartmentTestSupport.request(viewer, port, "POST", "/api/households/" + householdId + "/close", payload, true,
                java.util.Map.of("Idempotency-Key", java.util.UUID.randomUUID().toString())).statusCode());
        var closed = ApartmentTestSupport.request(client, port, "POST", "/api/households/" + householdId + "/close", payload, true,
                java.util.Map.of("Idempotency-Key", key));
        assertEquals(200, closed.statusCode(), closed.body());
        assertEquals(200, ApartmentTestSupport.request(client, port, "POST", "/api/households/" + householdId + "/close", payload, true,
                java.util.Map.of("Idempotency-Key", key)).statusCode());
        assertEquals(Household.Status.INACTIVE, households.findById(householdId).orElseThrow().getStatus());
        assertEquals(Resident.Status.INACTIVE, residents.findById(headId).orElseThrow().getStatus());
        assertEquals(Resident.Status.INACTIVE, residents.findById(child.getId()).orElseThrow().getStatus());
        assertEquals(409, send(port, "POST", "/api/households", "{" + base + "," + head + "}", "write").statusCode());
        String nextIdentityNumber = String.format("%012d", (Long.parseLong(identityNumber) + 1) % 1_000_000_000_000L);
        String nextHead = head.replace(identityNumber, nextIdentityNumber);
        var next = send(port, "POST", "/api/households", "{" + base + "," + nextHead + "}", "write");
        assertEquals(201, next.statusCode(), next.body());
        assertNotEquals(generatedCode, json.readTree(next.body()).get("code").asString());
        String nextCode = json.readTree(next.body()).get("code").asString();
        assertEquals("H" + String.format("%04d", Integer.parseInt(generatedCode.substring(1)) + 1), nextCode);
    }
}
