package vn.bluemoon.resident;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@TestPropertySource(properties = {
    "spring.datasource.url=${APARTMENTS_TEST_DB_URL:jdbc:h2:mem:apartments;MODE=MySQL;DB_CLOSE_DELAY=-1}",
    "spring.datasource.username=${APARTMENTS_TEST_DB_USERNAME:sa}",
    "spring.datasource.password=${APARTMENTS_TEST_DB_PASSWORD:}",
    "spring.flyway.locations=classpath:db/migration,classpath:db/sprint1-fixture,classpath:db/apartments",
    "bluemoon.apartments.data-enabled=true",
    "spring.jpa.properties.hibernate.jdbc.time_zone=UTC"
})
@Transactional
class HouseholdPersistenceTests {
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdRepository households;

    @Test
    void draftHouseholdReferencesExistingApartmentAndHasNoHead() {
        var apartment = apartments.saveAndFlush(new Apartment("HOUSEHOLD-PARENT", (short) 2,
                new java.math.BigDecimal("75.50")));
        var household = households.saveAndFlush(new Household("HOUSEHOLD-01", apartment.getId(), null));

        assertEquals(Household.Status.DRAFT, household.getStatus());
        assertNull(household.getHeadResidentId());
        assertEquals(apartment.getId(), household.getApartmentId());
        assertNotNull(household.getCreatedAt());
        assertEquals(0, household.getVersion());
    }

    @Test
    void databaseRejectsMissingApartment() {
        assertThrows(DataIntegrityViolationException.class,
                () -> households.saveAndFlush(new Household("HOUSEHOLD-ORPHAN", 987654321, null)));
    }

    @Test
    void databaseRejectsDuplicateCode() {
        var apartment = apartments.saveAndFlush(new Apartment("HOUSEHOLD-DUP-PARENT", (short) 1,
                new java.math.BigDecimal("10.00")));
        households.saveAndFlush(new Household("HOUSEHOLD-DUP", apartment.getId(), null));
        assertThrows(DataIntegrityViolationException.class,
                () -> households.saveAndFlush(new Household("HOUSEHOLD-DUP", apartment.getId(), null)));
    }
}
