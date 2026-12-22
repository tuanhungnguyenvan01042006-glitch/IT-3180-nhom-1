package vn.bluemoon.resident.dto;

import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import com.fasterxml.jackson.annotation.JsonCreator;
import vn.bluemoon.resident.service.ApartmentException;

public final class HouseholdRequests {
    private HouseholdRequests() {}

    public record Official(long apartmentId, String note, ResidentRequests.Create head, LocalDate startMonth) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Official from(Map<String, Object> body) {
            allow(body, Set.of("apartmentId", "note", "head", "startMonth"));
            Object rawHead = body.get("head");
            if (!(rawHead instanceof Map<?, ?> head)) throw ApartmentException.invalid("head", "Cần nhập thông tin chủ hộ.");
            Map<String, Object> personal = new java.util.HashMap<>();
            for (var entry : head.entrySet()) {
                if (!(entry.getKey() instanceof String key)) throw ApartmentException.invalid("head", "Thông tin chủ hộ không hợp lệ.");
                personal.put(key, entry.getValue());
            }
            personal.put("householdId", "1");
            personal.put("relationship", "OTHER");
            ResidentRequests.Create parsedHead = ResidentRequests.Create.from(personal);
            if (parsedHead.identityNumber() == null)
                throw ApartmentException.invalid("identityNumber", "CCCD của chủ hộ là bắt buộc và gồm 12 chữ số.");
            LocalDate start;
            try { start = java.time.YearMonth.parse((String)body.get("startMonth")).atDay(1); }
            catch (RuntimeException ex) { throw ApartmentException.invalid("startMonth", "Chọn tháng chuyển đến hợp lệ."); }
            if (start.isAfter(LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh")).withDayOfMonth(1))) throw ApartmentException.invalid("startMonth", "Tháng chuyển đến không được ở tương lai.");
            return new Official(id(body.get("apartmentId"), "apartmentId"), HouseholdRequests.note(body.get("note")), parsedHead, start);
        }
    }

    public record Create(String code, long apartmentId, String note) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Create from(Map<String, Object> body) {
            allow(body, Set.of("code", "apartmentId", "note"));
            Object rawCode = body.get("code");
            if (!(rawCode instanceof String code)) throw ApartmentException.invalid("code", "Mã hộ phải là chuỗi.");
            String normalized = code.trim();
            if (!normalized.matches("[A-Za-z0-9][A-Za-z0-9-]{0,31}"))
                throw ApartmentException.invalid("code", "Mã hộ gồm 1–32 ký tự ASCII, số hoặc dấu gạch ngang.");
            return new Create(normalized.toUpperCase(Locale.ROOT), id(body.get("apartmentId"), "apartmentId"),
                    HouseholdRequests.note(body.get("note")));
        }
    }

    public record Update(Long apartmentId, String note, boolean apartmentIdProvided,
                         boolean noteProvided, long version) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Update from(Map<String, Object> body) {
            allow(body, Set.of("apartmentId", "note", "version"));
            if (!body.containsKey("version")) throw ApartmentException.invalid("version", "Thiếu phiên bản dữ liệu.");
            Long apartmentId = body.containsKey("apartmentId")
                    ? id(body.get("apartmentId"), "apartmentId") : null;
            String note = body.containsKey("note") ? HouseholdRequests.note(body.get("note")) : null;
            return new Update(apartmentId, note, body.containsKey("apartmentId"),
                    body.containsKey("note"), HouseholdRequests.version(body.get("version")));
        }
    }

    public record Activate(long headResidentId, LocalDate startedOn, long version) {
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Activate from(Map<String, Object> body) {
            allow(body, Set.of("headResidentId", "startedOn", "version"));
            for (String required : Set.of("headResidentId", "startedOn", "version")) {
                if (!body.containsKey(required))
                    throw ApartmentException.invalid(required, "Thiếu trường bắt buộc.");
            }
            Object rawStartedOn = body.get("startedOn");
            if (!(rawStartedOn instanceof String value))
                throw ApartmentException.invalid("startedOn", "Ngày bắt đầu phải theo định dạng YYYY-MM-DD.");
            LocalDate startedOn;
            try {
                startedOn = LocalDate.parse(value);
            } catch (DateTimeParseException ex) {
                throw ApartmentException.invalid("startedOn", "Ngày bắt đầu không hợp lệ.");
            }
            return new Activate(id(body.get("headResidentId"), "headResidentId"), startedOn,
                    HouseholdRequests.version(body.get("version")));
        }
    }

    public static long id(Object raw, String field) {
        if (!(raw instanceof String value) || !value.matches("[1-9][0-9]{0,18}"))
            throw ApartmentException.invalid(field, "ID phải là chuỗi số nguyên dương.");
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException ex) {
            throw ApartmentException.invalid(field, "ID không hợp lệ.");
        }
    }

    public static long version(Object raw) {
        if (!(raw instanceof Integer || raw instanceof Long) || ((Number) raw).longValue() < 0
                || ((Number) raw).longValue() > 9007199254740991L)
            throw ApartmentException.invalid("version", "Phiên bản phải là số nguyên không âm hợp lệ.");
        return ((Number) raw).longValue();
    }

    private static String note(Object raw) {
        if (raw == null) return null;
        if (!(raw instanceof String value)) throw ApartmentException.invalid("note", "Ghi chú phải là chuỗi.");
        String normalized = value.trim();
        if (normalized.length() > 500) throw ApartmentException.invalid("note", "Ghi chú không được quá 500 ký tự.");
        return normalized.isEmpty() ? null : normalized;
    }

    private static void allow(Map<String, Object> body, Set<String> fields) {
        if (body == null) throw ApartmentException.invalid("body", "Cần nhập dữ liệu.");
        for (String key : body.keySet()) {
            if (!fields.contains(key)) throw ApartmentException.invalid("body", "Có trường không được phép thay đổi.");
        }
    }
}
