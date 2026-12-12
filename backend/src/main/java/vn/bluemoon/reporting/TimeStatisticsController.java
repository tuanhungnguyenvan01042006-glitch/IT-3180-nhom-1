package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/statistics/time")
public class TimeStatisticsController {
    private final TimeStatisticsService service;

    public TimeStatisticsController(TimeStatisticsService service) {
        this.service = service;
    }

    @GetMapping
    public TimeStatisticsReport report(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query);
        LocalDate from = parseDate(query.getFirst("from"), "Ngày bắt đầu không hợp lệ.");
        LocalDate to = parseDate(query.getFirst("to"), "Ngày kết thúc không hợp lệ.");
        if (from == null || to == null) {
            throw invalid("Cần nhập ngày bắt đầu và ngày kết thúc.");
        }
        if (from.isAfter(to)) {
            throw invalid("Ngày bắt đầu không được sau ngày kết thúc.");
        }
        TimeStatisticsGroupBy groupBy = parseGroupBy(query.getFirst("groupBy"));
        String kind=query.getFirst("mandatory");
        if (kind != null && !kind.equals("true") && !kind.equals("false")) throw invalid("Tính chất khoản thu không hợp lệ.");
        return service.report(from, to, groupBy, kind == null ? true : Boolean.valueOf(kind), parseId(query.getFirst("feeTypeId")), parseId(query.getFirst("collectionPeriodId")), parseId(query.getFirst("householdId")));
    }

    private void validateQuery(MultiValueMap<String, String> query) {
        Set<String> allowed = Set.of("from", "to", "groupBy", "mandatory", "feeTypeId", "collectionPeriodId", "householdId");
        for (String key : query.keySet()) {
            if (!allowed.contains(key) || query.get(key).size() != 1) {
                throw invalid("Tham số truy vấn không hợp lệ hoặc bị lặp.");
            }
        }
    }

    private Long parseId(String value) {
        if (value == null || value.isBlank()) return null;
        try { long id=Long.parseLong(value); if(id<=0) throw new NumberFormatException(); return id; }
        catch(NumberFormatException ex) { throw invalid("Mã lọc không hợp lệ."); }
    }

    private LocalDate parseDate(String value, String message) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException ex) {
            throw invalid(message);
        }
    }

    private TimeStatisticsGroupBy parseGroupBy(String value) {
        if (value == null || value.isBlank()) return TimeStatisticsGroupBy.MONTH;
        try {
            return TimeStatisticsGroupBy.valueOf(value.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw invalid("Cách nhóm thời gian không hợp lệ.");
        }
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
