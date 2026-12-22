package vn.bluemoon.resident;

import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HeadIdentityTests extends ResidentWorkflowTestSupport {
    Map<String, Object> head(String[] h) {
        var body = command(versions(List.of(h[0]), List.of(h[1], h[2])));
        body.put("newHeadResidentId", h[2]);
        body.put("relationships", Map.of(h[1], "PARENT"));
        return body;
    }
    @Test void missingMalformedAndDuplicateIdentityDoNotChangeHead() throws Exception {
        var h = activeHousehold(2);
        var body = head(h);
        String path = "/api/households/" + h[0] + "/change-head";
        assertEquals(400, change(path, body, UUID.randomUUID().toString()).statusCode());
        body.put("identityNumber", "123");
        assertEquals(400, change(path, body, UUID.randomUUID().toString()).statusCode());
        jdbc.update("UPDATE residents SET identity_number=? WHERE id=?", "999999999901", h[1]);
        body.put("identityNumber", "999999999901");
        assertEquals(409, change(path, body, UUID.randomUUID().toString()).statusCode());
        assertEquals(h[1], jdbc.queryForObject("SELECT head_resident_id FROM households WHERE id=?", String.class, h[0]));
        assertNull(jdbc.queryForObject("SELECT identity_number FROM residents WHERE id=?", String.class, h[2]));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE from_household_id=?", Integer.class, h[0]));
    }
    @Test void newIdentityIsSavedAtomicallyAndReplayWorks() throws Exception {
        var h = activeHousehold(2); var body = head(h);
        body.put("identityNumber", "999999999902");
        String path = "/api/households/" + h[0] + "/change-head", key = UUID.randomUUID().toString();
        var response = change(path, body, key);
        assertEquals(200, response.statusCode(), response.body());
        assertEquals("999999999902", jdbc.queryForObject("SELECT identity_number FROM residents WHERE id=?", String.class, h[2]));
        assertEquals(h[2], jdbc.queryForObject("SELECT head_resident_id FROM households WHERE id=?", String.class, h[0]));
        assertEquals(response.body(), change(path, body, key).body());
        var view = ok(200, "GET", "/api/residents/" + h[2], null);
        assertTrue(view.get("hasIdentityNumber").asBoolean());
        assertNull(view.get("identityNumber"));
    }
    @Test void existingIdentityIsReusedAndCannotBeOverwritten() throws Exception {
        var h = activeHousehold(2);
        jdbc.update("UPDATE residents SET identity_number=? WHERE id=?", "999999999903", h[2]);
        var body = head(h); String path = "/api/households/" + h[0] + "/change-head";
        body.put("identityNumber", "999999999904");
        assertEquals(409, change(path, body, UUID.randomUUID().toString()).statusCode());
        body.remove("identityNumber");
        var result = change(path, body, UUID.randomUUID().toString());
        assertEquals(200, result.statusCode(), result.body());
        assertEquals("999999999903", jdbc.queryForObject("SELECT identity_number FROM residents WHERE id=?", String.class, h[2]));
    }
}
