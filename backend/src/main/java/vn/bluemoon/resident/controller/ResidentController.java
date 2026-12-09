package vn.bluemoon.resident.controller;

import java.net.URI;
import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import vn.bluemoon.resident.dto.HouseholdRequests;
import vn.bluemoon.resident.dto.ResidentRequests;
import vn.bluemoon.resident.dto.ResidentView;
import vn.bluemoon.resident.service.ApartmentException;
import vn.bluemoon.resident.service.ResidentService;

@RestController
@RequestMapping("/api/residents")
@Tag(name = "Nhân khẩu")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentController {
    private final ResidentService service;

    public ResidentController(ResidentService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Danh sách nhân khẩu theo hộ; không trả CCCD")
    public ResidentView.Page list(@RequestParam MultiValueMap<String, String> query) {
        for (String key : query.keySet()) {
            if (!Set.of("householdId", "status", "page", "size", "sort").contains(key) || query.get(key).size() != 1)
                throw ApartmentException.invalid("query", "Tham số không hợp lệ hoặc bị lặp.");
        }
        try {
            long householdId = HouseholdRequests.id(query.getOrDefault("householdId", List.of()).getFirst(), "householdId");
            return service.list(householdId, query.getOrDefault("status", List.of()).stream().findFirst().orElse(null),
                    Integer.parseInt(query.getOrDefault("page", List.of("0")).getFirst()),
                    Integer.parseInt(query.getOrDefault("size", List.of("20")).getFirst()),
                    query.getOrDefault("sort", List.of("id,asc")).getFirst());
        } catch (NumberFormatException ex) {
            throw ApartmentException.invalid("page", "Trang và số dòng phải là số nguyên.");
        } catch (java.util.NoSuchElementException ex) {
            throw ApartmentException.invalid("householdId", "Cần chỉ định hộ gia đình.");
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết nhân khẩu; không trả CCCD")
    public ResidentView get(@PathVariable String id) {
        return service.get(HouseholdRequests.id(id, "id"));
    }

    @PostMapping
    @Operation(summary = "Thêm nhân khẩu ban đầu vào hộ nháp")
    public ResponseEntity<ResidentView> create(@RequestBody ResidentRequests.Create input) {
        ResidentView value = service.create(input);
        return ResponseEntity.created(URI.create("/api/residents/" + value.id())).body(value);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật thông tin cá nhân; không đổi hộ hoặc quan hệ")
    public ResidentView update(@PathVariable String id, @RequestBody ResidentRequests.Update input) {
        return service.update(HouseholdRequests.id(id, "id"), input);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Ngừng nhân khẩu trong hộ nháp, giữ dữ liệu")
    public ResponseEntity<Void> deactivate(@PathVariable String id, @RequestParam String expectedVersion) {
        service.deactivate(HouseholdRequests.id(id, "id"), expectedVersion(expectedVersion));
        return ResponseEntity.noContent().build();
    }

    private long expectedVersion(String value) {
        if (!value.matches("(?:0|[1-9][0-9]{0,15})"))
            throw ApartmentException.invalid("expectedVersion", "Phiên bản không hợp lệ.");
        try {
            long version = Long.parseLong(value);
            if (version > 9007199254740991L) throw new NumberFormatException();
            return version;
        } catch (NumberFormatException ex) {
            throw ApartmentException.invalid("expectedVersion", "Phiên bản không hợp lệ.");
        }
    }
}
