package vn.bluemoon.parking;

import java.sql.DriverManager;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="FEE_MIGRATION_DB_URL",matches=".+")
class ParkingBillingMigrationTests {
    @Test void upgradesV31WithoutChangingPublishedFeesAndIsIdempotent() throws Exception {
        String url=System.getenv("FEE_MIGRATION_DB_URL"),user=System.getenv("FEE_MIGRATION_DB_USER"),password=System.getenv("FEE_MIGRATION_DB_PASSWORD");
        var previous=Flyway.configure().dataSource(url,user,password).locations("classpath:db/migration","classpath:db/apartments").target("31").load();
        previous.migrate();
        try(var c=DriverManager.getConnection(url,user,password);var s=c.createStatement()) {
            s.executeUpdate("INSERT INTO collection_periods(period_month) VALUES ('2055-01-01')");
            s.executeUpdate("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,published) SELECT id,LAST_INSERT_ID(),'Existing parking fee','2055-01-20',TRUE FROM fee_types WHERE code='PARKING_V2'");
            s.executeUpdate("INSERT INTO parking_batches(period_month,cutoff_date,fee_id) VALUES ('2055-01-01','2055-01-10',LAST_INSERT_ID())");
            var latest=Flyway.configure().dataSource(url,user,password).locations("classpath:db/migration","classpath:db/apartments").load();
            assertEquals(3,latest.migrate().migrationsExecuted); assertEquals(0,latest.migrate().migrationsExecuted);
            try(var roles=s.executeQuery("SELECT COUNT(*) FROM roles WHERE name='PARKING_MANAGER'")) {assertTrue(roles.next());assertEquals(1,roles.getInt(1));}
            try(var r=s.executeQuery("SELECT b.name,b.due_date,f.name,f.published FROM parking_batches b JOIN fees f ON f.id=b.fee_id WHERE b.period_month='2055-01-01'")) {
                assertTrue(r.next()); assertEquals("Existing parking fee",r.getString(1)); assertEquals("2055-01-20",r.getString(2)); assertEquals(r.getString(1),r.getString(3)); assertTrue(r.getBoolean(4));
            }
        }
    }
}
