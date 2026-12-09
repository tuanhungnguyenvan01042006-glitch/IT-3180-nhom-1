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
    public record Create(String code, short floor, @Schema(type = "string", example = "75.50") BigDecimal area) {
        public Create {
            if (code == null || !code.trim().matches("[A-Za-z0-9][A-Za-z0-9-]{0,31}"))
                throw ApartmentException.invalid("code","Mã căn hộ không hợp lệ.");
            code = code.trim().toUpperCase(Locale.ROOT);
            validateValues(floor,area);
        }
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Create from(Map<String,Object> body) {
            allow(body,Set.of("code","floor","area"));
            String raw = string(body,"code").trim();
            if (!raw.matches("[A-Za-z0-9][A-Za-z0-9-]{0,31}"))
                throw ApartmentException.invalid("code","Mã gồm 1–32 ký tự chữ ASCII, số hoặc dấu gạch ngang.");
            return new Create(raw.toUpperCase(Locale.ROOT),ApartmentRequests.floor(body),ApartmentRequests.area(body));
        }
    }
    public record Update(short floor, @Schema(type = "string", example = "75.50") BigDecimal area, long version) {
        public Update { validateValues(floor,area); ApartmentRequests.version(version); }
        @JsonCreator(mode = JsonCreator.Mode.DELEGATING)
        public static Update from(Map<String,Object> body) {
            allow(body,Set.of("floor","area","version"));
            return new Update(ApartmentRequests.floor(body),ApartmentRequests.area(body),ApartmentRequests.version(body.get("version")));
        }
    }
    private static void allow(Map<String,Object> body, Set<String> fields) {
        if (body == null) throw ApartmentException.invalid("body","Cần nhập dữ liệu.");
        for (String key : body.keySet()) if (!fields.contains(key))
            throw ApartmentException.invalid("body","Có trường không được phép thay đổi.");
    }
    private static void validateValues(short floor,BigDecimal area) {
        if (floor < 1 || floor > 100) throw ApartmentException.invalid("floor","Tầng phải từ 1 đến 100.");
        if (area == null || area.signum() <= 0 || area.scale() > 2 || area.compareTo(new BigDecimal("99999999.99")) > 0)
            throw ApartmentException.invalid("area","Diện tích phải dương, tối đa 8 chữ số nguyên và 2 chữ số lẻ.");
    }
    private static String string(Map<String,Object> body, String key) {
        if (!(body.get(key) instanceof String value)) throw ApartmentException.invalid(key,"Giá trị phải là chuỗi.");
        return value;
    }
    private static short floor(Map<String,Object> body) {
        Object value = body.get("floor");
        if (!(value instanceof Integer number) || number < 1 || number > 100)
            throw ApartmentException.invalid("floor","Tầng phải là số nguyên từ 1 đến 100.");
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
