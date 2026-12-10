package vn.bluemoon.resident.dto;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import com.fasterxml.jackson.annotation.JsonCreator;
import io.swagger.v3.oas.annotations.media.Schema;
import vn.bluemoon.resident.service.ApartmentException;

public final class ApartmentRequests {
    private ApartmentRequests() {}
    public record Create(String apartmentNumber, short floor, @Schema(type = "string", example = "75.50") BigDecimal area) {
        public Create {
            apartmentNumber = number(apartmentNumber);
            validateValues(floor,area);
        }
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Create from(Map<String,Object> body) {
            allow(body,Set.of("apartmentNumber","floor","area"));
            return new Create(string(body,"apartmentNumber"),ApartmentRequests.floor(body),ApartmentRequests.area(body));
        }
    }
    public record Update(String apartmentNumber, short floor, @Schema(type = "string", example = "75.50") BigDecimal area, long version) {
        public Update { apartmentNumber = number(apartmentNumber); validateValues(floor,area); ApartmentRequests.version(version); }
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Update from(Map<String,Object> body) {
            allow(body,Set.of("apartmentNumber","floor","area","version"));
            return new Update(string(body,"apartmentNumber"),ApartmentRequests.floor(body),ApartmentRequests.area(body),ApartmentRequests.version(body.get("version")));
        }
    }
    private static String number(String value) {
        if (value == null || !value.trim().matches("[A-Za-z0-9][A-Za-z0-9-]{0,31}"))
            throw ApartmentException.invalid("apartmentNumber", "Số căn hộ gồm 1–32 ký tự chữ, số hoặc dấu gạch ngang.");
        return value.trim().toUpperCase(Locale.ROOT);
    }
    private static void allow(Map<String,Object> body, Set<String> fields) {
        if (body == null) throw ApartmentException.invalid("body","Cần nhập dữ liệu.");
        for (String key : body.keySet()) if (!fields.contains(key))
            throw ApartmentException.invalid("body","Có trường không được phép thay đổi.");
    }
    private static void validateValues(short floor,BigDecimal area) {
        if (floor < 6 || floor > 30) throw ApartmentException.invalid("floor","Tầng phải từ 6 đến 30.");
        if (area == null || area.compareTo(new BigDecimal("40")) < 0 || area.scale() > 2 || area.compareTo(new BigDecimal("350")) > 0)
            throw ApartmentException.invalid("area","Diện tích phải từ 40 đến 350 m² và tối đa 2 chữ số lẻ.");
    }
    private static String string(Map<String,Object> body, String key) {
        if (!(body.get(key) instanceof String value)) throw ApartmentException.invalid(key,"Giá trị phải là chuỗi.");
        return value;
    }
    private static short floor(Map<String,Object> body) {
        Object value = body.get("floor");
        if (!(value instanceof Integer number) || number < 6 || number > 30)
            throw ApartmentException.invalid("floor","Tầng phải là số nguyên từ 6 đến 30.");
        return number.shortValue();
    }
    private static BigDecimal area(Map<String,Object> body) {
        String raw = string(body,"area");
        if (!raw.matches("(?:0|[1-9][0-9]{0,7})(?:\\.[0-9]{1,2})?"))
            throw ApartmentException.invalid("area","Diện tích tối đa 8 chữ số nguyên và 2 chữ số thập phân.");
        BigDecimal value = new BigDecimal(raw);
        if (value.signum() <= 0) throw ApartmentException.invalid("area","Diện tích phải lớn hơn 0.");
        return value.setScale(2);
    }
    public static long version(Object raw) {
        if (!(raw instanceof Integer || raw instanceof Long) || ((Number)raw).longValue() < 0
                || ((Number)raw).longValue() > 9007199254740991L)
            throw ApartmentException.invalid("version","Phiên bản phải là số nguyên không âm hợp lệ.");
        return ((Number)raw).longValue();
    }
}
