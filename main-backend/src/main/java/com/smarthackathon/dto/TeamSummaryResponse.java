package com.smarthackathon.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Compact team row for list endpoints. teamCode follows the same visibility
 * rule as TeamResponse: only members/leader/organizer/ADMIN see it.
 */
public record TeamSummaryResponse(
        UUID id,
        UUID hackathonId,
        String name,
        String teamCode,
        UUID leaderId,
        String leaderName,
        long activeMemberCount,
        int teamMaxSize,
        Instant createdAt,
        Instant updatedAt
) {
}
