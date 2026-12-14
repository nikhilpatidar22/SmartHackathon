package com.smarthackathon.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record EvaluationCriterionResponse(
        UUID id,
        UUID hackathonId,
        String name,
        String description,
        BigDecimal maxScore,
        BigDecimal weight,
        Instant createdAt
) {
}
