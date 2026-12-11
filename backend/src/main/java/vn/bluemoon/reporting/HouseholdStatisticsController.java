package vn.bluemoon.reporting;

import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/statistics/households")
public class HouseholdStatisticsController {
    private final HouseholdStatisticsService service;

    public HouseholdStatisticsController(HouseholdStatisticsService service) {
        this.service = service;
    }

    @GetMapping
    public HouseholdStatisticsReport report(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of("householdId", "feeId"));
        Long householdId = parseId(query.getFirst("householdId"), "Cần chọn hộ gia đình.");
        if (householdId == null) {
            throw invalid("Cần chọn hộ gia đình.");
        }
        return service.report(householdId, parseId(query.getFirst("feeId"), "Khoản thu không hợp lệ."));
    }

    @GetMapping("/options")
    public HouseholdStatisticsOptions options(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of());
        return service.options();
    }

    private void validateQuery(MultiValueMap<String, String> query, Set<String> allowed) {
        for (String key : query.keySet()) {
            if (!allowed.contains(key) || query.get(key).size() != 1) {
                throw invalid("Tham số truy vấn không hợp lệ hoặc bị lặp.");
            }
        }
    }

    private Long parseId(String value, String message) {
        if (value == null || value.isBlank()) return null;
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException ex) {
            throw invalid(message);
        }
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
