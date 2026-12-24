package vn.bluemoon.resident;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import static org.junit.jupiter.api.Assertions.*;

class InitialHeadStatisticsIntegrationTests extends ResidentWorkflowTestSupport {
    private long added(String from, String to) throws Exception {
        JsonNode report = ok(200, "GET", "/api/statistics/residents?fromDate=" + from + "&toDate=" + to, null);
        for (JsonNode item : report.get("changesByType")) if (item.get("type").asString().equals("ADD")) return item.get("count").asLong();
        throw new AssertionError("Missing ADD category");
    }

    @Test void initialHeadCountsByMoveInMonthAndExistingAddIsNotCountedTwice() throws Exception {
        String apartment = apartment();
        long before = added("2025-01-01", "2025-01-31");
        long later = added("2026-12-01", "2026-12-22");
        String identity = String.format("%012d", ThreadLocalRandom.current().nextLong(800000000000L, 899999999999L));
        var home = ok(201, "POST", "/api/households", Map.of("apartmentId", apartment, "startMonth", "2025-01", "head", Map.of(
                "fullName", "Chủ hộ kiểm thử", "dateOfBirth", "1990-01-01", "gender", "OTHER", "identityNumber", identity)));
        assertEquals(before + 1, added("2025-01-01", "2025-01-31"));
        assertEquals(later, added("2026-12-01", "2026-12-22"));

        long actor = jdbc.queryForObject("SELECT id FROM users WHERE status='ACTIVE' ORDER BY id DESC LIMIT 1", Long.class);
        String key = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO resident_changes(resident_id,change_type,effective_on,to_household_id,recorded_by,recorded_at,reason,after_state,operation_id,command_key,request_hash) VALUES (?,'ADD',?,?,?,CURRENT_TIMESTAMP,'Test','{}',?,?,?)",
                home.get("headResidentId").asString(), "2025-01-10", home.get("id").asString(), actor, key, key, "a".repeat(64));
        assertEquals(before + 1, added("2025-01-01", "2025-01-31"));
    }

    @Test void monthOverlapsPartialDateRangesAndExistingPersonIsNotAdded() throws Exception {
        long may = added("2015-05-15", "2015-05-20");
        long april = added("2015-04-01", "2015-04-30");
        String identity = String.format("%012d", ThreadLocalRandom.current().nextLong(800000000000L, 899999999999L));
        var home = ok(201, "POST", "/api/households", Map.of("apartmentId", apartment(), "startMonth", "2015-05", "head", Map.of(
                "fullName", "Kiểm thử múi giờ", "dateOfBirth", "1990-01-01", "gender", "OTHER", "identityNumber", identity)));
        String id = home.get("id").asString();
        String head = home.get("headResidentId").asString();
        assertEquals(may + 1, added("2015-05-15", "2015-05-20"));
        assertEquals(april, added("2015-04-01", "2015-04-30"));
        jdbc.update("UPDATE residents SET created_at='2010-01-01 00:00:00' WHERE id=?", head);
        assertEquals(may, added("2015-05-15", "2015-05-20"));
        jdbc.update("UPDATE residents r JOIN households h ON h.id=? SET r.created_at=h.created_at WHERE r.id=?", id, head);
        jdbc.update("UPDATE apartment_occupancies SET start_month=NULL WHERE household_id=?", id);
        assertEquals(may, added("2015-05-15", "2015-05-20"));
    }
}
