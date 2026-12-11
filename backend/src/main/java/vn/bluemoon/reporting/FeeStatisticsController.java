package vn.bluemoon.reporting;

import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/statistics/fees")
public class FeeStatisticsController {
    private final FeeStatisticsService service;

    public FeeStatisticsController(FeeStatisticsService service) {
        this.service = service;
    }

    @GetMapping
    public FeeStatisticsReport statistics(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of("feeTypeId", "collectionPeriodId", "mandatory"));
        return service.report(
                parseId(query.getFirst("feeTypeId"), "Loại phí không hợp lệ."),
                parseId(query.getFirst("collectionPeriodId"), "Kỳ thu không hợp lệ."),
                parseMandatory(query.getFirst("mandatory")));
    }

    @GetMapping("/options")
    public FeeStatisticsOptions options(@RequestParam MultiValueMap<String, String> query) {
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

    private Boolean parseMandatory(String value) {
        if (value == null || value.isBlank()) return null;
        if ("true".equals(value)) return true;
        if ("false".equals(value)) return false;
        throw invalid("Tính chất khoản thu không hợp lệ.");
    }

    private ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
