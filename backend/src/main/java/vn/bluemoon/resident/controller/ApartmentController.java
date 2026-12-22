package vn.bluemoon.resident.controller;

import java.net.URI;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.service.*;

@RestController
@RequestMapping("/api/apartments")
@Tag(name = "Căn hộ")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ApartmentController {
    private final ApartmentService service;
    private final OccupancyService occupancy;
    public ApartmentController(ApartmentService service, OccupancyService occupancy) { this.service = service; this.occupancy = occupancy; }
    @GetMapping @Operation(summary = "Danh sách căn hộ, phân trang từ 0, tối đa 100 dòng")
    public ApartmentView.Page list(@RequestParam MultiValueMap<String,String> query) {
        for (String key : query.keySet()) if (!Set.of("page","size","sort","apartmentNumber","floor","minArea","maxArea","status").contains(key) || query.get(key).size() != 1)
            throw ApartmentException.invalid("query","Tham số không hợp lệ hoặc bị lặp.");
        try { return service.list(Integer.parseInt(query.getOrDefault("page",java.util.List.of("0")).getFirst()),
                Integer.parseInt(query.getOrDefault("size",java.util.List.of("20")).getFirst()),query.getOrDefault("sort",java.util.List.of("id,asc")).getFirst(), query.getFirst("apartmentNumber"), query.getFirst("floor"), query.getFirst("minArea"), query.getFirst("maxArea"), query.getFirst("status")); }
        catch (NumberFormatException ex) { throw ApartmentException.invalid("page","Trang và số dòng phải là số nguyên."); }
    }
    @GetMapping("/summary") public java.util.Map<String,Long> summary() { return service.summary(); }
    @GetMapping("/{id}/history") public java.util.List<java.util.Map<String,Object>> history(@PathVariable String id) { return occupancy.history(id(id)); }
    @PostMapping("/{id}/maintenance")
    public ApartmentView maintenance(@PathVariable String id, @RequestParam long expectedVersion) { return service.setMaintenance(id(id),expectedVersion,true); }
    @PostMapping("/{id}/reopen")
    public ApartmentView reopen(@PathVariable String id, @RequestParam long expectedVersion) { return service.setMaintenance(id(id),expectedVersion,false); }
    @GetMapping("/{id}") @Operation(summary = "Chi tiết căn hộ")
    public ApartmentView get(@PathVariable String id) { return service.get(id(id)); }
    @PostMapping @Operation(summary = "Tạo căn hộ; mã duy nhất và bất biến")
    public ResponseEntity<ApartmentView> create(@RequestBody ApartmentRequests.Create input) {
        var value = service.create(input);
        return ResponseEntity.created(URI.create("/api/apartments/" + value.id())).body(value);
    }
    @PutMapping("/{id}") @Operation(summary = "Cập nhật thông tin căn hộ còn trống")
    public ApartmentView update(@PathVariable String id,@RequestBody ApartmentRequests.Update input) { return service.update(id(id),input); }
    private long id(String value) {
        if (!value.matches("[1-9][0-9]{0,18}")) throw ApartmentException.invalid("id","ID không hợp lệ.");
        try { return Long.parseLong(value); } catch (NumberFormatException ex) { throw ApartmentException.invalid("id","ID không hợp lệ."); }
    }
}
