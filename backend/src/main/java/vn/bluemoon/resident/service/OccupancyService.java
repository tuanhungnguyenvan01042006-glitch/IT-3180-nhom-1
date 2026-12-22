package vn.bluemoon.resident.service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import vn.bluemoon.resident.api.ApartmentAccess;

@Service
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class OccupancyService {
    private final JdbcTemplate jdbc;
    private final ApartmentAccess access;
    public OccupancyService(JdbcTemplate jdbc, ApartmentAccess access) { this.jdbc = jdbc; this.access = access; }
    public void start(long apartment, long household, long head, LocalDate date) {
        LocalDate month = date.withDayOfMonth(1);
        var overlaps = jdbc.queryForObject("SELECT COUNT(*) FROM apartment_occupancies WHERE apartment_id=? AND (end_month IS NULL OR end_month>?)", Long.class, apartment, month);
        if (overlaps != null && overlaps > 0) throw new ApartmentException(HttpStatus.CONFLICT, "OCCUPANCY_OVERLAP", "Căn hộ đã có hộ cư trú trong khoảng tháng này.");
        jdbc.update("INSERT INTO apartment_occupancies(apartment_id,household_id,start_month,head_resident_id,area_snapshot) SELECT id,?,?,?,area FROM apartments WHERE id=?", household, month, head, apartment);
    }
    public void close(long household, LocalDate date) {
        LocalDate month = date.withDayOfMonth(1);
        int count = jdbc.update("UPDATE apartment_occupancies SET end_month=? WHERE household_id=? AND end_month IS NULL AND (start_month IS NULL OR start_month<=?)", month, household, month);
        if (count != 1) throw new ApartmentException(HttpStatus.CONFLICT, "INVALID_OCCUPANCY", "Không thể kết thúc lịch sử cư trú; kiểm tra tháng chuyển đi.");
    }
    public List<Map<String,Object>> history(long apartment) {
        access.requireRead();
        return jdbc.queryForList("SELECT o.id,h.code AS household_code,DATE_FORMAT(o.start_month,'%Y-%m') AS start_month,DATE_FORMAT(o.end_month,'%Y-%m') AS end_month,r.full_name AS head_name FROM apartment_occupancies o JOIN households h ON h.id=o.household_id LEFT JOIN residents r ON r.id=o.head_resident_id WHERE o.apartment_id=? ORDER BY o.start_month DESC,o.id DESC", apartment);
    }
}
