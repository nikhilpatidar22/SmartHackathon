package com.smarthackathon.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Full team representation used for detail/create/join responses.
 *
 * teamCode is only populated for callers allowed to see it (leader, members,
 * hackathon organizer or ADMIN); for everyone else it is null and omitted.
 */
public record TeamResponse(
        UUID id,
        UUID hackathonId,
        String name,
        String teamCode,
        UUID leaderId,
        String leaderName,
        long activeMemberCount,
        long invitedMemberCount,
        int teamMaxSize,
        List<TeamMemberResponse> members,
        Instant createdAt,
        Instant updatedAt
) {
}
