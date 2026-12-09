package vn.bluemoon.account;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegistrationRequest(
    @NotBlank @Pattern(regexp = "[A-Za-z0-9_.]{3,50}") String username,
    @NotBlank @Size(max = 100) String fullName,
    @NotBlank @Size(min = 8, max = 72) String password
) {
    @Override public String toString() { return "RegistrationRequest[redacted]"; }
}
