package vn.bluemoon.payment;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Read filters only. Financial obligations and payments keep their existing identities. */
final class FeeCategory {
    private FeeCategory() {}
    static String condition(String category) {
        if (category == null || category.isBlank() || category.equals("ALL")) return "";
        String utilityCodes = "('ELECTRICITY_V2','WATER_V2','INTERNET_V2','PARKING_V2')";
        return switch (category) {
            case "UTILITY" -> " AND ft.code IN ('ELECTRICITY_V2','WATER_V2','INTERNET_V2')";
            case "PARKING" -> " AND ft.code='PARKING_V2'";
            case "STANDARD" -> " AND ft.code NOT IN " + utilityCodes;
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Nhóm phí không hợp lệ.");
        };
    }
}
