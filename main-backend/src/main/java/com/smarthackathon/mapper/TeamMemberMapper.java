package com.smarthackathon.mapper;

import com.smarthackathon.dto.TeamMemberResponse;
import com.smarthackathon.entity.TeamMember;

import java.util.UUID;

public final class TeamMemberMapper {

    private TeamMemberMapper() {
    }

    public static TeamMemberResponse toResponse(TeamMember member, UUID leaderId) {
        return new TeamMemberResponse(
                member.getId(),
                member.getTeam().getId(),
                member.getUser().getId(),
                member.getUser().getName(),
                member.getStatus(),
                member.getUser().getId().equals(leaderId),
                member.getJoinedAt()
        );
    }
}
