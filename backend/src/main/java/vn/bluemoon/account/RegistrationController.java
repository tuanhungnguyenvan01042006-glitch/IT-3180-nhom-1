package vn.bluemoon.account;

import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/accounts")
public class RegistrationController {
    private final RegistrationService service;
    public RegistrationController(RegistrationService service) { this.service = service; }

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> register(@Valid @RequestBody RegistrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(new RegistrationResponse(service.register(request), "PENDING"));
    }

    @ExceptionHandler(DuplicateUsernameException.class)
    ResponseEntity<ApiError> duplicate() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("Tên đăng nhập đã tồn tại."));
    }
    @ExceptionHandler(DuplicatePhoneNumberException.class)
    ResponseEntity<ApiError> duplicatePhone() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError("Số điện thoại đã tồn tại."));
    }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ApiError> integrityFailure(DataIntegrityViolationException error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                    && violation.getConstraintName() != null
                    && violation.getConstraintName().toLowerCase(java.util.Locale.ROOT).contains("uk_users_username")) {
                return duplicate();
            }
            if (cause instanceof org.hibernate.exception.ConstraintViolationException violation
                    && violation.getConstraintName() != null
                    && violation.getConstraintName().toLowerCase(java.util.Locale.ROOT).contains("uk_users_phone_number")) {
                return duplicatePhone();
            }
        }
        throw error;
    }
    @ExceptionHandler({MethodArgumentNotValidException.class, IllegalArgumentException.class})
    ResponseEntity<ApiError> invalid() {
        return ResponseEntity.badRequest().body(new ApiError("Dữ liệu không hợp lệ. Tên đăng nhập gồm 3–50 ký tự chữ, số, dấu chấm hoặc gạch dưới; họ tên tối đa 100 ký tự; số điện thoại gồm 10–15 chữ số; mật khẩu từ 8 ký tự và tối đa 72 byte UTF-8."));
    }
    record RegistrationResponse(Long id, String status) {}
    record ApiError(String message) {}
}
