package com.smarthackathon.service;

import com.smarthackathon.entity.TeamMember;
import com.smarthackathon.entity.TeamMemberStatus;
import com.smarthackathon.repository.TeamMemberRepository;
import org.springframework.security.access.AccessDeniedException;

import java.util.UUID;

/**
 * Shared membership check for project/submission writes: only ACTIVE team
 * members (or ADMIN) may create/edit projects and add submissions.
 */
final class TeamAccessPolicy {

    private TeamAccessPolicy() {
    }

    static void assertActiveMember(
            TeamMemberRepository teamMemberRepository, UUID teamId, UUID userId, boolean admin) {

        if (admin) {
            return;
        }
        TeamMember member = teamMemberRepository.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new AccessDeniedException(
                        "Only active team members can perform this action"));
        if (member.getStatus() != TeamMemberStatus.ACTIVE) {
            throw new AccessDeniedException(
                    "Only active team members can perform this action");
        }
    }
}
