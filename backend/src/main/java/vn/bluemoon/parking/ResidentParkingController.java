package vn.bluemoon.parking;

import java.security.Principal;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/resident-portal/vehicles")
public class ResidentParkingController {
    private final ParkingService parking;
    public ResidentParkingController(ParkingService parking) { this.parking=parking; }
    @GetMapping
    public Map<String,Object> list(Principal principal) { return parking.residentVehicles(principal.getName()); }
    @PostMapping @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(Principal principal,@RequestBody ParkingService.Registration vehicle) {
        parking.register(principal.getName(),vehicle);
    }
    @PostMapping("/{id}/stop") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stop(Principal principal,@PathVariable long id) { parking.stop(principal.getName(),id); }
}
