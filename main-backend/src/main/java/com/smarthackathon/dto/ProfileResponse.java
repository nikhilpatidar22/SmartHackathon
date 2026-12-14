package com.smarthackathon.dto;

import com.smarthackathon.entity.Role;

import java.time.Instant;
import java.util.UUID;

/**
 * Profile representation returned by the API. Deliberately excludes
 * password_hash and other auth-only data.
 */
public record ProfileResponse(
        UUID profileId,
        UUID userId,
        String name,
        String email,
        Role role,
        String bio,
        String college,
        String course,
        String skills,
        String githubUrl,
        String linkedinUrl,
        String profileImageUrl,
        Instant profileCreatedAt,
        Instant profileUpdatedAt,
        Instant userCreatedAt
) {
}
