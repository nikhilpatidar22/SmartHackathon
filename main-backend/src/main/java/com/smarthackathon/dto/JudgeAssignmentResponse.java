package com.smarthackathon.dto;

import java.time.Instant;
import java.util.UUID;

public record JudgeAssignmentResponse(
        UUID id,
        UUID hackathonId,
        String hackathonTitle,
        UUID judgeId,
        String judgeName,
        UUID projectId,
        String projectTitle,
        UUID teamId,
        String teamName,
        Instant assignedAt
) {
}
