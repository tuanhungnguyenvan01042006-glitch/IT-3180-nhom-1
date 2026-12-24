package vn.bluemoon.resident;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import static org.junit.jupiter.api.Assertions.*;

class ApartmentMigrationGuardTests {
    @Test void refusesInvalidLegacyApartmentsBeforeChangingSchema() throws Exception {
        String url = System.getenv().getOrDefault("APARTMENT_GUARD_DB_URL", "jdbc:h2:mem:apartment_legacy_guard;MODE=MySQL;DB_CLOSE_DELAY=-1");
        var db = new SingleConnectionDataSource(url, System.getenv().getOrDefault("APARTMENTS_TEST_DB_USERNAME", "sa"),
                System.getenv().getOrDefault("APARTMENTS_TEST_DB_PASSWORD", ""), true);
        try {
            var config = Flyway.configure().dataSource(db).locations("classpath:db/migration", "classpath:db/apartments");
            config.target("10").load().migrate();
            try (var c = db.getConnection(); var s = c.createStatement()) {
                s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('LEGACY',1,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            }
            assertThrows(Exception.class, () -> Flyway.configure().dataSource(db).locations("classpath:db/migration", "classpath:db/apartments").load().migrate());
            try (var c = db.getConnection(); var s = c.createStatement(); var rows = s.executeQuery("SELECT floor FROM apartments WHERE code='LEGACY'")) {
                assertTrue(rows.next()); assertEquals(1, rows.getInt(1));
                try (var columns = s.executeQuery("SELECT * FROM apartments WHERE 1=0")) {
                    var metadata = columns.getMetaData();
                    for (int i = 1; i <= metadata.getColumnCount(); i++)
                        assertNotEquals("apartment_number", metadata.getColumnName(i).toLowerCase(java.util.Locale.ROOT));
                }
            }
        } finally { db.destroy(); }
    }
}
