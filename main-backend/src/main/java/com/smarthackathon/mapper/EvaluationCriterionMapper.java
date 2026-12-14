package com.smarthackathon.mapper;

import com.smarthackathon.dto.EvaluationCriterionResponse;
import com.smarthackathon.entity.EvaluationCriterion;

public final class EvaluationCriterionMapper {

    private EvaluationCriterionMapper() {
    }

    public static EvaluationCriterionResponse toResponse(EvaluationCriterion criterion) {
        return new EvaluationCriterionResponse(
                criterion.getId(),
                criterion.getHackathon().getId(),
                criterion.getName(),
                criterion.getDescription(),
                criterion.getMaxScore(),
                criterion.getWeight(),
                criterion.getCreatedAt()
        );
    }
}
