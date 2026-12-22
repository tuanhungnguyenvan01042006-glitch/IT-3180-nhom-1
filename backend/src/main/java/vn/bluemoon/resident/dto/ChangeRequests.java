package vn.bluemoon.resident.dto;

import java.time.LocalDate;
import java.util.*;
import vn.bluemoon.resident.entity.Resident;
import vn.bluemoon.resident.entity.ResidentChange.Type;
import vn.bluemoon.resident.service.ApartmentException;
import static vn.bluemoon.resident.dto.ResidentInput.*;

public final class ChangeRequests {
    private ChangeRequests() {}
    public sealed interface Command permits Movement, Head, Split, CloseHousehold {
        Type type(); LocalDate effectiveOn(); String reason(); Map<String, Long> expectedVersions();
    }
    public record CloseHousehold(long householdId, LocalDate effectiveOn, LocalDate endMonth, String reason,
            Map<String, Long> expectedVersions) implements Command {
        public Type type() { return Type.MOVE_OUT; }
    }
    public static CloseHousehold closeHousehold(long householdId, Map<String, Object> body) {
        allow(body, Set.of("effectiveOn", "endMonth", "reason", "expectedVersions"));
        return new CloseHousehold(householdId, date(body.get("effectiveOn"), "effectiveOn", true),
                month(body.get("endMonth")), text(body.get("reason"), "reason", 500, true), versions(body.get("expectedVersions")));
    }
    private static LocalDate month(Object value) {
        try { return java.time.YearMonth.parse((String)value).atDay(1); }
        catch (RuntimeException ex) { throw ApartmentException.invalid("endMonth", "Chọn tháng chuyển đi hợp lệ."); }
    }
    public record Movement(Type type, Long residentId, Long fromHouseholdId, Long toHouseholdId,
            Resident.Relationship relationship, ResidentRequests.Create newResident,
            LocalDate effectiveOn, String reason, Map<String, Long> expectedVersions) implements Command {}
    public record Head(long householdId, long newHeadResidentId, Map<Long, Resident.Relationship> relationships,
            LocalDate effectiveOn, String reason, Map<String, Long> expectedVersions, String identityNumber) implements Command {
        public Type type() { return Type.HEAD_CHANGE; }
    }
    public record Split(long householdId, List<Long> residentIds, String newHouseholdCode, long apartmentId,
            long sourceHeadId, long targetHeadId, Map<Long, Resident.Relationship> sourceRelationships,
            Map<Long, Resident.Relationship> targetRelationships, LocalDate effectiveOn, String reason,
            Map<String, Long> expectedVersions) implements Command {
        public Type type() { return Type.SPLIT; }
    }
    public static Command movement(Type type, Map<String, Object> body) {
        Set<String> fields = new HashSet<>(Set.of("effectiveOn", "reason", "expectedVersions"));
        if (type != Type.ADD) fields.add("residentId");
        if (type == Type.MOVE_OUT || type == Type.TRANSFER) fields.add("fromHouseholdId");
        if (type != Type.MOVE_OUT) { fields.add("toHouseholdId"); fields.add("relationship"); }
        if (type == Type.ADD) fields.addAll(Set.of("fullName", "dateOfBirth", "gender", "identityNumber"));
        allow(body, fields);
        Long resident = type == Type.ADD ? null : HouseholdRequests.id(body.get("residentId"), "residentId");
        Long from = type == Type.MOVE_OUT || type == Type.TRANSFER ? HouseholdRequests.id(body.get("fromHouseholdId"), "fromHouseholdId") : null;
        Long to = type == Type.MOVE_OUT ? null : HouseholdRequests.id(body.get("toHouseholdId"), "toHouseholdId");
        Resident.Relationship relationship = type == Type.MOVE_OUT ? null : relation(body.get("relationship"));
        ResidentRequests.Create created = null;
        if (type == Type.ADD) {
            Map<String, Object> personal = new HashMap<>();
            for (String field : Set.of("fullName", "dateOfBirth", "gender", "identityNumber", "relationship"))
                if (body.containsKey(field)) personal.put(field, body.get(field));
            personal.put("householdId", to.toString()); created = ResidentRequests.Create.from(personal);
        }
        return new Movement(type, resident, from, to, relationship, created, date(body.get("effectiveOn"), "effectiveOn", true),
                text(body.get("reason"), "reason", 500, true), versions(body.get("expectedVersions")));
    }
    public static Head head(long householdId, Map<String, Object> body) {
        allow(body, Set.of("newHeadResidentId", "relationships", "effectiveOn", "reason", "expectedVersions", "identityNumber"));
        String identity = text(body.get("identityNumber"), "identityNumber", 12, false);
        if (identity != null && !identity.matches("[0-9]{12}")) throw ApartmentException.invalid("identityNumber", "CCCD phải gồm đúng 12 chữ số.");
        return new Head(householdId, HouseholdRequests.id(body.get("newHeadResidentId"), "newHeadResidentId"),
                relations(body.get("relationships"), "relationships"), date(body.get("effectiveOn"), "effectiveOn", true),
                text(body.get("reason"), "reason", 500, true), versions(body.get("expectedVersions")), identity);
    }
    public static Split split(long householdId, Map<String, Object> body) {
        allow(body, Set.of("residentIds", "newHouseholdCode", "apartmentId", "sourceHeadId", "targetHeadId", "sourceRelationships", "targetRelationships", "effectiveOn", "reason", "expectedVersions"));
        if (!(body.get("residentIds") instanceof List<?> rawIds) || rawIds.isEmpty() || rawIds.size() > 1000)
            throw ApartmentException.invalid("residentIds", "Chọn từ 1 đến 1000 nhân khẩu để tách.");
        List<Long> ids = rawIds.stream().map(id -> HouseholdRequests.id(id, "residentIds")).sorted().toList();
        if (new HashSet<>(ids).size() != ids.size()) throw ApartmentException.invalid("residentIds", "Nhân khẩu bị lặp.");
        return new Split(householdId, ids, "", HouseholdRequests.id(body.get("apartmentId"), "apartmentId"),
                HouseholdRequests.id(body.get("sourceHeadId"), "sourceHeadId"), HouseholdRequests.id(body.get("targetHeadId"), "targetHeadId"),
                relations(body.get("sourceRelationships"), "sourceRelationships"), relations(body.get("targetRelationships"), "targetRelationships"),
                date(body.get("effectiveOn"), "effectiveOn", true), text(body.get("reason"), "reason", 500, true), versions(body.get("expectedVersions")));
    }
    private static Resident.Relationship relation(Object raw) {
        var value = enumeration(raw, "relationship", Resident.Relationship.class);
        if (value == Resident.Relationship.HEAD) throw ApartmentException.invalid("relationship", "Chủ hộ cần được chọn qua nghiệp vụ đổi chủ hộ.");
        return value;
    }
    private static Map<Long, Resident.Relationship> relations(Object raw, String field) {
        if (!(raw instanceof Map<?, ?> map)) throw ApartmentException.invalid(field, "Cần ánh xạ quan hệ cho các thành viên còn lại.");
        Map<Long, Resident.Relationship> result = new TreeMap<>();
        map.forEach((key, value) -> result.put(HouseholdRequests.id(key, field), relation(value)));
        return result;
    }
    private static Map<String, Long> versions(Object raw) {
        if (!(raw instanceof Map<?, ?> map) || map.isEmpty()) throw ApartmentException.invalid("expectedVersions", "Cần phiên bản hộ và nhân khẩu bị tác động.");
        Map<String, Long> result = new TreeMap<>();
        map.forEach((key, value) -> {
            if (!(key instanceof String name) || !name.matches("(?:household|resident):[1-9][0-9]{0,18}"))
                throw ApartmentException.invalid("expectedVersions", "Khóa phiên bản phải là household:ID hoặc resident:ID.");
            HouseholdRequests.id(name.substring(name.indexOf(':') + 1), "expectedVersions");
            result.put(name, HouseholdRequests.version(value));
        });
        return result;
    }
}
