package vn.bluemoon.payment;

import java.math.BigDecimal;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record ContributionRequest(@NotBlank String feeId, @NotBlank String householdId,
                                  @NotNull BigDecimal amount) {}
