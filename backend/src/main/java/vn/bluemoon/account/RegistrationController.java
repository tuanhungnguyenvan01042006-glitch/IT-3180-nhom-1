package vn.bluemoon.account;

import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Retired self-registration URL, retained to explain the new provisioning flow. */
@RestController
@RequestMapping("/api/accounts")
public class RegistrationController {
    @PostMapping("/register")
    public ResponseEntity<Map<String,String>> register() {
        return ResponseEntity.status(HttpStatus.GONE).body(Map.of("message", "Vui lòng liên hệ Ban quản lý để được cấp tài khoản."));
    }
}
