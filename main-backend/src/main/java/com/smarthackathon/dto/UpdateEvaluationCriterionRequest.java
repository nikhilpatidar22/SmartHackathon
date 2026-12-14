package com.smarthackathon.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Partial update. null leaves a field unchanged; "" clears description.
 * maxScore cannot be lowered below any already-awarded score (service check).
 */
public record UpdateEvaluationCriterionRequest(
        @Size(max = 150, message = "Name must be at most 150 characters")
        String name,

        @Size(max = 20000, message = "Description must be at most 20000 characters")
        String description,

        @DecimalMin(value = "0.0", inclusive = false, message = "Max score must be greater than 0")
        @Digits(integer = 4, fraction = 2, message = "Max score must have at most 4 integer and 2 decimal digits")
        BigDecimal maxScore,

        @DecimalMin(value = "0.0", inclusive = false, message = "Weight must be greater than 0")
        @Digits(integer = 4, fraction = 2, message = "Weight must have at most 4 integer and 2 decimal digits")
        BigDecimal weight
) {
}
