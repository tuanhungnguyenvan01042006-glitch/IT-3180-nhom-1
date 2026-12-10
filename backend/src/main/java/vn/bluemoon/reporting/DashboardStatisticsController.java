package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/statistics/dashboard")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class DashboardStatisticsController {
    private final DashboardStatisticsService service;

    public DashboardStatisticsController(DashboardStatisticsService service) {
        this.service = service;
    }

    @GetMapping
    public DashboardStatisticsReport report(@RequestParam MultiValueMap<String, String> query) {
        Set<String> allowed = Set.of("from", "to", "groupBy");
        for (String key : query.keySet()) {
            if (!allowed.contains(key) || query.get(key).size() != 1) {
                throw invalid("Tham số truy vấn không hợp lệ hoặc bị lặp.");
            }
        }

        LocalDate from = parseDate(query.getFirst("from"), "Ngày bắt đầu không hợp lệ.");
        LocalDate to = parseDate(query.getFirst("to"), "Ngày kết thúc không hợp lệ.");
        if (from == null || to == null) {
            throw invalid("Cần nhập ngày bắt đầu và ngày kết thúc.");
        }
        if (from.isAfter(to)) {
            throw invalid("Ngày bắt đầu không được sau ngày kết thúc.");
        }

        TimeStatisticsGroupBy groupBy = parseGroupBy(query.getFirst("groupBy"));
        return service.report(from, to, groupBy);
    }

    private LocalDate parseDate(String value, String message) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw invalid(message);
        }
    }

    private TimeStatisticsGroupBy parseGroupBy(String value) {
        if (value == null || value.isBlank()) return TimeStatisticsGroupBy.MONTH;
        try {
            return TimeStatisticsGroupBy.valueOf(value.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw invalid("Cách nhóm thời gian không hợp lệ.");
        }
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
