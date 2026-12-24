package vn.bluemoon.payment;

import java.util.Map;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = {PaymentController.class, ParkingFinanceController.class})
class PaymentErrors {
    @ExceptionHandler(AuthenticationCredentialsNotFoundException.class)
    ResponseEntity<Map<String, String>> unauthenticated() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).cacheControl(CacheControl.noStore())
                .body(Map.of("code", "UNAUTHENTICATED", "message", "Yêu cầu đăng nhập để tiếp tục."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> rejected(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(Map.of("code", "PAYMENT_REQUEST_REJECTED",
                        "message", ex.getReason() == null ? "Không thể thực hiện yêu cầu." : ex.getReason()));
    }

    @ExceptionHandler({
            MethodArgumentNotValidException.class,
            HttpMessageNotReadableException.class,
            MissingRequestHeaderException.class,
            MethodArgumentTypeMismatchException.class
    })
    ResponseEntity<Map<String, String>> invalid() {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                .body(Map.of("code", "VALIDATION_ERROR", "message", "Thông tin thanh toán không hợp lệ."));
    }

    @ExceptionHandler({
            CannotAcquireLockException.class,
            PessimisticLockingFailureException.class
    })
    ResponseEntity<Map<String, String>> concurrent() {
        return ResponseEntity.status(409).cacheControl(CacheControl.noStore())
                .body(Map.of("code", "PAYMENT_CONFLICT",
                        "message", "Dữ liệu đang được cập nhật; hãy tải lại và thử lại."));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, String>> integrity() {
        return ResponseEntity.status(409).cacheControl(CacheControl.noStore())
                .body(Map.of("code", "PAYMENT_CONFLICT",
                        "message", "Không thể ghi nhận giao dịch; hãy tải lại và thử lại."));
    }
}
