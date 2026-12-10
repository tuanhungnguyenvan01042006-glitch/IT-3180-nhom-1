package vn.bluemoon.fee;

import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/fees")
public class FeeController {
    private final FeeService service;
    private final FeeCalculationService calculation;
    public FeeController(FeeService service, FeeCalculationService calculation) { this.service=service; this.calculation=calculation; }
    @GetMapping("/types") public List<Map<String,Object>> types() { return service.types(); }
    @PostMapping("/types") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> createType(@RequestBody FeeService.TypeInput input) { return service.createType(input); }
    @PutMapping("/types/{id}") public Map<String,Object> updateType(@PathVariable long id,@RequestBody FeeService.TypeInput input) { return service.updateType(id,input); }
    @GetMapping public List<Map<String,Object>> fees() { return service.fees(); }
    @GetMapping("/{id}/preview") public List<Map<String,Object>> preview(@PathVariable long id) { return calculation.preview(id); }
    @PostMapping("/{id}/publish") @ResponseStatus(HttpStatus.NO_CONTENT) public void publish(@PathVariable long id, @RequestBody List<Map<String,String>> expected) { calculation.publish(id,expected); }
    @GetMapping("/{id}/notices") public List<Map<String,Object>> notices(@PathVariable long id) { return calculation.notices(id); }
    @PutMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void edit(@PathVariable long id,@RequestBody FeeService.EditFee input) { service.editFee(id,input); }
    @DeleteMapping("/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) public void delete(@PathVariable long id) { service.deleteFee(id); }
    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    public Map<String,Object> createFee(@RequestBody FeeService.FeeInput input) { return service.createFee(input); }
}
