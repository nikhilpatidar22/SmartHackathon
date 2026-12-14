package com.smarthackathon.dto;

import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.RegistrationStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Public registration representation. Never exposes the participant's email.
 */
public record RegistrationResponse(
        UUID id,
        UUID hackathonId,
        String hackathonTitle,
        String hackathonSlug,
        HackathonStatus hackathonStatus,
        UUID userId,
        String userName,
        RegistrationStatus status,
        Instant registeredAt
) {
}
