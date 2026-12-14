package com.smarthackathon.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record CreateScoreRequest(
        @NotNull(message = "Criterion id is required")
        UUID criterionId,

        @NotNull(message = "Score is required")
        @DecimalMin(value = "0.0", message = "Score cannot be negative")
        @Digits(integer = 4, fraction = 2, message = "Score must have at most 4 integer and 2 decimal digits")
        BigDecimal score,

        @Size(max = 5000, message = "Feedback must be at most 5000 characters")
        String feedback
) {
}
