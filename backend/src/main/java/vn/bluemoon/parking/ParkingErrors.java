package vn.bluemoon.parking;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes={ParkingController.class,ResidentParkingController.class})
class ParkingErrors {
    record Error(String code,String message) {}
    @ExceptionHandler(org.springframework.dao.CannotAcquireLockException.class)
    ResponseEntity<Error> busy() { return ResponseEntity.status(409).body(new Error("PARKING_CONCURRENT_UPDATE","Dữ liệu đang được cập nhật. Hãy mở lại khoản thu và thử lại.")); }
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Error> rejected(ResponseStatusException e) {
        return ResponseEntity.status(e.getStatusCode()).body(new Error("PARKING_REJECTED",
            e.getReason()==null ? "Không thể xử lý yêu cầu gửi xe." : e.getReason()));
    }
}
