package vn.bluemoon.resident.controller;

import java.net.URI;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.ResponseEntity;
import org.springframework.util.MultiValueMap;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.tags.Tag;
import vn.bluemoon.resident.dto.*;
import vn.bluemoon.resident.service.ResidenceService;

@RestController
@RequestMapping("/api/residence-records")
@Tag(name = "Tạm trú, tạm vắng")
@ConditionalOnProperty(name = "bluemoon.apartments.api-enabled", havingValue = "true")
public class ResidenceController {
    private final ResidenceService service;
    public ResidenceController(ResidenceService service) { this.service = service; }
    @GetMapping public ResidenceView.Page list(@RequestParam MultiValueMap<String, String> query) { return service.list(query); }
    @GetMapping("/{id}") public ResidenceView get(@PathVariable String id) { return service.get(HouseholdRequests.id(id, "id")); }
    @PostMapping public ResponseEntity<ResidenceView> create(@RequestBody ResidenceRequests.Create input) {
        var value = service.create(input);
        return ResponseEntity.created(URI.create("/api/residence-records/" + value.id())).body(value);
    }
    @PostMapping("/guests") public ResponseEntity<ResidenceView> createGuest(@RequestBody ResidenceRequests.GuestCreate input) {
        var value = service.createGuest(input);
        return ResponseEntity.created(URI.create("/api/residence-records/" + value.id())).body(value);
    }
    @PostMapping("/{id}/end") public ResidenceView end(@PathVariable String id, @RequestBody ResidenceRequests.End input) { return service.end(HouseholdRequests.id(id, "id"), input); }
    @PostMapping("/{id}/cancel") public ResidenceView cancel(@PathVariable String id, @RequestBody ResidenceRequests.Cancel input) { return service.cancel(HouseholdRequests.id(id, "id"), input); }
}
