package com.smarthackathon.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ScoreResponse(
        UUID id,
        UUID judgeAssignmentId,
        UUID criterionId,
        String criterionName,
        BigDecimal criterionMaxScore,
        UUID hackathonId,
        UUID projectId,
        UUID judgeId,
        String judgeName,
        BigDecimal score,
        String feedback,
        Instant evaluatedAt
) {
}
