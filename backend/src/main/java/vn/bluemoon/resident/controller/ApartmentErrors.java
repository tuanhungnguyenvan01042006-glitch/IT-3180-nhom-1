package vn.bluemoon.resident.controller;

import java.util.List;
import java.util.UUID;
import org.springframework.http.*;
import org.springframework.dao.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import vn.bluemoon.resident.service.ApartmentException;

@RestControllerAdvice(assignableTypes = ApartmentController.class)
public class ApartmentErrors {
    public record Error(String code,String message,List<ApartmentException.FieldError> fieldErrors,String traceId) {}
    @ExceptionHandler(ApartmentException.class)
    ResponseEntity<Error> domain(ApartmentException ex) { return reply(ex.status(),ex.code(),ex.getMessage(),ex.fieldErrors()); }
    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Error> unreadable(HttpMessageNotReadableException ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) if (cause instanceof ApartmentException error) return domain(error);
        return reply(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","JSON không hợp lệ.",List.of());
    }
    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<Error> missing() { return reply(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","Thiếu tham số bắt buộc.",List.of()); }
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Error> integrity() { return reply(HttpStatus.CONFLICT,"DUPLICATE_CODE","Mã căn hộ đã tồn tại hoặc dữ liệu đang được tham chiếu.",List.of()); }
    @ExceptionHandler({OptimisticLockingFailureException.class,PessimisticLockingFailureException.class})
    ResponseEntity<Error> concurrent() { return reply(HttpStatus.CONFLICT,"STALE_VERSION","Dữ liệu đang thay đổi. Vui lòng tải lại.",List.of()); }
    private ResponseEntity<Error> reply(HttpStatus status,String code,String message,List<ApartmentException.FieldError> fields) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(new Error(code,message,fields,UUID.randomUUID().toString()));
    }
}
