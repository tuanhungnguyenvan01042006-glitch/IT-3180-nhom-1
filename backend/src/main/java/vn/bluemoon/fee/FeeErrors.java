package vn.bluemoon.fee;

import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = FeeController.class)
class FeeErrors {
    @ExceptionHandler(org.springframework.dao.CannotAcquireLockException.class)
    ResponseEntity<Map<String,String>> conflict() {
        return ResponseEntity.status(409).body(Map.of("message", "Dữ liệu đang được cập nhật; hãy tải lại và thử lại."));
    }

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String,String>> error(ResponseStatusException ex) {
        return ResponseEntity.status(ex.getStatusCode()).body(Map.of("message", ex.getReason() == null ? "Không thể thực hiện yêu cầu." : ex.getReason()));
    }
}
