package com.smarthackathon.dto;

import com.smarthackathon.entity.TeamMemberStatus;

import java.time.Instant;
import java.util.UUID;

/** One member row inside a team. Emails are intentionally never exposed. */
public record TeamMemberResponse(
        UUID id,
        UUID teamId,
        UUID userId,
        String userName,
        TeamMemberStatus status,
        boolean leader,
        Instant joinedAt
) {
}
