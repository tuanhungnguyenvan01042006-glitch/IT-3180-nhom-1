package vn.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountMigrationTests {
    @Test
    void upgradesRegisteredAccountsFromVersionTwo() throws Exception {
        String url = System.getenv().getOrDefault("ACCOUNT_V2_MIGRATION_DB_URL", "jdbc:h2:mem:migration_v2;MODE=MySQL;DB_CLOSE_DELAY=-1");
        String user = System.getenv().getOrDefault("TEST_DB_USERNAME", "sa");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        var dataSource = new org.springframework.jdbc.datasource.SingleConnectionDataSource(url, user, password, true);
        Flyway.configure().dataSource(dataSource).target("2").load().migrate();
        try (var connection = dataSource.getConnection(); var sql = connection.createStatement()) {
            sql.execute("INSERT INTO users(username, full_name, password_hash, status) VALUES ('existing', 'Existing', 'hash', 'PENDING')");
        }
        Flyway.configure().dataSource(dataSource).load().migrate();
        try (var connection = dataSource.getConnection(); var sql = connection.createStatement();
             var rows = sql.executeQuery("SELECT status, auth_version FROM users WHERE username = 'existing'")) {
            rows.next();
            assertEquals("PENDING", rows.getString(1));
            assertEquals(0, rows.getLong(2));
        }
        dataSource.destroy();
    }
    @Test
    void upgradesBaselineWithoutLosingExistingData() throws Exception {
        String url = System.getenv().getOrDefault("ACCOUNT_BASELINE_MIGRATION_DB_URL", "jdbc:h2:mem:migration;MODE=MySQL;DB_CLOSE_DELAY=-1");
        String user = System.getenv().getOrDefault("TEST_DB_USERNAME", "sa");
        String password = System.getenv().getOrDefault("TEST_DB_PASSWORD", "");
        Flyway.configure().dataSource(url, user, password).target("1").load().migrate();
        try (var connection = DriverManager.getConnection(url, user, password); var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE existing_data (id INT PRIMARY KEY)");
            sql.execute("INSERT INTO existing_data VALUES (42)");
        }
        Flyway.configure().dataSource(url, user, password).load().migrate();
        try (var connection = DriverManager.getConnection(url, user, password); var sql = connection.createStatement();
             var rows = sql.executeQuery("SELECT id FROM existing_data")) {
            rows.next();
            assertEquals(42, rows.getInt(1));
        }
    }
}
