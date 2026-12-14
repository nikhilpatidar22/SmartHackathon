package com.smarthackathon.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Project representation. problemStatementTitle is null (omitted) when the
 * team has not chosen a problem statement.
 */
public record ProjectResponse(
        UUID id,
        UUID teamId,
        String teamName,
        UUID hackathonId,
        String hackathonTitle,
        UUID problemStatementId,
        String problemStatementTitle,
        String title,
        String description,
        String githubUrl,
        String demoUrl,
        long submissionCount,
        Integer latestSubmissionVersion,
        Instant createdAt,
        Instant updatedAt
) {
}
