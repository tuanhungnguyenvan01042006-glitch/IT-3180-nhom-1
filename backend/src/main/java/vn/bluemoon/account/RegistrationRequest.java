package vn.bluemoon.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
    @NotBlank @Pattern(regexp = "[A-Za-z0-9_.]{3,50}") String username,
    @NotBlank @Size(max = 100) String fullName,
    @NotBlank @Pattern(regexp = "[0-9]{10,15}") String phoneNumber,
    @NotBlank @Size(min = 8, max = 72) String password
) {
    @Override public String toString() { return "RegistrationRequest[redacted]"; }
}
