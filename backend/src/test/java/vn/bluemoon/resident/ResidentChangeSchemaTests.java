package vn.bluemoon.resident;

import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import static org.junit.jupiter.api.Assertions.*;

class ResidentChangeSchemaTests extends ResidentWorkflowTestSupport {
    @Test void realActorAndResidentForeignKeysPreserveAppendOnlyHistoryAcrossPersonalChanges() throws Exception {
        var h = activeHousehold(1); var body = command(versions(List.of(h[0]), List.of()));
        body.putAll(Map.of("toHouseholdId", h[0], "fullName", "Audit resident", "dateOfBirth", "2000-01-01", "gender", "OTHER", "relationship", "OTHER"));
        String key = UUID.randomUUID().toString();
        var result = change("/api/resident-changes/add", body, key); assertEquals(200, result.statusCode(), result.body());
        String resident = json.readTree(result.body()).get("affectedResidentIds").get(0).asString();
        var before = ok(200, "GET", "/api/resident-changes?residentId=" + resident, null);
        ok(200, "PUT", "/api/residents/" + resident, Map.of("fullName", "Changed name", "dateOfBirth", "2000-01-01", "gender", "OTHER", "version", 0));
        var after = ok(200, "GET", "/api/resident-changes?residentId=" + resident, null);
        assertEquals("Audit resident", before.get("items").get(0).get("residentName").asString());
        assertEquals("Changed name", after.get("items").get(0).get("residentName").asString());
        for (String field : List.of("id", "operationId", "residentId", "type", "effectiveOn", "reason", "before", "after"))
            assertEquals(before.get("items").get(0).get(field), after.get("items").get(0).get(field));
        String actor = before.get("items").get(0).get("recordedBy").asString();
        assertThrows(DataAccessException.class, () -> jdbc.update("DELETE FROM residents WHERE id=?", resident));
        assertThrows(DataAccessException.class, () -> jdbc.update("DELETE FROM users WHERE id=?", actor));
        String sql = """
            INSERT INTO resident_changes(resident_id,change_type,effective_on,from_household_id,to_household_id,
                recorded_by,recorded_at,reason,before_state,after_state,operation_id,command_key,request_hash)
            SELECT ?,change_type,effective_on,?,?,?,recorded_at,reason,before_state,after_state,?,?,request_hash
            FROM resident_changes WHERE operation_id=?
            """;
        for (int invalid = 0; invalid < 4; invalid++) {
            String newKey = UUID.randomUUID().toString(); int index = invalid;
            assertThrows(DataAccessException.class, () -> jdbc.update(sql,
                index == 0 ? Long.MAX_VALUE : resident, index == 1 ? Long.MAX_VALUE : h[0],
                index == 2 ? Long.MAX_VALUE : h[0], index == 3 ? Long.MAX_VALUE : actor, newKey, newKey, key));
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE resident_id=?", Integer.class, resident));
    }
}
