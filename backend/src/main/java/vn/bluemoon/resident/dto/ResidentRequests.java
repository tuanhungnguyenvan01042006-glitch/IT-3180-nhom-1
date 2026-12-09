package vn.bluemoon.resident.dto;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.Set;
import com.fasterxml.jackson.annotation.JsonCreator;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.service.ApartmentException;

public final class ResidentRequests {
    private ResidentRequests() {}

    public record Create(long householdId, String fullName, LocalDate dateOfBirth, Resident.Gender gender,
                         String identityNumber, Resident.Relationship relationship) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Create from(Map<String, Object> body) {
            allow(body, Set.of("householdId", "fullName", "dateOfBirth", "gender", "identityNumber", "relationship"));
            return new Create(HouseholdRequests.id(body.get("householdId"), "householdId"),
                    ResidentRequests.fullName(body.get("fullName")), birthDate(body.get("dateOfBirth")),
                    ResidentRequests.gender(body.get("gender")), identity(body.get("identityNumber")),
                    ResidentRequests.relationship(body.get("relationship")));
        }
    }

    public record Update(String fullName, LocalDate dateOfBirth, Resident.Gender gender,
                         String identityNumber, Resident.Relationship relationship,
                         boolean relationshipProvided, boolean identityProvided, long version) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Update from(Map<String, Object> body) {
            allow(body, Set.of("fullName", "dateOfBirth", "gender", "identityNumber", "relationship", "version"));
            for (String required : Set.of("fullName", "dateOfBirth", "gender", "version")) {
                if (!body.containsKey(required))
                    throw ApartmentException.invalid(required, "Thiếu trường bắt buộc.");
            }
            return new Update(ResidentRequests.fullName(body.get("fullName")), birthDate(body.get("dateOfBirth")),
                    ResidentRequests.gender(body.get("gender")), identity(body.get("identityNumber")),
                    body.containsKey("relationship") ? ResidentRequests.relationship(body.get("relationship")) : null,
                    body.containsKey("relationship"), body.containsKey("identityNumber"), HouseholdRequests.version(body.get("version")));
        }
    }

    private static String fullName(Object raw) {
        if (!(raw instanceof String value)) throw ApartmentException.invalid("fullName", "Họ tên phải là chuỗi.");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 120)
            throw ApartmentException.invalid("fullName", "Họ tên phải từ 1 đến 120 ký tự.");
        return normalized;
    }

    private static LocalDate birthDate(Object raw) {
        if (!(raw instanceof String value))
            throw ApartmentException.invalid("dateOfBirth", "Ngày sinh phải theo định dạng YYYY-MM-DD.");
        LocalDate date;
        try {
            date = LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw ApartmentException.invalid("dateOfBirth", "Ngày sinh không hợp lệ.");
        }
        if (date.isAfter(LocalDate.now(ZoneId.of("Asia/Ho_Chi_Minh"))))
            throw ApartmentException.invalid("dateOfBirth", "Ngày sinh không được ở tương lai.");
        return date;
    }

    private static Resident.Gender gender(Object raw) {
        if (!(raw instanceof String value)) throw ApartmentException.invalid("gender", "Giới tính không hợp lệ.");
        try {
            return Resident.Gender.valueOf(value);
        } catch (IllegalArgumentException ex) {
            throw ApartmentException.invalid("gender", "Giới tính phải là MALE, FEMALE, OTHER hoặc UNSPECIFIED.");
        }
    }

    private static Resident.Relationship relationship(Object raw) {
        if (!(raw instanceof String value)) throw ApartmentException.invalid("relationship", "Quan hệ không hợp lệ.");
        try {
            Resident.Relationship relationship = Resident.Relationship.valueOf(value);
            if (relationship == Resident.Relationship.HEAD)
                throw ApartmentException.invalid("relationship", "Chủ hộ chỉ được gán khi kích hoạt hộ.");
            return relationship;
        } catch (IllegalArgumentException ex) {
            throw ApartmentException.invalid("relationship", "Quan hệ nhân khẩu không hợp lệ.");
        }
    }

    private static String identity(Object raw) {
        if (raw == null) return null;
        if (!(raw instanceof String value))
            throw ApartmentException.invalid("identityNumber", "Số CCCD phải là chuỗi.");
        String normalized = value.trim();
        if (normalized.isEmpty()) return null;
        if (!normalized.matches("[0-9]{12}"))
            throw ApartmentException.invalid("identityNumber", "Số CCCD phải gồm đúng 12 chữ số.");
        return normalized;
    }

    private static void allow(Map<String, Object> body, Set<String> fields) {
        if (body == null) throw ApartmentException.invalid("body", "Cần nhập dữ liệu.");
        for (String key : body.keySet()) {
            if (!fields.contains(key)) throw ApartmentException.invalid("body", "Có trường không được phép thay đổi.");
        }
    }
}
