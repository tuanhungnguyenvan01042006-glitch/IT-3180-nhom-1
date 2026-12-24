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
        String[] locations = {"classpath:db/migration", "classpath:db/apartments"};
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
        try (var c = pool.getConnection(); var s = c.createStatement()) {
            s.execute("INSERT INTO users(username,full_name,password_hash,status) VALUES ('upgrade_account','Upgrade marker','preserved-hash','PENDING')");
        }
        Flyway.configure().dataSource(pool).locations(locations).target("4").load().migrate();
        try (var c = pool.getConnection(); var s = c.createStatement()) {
            s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('UPGRADE-APARTMENT',6,75.50,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
        }
        assertEquals(3, Flyway.configure().dataSource(pool).locations(locations).target("7").load().migrate().migrationsExecuted);
        try (var c = pool.getConnection(); var s = c.createStatement()) {
            s.execute("INSERT INTO households(code,apartment_id,status,created_at,updated_at) SELECT 'PRE-V8-HH',id,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM apartments WHERE code='UPGRADE-APARTMENT'");
            s.execute("INSERT INTO residents(household_id,full_name,date_of_birth,gender,identity_number,relationship,status,created_at,updated_at) SELECT id,'Pre V8 resident','1990-01-01','OTHER','000000000099','OTHER','ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM households WHERE code='PRE-V8-HH'");
        }
        assertEquals(1, Flyway.configure().dataSource(pool).locations(locations).target("8").load().migrate().migrationsExecuted);
        try (var c = pool.getConnection(); var s = c.createStatement()) {
            s.execute("INSERT INTO residence_records(resident_id,household_id,type,start_date,created_at,updated_at) SELECT r.id,r.household_id,'TEMPORARY_STAY','2026-01-01',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM residents r WHERE identity_number='000000000099'");
        }
        assertEquals(1, Flyway.configure().dataSource(pool).locations(locations).target("9").load().migrate().migrationsExecuted);
        assertEquals(4, Flyway.configure().dataSource(pool).locations(locations).target("13").load().migrate().migrationsExecuted);
        assertEquals(6, Flyway.configure().dataSource(pool).locations(locations).target("19").load().migrate().migrationsExecuted);
        var flyway = Flyway.configure().dataSource(pool).locations(locations).load();
        assertEquals(10, flyway.migrate().migrationsExecuted);
        assertEquals("29", flyway.info().current().getVersion().getVersion());
        flyway.validate();
        assertEquals(0, flyway.migrate().migrationsExecuted);
        try (var c = DriverManager.getConnection(url,user,password); var s = c.createStatement()) {
            try (var rs = s.executeQuery("SELECT r.full_name,rr.end_date FROM residents r JOIN residence_records rr ON rr.resident_id=r.id WHERE identity_number='000000000099'")) {
                assertTrue(rs.next()); assertEquals("Pre V8 resident", rs.getString(1)); assertNull(rs.getDate(2));
            }
            try (var rs = s.executeQuery("""
                    SELECT status,password_hash,auth_version,phone_number,login_attempt_count,login_window_expires_at
                    FROM users WHERE username='upgrade_account'
                    """)) {
                assertTrue(rs.next()); assertEquals("PENDING",rs.getString(1));
                assertEquals("preserved-hash",rs.getString(2)); assertEquals(0,rs.getLong(3)); assertNull(rs.getString(4));
                assertEquals(0, rs.getInt(5)); assertNull(rs.getTimestamp(6));
            }
            try (var rs = s.executeQuery("SELECT area FROM apartments WHERE code='UPGRADE-APARTMENT'")) {
                assertTrue(rs.next()); assertEquals(new java.math.BigDecimal("75.50"),rs.getBigDecimal(1));
            }
            try (var rs = s.executeQuery("SELECT note FROM upgrade_marker WHERE id=91")) {
                assertTrue(rs.next()); assertEquals("preserve-before-v4", rs.getString(1));
            }
            s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('HOUSEHOLD-PARENT',6,75.50,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            s.execute("INSERT INTO households(code,apartment_id,status,created_at,updated_at) SELECT 'SCHEMA-HOUSEHOLD', id, 'DRAFT', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM apartments WHERE code='HOUSEHOLD-PARENT'");
            s.execute("INSERT INTO households(code,apartment_id,status,created_at,updated_at) SELECT 'SCHEMA-HOUSEHOLD-2', id, 'DRAFT', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM apartments WHERE code='HOUSEHOLD-PARENT'");
            assertThrows(SQLException.class, () -> s.execute("INSERT INTO households(code,apartment_id,status,created_at,updated_at) VALUES ('ORPHAN-HOUSEHOLD',987654321,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)"));
            assertThrows(SQLException.class, () -> s.execute("INSERT INTO households(code,apartment_id,status,created_at,updated_at) SELECT 'SCHEMA-HOUSEHOLD', id, 'DRAFT', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP FROM apartments WHERE code='HOUSEHOLD-PARENT'"));
            assertThrows(SQLException.class, () -> s.execute("INSERT INTO households(code,apartment_id,status,created_at,updated_at,started_on) SELECT 'INVALID-ACTIVE',id,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP,CURRENT_DATE FROM apartments WHERE code='HOUSEHOLD-PARENT'"));
            long firstHouseholdId;
            long secondHouseholdId;
            try (var rs = s.executeQuery("SELECT id, code FROM households WHERE code LIKE 'SCHEMA-HOUSEHOLD%' ORDER BY code")) {
                assertTrue(rs.next()); firstHouseholdId = rs.getLong("id");
                assertTrue(rs.next()); secondHouseholdId = rs.getLong("id");
            }
            long residentId;
            try (var statement = c.prepareStatement("INSERT INTO residents(household_id,full_name,date_of_birth,gender,relationship,status,created_at,updated_at) VALUES (?, 'Nguyen Van A', '1990-01-01', 'UNSPECIFIED', 'OTHER', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)", Statement.RETURN_GENERATED_KEYS)) {
                statement.setLong(1, firstHouseholdId); statement.executeUpdate();
                try (var keys = statement.getGeneratedKeys()) { assertTrue(keys.next()); residentId = keys.getLong(1); }
            }
            try (var statement = c.prepareStatement("UPDATE households SET head_resident_id=? WHERE id=?")) {
                statement.setLong(1, residentId); statement.setLong(2, secondHouseholdId);
                assertThrows(SQLException.class, statement::executeUpdate);
            }
            try (var statement = c.prepareStatement("UPDATE households SET head_resident_id=?, status='ACTIVE', started_on=CURRENT_DATE WHERE id=?")) {
                statement.setLong(1, residentId); statement.setLong(2, firstHouseholdId);
                assertEquals(1, statement.executeUpdate());
            }
            try (var statement = c.prepareStatement("DELETE FROM residents WHERE id=?")) {
                statement.setLong(1, residentId);
                assertThrows(SQLException.class, statement::executeUpdate);
            }
            s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('SCHEMA-01',6,75.50,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            assertThrows(SQLException.class, () -> s.execute("INSERT INTO apartments(code,floor,area,status,created_at,updated_at) VALUES ('SCHEMA-01',6,40,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET area=0 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET area=-1 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET floor=0 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET floor=101 WHERE code='SCHEMA-01'"));
            assertThrows(SQLException.class, () -> s.execute("UPDATE apartments SET status='UNKNOWN' WHERE code='SCHEMA-01'"));
        }
        }
    }
}
