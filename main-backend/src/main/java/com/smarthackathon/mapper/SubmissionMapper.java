package com.smarthackathon.mapper;

import com.smarthackathon.dto.SubmissionResponse;
import com.smarthackathon.entity.Submission;

public final class SubmissionMapper {

    private SubmissionMapper() {
    }

    public static SubmissionResponse toResponse(Submission submission) {
        return new SubmissionResponse(
                submission.getId(),
                submission.getProject().getId(),
                submission.getProject().getHackathon().getId(),
                submission.getSubmittedBy().getId(),
                submission.getSubmittedBy().getName(),
                submission.getSubmissionVersion(),
                submission.getDocumentUrl(),
                submission.getAdditionalNotes(),
                submission.getSubmittedAt()
        );
    }
}
