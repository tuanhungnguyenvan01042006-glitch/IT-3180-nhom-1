package vn.bluemoon.payment;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

public record PaymentRequest(
        @NotBlank @Pattern(regexp = "[1-9][0-9]{0,18}") String householdFeeId,
        @NotNull @Positive @Digits(integer = 17, fraction = 2) BigDecimal amount) {
}
