package vn.bluemoon.resident.dto;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.*;
import org.springframework.data.domain.*;
import org.springframework.util.MultiValueMap;
import vn.bluemoon.resident.service.ApartmentException;

/** Shared strict parsing for resident commands; never accepts actor or server-owned fields. */
public final class ResidentInput {
    private ResidentInput() {}
    public static void allow(Map<String, ?> body, Set<String> fields) {
        if (body == null) throw ApartmentException.invalid("body", "Cần nhập dữ liệu.");
        for (String key : body.keySet()) if (!fields.contains(key))
            throw ApartmentException.invalid(key, "Trường không được phép.");
    }
    public static void query(MultiValueMap<String, String> query, Set<String> fields) {
        allow(query, fields);
        for (var values : query.values()) if (values.size() != 1)
            throw ApartmentException.invalid("query", "Tham số không được lặp.");
    }
    public static String text(Object raw, String field, int max, boolean required) {
        if (raw == null && !required) return null;
        if (!(raw instanceof String value) || value.trim().length() > max || (required && value.isBlank()))
            throw ApartmentException.invalid(field, "Giá trị không hợp lệ, tối đa " + max + " ký tự.");
        return value.isBlank() ? null : value.trim();
    }
    public static LocalDate date(Object raw, String field, boolean required) {
        if (raw == null && !required) return null;
        if (raw instanceof String value && value.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
            try { return LocalDate.parse(value); } catch (DateTimeParseException ignored) { }
        }
        throw ApartmentException.invalid(field, "Ngày phải hợp lệ, theo YYYY-MM-DD.");
    }
    public static <E extends Enum<E>> E enumeration(Object raw, String field, Class<E> type) {
        if (raw instanceof String value) {
            try { return Enum.valueOf(type, value); } catch (IllegalArgumentException ignored) { }
        }
        throw ApartmentException.invalid(field, "Giá trị không hợp lệ.");
    }
    public static PageRequest page(MultiValueMap<String, String> query, Set<String> sorts, String defaultSort) {
        try {
            int page = Integer.parseInt(query.getOrDefault("page", List.of("0")).getFirst());
            int size = Integer.parseInt(query.getOrDefault("size", List.of("20")).getFirst());
            if (page < 0 || size < 1 || size > 100) throw new NumberFormatException();
            String[] parts = query.getOrDefault("sort", List.of(defaultSort)).getFirst().split(",", -1);
            if (parts.length != 2 || !sorts.contains(parts[0]) || !Set.of("asc", "desc").contains(parts[1]))
                throw ApartmentException.invalid("sort", "Thứ tự sắp xếp không hợp lệ.");
            Sort sort = Sort.by(Sort.Direction.fromString(parts[1]), parts[0]);
            if (!parts[0].equals("id")) sort = sort.and(Sort.by("id"));
            return PageRequest.of(page, size, sort);
        } catch (NumberFormatException ex) { throw ApartmentException.invalid("page", "Trang không âm, số dòng từ 1 đến 100."); }
    }
}
