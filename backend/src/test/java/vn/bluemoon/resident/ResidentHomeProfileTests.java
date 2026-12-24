package vn.bluemoon.resident;
import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ResidentHomeProfileTests extends ResidentWorkflowTestSupport {
 @Test void ownProfileAndBillingExposeApartmentNumberAndCurrentMemberCount() throws Exception {
  var family=activeHousehold(2);
  var client=ApartmentTestSupport.account(port,"ACTIVE","RESIDENT");
  var me=json.readTree(ApartmentTestSupport.request(client,port,"GET","/api/account/me",null,false).body());
  jdbc.update("INSERT INTO resident_account_households(user_id,household_id) VALUES (?,?)",me.get("id").asLong(),Long.parseLong(family[0]));
  var response=ApartmentTestSupport.request(client,port,"GET","/api/account/me",null,false);
  assertEquals(200,response.statusCode());
  var home=json.readTree(response.body()).get("home");
  assertEquals(2,home.get("memberCount").asInt());
  assertFalse(home.get("apartmentNumber").asString().isBlank());
  assertFalse(home.get("apartmentCode").asString().isBlank());
  var billing=ApartmentTestSupport.request(client,port,"GET","/api/resident-portal/billing",null,false);
  assertEquals(200,billing.statusCode());
  assertEquals(home.get("apartmentNumber").asString(),json.readTree(billing.body()).get("apartmentNumber").asString());
  assertEquals(403,ApartmentTestSupport.request(client,port,"GET","/api/parking/vehicles",null,false).statusCode());
  jdbc.update("INSERT INTO parking_vehicles(household_id,plate,vehicle_type,starts_on,active_plate) VALUES (?,'PROFILE001','CAR',CURRENT_DATE,'PROFILE001')",Long.parseLong(family[0]));
  var cars=ApartmentTestSupport.request(manager(),port,"GET","/api/parking/vehicles",null,false);
  assertEquals(200,cars.statusCode());
  assertEquals(home.get("apartmentNumber").asString(),json.readTree(cars.body()).get(0).get("apartmentNumber").asString());
 }
}
