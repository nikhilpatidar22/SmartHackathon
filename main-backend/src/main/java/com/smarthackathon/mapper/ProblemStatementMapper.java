package com.smarthackathon.mapper;

import com.smarthackathon.dto.ProblemStatementResponse;
import com.smarthackathon.entity.ProblemStatement;

public final class ProblemStatementMapper {

    private ProblemStatementMapper() {
    }

    public static ProblemStatementResponse toResponse(ProblemStatement statement) {
        return new ProblemStatementResponse(
                statement.getId(),
                statement.getHackathon().getId(),
                statement.getTitle(),
                statement.getDescription(),
                statement.getCategory(),
                statement.getDifficulty(),
                statement.getCreatedAt(),
                statement.getUpdatedAt()
        );
    }
}
