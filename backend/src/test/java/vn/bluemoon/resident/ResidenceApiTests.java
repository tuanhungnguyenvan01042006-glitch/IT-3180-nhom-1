package vn.bluemoon.resident;

import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DataAccessException;
import static org.junit.jupiter.api.Assertions.*;
import static vn.bluemoon.resident.ApartmentTestSupport.send;

@Import(ResidenceApiTests.FixedTime.class)
class ResidenceApiTests extends ResidentWorkflowTestSupport {
    @TestConfiguration(proxyBeanMethods = false)
    static class FixedTime {
        @Bean @Primary Clock fixedResidentClock() { return Clock.fixed(Instant.parse("2026-12-09T17:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh")); }
    }
    Map<String, Object> registration(String resident, String type, String start, String end) {
        var body = new HashMap<String, Object>(); body.put("residentId", resident); body.put("type", type);
        body.put("startDate", start); body.put("endDate", end); return body;
    }
    @Test void activeResidenceMayEndInFutureButCannotBeExtended() throws Exception {
        var h = activeHousehold(1);
        var created = ok(201, "POST", "/api/residence-records", registration(h[1], "TEMPORARY_ABSENCE", "2026-12-09", "2026-12-15"));
        String path = "/api/residence-records/" + created.get("id").asString() + "/end";
        assertEquals(400, call("POST", path, Map.of("endDate", "2026-12-16", "version", 0)).statusCode());
        var shortened = ok(200, "POST", path, Map.of("endDate", "2026-12-12", "version", 0));
        assertEquals("2026-12-12", shortened.get("endDate").asString());
        assertEquals("ACTIVE", shortened.get("status").asString());
    }
    @Test void registersBothTypesComputesBoundaryStatusesFiltersAndPreservesHistory() throws Exception {
        var household = activeHousehold(2);
        String resident = household[2];
        var scheduled = ok(201, "POST", "/api/residence-records", registration(resident, "TEMPORARY_STAY", "2026-12-11", null));
        assertEquals("SCHEDULED", scheduled.get("status").asString());
        String id = scheduled.get("id").asString();
        assertEquals(409, call("POST", "/api/residence-records/" + id + "/end", Map.of("endDate", "2026-12-11", "version", 0)).statusCode());
        var cancelled = ok(200, "POST", "/api/residence-records/" + id + "/cancel", Map.of("reason", "Đăng ký nhầm", "version", 0));
        assertEquals("CANCELLED", cancelled.get("status").asString());
        assertEquals("Đăng ký nhầm", cancelled.get("cancelReason").asString());
        assertEquals(409, call("POST", "/api/residence-records/" + id + "/cancel", Map.of("reason", "Lặp", "version", 1)).statusCode());
        var active = ok(201, "POST", "/api/residence-records", registration(resident, "TEMPORARY_ABSENCE", "2026-12-09", "2026-12-10"));
        assertEquals("ACTIVE", active.get("status").asString());
        String path = "/api/residence-records/" + active.get("id").asString();
        assertEquals(409, call("POST", path + "/end", Map.of("endDate", "2026-12-09", "version", 7)).statusCode());
        var ended = ok(200, "POST", path + "/end", Map.of("endDate", "2026-12-09", "version", 0));
        assertEquals("ENDED", ended.get("status").asString());
        var equalDates = ok(201, "POST", "/api/residence-records", registration(resident, "TEMPORARY_STAY", "2026-12-10", "2026-12-10"));
        assertEquals("ACTIVE", equalDates.get("status").asString());
        assertEquals(409, call("POST", "/api/residence-records", registration(resident, "TEMPORARY_ABSENCE", "2026-12-10", null)).statusCode());
        assertEquals(1, ok(200, "GET", "/api/residence-records?residentId=" + resident + "&householdId=" + household[0] + "&type=TEMPORARY_STAY&status=ACTIVE&fromDate=2026-12-10&toDate=2026-12-10", null).get("totalElements").asInt());
        assertEquals(3, ok(200, "GET", "/api/residence-records?residentId=" + resident + "&size=1&page=2", null).get("totalElements").asInt());
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update("DELETE FROM residents WHERE id=?", resident));
    }
    @Test void invalidInputsAndUnauthorizedCallsNeverCreateRecords() throws Exception {
        var h = activeHousehold(2);
        long before = jdbc.queryForObject("SELECT COUNT(*) FROM residence_records", Long.class);
        for (var body : List.of(registration(h[2], "BAD", "2026-12-10", null), registration(h[2], "TEMPORARY_STAY", "2026-02-30", null),
                registration(h[2], "TEMPORARY_STAY", "2026-12-11", "2026-12-10"))) assertEquals(400, call("POST", "/api/residence-records", body).statusCode());
        assertEquals(404, call("POST", "/api/residence-records", registration("9223372036854775807", "TEMPORARY_STAY", "2026-12-10", null)).statusCode());
        String draftResident = resident(draft(apartment()));
        assertEquals(409, call("POST", "/api/residence-records", registration(draftResident, "TEMPORARY_STAY", "2026-12-10", null)).statusCode());
        for (String suffix : List.of("", "/1", "/1/end", "/1/cancel")) {
            for (String method : List.of("GET", "POST")) {
                if ((!suffix.isEmpty() && !suffix.equals("/1") && method.equals("GET"))
                        || (suffix.equals("/1") && method.equals("POST"))) continue;
                assertEquals(403, send(port, method, "/api/residence-records" + suffix, "{", "viewer").statusCode());
                assertEquals(401, send(port, method, "/api/residence-records" + suffix, "{", null).statusCode());
            }
        }
        for (String query : List.of("page=-1", "size=101", "status=BAD", "type=BAD", "residentId=1&residentId=2", "fromDate=2026-12-11&toDate=2026-12-10", "sort=note,asc"))
            assertEquals(400, call("GET", "/api/residence-records?" + query, null).statusCode());
        assertEquals(before, jdbc.queryForObject("SELECT COUNT(*) FROM residence_records", Long.class));
    }
    @Test void concurrentOverlappingRegistrationsCommitExactlyOneRecord() throws Exception {
        var h = activeHousehold(2);
        var start = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> results = new ArrayList<>();
            for (String type : List.of("TEMPORARY_STAY", "TEMPORARY_ABSENCE")) results.add(pool.submit(() -> {
                assertTrue(start.await(5, TimeUnit.SECONDS));
                return call("POST", "/api/residence-records", registration(h[2], type, "2026-12-10", null)).statusCode();
            }));
            start.countDown();
            var statuses = List.of(results.get(0).get(15, TimeUnit.SECONDS), results.get(1).get(15, TimeUnit.SECONDS)).stream().sorted().toList();
            assertEquals(List.of(201, 409), statuses);
        }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM residence_records WHERE resident_id=?", Integer.class, h[2]));
    }
    @Test void databaseRejectsInvalidDatesOrphanReferencesAndCancellationWithoutReason() throws Exception {
        var h = activeHousehold(2);
        String sql = "INSERT INTO residence_records(resident_id,household_id,type,start_date,end_date,created_at,updated_at) VALUES (?,?,'TEMPORARY_STAY','2026-12-10',?,CURRENT_TIMESTAMP,CURRENT_TIMESTAMP)";
        assertThrows(DataAccessException.class, () -> jdbc.update(sql, h[2], h[0], "2026-12-09"));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(sql, Long.MAX_VALUE, h[0], null));
        assertThrows(DataIntegrityViolationException.class, () -> jdbc.update(sql, h[2], Long.MAX_VALUE, null));
        var record = ok(201, "POST", "/api/residence-records", registration(h[2], "TEMPORARY_STAY", "2026-12-10", null));
        assertThrows(DataAccessException.class, () -> jdbc.update("UPDATE residence_records SET cancelled_at=CURRENT_TIMESTAMP WHERE id=?", record.get("id").asString()));
    }
    @Test void guestIsSeparateFromHouseholdResidentsAndExpiresAfterInclusiveEndDate() throws Exception {
        var h = activeHousehold(1);
        long residentsBefore = jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=?", Long.class, h[0]);
        String identity = String.format("%012d", ThreadLocalRandom.current().nextLong(900000000000L, 999999999999L));
        var guest = Map.of("householdId", h[0], "fullName", "Khách thử nghiệm", "dateOfBirth", "1990-01-02", "identityNumber", identity, "startDate", "2026-12-09", "endDate", "2026-12-10");
        long staysBefore = ok(200, "GET", "/api/statistics/residents", null).get("residence").get("temporaryStay").asLong();
        var created = ok(201, "POST", "/api/residence-records/guests", guest);
        assertTrue(created.get("residentId").isNull());
        assertEquals("Khách thử nghiệm", created.get("residentName").asString());
        var listedGuest = ok(200, "GET", "/api/residence-records?householdId=" + h[0], null).get("items").get(0);
        assertEquals(jdbc.queryForObject("SELECT code FROM households WHERE id=?", String.class, h[0]), listedGuest.get("householdCode").asString());
        assertEquals(jdbc.queryForObject("SELECT a.apartment_number FROM households h JOIN apartments a ON a.id=h.apartment_id WHERE h.id=?", String.class, h[0]), listedGuest.get("apartmentNumber").asString());
        assertEquals("ACTIVE", created.get("status").asString());
        assertEquals(staysBefore + 1, ok(200, "GET", "/api/statistics/residents", null).get("residence").get("temporaryStay").asLong());
        assertEquals(residentsBefore, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=?", Long.class, h[0]));
        assertEquals(409, call("POST", "/api/residence-records/guests", guest).statusCode());
        assertEquals(1, ok(200, "GET", "/api/residence-records?householdId=" + h[0] + "&type=TEMPORARY_STAY&status=ACTIVE", null).get("totalElements").asInt());
        var ended = new HashMap<String, Object>(guest); ended.put("startDate", "2026-12-01"); ended.put("endDate", "2026-12-08");
        assertEquals("ENDED", ok(201, "POST", "/api/residence-records/guests", ended).get("status").asString());
        var invalid = new HashMap<String, Object>(guest); invalid.remove("endDate");
        assertEquals(400, call("POST", "/api/residence-records/guests", invalid).statusCode());
        assertEquals(403, send(port, "POST", "/api/residence-records/guests", json.writeValueAsString(guest), "viewer").statusCode());
        assertEquals(401, send(port, "POST", "/api/residence-records/guests", json.writeValueAsString(guest), null).statusCode());
        ok(200, "POST", "/api/residence-records/" + created.get("id").asString() + "/cancel", Map.of("reason", "Đăng ký nhầm", "version", 0));
        assertEquals(staysBefore, ok(200, "GET", "/api/statistics/residents", null).get("residence").get("temporaryStay").asLong());
    }
    @Test void overlappingGuestRegistrationsAcrossHouseholdsAreSerialized() throws Exception {
        var a = activeHousehold(1); var b = activeHousehold(1);
        String identity = String.format("%012d", ThreadLocalRandom.current().nextLong(900000000000L, 999999999999L));
        var gate = new CountDownLatch(1);
        try (var pool = Executors.newFixedThreadPool(2)) {
            List<Future<Integer>> responses = new ArrayList<>();
            for (String household : List.of(a[0], b[0])) responses.add(pool.submit(() -> {
                gate.await();
                return call("POST", "/api/residence-records/guests", Map.of("householdId", household, "fullName", "Khách", "dateOfBirth", "1990-01-01", "identityNumber", identity, "startDate", "2026-12-10", "endDate", "2026-12-15")).statusCode();
            }));
            gate.countDown();
            assertEquals(List.of(201, 409), List.of(responses.get(0).get(15, TimeUnit.SECONDS), responses.get(1).get(15, TimeUnit.SECONDS)).stream().sorted().toList());
        }
    }
}
