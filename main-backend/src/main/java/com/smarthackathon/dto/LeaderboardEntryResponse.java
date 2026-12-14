package com.smarthackathon.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One project's weighted result.
 *
 * weightedTotal = sum over criteria of (average / maxScore) * weight, and
 * percentage = weightedTotal / sum(weights) * 100. rank uses competition
 * ranking ("1224") among projects with at least one score; unscored projects
 * have a null rank and sort last.
 */
public record LeaderboardEntryResponse(
        Integer rank,
        UUID projectId,
        String projectTitle,
        UUID teamId,
        String teamName,
        BigDecimal weightedTotal,
        BigDecimal percentage,
        BigDecimal maxPossibleWeight,
        int scoredCriterionCount,
        int totalCriterionCount,
        long judgeAssignmentCount,
        Instant lastEvaluatedAt,
        List<CriterionScoreResponse> breakdown
) {
}
