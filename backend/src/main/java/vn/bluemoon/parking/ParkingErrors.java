package vn.bluemoon.parking;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes={ParkingController.class,ResidentParkingController.class})
class ParkingErrors {
    record Error(String code,String message) {}
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Error> rejected(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(new Error("PARKING_REJECTED",
            e.getReason()==null ? "Không thể xử lý yêu cầu gửi xe." : e.getReason()));
    }
}
