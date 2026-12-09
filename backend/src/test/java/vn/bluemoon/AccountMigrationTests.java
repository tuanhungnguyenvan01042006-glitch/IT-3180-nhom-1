package vn.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.*;

class AccountMigrationTests {
    @Test
    void upgradesRegisteredAccountsFromVersionTwo() throws Exception {
        String url = "jdbc:h2:mem:migration_v2;MODE=MySQL;DB_CLOSE_DELAY=-1";
        var dataSource = new org.springframework.jdbc.datasource.SingleConnectionDataSource(url, "sa", "", true);
        Flyway.configure().dataSource(dataSource).target("2").load().migrate();
        try (var connection = dataSource.getConnection(); var sql = connection.createStatement()) {
            sql.execute("INSERT INTO users(username, full_name, password_hash, status) VALUES ('existing', 'Existing', 'hash', 'PENDING')");
        }
        Flyway.configure().dataSource(dataSource).load().migrate();
        try (var connection = dataSource.getConnection(); var sql = connection.createStatement();
             var rows = sql.executeQuery("SELECT status, auth_version, phone_number FROM users WHERE username = 'existing'")) {
            rows.next();
            assertEquals("PENDING", rows.getString(1));
            assertEquals(0, rows.getLong(2));
            assertNull(rows.getString(3));
        }
        dataSource.destroy();
    }
    @Test
    void upgradesBaselineWithoutLosingExistingData() throws Exception {
        String url = "jdbc:h2:mem:migration;MODE=MySQL;DB_CLOSE_DELAY=-1";
        Flyway.configure().dataSource(url, "sa", "").target("1").load().migrate();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement()) {
            sql.execute("CREATE TABLE existing_data (id INT PRIMARY KEY)");
            sql.execute("INSERT INTO existing_data VALUES (42)");
        }
        Flyway.configure().dataSource(url, "sa", "").load().migrate();
        try (var connection = DriverManager.getConnection(url, "sa", ""); var sql = connection.createStatement();
             var rows = sql.executeQuery("SELECT id FROM existing_data")) {
            rows.next();
            assertEquals(42, rows.getInt(1));
        }
    }
}
