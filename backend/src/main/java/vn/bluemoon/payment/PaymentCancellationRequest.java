package vn.bluemoon.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PaymentCancellationRequest(
        @NotBlank @Size(max = 500) String reason) {
}
