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
import vn.bluemoon.resident.dto.HouseholdView;
import vn.bluemoon.resident.service.ApartmentException;
import vn.bluemoon.resident.service.HouseholdService;

@RestController
@RequestMapping("/api/households")
@Tag(name = "Hộ gia đình")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class HouseholdController {
    private final HouseholdService service;

    public HouseholdController(HouseholdService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "Danh sách hộ gia đình, phân trang từ 0")
    public HouseholdView.Page list(@RequestParam MultiValueMap<String, String> query) {
        for (String key : query.keySet()) {
            if (!Set.of("page", "size", "sort", "code", "headName", "apartmentCode", "status").contains(key) || query.get(key).size() != 1)
                throw ApartmentException.invalid("query", "Tham số không hợp lệ hoặc bị lặp.");
        }
        try {
            return service.search(Integer.parseInt(query.getOrDefault("page", List.of("0")).getFirst()),
                    Integer.parseInt(query.getOrDefault("size", List.of("20")).getFirst()),
                    query.getOrDefault("sort", List.of("id,asc")).getFirst(),
                    query.getFirst("code"), query.getFirst("headName"), query.getFirst("apartmentCode"), query.getFirst("status"));
        } catch (NumberFormatException ex) {
            throw ApartmentException.invalid("page", "Trang và số dòng phải là số nguyên.");
        }
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết hộ gia đình")
    public HouseholdView get(@PathVariable String id) {
        return service.get(id(id));
    }

    @PostMapping
    @Operation(summary = "Tạo hộ đang hoạt động cùng chủ hộ")
    public ResponseEntity<HouseholdView> create(@RequestBody HouseholdRequests.Official input) {
        HouseholdView value = service.createOfficial(input);
        return ResponseEntity.created(URI.create("/api/households/" + value.id())).body(value);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật hộ nháp; mã hộ bất biến")
    public HouseholdView update(@PathVariable String id, @RequestBody HouseholdRequests.Update input) {
        return service.update(id(id), input);
    }

    @PostMapping("/{id}/activate")
    @Operation(summary = "Kích hoạt hộ và gán chủ hộ ban đầu")
    public HouseholdView activate(@PathVariable String id, @RequestBody HouseholdRequests.Activate input) {
        return service.activate(id(id), input);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Ngừng sử dụng hộ nháp, không xóa dữ liệu")
    public ResponseEntity<Void> deactivate(@PathVariable String id, @RequestParam String expectedVersion) {
        service.deactivate(id(id), version(expectedVersion));
        return ResponseEntity.noContent().build();
    }

    private long id(String value) {
        return HouseholdRequests.id(value, "id");
    }

    private long version(String value) {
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
