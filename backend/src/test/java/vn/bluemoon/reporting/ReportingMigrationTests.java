package vn.bluemoon.reporting;

import java.math.BigDecimal;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.dao.DataAccessException;
import static org.junit.jupiter.api.Assertions.*;

class ReportingMigrationTests {
    @Test void upgradesVersion18PreservingPaymentHistoryAndEnforcingSourceConstraints() {
        String url=System.getenv().getOrDefault("REPORTING_MIGRATION_DB_URL","jdbc:h2:mem:report_upgrade;MODE=MySQL;DB_CLOSE_DELAY=-1");
        var ds=new SingleConnectionDataSource(url,System.getenv().getOrDefault("APARTMENTS_TEST_DB_USERNAME","sa"),
                System.getenv().getOrDefault("APARTMENTS_TEST_DB_PASSWORD",""),true);
        try {
            Flyway.configure().dataSource(ds).locations("classpath:db/migration","classpath:db/apartments").target("18").load().migrate();
            var jdbc=new JdbcTemplate(ds);
            jdbc.update("INSERT INTO users(username,full_name,password_hash,status) VALUES ('upgrade','Upgrade','hash','ACTIVE')");
            jdbc.update("INSERT INTO apartments(code,apartment_number,floor,area,status,created_at,updated_at) VALUES ('UPGRADE','UPGRADE',6,80,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            jdbc.update("INSERT INTO households(code,apartment_id,status,created_at,updated_at) SELECT 'UPGRADE',id,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP FROM apartments WHERE code='UPGRADE'");
            jdbc.update("INSERT INTO collection_periods(period_month) VALUES ('2026-01-01')");
            jdbc.update("INSERT INTO fees(fee_type_id,collection_period_id,name,published) SELECT id,1,'Upgrade',TRUE FROM fee_types WHERE code='MANAGEMENT'");
            jdbc.update("INSERT INTO household_fees(fee_id,household_id,area_snapshot,unit_price_snapshot,amount) SELECT 1,id,80,7000,560000 FROM households WHERE code='UPGRADE'");
            jdbc.update("INSERT INTO payments(household_fee_id,amount,original_amount,recorded_at,recorded_by,idempotency_key,request_hash) VALUES (1,120.35,120.35,CURRENT_TIMESTAMP,1,'00000000-0000-0000-0000-000000000001',REPEAT('a',64))");
            Flyway.configure().dataSource(ds).locations("classpath:db/migration","classpath:db/apartments").load().migrate();
            assertEquals(new BigDecimal("120.35"),jdbc.queryForObject("SELECT amount FROM payments WHERE id=1",BigDecimal.class));
            assertEquals(1,jdbc.queryForObject("SELECT household_fee_id FROM payments WHERE id=1",Long.class));
            assertThrows(DataAccessException.class,()->jdbc.update("UPDATE payments SET household_fee_id=NULL WHERE id=1"));
            assertThrows(DataAccessException.class,()->jdbc.update("UPDATE payments SET voluntary_fee_id=1,voluntary_household_id=1 WHERE id=1"));
            assertThrows(DataAccessException.class,()->jdbc.update("DELETE FROM household_fees WHERE id=1"));
            Flyway.configure().dataSource(ds).locations("classpath:db/migration","classpath:db/apartments").load().validate();
        } finally { ds.destroy(); }
    }
}
