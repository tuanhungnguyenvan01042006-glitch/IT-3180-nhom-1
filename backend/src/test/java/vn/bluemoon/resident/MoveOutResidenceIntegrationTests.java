package vn.bluemoon.resident;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class MoveOutResidenceIntegrationTests extends ResidentWorkflowTestSupport {
    @Test void movingOutCancelsCurrentAndFutureRecordsAndPreservesPastAndHistory() throws Exception {
        var household = activeHousehold(2);
        var today = LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"));
        var past = ok(201, "POST", "/api/residence-records", Map.of("residentId", household[2], "type", "TEMPORARY_STAY", "startDate", today.minusDays(5).toString(), "endDate", today.minusDays(3).toString()));
        var current = ok(201, "POST", "/api/residence-records", Map.of("residentId", household[2], "type", "TEMPORARY_ABSENCE", "startDate", today.toString(), "endDate", today.toString()));
        var future = ok(201, "POST", "/api/residence-records", Map.of("residentId", household[2], "type", "TEMPORARY_STAY", "startDate", today.plusDays(1).toString()));
        var body = command(versions(List.of(household[0]), List.of(household[2])));
        body.put("residentId", household[2]); body.put("fromHouseholdId", household[0]);
        String key = UUID.randomUUID().toString();
        var response = change("/api/resident-changes/move-out", body, key);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(response.body(), change("/api/resident-changes/move-out", body, key).body());
        assertEquals("ENDED", ok(200, "GET", "/api/residence-records/" + past.get("id").asString(), null).get("status").asString());
        for (var record : List.of(current, future)) {
            var saved = ok(200, "GET", "/api/residence-records/" + record.get("id").asString(), null);
            assertEquals("CANCELLED", saved.get("status").asString());
            assertEquals("Tự động hủy do nhân khẩu chuyển đi.", saved.get("cancelReason").asString());
            assertEquals("Workflow resident", saved.get("residentName").asString());
        }
        assertEquals("INACTIVE", jdbc.queryForObject("SELECT status FROM residents WHERE id=?", String.class, household[2]));
        var history = ok(200, "GET", "/api/resident-changes?householdId=" + household[0], null);
        assertEquals("Workflow resident", history.get("items").get(0).get("residentName").asString());
    }
}
