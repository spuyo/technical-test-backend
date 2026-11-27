package com.playtomic.tests.wallet.api.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

public record TopUpRequest(
        @NotBlank String creditCardNumber,
        @NotNull @DecimalMin(value = "0.01", inclusive = true) BigDecimal amount
) {
}