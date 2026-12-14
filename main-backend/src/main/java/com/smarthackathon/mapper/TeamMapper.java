package com.smarthackathon.mapper;

import com.smarthackathon.dto.InvitationResponse;
import com.smarthackathon.dto.TeamResponse;
import com.smarthackathon.dto.TeamSummaryResponse;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.TeamMember;
import com.smarthackathon.entity.TeamMemberStatus;

import java.util.List;

public final class TeamMapper {

    private TeamMapper() {
    }

    public static TeamResponse toResponse(
            Team team, List<TeamMember> members, boolean includeTeamCode) {

        long activeCount = members.stream()
                .filter(member -> member.getStatus() == TeamMemberStatus.ACTIVE)
                .count();
        long invitedCount = members.stream()
                .filter(member -> member.getStatus() == TeamMemberStatus.INVITED)
                .count();

        return new TeamResponse(
                team.getId(),
                team.getHackathon().getId(),
                team.getName(),
                includeTeamCode ? team.getTeamCode() : null,
                team.getLeader().getId(),
                team.getLeader().getName(),
                activeCount,
                invitedCount,
                team.getHackathon().getTeamMaxSize(),
                members.stream()
                        .map(member -> TeamMemberMapper.toResponse(member, team.getLeader().getId()))
                        .toList(),
                team.getCreatedAt(),
                team.getUpdatedAt()
        );
    }

    public static TeamSummaryResponse toSummary(
            Team team, long activeMemberCount, boolean includeTeamCode) {

        return new TeamSummaryResponse(
                team.getId(),
                team.getHackathon().getId(),
                team.getName(),
                includeTeamCode ? team.getTeamCode() : null,
                team.getLeader().getId(),
                team.getLeader().getName(),
                activeMemberCount,
                team.getHackathon().getTeamMaxSize(),
                team.getCreatedAt(),
                team.getUpdatedAt()
        );
    }

    public static InvitationResponse toInvitation(TeamMember member) {
        Team team = member.getTeam();
        return new InvitationResponse(
                member.getId(),
                team.getId(),
                team.getName(),
                team.getTeamCode(),
                team.getHackathon().getId(),
                team.getHackathon().getTitle(),
                team.getHackathon().getSlug(),
                team.getLeader().getId(),
                team.getLeader().getName(),
                member.getStatus(),
                member.getJoinedAt()
        );
    }
}
