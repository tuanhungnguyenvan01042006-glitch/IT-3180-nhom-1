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
@RequestMapping("/api/statistics/residents")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentStatisticsController {
    private final ResidentStatisticsService service;

    public ResidentStatisticsController(ResidentStatisticsService service) {
        this.service = service;
    }

    @GetMapping
    public ResidentStatisticsReport statistics(@RequestParam MultiValueMap<String, String> query) {
        for (String key : query.keySet()) {
            if (!Set.of("fromDate", "toDate").contains(key) || query.get(key).size() != 1) {
                throw invalid("Tham số truy vấn không hợp lệ hoặc bị lặp.");
            }
        }
        String fromValue = query.getFirst("fromDate");
        String toValue = query.getFirst("toDate");
        if ((fromValue == null) != (toValue == null)) {
            throw invalid("Cần cung cấp đồng thời ngày bắt đầu và ngày kết thúc.");
        }
        LocalDate fromDate = parseDate(fromValue);
        LocalDate toDate = parseDate(toValue);
        if (fromDate != null && fromDate.isAfter(toDate)) {
            throw invalid("Ngày bắt đầu không được sau ngày kết thúc.");
        }
        return service.report(fromDate, toDate);
    }

    private LocalDate parseDate(String value) {
        if (value == null) return null;
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw invalid("Ngày phải theo định dạng YYYY-MM-DD.");
        }
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
