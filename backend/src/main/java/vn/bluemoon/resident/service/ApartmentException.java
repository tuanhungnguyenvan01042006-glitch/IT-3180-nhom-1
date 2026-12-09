package vn.bluemoon.resident.service;

import java.util.List;
import org.springframework.http.HttpStatus;

public class ApartmentException extends RuntimeException {
    public record FieldError(String field, String code, String message) {}
    private final HttpStatus status;
    private final String code;
    private final List<FieldError> fieldErrors;
    public ApartmentException(HttpStatus status, String code, String message) {
        this(status,code,message,List.of());
    }
    private ApartmentException(HttpStatus status, String code, String message, List<FieldError> errors) {
        super(message); this.status = status; this.code = code; this.fieldErrors = errors;
    }
    public static ApartmentException invalid(String field, String message) {
        return new ApartmentException(HttpStatus.BAD_REQUEST,"VALIDATION_ERROR","Dữ liệu không hợp lệ.",
                List.of(new FieldError(field,"INVALID",message)));
    }
    public HttpStatus status() { return status; }
    public String code() { return code; }
    public List<FieldError> fieldErrors() { return fieldErrors; }
}
