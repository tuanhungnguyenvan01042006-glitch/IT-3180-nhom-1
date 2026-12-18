package vn.bluemoon.resident;

import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.*;

class ResidentMovementTests extends ResidentWorkflowTestSupport {
    Map<String, Object> add(String householdId) {
        var body = command(versions(List.of(householdId), List.of()));
        body.putAll(Map.of("toHouseholdId", householdId, "fullName", "Người mới", "dateOfBirth", "2000-01-01", "gender", "OTHER", "relationship", "CHILD"));
        return body;
    }
    Map<String, Object> move(String type, String resident, String from, String to) {
        var ids = new TreeSet<String>(); ids.add(from); if (to != null) ids.add(to);
        var body = command(versions(ids, List.of(resident))); body.put("residentId", resident);
        if (!type.equals("move-in")) body.put("fromHouseholdId", from);
        if (!type.equals("move-out")) { body.put("toHouseholdId", to); body.put("relationship", "OTHER"); }
        return body;
    }
    @Test void addMoveOutMoveInTransferPreserveIdentityAndHistoryWithRealActor() throws Exception {
        var a = activeHousehold(1); var b = activeHousehold(1);
        String key = UUID.randomUUID().toString(); var body = add(a[0]); body.put("identityNumber", "093456789012");
        var added = change("/api/resident-changes/add", body, key); assertEquals(200, added.statusCode(), added.body());
        String id = json.readTree(added.body()).get("affectedResidentIds").get(0).asString();
        assertEquals(added.body(), change("/api/resident-changes/add", body, key).body());
        for (String type : List.of("move-out", "move-in", "transfer")) {
            String from = type.equals("transfer") ? b[0] : a[0], to = type.equals("move-out") ? null : type.equals("move-in") ? b[0] : a[0];
            var response = change("/api/resident-changes/" + type, move(type, id, from, to), UUID.randomUUID().toString());
            assertEquals(200, response.statusCode(), response.body());
        }
        assertEquals(a[0], jdbc.queryForObject("SELECT household_id FROM residents WHERE id=?", String.class, id));
        assertEquals("093456789012", jdbc.queryForObject("SELECT identity_number FROM residents WHERE id=?", String.class, id));
        assertEquals("ACTIVE", jdbc.queryForObject("SELECT status FROM residents WHERE id=?", String.class, id));
        var history = ok(200, "GET", "/api/resident-changes?residentId=" + id, null);
        assertEquals(4, history.get("totalElements").asInt());
        String text = json.writeValueAsString(history);
        assertFalse(text.contains("093456789012")); assertFalse(text.contains("dateOfBirth")); assertFalse(text.contains("requestHash"));
        var profile = json.readTree(request(manager(), port, "GET", "/api/account/me", null, true).body());
        assertEquals(profile.get("id").asString(), history.get("items").get(0).get("recordedBy").asString());
        assertEquals("Integration test", history.get("items").get(0).get("actorDisplayName").asString());
    }
    @Test void rejectsHeadInvalidDateMissingKeyForbiddenActorAndDuplicateIdentityWithoutMutation() throws Exception {
        var a = activeHousehold(2);
        var head = move("move-out", a[1], a[0], null);
        assertEquals(409, change("/api/resident-changes/move-out", head, UUID.randomUUID().toString()).statusCode());
        var body = add(a[0]);
        assertEquals(400, change("/api/resident-changes/add", body, null).statusCode());
        body.put("effectiveOn", "2099-01-01"); assertEquals(400, change("/api/resident-changes/add", body, UUID.randomUUID().toString()).statusCode());
        body = add(a[0]); body.put("actorId", "1"); assertEquals(400, change("/api/resident-changes/add", body, UUID.randomUUID().toString()).statusCode());
        body = add(a[0]); body.put("identityNumber", "093456789013");
        assertEquals(200, change("/api/resident-changes/add", body, UUID.randomUUID().toString()).statusCode());
        body = add(a[0]); body.put("identityNumber", "093456789013");
        assertEquals(409, change("/api/resident-changes/add", body, UUID.randomUUID().toString()).statusCode());
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=?", Integer.class, a[0]));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE to_household_id=?", Integer.class, a[0]));
    }
    @Test void deniesAllCommandRoutesBeforeBindingAndRequiresCsrf() throws Exception {
        for (String path : List.of("/api/resident-changes/add", "/api/resident-changes/move-in", "/api/resident-changes/move-out", "/api/resident-changes/transfer", "/api/households/1/change-head", "/api/households/1/split")) {
            assertEquals(403, send(port, "POST", path, "{", "viewer").statusCode());
            assertEquals(401, send(port, "POST", path, "{", null).statusCode());
            assertEquals(403, request(manager(), port, "POST", path, "{}", false).statusCode());
        }
        assertEquals(403, send(port, "GET", "/api/resident-changes", null, "viewer").statusCode());
        for (String query : List.of("page=-1", "size=101", "type=BAD", "residentId=1&residentId=2", "fromDate=2026-12-10&toDate=2026-12-09", "sort=reason,desc"))
            assertEquals(400, call("GET", "/api/resident-changes?" + query, null).statusCode());
    }
    @Test void movingOutCancelsScheduledResidence() throws Exception {
        var a = activeHousehold(2);
        var record = ok(201, "POST", "/api/residence-records", Map.of("residentId", a[2], "type", "TEMPORARY_STAY", "startDate", "2090-01-01"));
        var move = move("move-out", a[2], a[0], null);
        assertEquals(200, change("/api/resident-changes/move-out", move, UUID.randomUUID().toString()).statusCode());
        var cancelled = ok(200, "GET", "/api/residence-records/" + record.get("id").asString(), null);
        assertEquals("CANCELLED", cancelled.get("status").asString());
        assertEquals("Tự động hủy do nhân khẩu chuyển đi.", cancelled.get("cancelReason").asString());
        assertEquals("INACTIVE", jdbc.queryForObject("SELECT status FROM residents WHERE id=?", String.class, a[2]));
    }
    @Test void concurrentIdenticalKeyReplaysOnceAndOtherActorCannotReplay() throws Exception {
        var a = activeHousehold(1); var body = add(a[0]); String key = UUID.randomUUID().toString();
        var start = new CountDownLatch(1);
        manager();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> { start.await(); return change("/api/resident-changes/add", body, key); });
            var second = executor.submit(() -> { start.await(); return change("/api/resident-changes/add", body, key); });
            start.countDown();
            var one = first.get(20, TimeUnit.SECONDS); var two = second.get(20, TimeUnit.SECONDS);
            assertEquals(200, one.statusCode(), one.body()); assertEquals(200, two.statusCode(), two.body()); assertEquals(one.body(), two.body());
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE operation_id=?", Integer.class, key));
        body.put("reason", "Khác"); assertEquals(409, change("/api/resident-changes/add", body, key).statusCode());
        var other = account(port, "ACTIVE", "ADMIN");
        assertEquals(409, request(other, port, "POST", "/api/resident-changes/add", json.writeValueAsString(body), true, Map.of("Idempotency-Key", key)).statusCode());
    }
    @Test void concurrentKeyAcrossUnrelatedHouseholdsRollsBackLosingMutation() throws Exception {
        var a = activeHousehold(1); var b = activeHousehold(1);
        var bodies = List.of(add(a[0]), add(b[0])); String key = UUID.randomUUID().toString();
        var start = new CountDownLatch(1); manager();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var first = executor.submit(() -> { start.await(); return change("/api/resident-changes/add", bodies.get(0), key).statusCode(); });
            var second = executor.submit(() -> { start.await(); return change("/api/resident-changes/add", bodies.get(1), key).statusCode(); });
            start.countDown();
            assertEquals(List.of(200, 409), List.of(first.get(20, TimeUnit.SECONDS), second.get(20, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        assertEquals(3, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id IN (?,?)", Integer.class, a[0], b[0]));
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE operation_id=?", Integer.class, key));
    }
    @Test void concurrentTransfersCannotMoveTheSameResidentTwice() throws Exception {
        var a = activeHousehold(2); var b = activeHousehold(1); var c = activeHousehold(1);
        var bodies = List.of(move("transfer", a[2], a[0], b[0]), move("transfer", a[2], a[0], c[0]));
        var start = new CountDownLatch(1); manager();
        try (var executor = Executors.newFixedThreadPool(2)) {
            var one = executor.submit(() -> { start.await(); return change("/api/resident-changes/transfer", bodies.get(0), UUID.randomUUID().toString()).statusCode(); });
            var two = executor.submit(() -> { start.await(); return change("/api/resident-changes/transfer", bodies.get(1), UUID.randomUUID().toString()).statusCode(); });
            start.countDown();
            assertEquals(List.of(200, 409), List.of(one.get(20, TimeUnit.SECONDS), two.get(20, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE resident_id=?", Integer.class, a[2]));
    }
}
