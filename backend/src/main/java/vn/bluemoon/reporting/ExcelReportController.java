package vn.bluemoon.reporting;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/statistics/reports")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ExcelReportController {
    private final ExcelReportService service;

    public ExcelReportController(ExcelReportService service) {
        this.service = service;
    }

    @GetMapping("/debts.xlsx")
    public ResponseEntity<byte[]> debts(@RequestParam(required = false) String search,
                                        @RequestParam(required = false) String householdId,
                                        @RequestParam(required = false) String feeId,
                                        @RequestParam(required = false) String feeTypeId,
                                        @RequestParam(required = false) String collectionPeriodId,
                                        @RequestParam(required = false) String status,
                                        @RequestParam(required = false) String mandatory,
                                        @RequestParam MultiValueMap<String, String> query) {
        validate(query, Set.of("search", "householdId", "feeId", "feeTypeId", "collectionPeriodId", "status", "mandatory"));
        Long household = positiveId(householdId, "Mã hộ gia đình không hợp lệ.");
        Long fee = positiveId(feeId, "Mã khoản thu không hợp lệ.");
        Long feeType = positiveId(feeTypeId, "Mã loại phí không hợp lệ.");
        Long period = positiveId(collectionPeriodId, "Mã đợt thu không hợp lệ.");
        if (status != null && !status.isBlank() && !List.of("UNPAID", "PARTIALLY_PAID", "PAID").contains(status))
            throw badRequest("Trạng thái thanh toán không hợp lệ.");
        Boolean mandatoryFilter = null;
        if (mandatory != null && !mandatory.isBlank()) {
            if (!List.of("true", "false").contains(mandatory))
                throw badRequest("Bộ lọc tính chất khoản thu không hợp lệ.");
            mandatoryFilter = Boolean.valueOf(mandatory);
        }
        byte[] body = service.debtReport(search, household, fee, feeType, period, status, mandatoryFilter);
        return attachment(body, "blue-moon-cong-no.xlsx");
    }

    @GetMapping("/contributions.xlsx")
    public ResponseEntity<byte[]> contributions(@RequestParam(required = false) String feeTypeId,
                                                @RequestParam(required = false) String collectionPeriodId,
                                                @RequestParam(required = false) String mandatory,
                                                @RequestParam(required = false) String householdId,
                                                @RequestParam MultiValueMap<String, String> query) {
        validate(query, Set.of("feeTypeId", "collectionPeriodId", "mandatory", "householdId"));
        if (mandatory != null && !mandatory.isBlank() && !List.of("true", "false").contains(mandatory))
            throw badRequest("Bộ lọc tính chất khoản thu không hợp lệ.");
        byte[] body = service.contributionReport(positiveId(feeTypeId,"Loại phí không hợp lệ."),
                positiveId(collectionPeriodId, "Kỳ thu không hợp lệ."),
                mandatory == null || mandatory.isBlank() ? null : Boolean.valueOf(mandatory),
                positiveId(householdId, "Mã hộ gia đình không hợp lệ."));
        return attachment(body, "blue-moon-dong-gop.xlsx");
    }

    @GetMapping("/residents.xlsx")
    public ResponseEntity<byte[]> residents(@RequestParam(required = false) String householdId,
                                            @RequestParam(required = false) String status,
                                            @RequestParam(required = false) String search,
                                            @RequestParam(required = false) String fromDate,
                                            @RequestParam(required = false) String toDate,
                                            @RequestParam MultiValueMap<String, String> query) {
        validate(query, Set.of("householdId", "status", "search", "fromDate", "toDate"));
        LocalDate from = parseDate(fromDate, "fromDate");
        LocalDate to = parseDate(toDate, "toDate");
        if (from != null && to != null && to.isBefore(from))
            throw badRequest("Ngày kết thúc không được trước ngày bắt đầu.");
        if (status != null && !status.isBlank() && !List.of("ACTIVE", "INACTIVE").contains(status))
            throw badRequest("Trạng thái nhân khẩu không hợp lệ.");
        byte[] body = service.residentReport(positiveId(householdId, "Mã hộ gia đình không hợp lệ."),
                status, search, from, to);
        return attachment(body, "blue-moon-nhan-khau.xlsx");
    }

    private void validate(MultiValueMap<String, String> query, Set<String> allowed) {
        for (String key : query.keySet()) {
            if (!allowed.contains(key) || query.get(key).size() != 1)
                throw badRequest("Tham số không hợp lệ hoặc bị lặp.");
        }
    }

    private Long positiveId(String value, String message) {
        if (value == null || value.isBlank()) return null;
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException exception) {
            throw badRequest(message);
        }
    }

    private LocalDate parseDate(String value, String field) {
        if (value == null || value.isBlank()) return null;
        try {
            return LocalDate.parse(value);
        } catch (Exception exception) {
            throw badRequest("Giá trị " + field + " phải có định dạng yyyy-MM-dd.");
        }
    }

    private ResponseEntity<byte[]> attachment(byte[] body, String filename) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        headers.setContentDisposition(ContentDisposition.attachment().filename(filename).build());
        headers.setCacheControl("no-store");
        return new ResponseEntity<>(body, headers, HttpStatus.OK);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
