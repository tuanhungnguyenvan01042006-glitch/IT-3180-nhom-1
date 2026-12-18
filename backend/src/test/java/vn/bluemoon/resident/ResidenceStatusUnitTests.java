package vn.bluemoon.resident;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import vn.bluemoon.resident.entity.ResidenceRecord;
import static org.junit.jupiter.api.Assertions.assertEquals;

class ResidenceStatusUnitTests {
    @Test void statusIncludesBothBoundaryDatesAndCancellationTakesPriority() {
        var start = LocalDate.of(2030, 1, 1);
        var end = LocalDate.of(2030, 1, 2);
        var record = new ResidenceRecord(1, 1, ResidenceRecord.Type.TEMPORARY_STAY, start, end, null);
        assertEquals(ResidenceRecord.Status.SCHEDULED, record.statusOn(start.minusDays(1)));
        assertEquals(ResidenceRecord.Status.ACTIVE, record.statusOn(start));
        assertEquals(ResidenceRecord.Status.ACTIVE, record.statusOn(end));
        assertEquals(ResidenceRecord.Status.ENDED, record.statusOn(end.plusDays(1)));
        record.cancel(Instant.parse("2030-01-01T00:00:00Z"), "Kiểm thử");
        assertEquals(ResidenceRecord.Status.CANCELLED, record.statusOn(start));
    }
}
