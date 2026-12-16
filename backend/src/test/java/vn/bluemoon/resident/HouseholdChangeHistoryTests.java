package vn.bluemoon.resident;

import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HouseholdChangeHistoryTests extends ResidentWorkflowTestSupport {
    @Test void householdHistoryIncludesDifferentResidentsEvenAfterMovingOut() throws Exception {
        var household = activeHousehold(3);
        for (String resident : List.of(household[2], household[3])) {
            var body = command(versions(List.of(household[0]), List.of(resident)));
            body.put("residentId", resident);
            body.put("fromHouseholdId", household[0]);
            var response = change("/api/resident-changes/move-out", body, UUID.randomUUID().toString());
            assertEquals(200, response.statusCode(), response.body());
        }
        var result = ok(200, "GET", "/api/resident-changes?householdId=" + household[0], null);
        assertEquals(2, result.get("totalElements").asInt());
        var ids = List.of(result.get("items").get(0).get("residentId").asString(), result.get("items").get(1).get("residentId").asString());
        assertTrue(ids.containsAll(List.of(household[2], household[3])));
    }
}
