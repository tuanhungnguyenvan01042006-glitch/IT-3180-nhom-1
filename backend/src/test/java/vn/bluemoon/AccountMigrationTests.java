package vn.bluemoon;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AccountMigrationTests {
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
