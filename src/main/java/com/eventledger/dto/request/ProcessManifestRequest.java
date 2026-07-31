package com.eventledger.dto.request;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

public record ProcessManifestRequest(
        @NotNull
        UUID manifestId,

        @NotNull
        UUID sourceAccountId,

        @NotNull
        UUID destinationAccountId,

        @NotNull @DecimalMin(value = "0", inclusive = false) @Digits(integer = 15, fraction = 4)
        BigDecimal amount,

        @NotBlank @Pattern(regexp = "^[A-Z]{3}$", message = "must be a 3-letter uppercase ISO currency code")
        String currency,

        @NotBlank @Size(max = 255)
        String idempotencyKey,

        @Size(max = 20)
        Map<String, String> metadata
) {
}
