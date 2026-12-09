package vn.bluemoon.resident;

import java.time.LocalDate;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import vn.bluemoon.resident.repository.ResidentRepository;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}",
    "spring.flyway.locations=classpath:db/migration,classpath:db/sprint1-fixture,classpath:db/apartments",
    "bluemoon.apartments.data-enabled=true",
    "bluemoon.apartments.api-enabled=true",
    "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
@Import(ApartmentTestSupport.class)
class HouseholdApiTests {
    @LocalServerPort int port;
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdRepository households;
    @Autowired ResidentRepository residents;
    private final JsonMapper json = JsonMapper.builder().build();
    private long apartmentNumber;

    private Apartment apartment() {
        return apartments.saveAndFlush(new Apartment("HH-API-" + (++apartmentNumber) + "-" + System.nanoTime(),
                (short) 2, new java.math.BigDecimal("75.50")));
    }

    private String createHousehold(Apartment apartment, String code) throws Exception {
        var response = send(port, "POST", "/api/households",
                "{\"code\":\"" + code + "\",\"apartmentId\":\"" + apartment.getId() + "\"}", "write");
        assertEquals(201, response.statusCode(), response.body());
        return json.readTree(response.body()).get("id").asString();
    }

    private String createResident(String householdId, String name, String relationship) throws Exception {
        var response = send(port, "POST", "/api/residents",
                "{\"householdId\":\"" + householdId + "\",\"fullName\":\"" + name
                        + "\",\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\","
                        + "\"relationship\":\"" + relationship + "\"}", "write");
        assertEquals(201, response.statusCode(), response.body());
        return json.readTree(response.body()).get("id").asString();
    }

    private java.net.http.HttpResponse<String> activate(String householdId, String headResidentId) throws Exception {
        return send(port, "POST", "/api/households/" + householdId + "/activate",
                "{\"headResidentId\":\"" + headResidentId + "\",\"startedOn\":\""
                        + LocalDate.now() + "\",\"version\":0}", "write");
    }

    @Test
    void activatesDraftAndSynchronizesHeadRelationAtomically() throws Exception {
        Apartment apartment = apartment();
        String householdId = createHousehold(apartment, "HH-ACTIVATE");
        String headId = createResident(householdId, "Resident One", "SPOUSE");
        createResident(householdId, "Resident Two", "CHILD");

        var response = activate(householdId, headId);
        assertEquals(200, response.statusCode(), response.body());
        var household = json.readTree(response.body());
        assertEquals("ACTIVE", household.get("status").asString());
        assertEquals(headId, household.get("headResidentId").asString());
        assertEquals(LocalDate.now().toString(), household.get("startedOn").asString());
        assertEquals(Resident.Relationship.HEAD,
                residents.findById(Long.parseLong(headId)).orElseThrow().getRelationship());
    }

    @Test
    void activationRejectsMissingForeignAndInactiveHeadsWithoutChangingDraft() throws Exception {
        Apartment apartment = apartment();
        String householdId = createHousehold(apartment, "HH-ACTIVATE-INVALID");
        String headId = createResident(householdId, "Resident One", "OTHER");
        String otherHouseholdId = createHousehold(apartment(), "HH-ACTIVATE-OTHER");
        String foreignHeadId = createResident(otherHouseholdId, "Resident Two", "OTHER");
        String inactiveHeadId = createResident(householdId, "Resident Three", "OTHER");
        assertEquals(204, send(port, "DELETE", "/api/residents/" + inactiveHeadId
                + "?expectedVersion=0", null, "write").statusCode());

        assertEquals(400, send(port, "POST", "/api/households/" + householdId + "/activate",
                "{}", "write").statusCode());
        assertEquals(404, activate(householdId, "9223372036854775807").statusCode());
        assertEquals(409, activate(householdId, foreignHeadId).statusCode());
        assertEquals(409, activate(householdId, inactiveHeadId).statusCode());
        var draft = households.findById(Long.parseLong(householdId)).orElseThrow();
        assertEquals(Household.Status.DRAFT, draft.getStatus());
        assertNull(draft.getHeadResidentId());
        assertEquals(Resident.Relationship.OTHER,
                residents.findById(Long.parseLong(headId)).orElseThrow().getRelationship());
    }

