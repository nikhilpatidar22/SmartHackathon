package com.smarthackathon.mapper;

import com.smarthackathon.dto.ScoreResponse;
import com.smarthackathon.entity.Score;

public final class ScoreMapper {

    private ScoreMapper() {
    }

    public static ScoreResponse toResponse(Score score) {
        return new ScoreResponse(
                score.getId(),
                score.getJudgeAssignment().getId(),
                score.getCriterion().getId(),
                score.getCriterion().getName(),
                score.getCriterion().getMaxScore(),
                score.getJudgeAssignment().getHackathon().getId(),
                score.getJudgeAssignment().getProject().getId(),
                score.getJudgeAssignment().getJudge().getId(),
                score.getJudgeAssignment().getJudge().getName(),
                score.getScore(),
                score.getFeedback(),
                score.getEvaluatedAt()
        );
    }
}
