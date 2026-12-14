package com.smarthackathon.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateJudgeAssignmentRequest(
        @NotNull(message = "Judge user id is required")
        UUID judgeId,

        @NotNull(message = "Project id is required")
        UUID projectId
) {
}
