package vn.bluemoon.utility;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = UtilityController.class)
class UtilityErrors {
    record Error(String code, String message) {}

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Error> rejected(ResponseStatusException error) {
        return ResponseEntity.status(error.getStatusCode()).body(new Error("UTILITY_REQUEST_REJECTED",
            error.getReason() == null ? "Không thể thực hiện yêu cầu." : error.getReason()));
    }
}
