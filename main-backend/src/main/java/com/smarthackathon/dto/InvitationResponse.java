package com.smarthackathon.dto;

import com.smarthackathon.entity.TeamMemberStatus;

import java.time.Instant;
import java.util.UUID;

/** A team invitation addressed to the current user. */
public record InvitationResponse(
        UUID id,
        UUID teamId,
        String teamName,
        String teamCode,
        UUID hackathonId,
        String hackathonTitle,
        String hackathonSlug,
        UUID leaderId,
        String leaderName,
        TeamMemberStatus status,
        Instant invitedAt
) {
}
