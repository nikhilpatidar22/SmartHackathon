package com.smarthackathon.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Invite payload. Exactly one of userId / email must be supplied; the service
 * layer rejects requests that provide neither or both.
 */
public record InviteTeamMemberRequest(
        UUID userId,

        @Email(message = "A valid email address is required")
        @Size(max = 320, message = "Email must be at most 320 characters")
        String email
) {
}
