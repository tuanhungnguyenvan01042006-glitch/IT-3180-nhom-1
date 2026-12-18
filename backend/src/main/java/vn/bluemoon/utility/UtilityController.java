package vn.bluemoon.utility;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/utilities")
public class UtilityController {
    private final UtilityService service;
    public UtilityController(UtilityService service) { this.service=service; }
    @GetMapping public List<Map<String,Object>> list(@RequestParam(required=false) String type,
            @RequestParam(required=false) String month) { return service.list(type,month); }
    @GetMapping("/{id}") public Map<String,Object> detail(@PathVariable long id) { return service.detail(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Long> create(@RequestBody UtilityService.Invoice in) { return Map.of("id",service.save(null,in)); }
    @PutMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id,@RequestBody UtilityService.Invoice in) { service.save(id,in); }
    @PostMapping("/{id}/preview") public UtilityService.Preview preview(@PathVariable long id,
            @RequestBody List<UtilityService.Line> lines) { return service.preview(id,lines); }
    @PostMapping("/{id}/publish") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void publish(@PathVariable long id,@RequestBody List<UtilityService.Line> lines) { service.publish(id,lines); }
    @PostMapping("/{id}/households/{household}/adjust") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void adjust(@PathVariable long id,@PathVariable long household,
            @RequestBody UtilityService.Adjustment input, Principal principal) {
        service.adjust(id,household,input,principal.getName());
    }
}
