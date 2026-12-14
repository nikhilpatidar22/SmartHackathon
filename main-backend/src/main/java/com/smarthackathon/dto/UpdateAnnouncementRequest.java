package com.smarthackathon.dto;

import jakarta.validation.constraints.Size;

/**
 * Partial update. null leaves a field unchanged; blank values are rejected
 * by the service because title/message are required columns.
 */
public record UpdateAnnouncementRequest(
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 20000, message = "Message must be at most 20000 characters")
        String message
) {
}
