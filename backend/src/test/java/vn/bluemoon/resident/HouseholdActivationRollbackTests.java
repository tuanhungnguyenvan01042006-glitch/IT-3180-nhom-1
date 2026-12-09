package vn.bluemoon.resident;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.TestPropertySource;
import vn.bluemoon.resident.dto.HouseholdRequests;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import vn.bluemoon.resident.repository.ResidentRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.reset;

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
class HouseholdActivationRollbackTests {
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdRepository households;
    @Autowired ResidentRepository residents;
    @MockitoSpyBean HouseholdRepository householdSpy;
    @LocalServerPort int port;

    @Test
    void rollsBackHeadRelationWhenHouseholdWriteFails() throws Exception {
        Apartment apartment = apartments.saveAndFlush(new Apartment("HH-ROLLBACK-" + System.nanoTime(),
                (short) 2, new BigDecimal("75.50")));
        Household household = households.saveAndFlush(new Household("HH-RB-" + System.nanoTime(),
                apartment.getId(), null));
        Resident resident = residents.saveAndFlush(new Resident(household.getId(), "Resident",
                LocalDate.of(1990, 1, 1), Resident.Gender.OTHER, null, Resident.Relationship.OTHER));
        var activation = new HouseholdRequests.Activate(resident.getId(), LocalDate.now(), household.getVersion());

        doThrow(new IllegalStateException("test failure")).when(householdSpy).flush();
        try {
            var response = ApartmentTestSupport.send(port, "POST",
                    "/api/households/" + household.getId() + "/activate",
                    "{\"headResidentId\":\"" + resident.getId() + "\",\"startedOn\":\""
                            + activation.startedOn() + "\",\"version\":" + activation.version() + "}", "write");
            assertEquals(500, response.statusCode());
        } finally {
            reset(householdSpy);
        }

        assertEquals(Household.Status.DRAFT, households.findById(household.getId()).orElseThrow().getStatus());
        assertNull(households.findById(household.getId()).orElseThrow().getHeadResidentId());
        assertEquals(Resident.Relationship.OTHER,
                residents.findById(resident.getId()).orElseThrow().getRelationship());
    }
}
