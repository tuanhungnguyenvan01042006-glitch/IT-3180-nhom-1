package vn.bluemoon.fee;

import java.sql.DriverManager;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class FeeMigrationTests {
    @Test void upgradePreservesExistingVoluntaryFees() throws Exception {
        String url=System.getenv().getOrDefault("FEE_MIGRATION_DB_URL", "jdbc:h2:mem:feeupgrade_"+UUID.randomUUID().toString().replace("-", "")+";MODE=MySQL;DB_CLOSE_DELAY=-1");
        String user=System.getenv().getOrDefault("FEE_MIGRATION_DB_USER", "sa");
        String password=System.getenv().getOrDefault("FEE_MIGRATION_DB_PASSWORD", "");
        var old=Flyway.configure().dataSource(url,user,password).locations("classpath:db/migration","classpath:db/apartments").target("15").load();
        old.migrate();
        try (var c=DriverManager.getConnection(url,user,password); var s=c.createStatement()) {
            s.executeUpdate("INSERT INTO fee_types(code,name,mandatory,calculation_method,active) VALUES ('LEGACY_VOL','Quy cu',FALSE,'VOLUNTARY',TRUE)");
            s.executeUpdate("INSERT INTO collection_periods(starts_on,ends_on) VALUES ('2026-01-01','2026-01-31')");
            s.executeUpdate("INSERT INTO fees(fee_type_id,collection_period_id,name) SELECT t.id,p.id,'Dot cu' FROM fee_types t CROSS JOIN collection_periods p WHERE t.code='LEGACY_VOL'");
        }
        Flyway.configure().dataSource(url,user,password).locations("classpath:db/migration","classpath:db/apartments").target("16").load().migrate();
        try (var c=DriverManager.getConnection(url,user,password); var s=c.createStatement()) {
            s.executeUpdate("INSERT INTO fees(fee_type_id,collection_period_id,name) SELECT t.id,p.id,'Dot Sprint03' FROM fee_types t CROSS JOIN collection_periods p WHERE t.code='SYSTEM_VOLUNTARY_8F1A3B2C'");
        }
        var current=Flyway.configure().dataSource(url,user,password).locations("classpath:db/migration","classpath:db/apartments").load();
        current.migrate(); current.validate();
        try (var c=DriverManager.getConnection(url,user,password); var s=c.createStatement()) {
            try (var rs=s.executeQuery("SELECT count(*) FROM fees f JOIN fee_types t ON t.id=f.fee_type_id WHERE t.code='LEGACY_VOL' AND f.name='Dot cu'")) { assertTrue(rs.next()); assertEquals(1,rs.getInt(1)); }
            try (var rs=s.executeQuery("SELECT count(*) FROM fees WHERE name='Dot Sprint03'")) { assertTrue(rs.next()); assertEquals(1,rs.getInt(1)); }
            try (var rs=s.executeQuery("SELECT count(*) FROM fee_types WHERE code='SYSTEM_VOLUNTARY_8F1A3B2C' AND mandatory=FALSE")) { assertTrue(rs.next()); assertEquals(1,rs.getInt(1)); }
        }
    }
}
