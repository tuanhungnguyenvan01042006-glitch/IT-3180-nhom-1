package vn.bluemoon.resident;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.entity.Household;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.repository.ApartmentRepository;
import vn.bluemoon.resident.repository.HouseholdRepository;
import vn.bluemoon.resident.repository.ResidentRepository;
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
class ResidentPersistenceTests {
    @Autowired ApartmentRepository apartments;
    @Autowired HouseholdRepository households;
    @Autowired ResidentRepository residents;

    private Household household() {
        Apartment apartment = apartments.saveAndFlush(new Apartment("RESIDENT-PARENT-" + System.nanoTime(),
                (short) 2, new java.math.BigDecimal("75.50")));
        return households.saveAndFlush(new Household("R-HH-" + System.nanoTime(),
                apartment.getId(), null));
    }

    private Resident resident(Household household, String identityNumber) {
        return new Resident(household.getId(), "Nguyen Van A", LocalDate.of(1990, 1, 1),
                Resident.Gender.UNSPECIFIED, identityNumber, Resident.Relationship.OTHER);
    }

    @Test
    void allowsMultipleResidentsWithoutOptionalIdentityNumber() {
        Household household = household();
        residents.saveAllAndFlush(List.of(resident(household, null), resident(household, null)));
        assertEquals(2, residents.countByHouseholdId(household.getId()));
    }

    @Test
    void databaseRejectsDuplicateIdentityNumber() {
        Household household = household();
        String identityNumber = String.format("%012d",
                Math.floorMod(System.nanoTime(), 1_000_000_000_000L));
        residents.saveAndFlush(resident(household, identityNumber));
        assertThrows(DataIntegrityViolationException.class,
                () -> residents.saveAndFlush(resident(household, identityNumber)));
    }

    @Test
    void databaseRejectsResidentWithoutHousehold() {
        assertThrows(DataIntegrityViolationException.class, () -> residents.saveAndFlush(
                new Resident(987654321, "Nguyen Van A", LocalDate.of(1990, 1, 1),
                        Resident.Gender.UNSPECIFIED, null, Resident.Relationship.OTHER)));
    }
}
