package vn.bluemoon.payment;

import java.sql.*;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="PAYMENT_REMOVAL_DB_URL",matches=".+")
class PaymentConfirmationRemovalMigrationTests {
    @Test void dropsPendingReviewedEvidenceButPreservesPaymentsAndAudit() throws Exception {
        String url=System.getenv("PAYMENT_REMOVAL_DB_URL"),user=System.getenv("APARTMENTS_TEST_DB_USERNAME"),password=System.getenv("APARTMENTS_TEST_DB_PASSWORD");
        Flyway.configure().dataSource(url,user,password).locations("classpath:db/migration","classpath:db/apartments").target("33").load().migrate();
        try(var c=DriverManager.getConnection(url,user,password);var s=c.createStatement()) {
            s.executeUpdate("INSERT INTO users(id,username,full_name,password_hash,status) VALUES (9001,'removal-test','Synthetic user','unused','ACTIVE')");
            s.executeUpdate("INSERT INTO apartments(id,code,apartment_number,floor,area,status,created_at,updated_at) VALUES (9001,'REMOVAL','REMOVAL',6,75,'ACTIVE',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            s.executeUpdate("INSERT INTO households(id,code,apartment_id,status,created_at,updated_at) VALUES (9001,'REMOVAL',9001,'DRAFT',CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)");
            s.executeUpdate("INSERT INTO collection_periods(id,period_month) VALUES (9001,'2054-01-01')");
            s.executeUpdate("INSERT INTO fees(id,fee_type_id,collection_period_id,name,due_date,published) SELECT 9001,id,9001,'Preserved fee','2054-01-20',TRUE FROM fee_types WHERE code='PARKING_V2'");
            s.executeUpdate("INSERT INTO household_fees(id,household_id,fee_id,amount,area_snapshot,unit_price_snapshot) VALUES (9001,9001,9001,70000,0,0)");
            s.executeUpdate("INSERT INTO payments(id,household_fee_id,amount,original_amount,recorded_at,recorded_by,idempotency_key,request_hash,status) VALUES (9001,9001,1000,2000,'2054-01-15 12:30:00',9001,'removal-test-key',REPEAT('a',64),'ADJUSTED')");
            s.executeUpdate("INSERT INTO payment_adjustments(payment_id,action,reason,performed_by,performed_at,before_amount,after_amount,before_status,after_status,before_state,after_state) VALUES (9001,'ADJUST','Preserve audit',9001,CURRENT_TIMESTAMP,2000,1000,'ACTIVE','ADJUSTED','{}','{}')");
            s.executeUpdate("INSERT INTO payment_claims(household_fee_id,submitted_by,amount,image_type,image_data,status,payment_id) VALUES (9001,9001,2000,'image/png',X'1234','APPROVED',9001),(9001,9001,3000,'image/png',X'5678','PENDING',NULL),(9001,9001,4000,'image/png',X'ABCD','REJECTED',NULL)");
            var latest=Flyway.configure().dataSource(url,user,password).locations("classpath:db/migration","classpath:db/apartments").load();
            assertEquals(1,latest.migrate().migrationsExecuted);assertEquals(0,latest.migrate().migrationsExecuted);
            try(var r=s.executeQuery("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='payment_claims'")){r.next();assertEquals(0,r.getInt(1));}
            try(var r=s.executeQuery("SELECT amount,original_amount,status,recorded_at FROM payments WHERE id=9001")){assertTrue(r.next());assertEquals("1000.00",r.getString(1));assertEquals("2000.00",r.getString(2));assertEquals("ADJUSTED",r.getString(3));assertTrue(r.getString(4).startsWith("2054-01-15 12:30:00"));}
            try(var r=s.executeQuery("SELECT reason,after_amount FROM payment_adjustments WHERE payment_id=9001")){assertTrue(r.next());assertEquals("Preserve audit",r.getString(1));assertEquals("1000.00",r.getString(2));assertFalse(r.next());}
            try(var r=s.executeQuery("SELECT amount FROM household_fees WHERE id=9001")){assertTrue(r.next());assertEquals("70000.00",r.getString(1));}
        }
    }
}
