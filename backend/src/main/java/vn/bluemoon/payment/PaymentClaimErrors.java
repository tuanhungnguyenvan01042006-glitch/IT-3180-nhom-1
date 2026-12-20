package vn.bluemoon.payment;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = PaymentClaimController.class)
class PaymentClaimErrors {
    record Error(String code, String message) {}
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Error> rejected(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(new Error("CLAIM_REJECTED", e.getReason() == null ? "Không thể xử lý minh chứng." : e.getReason()));
    }
}
