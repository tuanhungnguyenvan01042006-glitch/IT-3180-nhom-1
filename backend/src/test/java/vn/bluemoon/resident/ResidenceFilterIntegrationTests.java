package vn.bluemoon.resident;

import java.util.Map;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ResidenceFilterIntegrationTests extends ResidentWorkflowTestSupport {
    @Test void combinedFiltersAndResetReturnMatchingRecords() throws Exception {
        var household = activeHousehold(2);
        String first = household[1];
        String second = household[2];
        ok(201, "POST", "/api/residence-records", Map.of("residentId", first, "type", "TEMPORARY_STAY", "startDate", "2098-01-01"));
        ok(201, "POST", "/api/residence-records", Map.of("residentId", second, "type", "TEMPORARY_ABSENCE", "startDate", "2098-01-01"));

        String base = "/api/residence-records?householdId=" + household[0];
        assertEquals(2, ok(200, "GET", base, null).get("totalElements").asInt());
        String filters = base + "&residentId=" + first + "&type=TEMPORARY_STAY&status=SCHEDULED";
        var result = ok(200, "GET", filters, null);
        assertEquals(1, result.get("totalElements").asInt());
        assertEquals(first, result.get("items").get(0).get("residentId").asString());
        assertEquals(0, ok(200, "GET", base + "&residentId=" + first + "&type=TEMPORARY_ABSENCE&status=SCHEDULED", null).get("totalElements").asInt());
        assertEquals(2, ok(200, "GET", base, null).get("totalElements").asInt());
    }
}
