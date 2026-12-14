package com.smarthackathon.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * URL-based submission. At least one of documentUrl / additionalNotes must be
 * non-blank (enforced in the service). File uploads use the multipart
 * endpoint instead.
 */
public record CreateSubmissionRequest(
        @Size(max = 2000, message = "Document URL must be at most 2000 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "Document URL must be a valid http(s) URL")
        String documentUrl,

        @Size(max = 5000, message = "Additional notes must be at most 5000 characters")
        String additionalNotes
) {
}
