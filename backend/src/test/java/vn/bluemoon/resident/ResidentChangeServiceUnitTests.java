package vn.bluemoon.resident;

import java.time.*;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.test.util.ReflectionTestUtils;
import vn.bluemoon.resident.api.*;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.entity.*;
import vn.bluemoon.resident.repository.*;
import vn.bluemoon.resident.service.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ResidentChangeServiceUnitTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-15T17:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
    private static final String KEY = "8aba56bf-92a3-4827-b92e-77821004ea95";
    private static final Map<String, Long> VERSIONS = Map.of("household:5", 0L, "resident:9", 0L, "resident:10", 0L);

    private final ApartmentRepository apartments = mock(ApartmentRepository.class);
    private final HouseholdRepository households = mock(HouseholdRepository.class);
    private final ResidentRepository residents = mock(ResidentRepository.class);
    private final ResidenceRecordRepository records = mock(ResidenceRecordRepository.class);
    private final ResidentChangeRepository changes = mock(ResidentChangeRepository.class);
    private final AuthenticatedActor actors = mock(AuthenticatedActor.class);
    private final HouseholdCodeGenerator codes = mock(HouseholdCodeGenerator.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);

    private final ResidentChangeService service = new ResidentChangeService(apartments, households, residents,
            records, changes, mock(ApartmentAccess.class), actors, CLOCK, transactions, codes, mock(OccupancyService.class));
    private final Household source = new Household("HH-05", 4L, null);
    private final Resident originalHead = resident(9L, Resident.Relationship.HEAD);
    private final Resident member = resident(10L, Resident.Relationship.CHILD);

    @BeforeEach
    void stubCommandBoundary() {
        when(actors.requireId()).thenReturn(1L);
        when(transactions.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
    }

    @Test
    void changesHeadAndRecordsBothResidents() {
        stubSource();
        var history = captureHistory();
        var command = new ChangeRequests.Head(5L, 10L, Map.of(9L, Resident.Relationship.PARENT),
                TODAY, "Update head", VERSIONS, null);
        var result = service.execute(command, KEY);

        assertEquals(10L, source.getHeadResidentId());
        assertEquals(Resident.Relationship.HEAD, member.getRelationship());
        assertEquals(Resident.Relationship.PARENT, originalHead.getRelationship());
        assertEquals("5", result.targetHouseholdId());
        assertEquals(List.of(9L, 10L), history.stream().map(ResidentChange::getResidentId).toList());
        assertTrue(history.get(1).getAfterState().contains("\"headResidentId\":\"10\""));
    }

    @Test
    void rejectsHeadChangeWithIncompleteRelationshipMap() {
        stubSource();
        var command = new ChangeRequests.Head(5L, 10L, Map.of(), TODAY, "Update head", VERSIONS, null);
        assertEquals("INVALID_RELATIONSHIPS", assertThrows(ApartmentException.class,
                () -> service.execute(command, KEY)).code());
        assertEquals(9L, source.getHeadResidentId());
        verify(changes, never()).save(any(ResidentChange.class));
    }

    @Test
    void splitsOneMemberAndMaintainsOneHeadInEachHousehold() {
        stubSource();
        stubApartment(7L);
        var history = captureHistory();
        when(codes.next()).thenReturn("HH-06");
        var saved = new ArrayList<Household>();
        when(households.saveAndFlush(any(Household.class))).thenAnswer(call -> {
            Household target = call.getArgument(0);
            ReflectionTestUtils.setField(target, "id", 6L);
            saved.add(target);
            return target;
        });

        var result = service.execute(split(List.of(10L)), KEY);

        assertEquals("6", result.targetHouseholdId());
        assertEquals(5L, originalHead.getHouseholdId());
        assertEquals(9L, source.getHeadResidentId());
        assertEquals(6L, member.getHouseholdId());
        assertEquals(Resident.Relationship.HEAD, member.getRelationship());
        assertEquals(10L, saved.getFirst().getHeadResidentId());
        assertEquals(Household.Status.ACTIVE, saved.getFirst().getStatus());
        assertEquals(6L, history.get(1).getToHouseholdId());
    }

    @Test
    void rejectsSplitThatWouldLeaveSourceHouseholdEmpty() {
        stubSource();
        stubApartment(7L);
        assertEquals("INVALID_MEMBERS", assertThrows(ApartmentException.class,
                () -> service.execute(split(List.of(9L, 10L)), KEY)).code());
        assertEquals(5L, member.getHouseholdId());
        verify(households, never()).saveAndFlush(any(Household.class));
    }

    @Test
    void rejectsEffectiveDateBeforeVietnamToday() {
        var command = new ChangeRequests.Head(5L, 10L, Map.of(9L, Resident.Relationship.PARENT),
                TODAY.minusDays(1), "Update head", VERSIONS, null);
        var error = assertThrows(ApartmentException.class, () -> service.execute(command, KEY));
        assertEquals("effectiveOn", error.fieldErrors().getFirst().field());
        verifyNoInteractions(households, residents);
    }

    private void stubSource() {
        ReflectionTestUtils.setField(source, "id", 5L);
        source.activate(9L, TODAY.minusDays(1));
        stubApartment(4L);
        when(households.findApartmentIdById(5L)).thenReturn(Optional.of(4L));
        when(households.findLockedById(5L)).thenReturn(Optional.of(source));
        when(residents.findIdsByHouseholdIds(Set.of(5L))).thenReturn(List.of(9L, 10L));
        when(residents.findLockedById(9L)).thenReturn(Optional.of(originalHead));
        when(residents.findLockedById(10L)).thenReturn(Optional.of(member));
    }

    private void stubApartment(long id) {
        var apartment = new Apartment("A-" + id, "60" + id, (short) 6, new java.math.BigDecimal("40.00"));
        ReflectionTestUtils.setField(apartment, "id", id);
        when(apartments.findLockedById(id)).thenReturn(Optional.of(apartment));
    }

    private List<ResidentChange> captureHistory() {
        List<ResidentChange> history = new ArrayList<>();
        when(changes.save(any(ResidentChange.class))).thenAnswer(call -> {
            ResidentChange entry = call.getArgument(0);
            history.add(entry);
            return entry;
        });
        when(changes.findByOperationIdOrderById(KEY)).thenReturn(history);
        return history;
    }

    private static Resident resident(long id, Resident.Relationship relationship) {
        var resident = new Resident(5L, "Resident " + id, TODAY.minusYears(20), Resident.Gender.OTHER, String.format("%012d", id), relationship);
        ReflectionTestUtils.setField(resident, "id", id);
        return resident;
    }

    private static ChangeRequests.Split split(List<Long> selected) {
        return new ChangeRequests.Split(5L, selected, null, 7L, 9L, 10L,
                Map.of(), Map.of(), TODAY, "Split household", VERSIONS);
    }
}
