package vn.bluemoon.resident;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import vn.bluemoon.resident.entity.ResidentChange;
import vn.bluemoon.resident.repository.ResidentChangeRepository;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResidentChangeRollbackTests extends ResidentWorkflowTestSupport {
    @MockitoSpyBean ResidentChangeRepository changeSpy;
    @org.springframework.beans.factory.annotation.Autowired jakarta.persistence.EntityManager entityManager;
    @Test void failureAfterFirstHistoryRowRollsBackSplitHeadsMembershipAndNewHousehold() throws Exception {
        var h = activeHousehold(2); String targetApartment = apartment(); String code = "ROLLBACK-" + System.nanoTime();
        var body = command(versions(List.of(h[0]), List.of(h[1], h[2])));
        body.putAll(Map.of("residentIds", List.of(h[1]), "newHouseholdCode", code, "apartmentId", targetApartment,
                "sourceHeadId", h[2], "targetHeadId", h[1], "sourceRelationships", Map.of(), "targetRelationships", Map.of()));
        var writes = new AtomicInteger();
        doAnswer(invocation -> {
            if (writes.incrementAndGet() == 2) throw new IllegalStateException("Synthetic history write failure");
            ResidentChange row = invocation.getArgument(0);
            entityManager.persist(row);
            entityManager.flush();
            return row;
        }).when(changeSpy).save(any(ResidentChange.class));
        try { assertEquals(500, change("/api/households/" + h[0] + "/split", body, UUID.randomUUID().toString()).statusCode()); }
        finally { reset(changeSpy); }
        assertEquals(2, writes.get());
        assertEquals(h[1], jdbc.queryForObject("SELECT head_resident_id FROM households WHERE id=?", String.class, h[0]));
        assertEquals(2, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=?", Integer.class, h[0]));
        assertEquals("HEAD", jdbc.queryForObject("SELECT relationship FROM residents WHERE id=?", String.class, h[1]));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM households WHERE apartment_id=?", Integer.class, targetApartment));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE from_household_id=?", Integer.class, h[0]));
    }
    @Test void failedAuditInsertRollsBackAddedResident() throws Exception {
        var h = activeHousehold(1); var body = command(versions(List.of(h[0]), List.of()));
        body.putAll(Map.of("toHouseholdId", h[0], "fullName", "Rollback", "dateOfBirth", "2000-01-01", "gender", "OTHER", "relationship", "OTHER"));
        doThrow(new IllegalStateException("Synthetic history write failure")).when(changeSpy).save(any(ResidentChange.class));
        try { assertEquals(500, change("/api/resident-changes/add", body, UUID.randomUUID().toString()).statusCode()); }
        finally { reset(changeSpy); }
        assertEquals(1, jdbc.queryForObject("SELECT COUNT(*) FROM residents WHERE household_id=?", Integer.class, h[0]));
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM resident_changes WHERE to_household_id=?", Integer.class, h[0]));
    }
}
