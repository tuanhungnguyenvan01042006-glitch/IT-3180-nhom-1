package vn.bluemoon.resident;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import vn.bluemoon.resident.api.*;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.entity.*;
import vn.bluemoon.resident.repository.*;
import vn.bluemoon.resident.service.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HouseholdServiceUnitTests {
    private static final LocalDate START = LocalDate.of(2026, 12, 16);
    private final HouseholdRepository households = mock(HouseholdRepository.class);
    private final ApartmentRepository apartments = mock(ApartmentRepository.class);
    private final ResidentRepository residents = mock(ResidentRepository.class);
    private final HouseholdService service = new HouseholdService(households, apartments, residents,
            mock(ApartmentAccess.class), mock(HouseholdCodeGenerator.class), mock(OccupancyService.class));

    @Test
    void activatesDraftAndAssignsItsActiveResidentAsHead() {
        Household draft = stubDraft();
        Resident head = stubHead(5L);

        HouseholdView view = service.activate(5L, new HouseholdRequests.Activate(9L, START, 0));

        assertEquals("ACTIVE", view.status());
        assertEquals("9", view.headResidentId());
        assertEquals(START, view.startedOn());
        assertEquals(Resident.Relationship.HEAD, head.getRelationship());
        assertEquals(Household.Status.ACTIVE, draft.getStatus());
    }

    @Test
    void rejectsStaleVersionBeforeChangingHead() {
        Household draft = stubDraft();
        assertEquals("STALE_VERSION", assertThrows(ApartmentException.class,
                () -> service.activate(5L, new HouseholdRequests.Activate(9L, START, 1))).code());
        assertEquals(Household.Status.DRAFT, draft.getStatus());
        verifyNoInteractions(residents);
    }

    @Test
    void rejectsHeadFromAnotherHouseholdWithoutMutatingEitherEntity() {
        Household draft = stubDraft();
        Resident head = stubHead(6L);
        assertEquals("INVALID_HEAD", assertThrows(ApartmentException.class,
                () -> service.activate(5L, new HouseholdRequests.Activate(9L, START, 0))).code());
        assertEquals(Household.Status.DRAFT, draft.getStatus());
        assertEquals(Resident.Relationship.CHILD, head.getRelationship());
    }

    @Test
    void rejectsActivationWhenApartmentAlreadyHasActiveHousehold() {
        Household draft = stubDraft();
        when(households.findLockedByApartmentIdAndStatus(4L, Household.Status.ACTIVE))
                .thenReturn(List.of(new Household("HH-02", 4L, null)));
        assertEquals("ACTIVE_HOUSEHOLD_EXISTS", assertThrows(ApartmentException.class,
                () -> service.activate(5L, new HouseholdRequests.Activate(9L, START, 0))).code());
        assertEquals(Household.Status.DRAFT, draft.getStatus());
        verifyNoInteractions(residents);
    }

    private Household stubDraft() {
        var draft = new Household("HH-01", 4L, null);
        ReflectionTestUtils.setField(draft, "id", 5L);
        var apartment = new Apartment("A-04", "604", (short) 6, new java.math.BigDecimal("40.00"));
        ReflectionTestUtils.setField(apartment, "id", 4L);
        when(households.findApartmentIdById(5L)).thenReturn(Optional.of(4L));
        when(apartments.findLockedById(4L)).thenReturn(Optional.of(apartment));
        when(households.findLockedById(5L)).thenReturn(Optional.of(draft));
        return draft;
    }

    private Resident stubHead(long householdId) {
        var head = new Resident(householdId, "Resident", START.minusYears(20),
                Resident.Gender.OTHER, null, Resident.Relationship.CHILD);
        ReflectionTestUtils.setField(head, "id", 9L);
        when(residents.findLockedById(9L)).thenReturn(Optional.of(head));
        return head;
    }
}
