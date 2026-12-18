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
    public ParkingController(ParkingService service) { this.service=service; }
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
    @PostMapping("/vehicles") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void create(@RequestBody ParkingService.Vehicle vehicle) { service.save(null,vehicle); }
    @PutMapping("/vehicles/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id,@RequestBody ParkingService.Vehicle vehicle) { service.save(id,vehicle); }
    @PostMapping("/preview")
    public List<ParkingService.Line> preview(@RequestBody ParkingService.Request request) { return service.preview(request); }
    @PostMapping("/publish") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(@RequestBody ParkingService.Publish request) { service.publish(request); }
}
