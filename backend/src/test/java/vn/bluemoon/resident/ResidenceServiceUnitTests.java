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

class ResidenceServiceUnitTests {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-15T17:00:00Z"), ZoneId.of("Asia/Ho_Chi_Minh"));
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 16);
    private final ResidenceRecordRepository records = mock(ResidenceRecordRepository.class);
    private final ResidentRepository residents = mock(ResidentRepository.class);
    private final HouseholdRepository households = mock(HouseholdRepository.class);
    private final ResidenceService service = new ResidenceService(records, residents, households, mock(ApartmentAccess.class), CLOCK, mock(org.springframework.jdbc.core.JdbcTemplate.class));

    @Test
    void sameDayResidenceIsActiveAtBothInclusiveBounds() {
        stubActiveResident();
        stubSave();
        var result = service.create(request(TODAY, TODAY));
        assertEquals("ACTIVE", result.status());
        assertEquals(TODAY, result.startDate());
        assertEquals(TODAY, result.endDate());
    }

    @Test
    void openEndedResidenceIsScheduledBeforeItsStart() {
        stubActiveResident();
        stubSave();
        var result = service.create(request(TODAY.plusDays(1), null));
        assertEquals("SCHEDULED", result.status());
        assertNull(result.endDate());
    }

    @Test
    void rejectsEndBeforeStartWithoutLookingUpResident() {
        var error = assertThrows(ApartmentException.class, () -> service.create(request(TODAY, TODAY.minusDays(1))));
        assertEquals("endDate", error.fieldErrors().getFirst().field());
        verifyNoInteractions(records, residents, households);
    }

    @Test
    void rejectsOverlapAtSharedBoundaryWithoutSaving() {
        stubActiveResident();
        when(records.countOverlapping(9L, TODAY, TODAY.plusDays(1))).thenReturn(1L);
        assertEquals("RESIDENCE_OVERLAP", assertThrows(ApartmentException.class,
                () -> service.create(request(TODAY, TODAY.plusDays(1)))).code());
        verify(records, never()).saveAndFlush(any(ResidenceRecord.class));
    }

    @Test
    void allowsFutureEndForOpenResidence() {
        stubActiveResident();
        var record = new ResidenceRecord(9L, 5L, ResidenceRecord.Type.TEMPORARY_STAY, TODAY, null, null);
        ReflectionTestUtils.setField(record, "id", 17L);
        when(records.findById(17L)).thenReturn(Optional.of(record));
        when(records.findLockedById(17L)).thenReturn(Optional.of(record));
        var result = service.end(17L, new ResidenceRequests.End(TODAY.plusDays(1), 0));
        assertEquals(TODAY.plusDays(1), record.getEndDate());
        assertEquals("ACTIVE", result.status());
        verify(records).flush();
    }

    @Test
    void rejectsExtendingResidencePastExistingEnd() {
        stubActiveResident();
        var record = new ResidenceRecord(9L, 5L, ResidenceRecord.Type.TEMPORARY_STAY, TODAY, TODAY.plusDays(2), null);
        when(records.findById(17L)).thenReturn(Optional.of(record));
        when(records.findLockedById(17L)).thenReturn(Optional.of(record));
        var error = assertThrows(ApartmentException.class,
                () -> service.end(17L, new ResidenceRequests.End(TODAY.plusDays(3), 0)));
        assertEquals("endDate", error.fieldErrors().getFirst().field());
        assertEquals(TODAY.plusDays(2), record.getEndDate());
        verify(records, never()).flush();
    }

    private void stubActiveResident() {
        var household = new Household("HH-01", 4L, null);
        household.activate(9L, TODAY.minusDays(1));
        var resident = new Resident(5L, "Resident", TODAY.minusYears(20), Resident.Gender.OTHER, null, Resident.Relationship.HEAD);
        ReflectionTestUtils.setField(resident, "id", 9L);
        when(residents.findHouseholdIdById(9L)).thenReturn(Optional.of(5L));
        when(residents.findLockedById(9L)).thenReturn(Optional.of(resident));
        when(households.findLockedById(5L)).thenReturn(Optional.of(household));
        when(households.findById(5L)).thenReturn(Optional.of(household));
    }

    private void stubSave() {
        when(records.saveAndFlush(any(ResidenceRecord.class))).thenAnswer(call -> {
            ResidenceRecord record = call.getArgument(0);
            ReflectionTestUtils.setField(record, "id", 17L);
            return record;
        });
    }

    private static ResidenceRequests.Create request(LocalDate start, LocalDate end) {
        return new ResidenceRequests.Create(9L, ResidenceRecord.Type.TEMPORARY_STAY, start, end, null);
    }
}
