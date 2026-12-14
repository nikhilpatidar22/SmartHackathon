package com.smarthackathon.dto;

import com.smarthackathon.entity.HackathonMode;
import com.smarthackathon.entity.HackathonStatus;

import java.time.Instant;
import java.util.UUID;

/** Public representation of a hackathon. Never exposes the organizer's email. */
public record HackathonResponse(
        UUID id,
        String title,
        String slug,
        String description,
        UUID organizerId,
        String organizerName,
        HackathonMode mode,
        String location,
        String bannerUrl,
        Instant registrationStart,
        Instant registrationEnd,
        Instant startDate,
        Instant endDate,
        int teamMinSize,
        int teamMaxSize,
        HackathonStatus status,
        Instant resultsPublishedAt,
        Instant createdAt,
        Instant updatedAt
) {
}
