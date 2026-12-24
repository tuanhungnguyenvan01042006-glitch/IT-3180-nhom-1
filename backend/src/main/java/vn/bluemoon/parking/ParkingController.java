package vn.bluemoon.parking;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/parking")
public class ParkingController {
    private final ParkingService service;
    private final ParkingBillingService billing;
    public ParkingController(ParkingService service,ParkingBillingService billing) { this.service=service; this.billing=billing; }
    @GetMapping("/rates") public List<Map<String,Object>> rates() { return billing.rates(); }
    @GetMapping("/batches") public List<ParkingBillingService.Batch> batches() { return billing.list(); }
    @GetMapping("/batches/{month}") public ParkingBillingService.Detail batch(@PathVariable String month) { return billing.detail(month); }
    @PostMapping("/batches") @ResponseStatus(HttpStatus.CREATED)
    public void createBatch(@RequestBody ParkingBillingService.Draft input) { billing.save(null,input); }
    @PutMapping("/batches/{month}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editBatch(@PathVariable String month,@RequestBody ParkingBillingService.Draft input) { billing.save(month,input); }
    @DeleteMapping("/batches/{month}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteBatch(@PathVariable String month) { billing.delete(month); }
    @PostMapping("/batches/{month}/issue") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void issue(@PathVariable String month,@RequestBody ParkingBillingService.Issue input) { billing.issue(month,input); }
    @GetMapping("/requests")
    public List<Map<String,Object>> requests(java.security.Principal principal) { service.requireAdmin(principal.getName()); return service.registrationRequests(null); }
    @PostMapping("/requests/{id}/decision") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void decide(java.security.Principal principal,@PathVariable long id,@RequestBody ParkingService.Decision input) { service.decide(principal.getName(),id,input); }
    @GetMapping("/vehicles")
    public List<Map<String,Object>> list(@RequestParam(required=false) String plate,
            @RequestParam(required=false) Long household, @RequestParam(required=false) String type) {
        return service.vehicles(plate,household,type);
    }
    @GetMapping("/vehicles/{id}")
    public Map<String,Object> detail(@PathVariable long id) {
        return service.vehicles(null,null,null).stream()
            .filter(v -> Long.valueOf(id).equals(v.get("id"))).findFirst()
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,"Không tìm thấy xe."));
    }
    @GetMapping("/spaces")
    public List<ParkingService.Space> spaces() { return service.spaces(null); }
    @PostMapping("/preview")
    public List<ParkingService.Line> preview(@RequestBody ParkingService.Request request) { return service.preview(request); }
    @PostMapping("/publish") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(@RequestBody ParkingService.Publish request) { service.publish(request); }
}
