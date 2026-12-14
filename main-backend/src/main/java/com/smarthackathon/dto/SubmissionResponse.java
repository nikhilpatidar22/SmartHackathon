package com.smarthackathon.dto;

import java.time.Instant;
import java.util.UUID;

public record SubmissionResponse(
        UUID id,
        UUID projectId,
        UUID hackathonId,
        UUID submittedBy,
        String submittedByName,
        int submissionVersion,
        String documentUrl,
        String additionalNotes,
        Instant submittedAt
) {
}
