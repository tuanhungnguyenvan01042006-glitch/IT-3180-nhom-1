package vn.bluemoon.resident;

import java.sql.*;
import java.util.UUID;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ApartmentSchemaTests {
    @Test void createsAndUpgradesWithoutLosingExistingData() throws Exception {
        String url = System.getenv().getOrDefault("APARTMENTS_SCHEMA_DB_URL",
                "jdbc:h2:mem:schema-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        String user = System.getenv().getOrDefault("APARTMENTS_TEST_DB_USERNAME", "sa");
        String password = System.getenv().getOrDefault("APARTMENTS_TEST_DB_PASSWORD", "");
        String[] locations = {"classpath:db/migration", "classpath:db/sprint1-fixture", "classpath:db/apartments"};
        var poolConfig = new HikariConfig();
        poolConfig.setJdbcUrl(url); poolConfig.setUsername(user); poolConfig.setPassword(password);
        // Match the application's datasource lifecycle: H2 CHECK expressions retain the DDL session.
        try (var pool = new HikariDataSource(poolConfig)) {
        Flyway.configure().dataSource(pool).locations(locations).target("1").load().migrate();
        try (var c = DriverManager.getConnection(url,user,password); var s = c.createStatement()) {
            s.execute("CREATE TABLE upgrade_marker (id BIGINT PRIMARY KEY, note VARCHAR(40))");
            s.execute("INSERT INTO upgrade_marker VALUES (91, 'preserve-before-v4')");
        }
        Flyway.configure().dataSource(pool).locations(locations).target("3").load().migrate();
        var flyway = Flyway.configure().dataSource(pool).locations(locations).load();
        assertEquals(1, flyway.migrate().migrationsExecuted);
        flyway.validate();
        assertEquals(0, flyway.migrate().migrationsExecuted);
        try (var c = DriverManager.getConnection(url,user,password); var s = c.createStatement()) {
            try (var rs = s.executeQuery("SELECT note FROM upgrade_marker WHERE id=91")) {
                assertTrue(rs.next()); assertEquals("preserve-before-v4", rs.getString(1));
            }
            s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('SCHEMA-01',1,75.50,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            assertThrows(SQLException.class, () -> s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('SCHEMA-01',1,10,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET area=0 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET area=-1 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET floor=0 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET floor=101 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET status='UNKNOWN' WHERE code='SCHEMA-01'"));
        }
        }
    }
}
