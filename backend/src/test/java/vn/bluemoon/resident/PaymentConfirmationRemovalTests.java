package vn.bluemoon.resident;

import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class PaymentConfirmationRemovalTests extends ResidentWorkflowTestSupport {
    long value(String sql,Object... args) {return jdbc.queryForObject(sql,Long.class,args);}
    @Test void residentCanReadActualBillingAndVoluntaryHistoryAfterEvidenceIsRemoved() throws Exception {
        var family=activeHousehold(1);long home=Long.parseLong(family[0]);
        var resident=ApartmentTestSupport.account(port,"ACTIVE","RESIDENT");
        var me=json.readTree(ApartmentTestSupport.request(resident,port,"GET","/api/account/me",null,false).body());
        jdbc.update("INSERT INTO resident_account_households(user_id,household_id) VALUES (?,?)",me.get("id").asLong(),home);
        var staff=manager();
        jdbc.update("INSERT INTO collection_periods(period_month) VALUES ('2058-11-01')");
        long period=value("SELECT MAX(id) FROM collection_periods");
        jdbc.update("INSERT INTO fees(fee_type_id,collection_period_id,name,due_date,published) SELECT id,?,'Retained parking invoice','2058-11-20',TRUE FROM fee_types WHERE code='PARKING_V2'",period);
        long fee=value("SELECT MAX(id) FROM fees");
        jdbc.update("INSERT INTO household_fees(household_id,fee_id,amount,area_snapshot,unit_price_snapshot) VALUES (?,?,70000,0,0)",home,fee);
        long hf=value("SELECT id FROM household_fees WHERE household_id=? AND fee_id=?",home,fee);
        var recorded=ApartmentTestSupport.request(staff,port,"POST","/api/payments",json.writeValueAsString(Map.of("householdFeeId",Long.toString(hf),"amount","1000")),true,Map.of("Idempotency-Key",UUID.randomUUID().toString()));
        assertEquals(201,recorded.statusCode(),recorded.body());
        var response=ApartmentTestSupport.request(resident,port,"GET","/api/resident-portal/billing",null,false);
        assertEquals(200,response.statusCode(),response.body());
        var billing=json.readTree(response.body());
        assertEquals("1000.00",billing.get("invoices").get(0).get("paid").asString());
        assertEquals("69000.00",billing.get("invoices").get(0).get("remaining").asString());
        assertEquals(1,billing.get("receipts").size());
        assertEquals("1000.00",billing.get("receipts").get(0).get("amount").asString());

        String unique="REMOVAL_"+UUID.randomUUID().toString().substring(0,8);
        jdbc.update("INSERT INTO fee_types(code,name,mandatory,calculation_method,active) VALUES (?, 'Donation history',FALSE,'VOLUNTARY',TRUE)",unique);
        long type=value("SELECT id FROM fee_types WHERE code=?",unique);
        var day=LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
        jdbc.update("INSERT INTO collection_periods(starts_on,ends_on) VALUES (?,?)",day.minusDays(1),day.plusDays(1));
        long donationPeriod=value("SELECT MAX(id) FROM collection_periods");
        jdbc.update("INSERT INTO fees(fee_type_id,collection_period_id,name,published) VALUES (?,?,'Retained donation',TRUE)",type,donationPeriod);
        long donation=value("SELECT MAX(id) FROM fees");
        var receipt=ApartmentTestSupport.request(staff,port,"POST","/api/payments/contributions",json.writeValueAsString(Map.of("feeId",Long.toString(donation),"householdId",Long.toString(home),"amount","25000")),true,Map.of("Idempotency-Key",UUID.randomUUID().toString()));
        assertEquals(201,receipt.statusCode(),receipt.body());
        jdbc.update("UPDATE collection_periods SET starts_on=?,ends_on=? WHERE id=?",day.minusDays(10),day.minusDays(1),donationPeriod);
        var voluntary=ApartmentTestSupport.request(resident,port,"GET","/api/resident-portal/voluntary",null,false);
        assertEquals(200,voluntary.statusCode(),voluntary.body());
        var data=json.readTree(voluntary.body());
        assertEquals(1,data.get("receipts").size());
        boolean found=false;for(var campaign:data.get("campaigns")) if(campaign.get("id").asLong()==donation) {found=true;assertEquals("25000.00",campaign.get("contributed").asString());assertFalse(campaign.get("open").asBoolean());}
        assertTrue(found,"Closed campaign must remain visible in existing donation history");
        assertEquals(0,value("SELECT COUNT(*) FROM information_schema.tables WHERE table_schema=DATABASE() AND table_name='payment_claims'"));
        for(String path:List.of("/api/payments/claims","/api/payments/claims/status?month=2026-12","/api/payments/claims/1/image")) assertEquals(404,ApartmentTestSupport.request(staff,port,"GET",path,null,false).statusCode());
        assertEquals(404,ApartmentTestSupport.request(staff,port,"POST","/api/payments/claims/1/approve",null,true).statusCode());
        assertEquals(404,ApartmentTestSupport.request(resident,port,"GET","/api/resident-portal/payment-claims",null,false).statusCode());
        for(String path:List.of("/api/resident-portal/payment-claims","/api/resident-portal/voluntary-claims")) assertEquals(403,ApartmentTestSupport.request(resident,port,"POST",path,"{}",true).statusCode());
    }
}
