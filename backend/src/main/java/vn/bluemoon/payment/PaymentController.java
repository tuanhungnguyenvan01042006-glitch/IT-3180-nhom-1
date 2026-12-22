package vn.bluemoon.payment;

import jakarta.validation.Valid;
import java.security.Principal;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.util.MultiValueMap;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/payments")
public class PaymentController {
    private final PaymentService service;
    private final ReceivableService receivables;
    private final PaymentHistoryService history;
    private final ContributionQueryService contributions;

    public PaymentController(PaymentService service, ReceivableService receivables, PaymentHistoryService history, ContributionQueryService contributions) {
        this.service = service;
        this.receivables = receivables;
        this.history = history;
        this.contributions = contributions;
    }

    @GetMapping("/contributions/options")
    public ContributionOptions contributionOptions(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of());
        return contributions.options();
    }

    @GetMapping("/receivables")
    public ReceivablePage receivables(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of("page", "size", "search", "householdId", "collectionPeriodId", "status", "scope", "feeTypeId", "feeCategory"));
        try {
            return receivables.list(
                    Integer.parseInt(query.getOrDefault("page", List.of("0")).getFirst()),
                    Integer.parseInt(query.getOrDefault("size", List.of("20")).getFirst()),
                    query.getFirst("search"),
                    query.getFirst("householdId"),
                    query.getFirst("collectionPeriodId"),
                    query.getFirst("status"), query.getFirst("scope"), query.getFirst("feeTypeId"), query.getFirst("feeCategory"));
        } catch (NumberFormatException ex) {
            throw new org.springframework.web.server.ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Trang và số dòng phải là số nguyên.");
        }
    }

    @GetMapping("/receivables/options")
    public ReceivableFilterOptions receivableFilterOptions(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of("feeCategory"));
        return receivables.filterOptions(query.getFirst("feeCategory"));
    }

    @GetMapping("/history")
    public PaymentHistoryPage history(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of("page", "size", "fromDate", "toDate", "householdId", "feeId", "sort", "source", "feeCategory"));
        return history.list(query);
    }

    @GetMapping("/history/options")
    public PaymentHistoryOptions historyOptions(@RequestParam MultiValueMap<String, String> query) {
        validateQuery(query, Set.of("source", "feeCategory"));
        return history.options(query.getFirst("source"), query.getFirst("feeCategory"));
    }

    @GetMapping("/history/{id}")
    public PaymentHistoryView historyDetail(@org.springframework.web.bind.annotation.PathVariable String id) {
        return history.detail(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentView record(
            @RequestHeader("Idempotency-Key") UUID idempotencyKey,
            @Valid @RequestBody PaymentRequest request,
            Principal principal) {
        return service.record(request, idempotencyKey, principal.getName());
    }

    @PostMapping("/contributions")
    @ResponseStatus(HttpStatus.CREATED)
    public ContributionView contribute(@RequestHeader("Idempotency-Key") UUID key,
            @Valid @RequestBody ContributionRequest request, Principal principal) {
        return service.recordContribution(request, key, principal.getName());
    }

    @PatchMapping("/history/{id}")
    public PaymentAdjustmentView adjust(
            @PathVariable String id,
            @Valid @RequestBody PaymentAdjustmentRequest request,
            Principal principal) {
        return service.adjust(id, request, principal.getName());
    }

    @PostMapping("/history/{id}/cancel")
    public PaymentAdjustmentView cancel(
            @PathVariable String id,
            @Valid @RequestBody PaymentCancellationRequest request,
            Principal principal) {
        return service.cancel(id, request, principal.getName());
    }

    private void validateQuery(MultiValueMap<String, String> query, Set<String> allowed) {
        for (String key : query.keySet()) {
            if (!allowed.contains(key) || query.get(key).size() != 1) {
                throw new org.springframework.web.server.ResponseStatusException(
                        HttpStatus.BAD_REQUEST, "Tham số truy vấn không hợp lệ hoặc bị lặp.");
            }
        }
    }
}
