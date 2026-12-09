package vn.bluemoon.resident;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import tools.jackson.databind.json.JsonMapper;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}",
    "spring.flyway.locations=classpath:db/migration,classpath:db/apartments",
    "bluemoon.apartments.data-enabled=true",
    "bluemoon.apartments.api-enabled=true",
    "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
@Import(ApartmentTestSupport.class)
class ResidentApiTests {
    @LocalServerPort int port;
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdRepository households;
    private final JsonMapper json = JsonMapper.builder().build();

    private Household household() {
        Apartment apartment = apartments.saveAndFlush(new Apartment("RAPI-" + System.nanoTime(),
                (short) 2, new java.math.BigDecimal("75.50")));
        return households.saveAndFlush(new Household("RHH-" + System.nanoTime(), apartment.getId(), null));
    }

    private String createResident(Household household, String identityNumber, String relation) throws Exception {
        String identity = identityNumber == null ? "null" : "\"" + identityNumber + "\"";
        var response = send(port, "POST", "/api/residents",
                "{\"householdId\":\"" + household.getId()
                        + "\",\"fullName\":\" Nguyen Van A \",\"dateOfBirth\":\"1990-01-01\","
                        + "\"gender\":\"UNSPECIFIED\",\"identityNumber\":" + identity
                        + ",\"relationship\":\"" + relation + "\"}", "write");
        assertEquals(201, response.statusCode(), response.body());
        return json.readTree(response.body()).get("id").asString();
    }

    @Test
    void createsListsUpdatesAndDeactivatesWithoutExposingIdentityNumber() throws Exception {
        Household household = household();
        String id = createResident(household, "012345678901", "OTHER");
        String path = "/api/residents/" + id;

        var created = send(port, "GET", path, null, "read");
        assertEquals(200, created.statusCode());
        assertFalse(created.body().contains("012345678901"));
        assertEquals(household.getId().toString(), json.readTree(created.body()).get("householdId").asString());

        var list = send(port, "GET", "/api/residents?householdId=" + household.getId(), null, "read");
        assertEquals(200, list.statusCode());
        assertFalse(list.body().contains("012345678901"));

        var update = send(port, "PUT", path,
                "{\"fullName\":\"Nguyen Van B\",\"dateOfBirth\":\"1991-02-03\","
                        + "\"gender\":\"OTHER\",\"identityNumber\":\"012345678901\",\"version\":0}", "write");
        assertEquals(200, update.statusCode(), update.body());
        assertEquals("Nguyen Van B", json.readTree(update.body()).get("fullName").asString());
        assertEquals(400, send(port, "PUT", path,
                "{\"householdId\":\"" + (household.getId() + 1) + "\",\"fullName\":\"X\","
                        + "\"dateOfBirth\":\"1991-02-03\",\"gender\":\"OTHER\",\"version\":1}", "write").statusCode());
        assertEquals(200, send(port, "PUT", path,
                "{\"fullName\":\"Nguyen Van C\",\"dateOfBirth\":\"1991-02-03\",\"gender\":\"OTHER\",\"version\":1}", "write").statusCode());
        assertEquals(409, send(port, "POST", "/api/residents",
                "{\"householdId\":\"" + household.getId() + "\",\"fullName\":\"Duplicate\",\"dateOfBirth\":\"2000-01-01\",\"gender\":\"OTHER\",\"relationship\":\"OTHER\",\"identityNumber\":\"012345678901\"}", "write").statusCode());
        assertEquals(204, send(port, "DELETE", path + "?expectedVersion=2", null, "write").statusCode());
        assertEquals("INACTIVE", json.readTree(send(port, "GET", path, null, "read").body()).get("status").asString());
    }

    @Test
    void acceptsOptionalIdentityAndRejectsDuplicateOrInvalidPersonalData() throws Exception {
        Household household = household();
        createResident(household, null, "OTHER");
        createResident(household, "", "SPOUSE");
        createResident(household, "000000000001", "CHILD");
        var duplicate = send(port, "POST", "/api/residents",
                "{\"householdId\":\"" + household.getId() + "\",\"fullName\":\"A\","
                        + "\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\","
                        + "\"identityNumber\":\"000000000001\",\"relationship\":\"OTHER\"}", "write");
        assertEquals(409, duplicate.statusCode());
        assertTrue(duplicate.body().contains("DUPLICATE_IDENTITY"));

        for (String body : new String[] {
                "{\"householdId\":\"" + household.getId() + "\",\"fullName\":\"A\",\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\",\"identityNumber\":\"123\",\"relationship\":\"OTHER\"}",
                "{\"householdId\":\"" + household.getId() + "\",\"fullName\":\"A\",\"dateOfBirth\":\"2099-01-01\",\"gender\":\"OTHER\",\"relationship\":\"OTHER\"}",
                "{\"householdId\":\"" + household.getId() + "\",\"fullName\":\"A\",\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\",\"relationship\":\"HEAD\"}",
                "{\"householdId\":\"" + household.getId() + "\",\"fullName\":\"A\",\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\",\"relationship\":\"INVALID\"}"
        }) {
            var invalid = send(port, "POST", "/api/residents", body, "write");
            assertEquals(400, invalid.statusCode(), invalid.body());
        }
    }

    @Test
    void draftCannotHaveAHeadOrEditRelationshipThroughPersonalCrud() throws Exception {
        Household household = household();
        String headRequest = "{\"householdId\":\"" + household.getId()
                + "\",\"fullName\":\"A\",\"dateOfBirth\":\"1990-01-01\","
                + "\"gender\":\"OTHER\",\"relationship\":\"HEAD\"}";
        assertEquals(400, send(port, "POST", "/api/residents", headRequest, "write").statusCode());
        assertEquals(400, send(port, "POST", "/api/residents", headRequest, "write").statusCode());

        String residentId = createResident(household, null, "SPOUSE");
        var update = send(port, "PUT", "/api/residents/" + residentId,
                "{\"fullName\":\"A\",\"dateOfBirth\":\"1990-01-01\","
                        + "\"gender\":\"OTHER\",\"relationship\":\"CHILD\",\"version\":0}", "write");
        assertEquals(200, update.statusCode());
        assertEquals("CHILD", json.readTree(update.body()).get("relationship").asString());
        var selfAssignHead = send(port, "PUT", "/api/residents/" + residentId,
                "{\"fullName\":\"A\",\"dateOfBirth\":\"1990-01-01\","
                        + "\"gender\":\"OTHER\",\"relationship\":\"HEAD\",\"version\":1}", "write");
        assertEquals(400, selfAssignHead.statusCode());
        assertNull(households.findById(household.getId()).orElseThrow().getHeadResidentId());
    }

    @Test
    void rejectsUnknownHouseholdAndChecksAccessBeforeBindingBody() throws Exception {
        assertEquals(404, send(port, "POST", "/api/residents",
                "{\"householdId\":\"9223372036854775807\",\"fullName\":\"A\","
                        + "\"dateOfBirth\":\"1990-01-01\",\"gender\":\"OTHER\",\"relationship\":\"OTHER\"}", "write").statusCode());
        assertEquals(401, send(port, "POST", "/api/residents", "{", null).statusCode());
        assertEquals(401, send(port, "GET", "/api/residents?householdId=1", null, "locked").statusCode());
        assertEquals(400, send(port, "GET", "/api/residents?page=-1&householdId=1", null, "read").statusCode());
    }
}
