package vn.bluemoon.resident;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ResidentHeadSplitTests extends ResidentWorkflowTestSupport {
    Map<String, Object> head(String[] household, String newHead) {
        var body = command(versions(List.of(household[0]), Arrays.asList(household).subList(1, household.length)));
        Map<String, String> relations = new TreeMap<>();
        for (int i = 1; i < household.length; i++) if (!household[i].equals(newHead)) relations.put(household[i], "OTHER");
        body.put("newHeadResidentId", newHead); body.put("relationships", relations); return body;
    }
    Map<String, Object> split(String[] household, String apartmentId, String code) {
        var body = command(versions(List.of(household[0]), Arrays.asList(household).subList(1, household.length)));
        body.putAll(Map.of("residentIds", List.of(household[1], household[3]), "newHouseholdCode", code, "apartmentId", apartmentId,
                "sourceHeadId", household[2], "targetHeadId", household[1], "sourceRelationships", Map.of(household[4], "CHILD"),
                "targetRelationships", Map.of(household[3], "CHILD")));
        return body;
    }
    @Test void headChangeUpdatesAllRelationshipsAndAppendsCompleteBeforeAfter() throws Exception {
        var h = activeHousehold(3); var body = head(h, h[2]); String key = UUID.randomUUID().toString();
        var result = change("/api/households/" + h[0] + "/change-head", body, key);
        assertEquals(200, result.statusCode(), result.body());
        assertEquals(h[2], jdbc.queryForObject("SELECT head_resident_id FROM households WHERE id=?", String.class, h[0]));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=? AND relationship='HEAD'", Integer.class, h[0]));
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE operation_id=?", Integer.class, key));
        assertEquals(result.body(), change("/api/households/" + h[0] + "/change-head", body, key).body());
        var history = ok(200, "GET", "/api/resident-changes?householdId=" + h[0] + "&type=HEAD_CHANGE&size=1&page=2", null);
        assertEquals(3, history.get("totalElements").asInt());
        var row = history.get("items").get(0);
        assertEquals(h[1], row.get("before").get("headResidentId").asString());
        assertEquals(h[2], row.get("after").get("headResidentId").asString());
    }
    @Test void splittingDepartingOriginalHeadPreservesCompositeFkResidentIdsAndBothHeads() throws Exception {
        var h = activeHousehold(4); String code = "SPLIT-" + System.nanoTime();
        var body = split(h, apartment(), code); String key = UUID.randomUUID().toString();
        var response = change("/api/households/" + h[0] + "/split", body, key);
        assertEquals(200, response.statusCode(), response.body());
        String target = json.readTree(response.body()).get("targetHouseholdId").asString();
        assertNotEquals(h[0], target);
        assertEquals(h[2], jdbc.queryForObject("SELECT head_resident_id FROM households WHERE id=?", String.class, h[0]));
        assertEquals(h[1], jdbc.queryForObject("SELECT head_resident_id FROM households WHERE id=?", String.class, target));
        assertEquals(target, jdbc.queryForObject("SELECT household_id FROM residents WHERE id=?", String.class, h[1]));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=? AND status='ACTIVE'", Integer.class, target));
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE operation_id=?", Integer.class, key));
        assertEquals(response.body(), change("/api/households/" + h[0] + "/split", body, key).body());
    }
    @Test void rejectsForeignHeadIncompleteRelationsWholeHouseholdAndDuplicateCode() throws Exception {
        var h = activeHousehold(4); var other = activeHousehold(1);
        assertEquals(409, change("/api/households/" + h[0] + "/change-head", head(h, other[1]), UUID.randomUUID().toString()).statusCode());
        var relations = head(h, h[2]); relations.put("relationships", Map.of());
        assertEquals(409, change("/api/households/" + h[0] + "/change-head", relations, UUID.randomUUID().toString()).statusCode());
        var body = split(h, apartment(), "SPLIT-INVALID-" + System.nanoTime()); body.put("residentIds", List.of(h[1], h[2], h[3], h[4]));
        assertEquals(409, change("/api/households/" + h[0] + "/split", body, UUID.randomUUID().toString()).statusCode());
        body = split(h, apartment(), jdbc.queryForObject("SELECT code FROM households WHERE id=?", String.class, other[0]));
        assertEquals(409, change("/api/households/" + h[0] + "/split", body, UUID.randomUUID().toString()).statusCode());
        body = split(h, apartment(), "SPLIT-INVALID-" + System.nanoTime()); body.put("residentIds", List.of(h[1], other[1]));
        assertEquals(409, change("/api/households/" + h[0] + "/split", body, UUID.randomUUID().toString()).statusCode());
        assertEquals(h[1], jdbc.queryForObject("SELECT head_resident_id FROM households WHERE id=?", String.class, h[0]));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE from_household_id=?", Integer.class, h[0]));
    }
    @Test void concurrentHeadChangesCommitOneConsistentSetOfRelationships() throws Exception {
        var h = activeHousehold(3); var bodies = List.of(head(h, h[2]), head(h, h[3])); manager();
        var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var one = executor.submit(() -> { start.await(); return change("/api/households/" + h[0] + "/change-head", bodies.get(0), UUID.randomUUID().toString()).statusCode(); });
            var two = executor.submit(() -> { start.await(); return change("/api/households/" + h[0] + "/change-head", bodies.get(1), UUID.randomUUID().toString()).statusCode(); });
            start.countDown();
            assertEquals(List.of(200, 409), List.of(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=? AND relationship='HEAD'", Integer.class, h[0]));
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE from_household_id=?", Integer.class, h[0]));
    }

    @Test void concurrentSplitAndHeadChangeRejectTheStaleCommandAtomically() throws Exception {
        var h = activeHousehold(4);
        var head = head(h, h[2]);
        String code = "RACE-SPLIT-" + System.nanoTime();
        var split = split(h, apartment(), code);
        manager(); var start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var one = executor.submit(() -> { start.await(); return change("/api/households/" + h[0] + "/change-head", head, UUID.randomUUID().toString()).statusCode(); });
            var two = executor.submit(() -> { start.await(); return change("/api/households/" + h[0] + "/split", split, UUID.randomUUID().toString()).statusCode(); });
            start.countDown();
            assertEquals(List.of(200, 409), List.of(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        assertEquals(4, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE from_household_id=?", Integer.class, h[0]));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=? AND relationship='HEAD'", Integer.class, h[0]));
        assertTrue(jdbc.queryForObject("SELECT COUNT(*) FROM households WHERE code=?", Integer.class, code) <= 1);
    }
}
