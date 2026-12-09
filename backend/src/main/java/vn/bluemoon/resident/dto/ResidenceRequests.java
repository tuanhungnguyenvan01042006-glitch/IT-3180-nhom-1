package vn.bluemoon.resident.dto;

import java.time.LocalDate;
import java.util.Map;
import java.util.Set;
import com.fasterxml.jackson.annotation.JsonCreator;
import vn.bluemoon.resident.entity.ResidenceRecord;
import static vn.bluemoon.resident.dto.ResidentInput.*;

public final class ResidenceRequests {
    private ResidenceRequests() {}
    public record Create(long residentId, ResidenceRecord.Type type, LocalDate startDate, LocalDate endDate, String note) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Create from(Map<String, Object> body) {
            allow(body, Set.of("residentId", "type", "startDate", "endDate", "note"));
            return new Create(HouseholdRequests.id(body.get("residentId"), "residentId"),
                    enumeration(body.get("type"), "type", ResidenceRecord.Type.class),
                    date(body.get("startDate"), "startDate", true), date(body.get("endDate"), "endDate", false),
                    text(body.get("note"), "note", 500, false));
        }
    }
    public record End(LocalDate endDate, long version) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static End from(Map<String, Object> body) {
            allow(body, Set.of("endDate", "version"));
            return new End(date(body.get("endDate"), "endDate", true), HouseholdRequests.version(body.get("version")));
        }
    }
    public record Cancel(String reason, long version) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Cancel from(Map<String, Object> body) {
            allow(body, Set.of("reason", "version"));
            return new Cancel(text(body.get("reason"), "reason", 500, true), HouseholdRequests.version(body.get("version")));
        }
    }
}
