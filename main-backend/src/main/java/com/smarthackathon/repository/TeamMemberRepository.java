package com.smarthackathon.repository;

import com.smarthackathon.entity.TeamMember;
import com.smarthackathon.entity.TeamMemberStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TeamMemberRepository extends JpaRepository<TeamMember, UUID> {

    @EntityGraph(attributePaths = {"team", "team.hackathon", "team.leader", "user"})
    Optional<TeamMember> findByTeamIdAndUserId(UUID teamId, UUID userId);

    @EntityGraph(attributePaths = {"user"})
    List<TeamMember> findByTeamIdOrderByJoinedAtAscIdAsc(UUID teamId);

    @EntityGraph(attributePaths = {"user"})
    List<TeamMember> findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(
            UUID teamId, Collection<TeamMemberStatus> statuses);

    @EntityGraph(attributePaths = {"team", "team.hackathon", "team.leader", "user"})
    List<TeamMember> findByUserIdAndStatusOrderByJoinedAtDesc(UUID userId, TeamMemberStatus status);

    @EntityGraph(attributePaths = {"team", "team.hackathon"})
    List<TeamMember> findByUserIdAndTeamHackathonIdAndStatusIn(
            UUID userId, UUID hackathonId, Collection<TeamMemberStatus> statuses);

    long countByTeamIdAndStatus(UUID teamId, TeamMemberStatus status);

    long countByTeamIdAndStatusIn(UUID teamId, Collection<TeamMemberStatus> statuses);

    boolean existsByUserIdAndTeamHackathonIdAndStatusIn(
            UUID userId, UUID hackathonId, Collection<TeamMemberStatus> statuses);
}
