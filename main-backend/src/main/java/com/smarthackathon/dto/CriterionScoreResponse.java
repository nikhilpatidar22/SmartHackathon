package com.smarthackathon.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One criterion's contribution to a project's weighted total:
 * contribution = (averageScore / maxScore) * weight, where averageScore is
 * the mean across judges who scored this criterion (null when nobody did).
 */
public record CriterionScoreResponse(
        UUID criterionId,
        String criterionName,
        BigDecimal maxScore,
        BigDecimal weight,
        long judgeCount,
        BigDecimal averageScore,
        BigDecimal contribution
) {
}