    @Test
    void concurrentActivationsForOneApartmentAllowOnlyOneActiveHousehold() throws Exception {
        Apartment apartment = apartment();
        String firstHouseholdId = createHousehold(apartment, "HH-RACE-ONE");
        String secondHouseholdId = createHousehold(apartment, "HH-RACE-TWO");
        String firstHeadId = createResident(firstHouseholdId, "Resident One", "OTHER");
        String secondHeadId = createResident(secondHouseholdId, "Resident Two", "OTHER");
        CountDownLatch start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var first = executor.submit(() -> {
                start.await();
                return activate(firstHouseholdId, firstHeadId);
            });
            var second = executor.submit(() -> {
                start.await();
                return activate(secondHouseholdId, secondHeadId);
            });
            start.countDown();
            var firstResponse = first.get(20, TimeUnit.SECONDS);
            var secondResponse = second.get(20, TimeUnit.SECONDS);
            assertTrue((firstResponse.statusCode() == 200 && secondResponse.statusCode() == 409)
                    || (firstResponse.statusCode() == 409 && secondResponse.statusCode() == 200),
                    firstResponse.statusCode() + " / " + secondResponse.statusCode());
        } finally {
            executor.shutdownNow();
        }
        assertEquals(1, households.findAll().stream()
                .filter(h -> h.getApartmentId().equals(apartment.getId()))
                .filter(h -> h.getStatus() == Household.Status.ACTIVE).count());
    }

    @Test
    void createsReadsUpdatesAndDeactivatesDraftWithoutChangingIdentity() throws Exception {
        Apartment apartment = apartment();
        String id = createHousehold(apartment, "hh-api-crud");
        String path = "/api/households/" + id;

        var created = json.readTree(send(port, "GET", path, null, "read").body());
        assertEquals("HH-API-CRUD", created.get("code").asString());
        assertEquals("DRAFT", created.get("status").asString());
        assertTrue(created.get("headResidentId").isNull());

        Apartment newApartment = apartment();
        var update = send(port, "PUT", path, "{\"apartmentId\":\"" + newApartment.getId()
                + "\",\"note\":\"Ghi chú\",\"version\":0}", "write");
        assertEquals(200, update.statusCode(), update.body());
        assertEquals("Ghi chú", json.readTree(update.body()).get("note").asString());
        assertEquals(newApartment.getId().toString(), json.readTree(update.body()).get("apartmentId").asString());
        assertEquals(400, send(port, "PUT", path,
                "{\"code\":\"CHANGED\",\"version\":1}", "write").statusCode());
        assertEquals(204, send(port, "DELETE", path + "?expectedVersion=1", null, "write").statusCode());
        assertEquals("INACTIVE", json.readTree(send(port, "GET", path, null, "read").body()).get("status").asString());
    }

    @Test
    void rejectsDuplicateCodeAndMissingOrInactiveApartment() throws Exception {
        Apartment apartment = apartment();
        createHousehold(apartment, "HH-DUPLICATE");
        assertEquals(409, send(port, "POST", "/api/households",
                "{\"code\":\"hh-duplicate\",\"apartmentId\":\"" + apartment.getId() + "\"}", "write").statusCode());
        assertEquals(404, send(port, "POST", "/api/households",
                "{\"code\":\"HH-ORPHAN\",\"apartmentId\":\"9223372036854775807\"}", "write").statusCode());
        var invalid = send(port, "POST", "/api/households",
                "{\"code\":\"HH-BAD\",\"apartmentId\":12}", "write");
        assertEquals(400, invalid.statusCode());
        assertTrue(invalid.body().contains("\"field\":\"apartmentId\""));
    }

    @Test
    void apartmentCannotBeDeactivatedWhileDraftHouseholdUsesIt() throws Exception {
        Apartment apartment = apartment();
        createHousehold(apartment, "HH-APARTMENT-USE");
        assertEquals(409, send(port, "DELETE", "/api/apartments/" + apartment.getId() + "?expectedVersion=0",
                null, "write").statusCode());
        assertEquals("ACTIVE", apartments.findById(apartment.getId()).orElseThrow().getStatus().name());
    }

    @Test
    void householdCannotBeDeactivatedWhileAnActiveResidentExists() throws Exception {
        Apartment apartment = apartment();
        String householdId = createHousehold(apartment, "HH-HAS-RESIDENT");
        var household = households.findById(Long.parseLong(householdId)).orElseThrow();
        var resident = send(port, "POST", "/api/residents",
                "{\"householdId\":\"" + householdId + "\",\"fullName\":\"Nguyen Van A\","
                        + "\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\",\"relationship\":\"OTHER\"}", "write");
        assertEquals(201, resident.statusCode(), resident.body());
        assertEquals(409, send(port, "DELETE", "/api/households/" + householdId
                + "?expectedVersion=" + household.getVersion(), null, "write").statusCode());
    }

    @Test
    void accessIsCheckedBeforeInvalidBodyAndUnknownIds() throws Exception {
        assertEquals(401, send(port, "POST", "/api/households", "{", null).statusCode());
        assertEquals(403, send(port, "POST", "/api/households", "{}", "read").statusCode());
        assertEquals(401, send(port, "GET", "/api/households/9223372036854775807", null, null).statusCode());
        assertEquals(404, send(port, "GET", "/api/households/9223372036854775807", null, "read").statusCode());
    }
}
