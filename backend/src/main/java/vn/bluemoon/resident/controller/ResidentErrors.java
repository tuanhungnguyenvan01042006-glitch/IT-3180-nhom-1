package vn.bluemoon.resident.controller;

import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.*;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.*;
import vn.bluemoon.resident.service.ApartmentException;

@RestControllerAdvice(assignableTypes = {HouseholdController.class, ResidentController.class, ResidenceController.class, ResidentChangeController.class})
public class ResidentErrors {
    public record Error(String code, String message, List<ApartmentException.FieldError> fieldErrors, String traceId) {}

    @ExceptionHandler(ApartmentException.class)
    ResponseEntity<Error> domain(ApartmentException ex) {
        return reply(ex.status(), ex.code(), ex.getMessage(), ex.fieldErrors());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Error> unreadable(HttpMessageNotReadableException ex) {
        for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
            if (cause instanceof ApartmentException error) return domain(error);
        }
        return reply(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "JSON không hợp lệ.", List.of());
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<Error> missingParameter() {
        return reply(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", "Thiếu tham số bắt buộc.", List.of());
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Error> integrity(DataIntegrityViolationException ex) {
        String detail = ex.getMostSpecificCause().getMessage();
        String normalized = detail == null ? "" : detail.toLowerCase(Locale.ROOT);
        if (normalized.contains("uk_residents_identity_number"))
            return reply(HttpStatus.CONFLICT, "DUPLICATE_IDENTITY", "Số CCCD đã được sử dụng.", List.of());
        if (normalized.contains("uk_households_code"))
            return reply(HttpStatus.CONFLICT, "DUPLICATE_CODE", "Mã hộ đã tồn tại.", List.of());
        return reply(HttpStatus.CONFLICT, "DATA_CONFLICT", "Dữ liệu đang được tham chiếu hoặc không hợp lệ.", List.of());
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class,
            org.springframework.dao.PessimisticLockingFailureException.class})
    ResponseEntity<Error> concurrent() {
        return reply(HttpStatus.CONFLICT, "STALE_VERSION", "Dữ liệu đang thay đổi. Vui lòng tải lại.", List.of());
    }

    private ResponseEntity<Error> reply(HttpStatus status, String code, String message,
                                        List<ApartmentException.FieldError> fields) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore())
                .body(new Error(code, message, fields, UUID.randomUUID().toString()));
    }
}
