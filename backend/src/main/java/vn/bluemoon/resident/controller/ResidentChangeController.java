package vn.bluemoon.resident.controller;

import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.entity.ResidentChange.Type;
import vn.bluemoon.resident.service.ResidentChangeService;

@RestController
@Tag(name = "Biến động nhân khẩu")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidentChangeController {
    private final ResidentChangeService service;
    public ResidentChangeController(ResidentChangeService service) { this.service = service; }
    @GetMapping("/api/resident-changes") public ChangeView.Page list(@RequestParam MultiValueMap<String, String> query) { return service.list(query); }
    @PostMapping("/api/resident-changes/add") public ChangeView.Operation add(@RequestBody Map<String, Object> body, @RequestHeader(value = "Idempotency-Key", required = false) String key) { return move(Type.ADD, body, key); }
    @PostMapping("/api/resident-changes/move-in") public ChangeView.Operation moveIn(@RequestBody Map<String, Object> body, @RequestHeader(value = "Idempotency-Key", required = false) String key) { return move(Type.MOVE_IN, body, key); }
    @PostMapping("/api/resident-changes/move-out") public ChangeView.Operation moveOut(@RequestBody Map<String, Object> body, @RequestHeader(value = "Idempotency-Key", required = false) String key) { return move(Type.MOVE_OUT, body, key); }
    @PostMapping("/api/resident-changes/transfer") public ChangeView.Operation transfer(@RequestBody Map<String, Object> body, @RequestHeader(value = "Idempotency-Key", required = false) String key) { return move(Type.TRANSFER, body, key); }
    private ChangeView.Operation move(Type type, Map<String, Object> body, String key) { return service.execute(ChangeRequests.movement(type, body), key); }
    @PostMapping("/api/households/{id}/change-head") public ChangeView.Operation head(@PathVariable String id, @RequestBody Map<String, Object> body, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return service.execute(ChangeRequests.head(HouseholdRequests.id(id, "id"), body), key);
    }
    @PostMapping("/api/households/{id}/split") public ChangeView.Operation split(@PathVariable String id, @RequestBody Map<String, Object> body, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return service.execute(ChangeRequests.split(HouseholdRequests.id(id, "id"), body), key);
    }
    @PostMapping("/api/households/{id}/close") public ChangeView.Operation close(@PathVariable String id, @RequestBody Map<String, Object> body, @RequestHeader(value = "Idempotency-Key", required = false) String key) {
        return service.execute(ChangeRequests.closeHousehold(HouseholdRequests.id(id, "id"), body), key);
    }
}
