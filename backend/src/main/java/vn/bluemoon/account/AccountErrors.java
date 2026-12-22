package vn.bluemoon.account;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

@RestControllerAdvice(assignableTypes = {AccountController.class, AdminAccountController.class})
class AccountErrors {
    record Error(String code, String message) {}

    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Error> rejected(ResponseStatusException error) {
        // Reasons are fixed messages from AccountController; never return SQL errors or input values.
        String message = error.getReason() == null ? "Không thể thực hiện yêu cầu." : error.getReason();
        return ResponseEntity.status(error.getStatusCode()).cacheControl(CacheControl.noStore())
                .body(new Error("ACCOUNT_REQUEST_REJECTED", message));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Error> invalid(MethodArgumentNotValidException error) {
        String message = "Thông tin không hợp lệ. Vui lòng kiểm tra lại.";
        if (error.getBindingResult().getTarget() instanceof AccountController.PasswordChange) {
            message = error.getBindingResult().hasFieldErrors("currentPassword")
                    ? "Mật khẩu hiện tại không được bỏ trống và tối đa 72 byte UTF-8."
                    : "Mật khẩu mới phải từ 8 đến 72 ký tự và tối đa 72 byte UTF-8.";
        }
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore())
                .body(new Error("VALIDATION_ERROR", message));
    }
}
