package vn.bluemoon.resident;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import static org.junit.jupiter.api.Assertions.*;

class ApartmentMigrationGuardTests {
    @Test void refusesInvalidLegacyApartmentsBeforeChangingSchema() throws Exception {
        var db = new SingleConnectionDataSource("jdbc:h2:mem:apartment_legacy_guard;MODE=MySQL;DB_CLOSE_DELAY=-1", "sa", "", true);
        try {
            var config = Flyway.configure().dataSource(db).locations("classpath:db/migration", "classpath:db/apartments");
            config.target("10").load().migrate();
            try (var c = db.getConnection(); var s = c.createStatement()) {
                s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('LEGACY',1,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            }
            assertThrows(Exception.class, () -> Flyway.configure().dataSource(db).locations("classpath:db/migration", "classpath:db/apartments").load().migrate());
            try (var c = db.getConnection(); var s = c.createStatement(); var rows = s.executeQuery("SELECT floor FROM apartments WHERE code='LEGACY'")) {
                assertTrue(rows.next()); assertEquals(1, rows.getInt(1));
                try (var columns = c.getMetaData().getColumns(null, null, "APARTMENTS", "APARTMENT_NUMBER")) { assertFalse(columns.next()); }
            }
        } finally { db.destroy(); }
    }
}
