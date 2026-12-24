package vn.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class AccountMigrationTests {
    @Test
    void convertsExistingAccountantsWithoutDuplicatingManagerAndRevokesSessions() throws Exception {
        String url = System.getenv().getOrDefault("ROLE_UPGRADE_DB_URL", "jdbc:h2:mem:role_upgrade;MODE=MySQL;DB_CLOSE_DELAY=-1");
        String user = System.getenv().getOrDefault("TEST_DB_USERNAME", "sa");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        var db = new org.springframework.jdbc.datasource.SingleConnectionDataSource(url, user, password, true);
        var config = Flyway.configure().locations("classpath:db/migration", "classpath:db/apartments").dataSource(db);
        config.target("12").load().migrate();
        var jdbc = new org.springframework.jdbc.core.JdbcTemplate(db);
        jdbc.update("INSERT INTO users(username,full_name,password_hash,status,auth_version) VALUES ('legacy','Legacy','hash','ACTIVE',5),('both','Both','hash','ACTIVE',8)");
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username IN ('legacy','both') AND r.name='ACCOUNTANT'");
        jdbc.update("INSERT INTO user_roles(user_id,role_id) SELECT u.id,r.id FROM users u CROSS JOIN roles r WHERE u.username='both' AND r.name='MANAGER'");
        Flyway.configure().locations("classpath:db/migration", "classpath:db/apartments").dataSource(db).load().migrate();
        assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM roles WHERE name='ACCOUNTANT'", Integer.class));
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM user_roles ur JOIN roles r ON r.id=ur.role_id WHERE r.name='MANAGER'", Integer.class));
        assertEquals(6, jdbc.queryForObject("SELECT auth_version FROM users WHERE username='legacy'", Long.class));
        assertEquals(9, jdbc.queryForObject("SELECT auth_version FROM users WHERE username='both'", Long.class));
        db.destroy();
    }
    @Test
    void upgradesRegisteredAccountsFromVersionTwo() throws Exception {
        String url = System.getenv().getOrDefault("ACCOUNT_V2_MIGRATION_DB_URL", "jdbc:h2:mem:migration_v2;MODE=MySQL;DB_CLOSE_DELAY=-1");
        String user = System.getenv().getOrDefault("TEST_DB_USERNAME", "sa");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        var dataSource = new org.springframework.jdbc.datasource.SingleConnectionDataSource(url, user, password, true);
        Flyway.configure().locations("classpath:db/migration", "classpath:db/apartments").dataSource(dataSource).target("2").load().migrate();
        try (var connection = dataSource.getConnection(); var sql = connection.createStatement()) {
            sql.execute("INSERT INTO users(username, full_name, password_hash, status) VALUES ('existing', 'Existing', 'hash', 'PENDING')");
        }
        Flyway.configure().locations("classpath:db/migration", "classpath:db/apartments").dataSource(dataSource).load().migrate();
        try (var connection = dataSource.getConnection(); var sql = connection.createStatement();
             var rows = sql.executeQuery("""
                     SELECT status, auth_version, phone_number, login_attempt_count, login_window_generation, login_window_expires_at
                     FROM users WHERE username = 'existing'
                     """)) {
            rows.next();
            assertEquals("PENDING", rows.getString(1));
            assertEquals(0, rows.getLong(2));
            assertNull(rows.getString(3));
            assertEquals(0, rows.getInt(4));
            assertEquals(0, rows.getLong(5));
            assertNull(rows.getTimestamp(6));
        }
        dataSource.destroy();
    }
    @Test
    void upgradesBaselineWithoutLosingExistingData() throws Exception {
        String url = System.getenv().getOrDefault("ACCOUNT_BASELINE_MIGRATION_DB_URL", "jdbc:h2:mem:migration;MODE=MySQL;DB_CLOSE_DELAY=-1");
        String user = System.getenv().getOrDefault("TEST_DB_USERNAME", "sa");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        Flyway.configure().locations("classpath:db/migration", "classpath:db/apartments").dataSource(url, user, password).target("1").load().migrate();
        try (var connection = DriverManager.getConnection(url, user, password); var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE existing_data (id INT PRIMARY KEY)");
            sql.execute("INSERT INTO existing_data VALUES (42)");
        }
        Flyway.configure().locations("classpath:db/migration", "classpath:db/apartments").dataSource(url, user, password).target("28").load().migrate();
        var upgrade = Flyway.configure().locations("classpath:db/migration", "classpath:db/apartments").dataSource(url, user, password).load();
        assertEquals(5, upgrade.migrate().migrationsExecuted);
        assertEquals("33", upgrade.info().current().getVersion().getVersion());
        try (var connection = DriverManager.getConnection(url, user, password); var sql = connection.createStatement();
             var rows = sql.executeQuery("SELECT id FROM existing_data")) {
            rows.next();
            assertEquals(42, rows.getInt(1));
        }
    }
}
