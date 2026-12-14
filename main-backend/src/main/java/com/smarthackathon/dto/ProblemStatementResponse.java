package com.smarthackathon.dto;

import com.smarthackathon.entity.ProblemDifficulty;

import java.time.Instant;
import java.util.UUID;

public record ProblemStatementResponse(
        UUID id,
        UUID hackathonId,
        String title,
        String description,
        String category,
        ProblemDifficulty difficulty,
        Instant createdAt,
        Instant updatedAt
) {
}
