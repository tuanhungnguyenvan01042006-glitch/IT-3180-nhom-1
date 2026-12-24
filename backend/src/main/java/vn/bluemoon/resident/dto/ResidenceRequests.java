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
    public record GuestCreate(long householdId, String fullName, LocalDate dateOfBirth, String identityNumber, LocalDate startDate, LocalDate endDate, String note) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static GuestCreate from(Map<String, Object> body) {
            allow(body, Set.of("householdId", "fullName", "dateOfBirth", "identityNumber", "startDate", "endDate", "note"));
            String identity = text(body.get("identityNumber"), "identityNumber", 12, true);
            if (!identity.matches("[0-9]{12}")) throw vn.bluemoon.resident.service.ApartmentException.invalid("identityNumber", "CCCD phải gồm 12 chữ số.");
            LocalDate birth = date(body.get("dateOfBirth"), "dateOfBirth", true);
            if (birth.isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")))) throw vn.bluemoon.resident.service.ApartmentException.invalid("dateOfBirth", "Ngày sinh không được ở tương lai.");
            return new GuestCreate(HouseholdRequests.id(body.get("householdId"), "householdId"), text(body.get("fullName"), "fullName", 120, true), birth, identity,
                    date(body.get("startDate"), "startDate", true), date(body.get("endDate"), "endDate", true), text(body.get("note"), "note", 500, false));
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
