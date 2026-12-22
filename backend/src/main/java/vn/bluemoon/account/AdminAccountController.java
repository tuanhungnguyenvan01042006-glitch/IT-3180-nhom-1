package vn.bluemoon.account;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

/** Account provisioning is restricted to ADMIN by AccountSecurity. */
@RestController
@RequestMapping("/api/admin/users")
class AdminAccountController {
    private final AdminAccountService service;
    AdminAccountController(AdminAccountService service) { this.service = service; }
    record Create(@NotNull @Valid RegistrationRequest account, @NotNull String role, Long householdId, Long residentId) {
        @Override public String toString() { return "Create[redacted]"; }
    }

    @PostMapping @ResponseStatus(HttpStatus.CREATED)
    Map<String, Object> create(@Valid @RequestBody Create input) {
        return Map.of("id", service.create(input.account(), input.role(), input.householdId(), input.residentId()), "status", "ACTIVE");
    }

    @ExceptionHandler({DuplicateUsernameException.class, DuplicatePhoneNumberException.class, DataIntegrityViolationException.class})
    ResponseEntity<Map<String,String>> duplicate() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Tên đăng nhập, số điện thoại hoặc hộ gia đình đã được sử dụng."));
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    ResponseEntity<Map<String,String>> invalid() {
        return ResponseEntity.badRequest().body(Map.of("message", "Kiểm tra thông tin tài khoản: tên đăng nhập 3–50 ký tự chữ, số, chấm hoặc gạch dưới; họ tên tối đa 100 ký tự; điện thoại 10–15 chữ số; mật khẩu từ 8 ký tự và tối đa 72 byte UTF-8."));
    }
}
