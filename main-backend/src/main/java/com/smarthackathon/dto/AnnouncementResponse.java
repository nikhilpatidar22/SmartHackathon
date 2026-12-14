package com.smarthackathon.dto;

import java.time.Instant;
import java.util.UUID;

public record AnnouncementResponse(
        UUID id,
        UUID hackathonId,
        UUID organizerId,
        String organizerName,
        String title,
        String message,
        Instant createdAt
) {
}
