package vn.bluemoon.resident;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;
import org.springframework.transaction.annotation.Transactional;
import vn.bluemoon.resident.entity.Apartment;
import vn.bluemoon.resident.repository.ApartmentRepository;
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
class ApartmentPersistenceTests {
    @Autowired ApartmentRepository repository;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Test void savesExactAreaAndStableIdentity() {
        var saved = repository.saveAndFlush(new Apartment("PERSIST-01", (short) 1, new BigDecimal("75.50")));
        assertNotNull(saved.getId());
        assertEquals(new BigDecimal("75.50"), saved.getArea());
        assertEquals(Apartment.Status.ACTIVE, saved.getStatus());
        assertNotNull(saved.getCreatedAt());
        assertEquals(0, saved.getVersion());
        var originalTime = saved.getCreatedAt();
        var id = saved.getId();
        entityManager.clear();
        var loaded = repository.findById(id).orElseThrow();
        assertEquals(new BigDecimal("75.50"),loaded.getArea());
        assertTrue(java.time.Duration.between(originalTime,loaded.getCreatedAt()).abs().toNanos() < 1000000,
                "UTC instant must survive DATETIME(6) round-trip within microsecond precision");
    }
    @Test void deactivationPreservesRowAndCode() {
        var saved = repository.saveAndFlush(new Apartment("PERSIST-02", (short) 100, new BigDecimal("0.01")));
        saved.deactivate(); repository.flush();
        assertEquals(Apartment.Status.INACTIVE, repository.findById(saved.getId()).orElseThrow().getStatus());
        assertTrue(repository.existsByCode("PERSIST-02"));
        assertEquals(1, saved.getVersion());
    }
}
