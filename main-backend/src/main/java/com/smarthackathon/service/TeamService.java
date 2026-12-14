package com.smarthackathon.service;

import com.smarthackathon.dto.CreateTeamRequest;
import com.smarthackathon.dto.InvitationResponse;
import com.smarthackathon.dto.InviteTeamMemberRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.JoinTeamRequest;
import com.smarthackathon.dto.TeamMemberResponse;
import com.smarthackathon.dto.TeamResponse;
import com.smarthackathon.dto.TeamSummaryResponse;
import com.smarthackathon.dto.TransferLeaderRequest;
import com.smarthackathon.dto.UpdateTeamRequest;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.Registration;
import com.smarthackathon.entity.RegistrationStatus;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.TeamMember;
import com.smarthackathon.entity.TeamMemberStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.exception.ResourceNotFoundException;
import com.smarthackathon.mapper.TeamMapper;
import com.smarthackathon.mapper.TeamMemberMapper;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.RegistrationRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.TeamRepository;
import com.smarthackathon.repository.UserRepository;
import com.smarthackathon.util.TeamCodeUtils;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Team formation for a hackathon.
 *
 * Invariants enforced here (the database backs up name/code uniqueness):
 *  - only registered participants can create, join or be invited to a team;
 *  - a user belongs to at most one team per hackathon (ACTIVE or INVITED);
 *  - invitations reserve capacity, so ACTIVE + INVITED never exceeds the
 *    hackathon's team_max_size;
 *  - team codes are only exposed to the leader, members, the hackathon
 *    organizer and ADMIN users.
 */
@Service
public class TeamService {

    private static final List<TeamMemberStatus> OPEN_STATUSES =
            List.of(TeamMemberStatus.ACTIVE, TeamMemberStatus.INVITED);

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final HackathonRepository hackathonRepository;
    private final RegistrationRepository registrationRepository;
    private final UserRepository userRepository;

    public TeamService(
            TeamRepository teamRepository,
            TeamMemberRepository teamMemberRepository,
            HackathonRepository hackathonRepository,
            RegistrationRepository registrationRepository,
            UserRepository userRepository) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.hackathonRepository = hackathonRepository;
        this.registrationRepository = registrationRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public TeamResponse createTeam(
            UUID hackathonId, CreateTeamRequest request, UUID actorId, boolean admin) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertTeamFormationOpen(hackathon);

        User leader = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        assertRegistered(actorId, hackathonId,
                "You must register for this hackathon before creating a team");
        assertNoOtherTeam(actorId, hackathonId, null);

        String name = cleanRequired(request.name(), "Team name");
        assertTeamNameAvailable(hackathonId, name, null);

        Team team = new Team(name, uniqueTeamCode(), hackathon, leader);
        Team savedTeam = saveTeam(team);

        teamMemberRepository.saveAndFlush(new TeamMember(savedTeam, leader, TeamMemberStatus.ACTIVE));
        return toDetail(savedTeam, actorId, admin);
    }

    @Transactional(readOnly = true)
    public TeamResponse getTeam(UUID teamId, UUID actorId, boolean admin) {
        Team team = loadTeam(teamId);
        HackathonAccessPolicy.assertVisible(team.getHackathon(), actorId, admin);
        return toDetail(team, actorId, admin);
    }

    @Transactional(readOnly = true)
    public TeamResponse getByCode(String teamCode, UUID actorId, boolean admin) {
        Team team = teamRepository.findByTeamCodeIgnoreCase(TeamCodeUtils.normalize(teamCode))
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
        HackathonAccessPolicy.assertVisible(team.getHackathon(), actorId, admin);
        return toDetail(team, actorId, admin);
    }

    @Transactional(readOnly = true)
    public PageResponse<TeamSummaryResponse> listTeams(
            UUID hackathonId, UUID actorId, boolean admin, String search, int page, int size) {

        Hackathon hackathon = loadHackathon(hackathonId);
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        Pageable pageable = PageRequest.of(
                page, size,
                Sort.by(Sort.Direction.ASC, "createdAt").and(Sort.by("id")));

        Page<Team> result = search == null || search.isBlank()
                ? teamRepository.findByHackathonId(hackathonId, pageable)
                : teamRepository.findByHackathonIdAndNameContainingIgnoreCase(
                        hackathonId, search.trim(), pageable);

        boolean canManageHackathon =
                admin || hackathon.getOrganizer().getId().equals(actorId);
        Set<UUID> actorTeamIds = teamMemberRepository
                .findByUserIdAndTeamHackathonIdAndStatusIn(actorId, hackathonId, OPEN_STATUSES)
                .stream()
                .map(member -> member.getTeam().getId())
                .collect(Collectors.toCollection(HashSet::new));

        List<TeamSummaryResponse> content = result.getContent().stream()
                .map(team -> TeamMapper.toSummary(
                        team,
                        teamMemberRepository.countByTeamIdAndStatus(team.getId(), TeamMemberStatus.ACTIVE),
                        canManageHackathon || actorTeamIds.contains(team.getId())))
                .toList();

        return new PageResponse<>(
                content,
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages(),
                result.isFirst(),
                result.isLast());
    }

    @Transactional
    public TeamResponse updateTeam(
            UUID teamId, UpdateTeamRequest request, UUID actorId, boolean admin) {

        Team team = loadTeam(teamId);
        HackathonAccessPolicy.assertVisible(team.getHackathon(), actorId, admin);
        assertTeamFormationOpen(team.getHackathon());
        assertLeader(team, actorId, admin);

        String name = cleanRequired(request.name(), "Team name");
        if (!name.equalsIgnoreCase(team.getName())) {
            assertTeamNameAvailable(team.getHackathon().getId(), name, team.getId());
            team.setName(name);
            saveTeam(team);
        }

        return toDetail(team, actorId, admin);
    }

    @Transactional
    public void deleteTeam(UUID teamId, UUID actorId, boolean admin) {
        Team team = loadTeam(teamId);
        Hackathon hackathon = team.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);

        boolean isLeader = team.getLeader().getId().equals(actorId);
        boolean isOrganizer = hackathon.getOrganizer().getId().equals(actorId);
        if (!admin && !isLeader && !isOrganizer) {
            throw new AccessDeniedException(
                    "Only the team leader, the hackathon organizer or an ADMIN can delete this team");
        }

        // team_members rows are removed by ON DELETE CASCADE.
        teamRepository.delete(team);
    }

    @Transactional
    public TeamMemberResponse invite(
            UUID teamId, InviteTeamMemberRequest request, UUID actorId, boolean admin) {

        Team team = loadTeam(teamId);
        Hackathon hackathon = team.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertTeamFormationOpen(hackathon);
        assertLeader(team, actorId, admin);

        User invitee = resolveInvitee(request);
        UUID hackathonId = hackathon.getId();

        if (invitee.getId().equals(team.getLeader().getId())) {
            throw new BadRequestException("The team leader is already a member of this team");
        }

        assertRegistered(invitee.getId(), hackathonId,
                "The invited user is not registered for this hackathon");

        Optional<TeamMember> existing =
                teamMemberRepository.findByTeamIdAndUserId(teamId, invitee.getId());

        if (existing.isPresent()) {
            TeamMember member = existing.get();
            if (member.getStatus() == TeamMemberStatus.ACTIVE
                    || member.getStatus() == TeamMemberStatus.INVITED) {
                throw new ConflictException("This user is already a member of the team");
            }
            // REJECTED / REMOVED: re-inviting reactivates the same row.
            assertNoOtherTeam(invitee.getId(), hackathonId, teamId);
            assertCapacityForInvitation(team);
            member.setStatus(TeamMemberStatus.INVITED);
            member.setJoinedAt(Instant.now());
            return TeamMemberMapper.toResponse(saveMember(member), team.getLeader().getId());
        }

        assertNoOtherTeam(invitee.getId(), hackathonId, teamId);
        assertCapacityForInvitation(team);

        TeamMember member = new TeamMember(team, invitee, TeamMemberStatus.INVITED);
        return TeamMemberMapper.toResponse(saveMember(member), team.getLeader().getId());
    }

    @Transactional
    public TeamResponse joinByCode(JoinTeamRequest request, UUID actorId, boolean admin) {
        Team team = teamRepository.findByTeamCodeIgnoreCase(TeamCodeUtils.normalize(request.teamCode()))
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Team not found. Check the team code and try again"));

        Hackathon hackathon = team.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertTeamFormationOpen(hackathon);

        User user = userRepository.findById(actorId)
                .orElseThrow(() -> new ResourceNotFoundException("User account not found"));

        assertRegistered(actorId, hackathon.getId(),
                "You must register for this hackathon before joining a team");

        Optional<TeamMember> existing =
                teamMemberRepository.findByTeamIdAndUserId(team.getId(), actorId);

        if (existing.isPresent() && existing.get().getStatus() == TeamMemberStatus.ACTIVE) {
            throw new ConflictException("You are already a member of this team");
        }

        assertNoOtherTeam(actorId, hackathon.getId(), team.getId());
        assertCapacityForActiveMember(team);

        if (existing.isPresent()) {
            TeamMember member = existing.get();
            member.setStatus(TeamMemberStatus.ACTIVE);
            member.setJoinedAt(Instant.now());
            saveMember(member);
        } else {
            saveMember(new TeamMember(team, user, TeamMemberStatus.ACTIVE));
        }

        return toDetail(team, actorId, admin);
    }

    @Transactional(readOnly = true)
    public List<TeamMemberResponse> listMembers(
            UUID teamId, UUID actorId, boolean admin, TeamMemberStatus status) {

        Team team = loadTeam(teamId);
        HackathonAccessPolicy.assertVisible(team.getHackathon(), actorId, admin);

        List<TeamMember> members = status == null
                ? teamMemberRepository.findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(team.getId(), OPEN_STATUSES)
                : teamMemberRepository.findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(team.getId(), List.of(status));

        return members.stream()
                .map(member -> TeamMemberMapper.toResponse(member, team.getLeader().getId()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<InvitationResponse> listMyInvitations(UUID actorId) {
        return teamMemberRepository
                .findByUserIdAndStatusOrderByJoinedAtDesc(actorId, TeamMemberStatus.INVITED)
                .stream()
                .map(TeamMapper::toInvitation)
                .toList();
    }

    @Transactional
    public TeamResponse acceptInvitation(UUID teamId, UUID actorId, boolean admin) {
        Team team = loadTeam(teamId);
        Hackathon hackathon = team.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertTeamFormationOpen(hackathon);

        TeamMember member = loadMembership(teamId, actorId);
        if (member.getStatus() == TeamMemberStatus.ACTIVE) {
            throw new ConflictException("You are already an active member of this team");
        }
        if (member.getStatus() != TeamMemberStatus.INVITED) {
            throw new ConflictException("This invitation is no longer pending");
        }

        assertRegistered(actorId, hackathon.getId(),
                "You must register for this hackathon before joining a team");
        assertCapacityForActiveMember(team);

        member.setStatus(TeamMemberStatus.ACTIVE);
        member.setJoinedAt(Instant.now());
        saveMember(member);

        return toDetail(team, actorId, admin);
    }

    @Transactional
    public TeamMemberResponse rejectInvitation(UUID teamId, UUID actorId) {
        Team team = loadTeam(teamId);
        TeamMember member = loadMembership(teamId, actorId);

        if (member.getStatus() != TeamMemberStatus.INVITED) {
            throw new ConflictException("This invitation is no longer pending");
        }

        member.setStatus(TeamMemberStatus.REJECTED);
        return TeamMemberMapper.toResponse(saveMember(member), team.getLeader().getId());
    }

    @Transactional
    public TeamResponse leaveTeam(UUID teamId, UUID actorId, boolean admin) {
        Team team = loadTeam(teamId);
        HackathonAccessPolicy.assertVisible(team.getHackathon(), actorId, admin);

        if (team.getLeader().getId().equals(actorId)) {
            throw new BadRequestException(
                    "The team leader cannot leave; transfer leadership or delete the team instead");
        }

        TeamMember member = loadMembership(teamId, actorId);
        if (member.getStatus() == TeamMemberStatus.INVITED) {
            throw new BadRequestException(
                    "You have a pending invitation for this team; reject it instead of leaving");
        }
        if (member.getStatus() != TeamMemberStatus.ACTIVE) {
            throw new ConflictException("You are not an active member of this team");
        }

        member.setStatus(TeamMemberStatus.REMOVED);
        saveMember(member);
        return toDetail(team, actorId, admin);
    }

    @Transactional
    public TeamResponse removeMember(
            UUID teamId, UUID targetUserId, UUID actorId, boolean admin) {

        Team team = loadTeam(teamId);
        HackathonAccessPolicy.assertVisible(team.getHackathon(), actorId, admin);
        assertLeader(team, actorId, admin);

        if (team.getLeader().getId().equals(targetUserId)) {
            throw new BadRequestException(
                    "The team leader cannot be removed; transfer leadership first");
        }

        TeamMember member = teamMemberRepository.findByTeamIdAndUserId(teamId, targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("Team member not found"));

        if (member.getStatus() == TeamMemberStatus.REJECTED
                || member.getStatus() == TeamMemberStatus.REMOVED) {
            throw new ConflictException("This user is not a member of the team");
        }

        member.setStatus(TeamMemberStatus.REMOVED);
        saveMember(member);
        return toDetail(team, actorId, admin);
    }

    @Transactional
    public TeamResponse transferLeader(
            UUID teamId, TransferLeaderRequest request, UUID actorId, boolean admin) {

        Team team = loadTeam(teamId);
        Hackathon hackathon = team.getHackathon();
        HackathonAccessPolicy.assertVisible(hackathon, actorId, admin);
        assertTeamFormationOpen(hackathon);
        assertLeader(team, actorId, admin);

        if (team.getLeader().getId().equals(request.userId())) {
            throw new BadRequestException("That user is already the team leader");
        }

        TeamMember newLeader = teamMemberRepository.findByTeamIdAndUserId(teamId, request.userId())
                .orElseThrow(() -> new ResourceNotFoundException(
                        "The new leader must be a member of this team"));

        if (newLeader.getStatus() != TeamMemberStatus.ACTIVE) {
            throw new BadRequestException("The new leader must be an active team member");
        }

        team.setLeader(newLeader.getUser());
        saveTeam(team);
        return toDetail(team, actorId, admin);
    }

    // ---------------------------------------------------------------- helpers

    private TeamResponse toDetail(Team team, UUID actorId, boolean admin) {
        List<TeamMember> members = teamMemberRepository
                .findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(team.getId(), OPEN_STATUSES);

        boolean isMember = members.stream()
                .anyMatch(member -> member.getUser().getId().equals(actorId));
        boolean isLeader = team.getLeader().getId().equals(actorId);
        boolean isOrganizer = team.getHackathon().getOrganizer().getId().equals(actorId);

        boolean includeCode = admin || isLeader || isOrganizer || isMember;
        return TeamMapper.toResponse(team, members, includeCode);
    }

    private User resolveInvitee(InviteTeamMemberRequest request) {
        boolean hasUserId = request.userId() != null;
        boolean hasEmail = request.email() != null && !request.email().isBlank();

        if (hasUserId == hasEmail) {
            throw new BadRequestException("Provide exactly one of userId or email");
        }
        if (hasUserId) {
            return userRepository.findById(request.userId())
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        }
        return userRepository.findByEmailIgnoreCase(request.email().trim())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private TeamMember loadMembership(UUID teamId, UUID userId) {
        return teamMemberRepository.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new ResourceNotFoundException("Team membership not found"));
    }

    private void assertRegistered(UUID userId, UUID hackathonId, String message) {
        Optional<Registration> registration =
                registrationRepository.findByHackathonIdAndUserId(hackathonId, userId);
        if (registration.isEmpty() || registration.get().getStatus() != RegistrationStatus.REGISTERED) {
            throw new BadRequestException(message);
        }
    }

    private void assertNoOtherTeam(UUID userId, UUID hackathonId, UUID excludedTeamId) {
        boolean inAnotherTeam = teamMemberRepository
                .findByUserIdAndTeamHackathonIdAndStatusIn(userId, hackathonId, OPEN_STATUSES)
                .stream()
                .anyMatch(member -> excludedTeamId == null
                        || !member.getTeam().getId().equals(excludedTeamId));

        if (inAnotherTeam) {
            throw new ConflictException(
                    "This user already belongs to another team in this hackathon");
        }
    }

    private void assertCapacityForInvitation(Team team) {
        long reserved = teamMemberRepository.countByTeamIdAndStatusIn(team.getId(), OPEN_STATUSES);
        if (reserved >= team.getHackathon().getTeamMaxSize()) {
            throw new BadRequestException("This team is already full");
        }
    }

    private void assertCapacityForActiveMember(Team team) {
        long active = teamMemberRepository.countByTeamIdAndStatus(team.getId(), TeamMemberStatus.ACTIVE);
        if (active >= team.getHackathon().getTeamMaxSize()) {
            throw new BadRequestException("This team is already full");
        }
    }

    private void assertLeader(Team team, UUID actorId, boolean admin) {
        if (admin) {
            return;
        }
        if (!team.getLeader().getId().equals(actorId)) {
            throw new AccessDeniedException("Only the team leader can perform this action");
        }
    }

    private static void assertTeamFormationOpen(Hackathon hackathon) {
        HackathonStatus status = hackathon.getStatus();
        if (status == HackathonStatus.DRAFT
                || status == HackathonStatus.COMPLETED
                || status == HackathonStatus.CANCELLED) {
            throw new BadRequestException("Teams cannot be changed for this hackathon right now");
        }
    }

    private void assertTeamNameAvailable(UUID hackathonId, String name, UUID excludedTeamId) {
        boolean taken = excludedTeamId == null
                ? teamRepository.existsByHackathonIdAndNameIgnoreCase(hackathonId, name)
                : teamRepository.existsByHackathonIdAndNameIgnoreCaseAndIdNot(hackathonId, name, excludedTeamId);
        if (taken) {
            throw new ConflictException("A team with this name already exists in this hackathon");
        }
    }

    private String uniqueTeamCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            String candidate = TeamCodeUtils.generate();
            if (!teamRepository.existsByTeamCode(candidate)) {
                return candidate;
            }
        }
        throw new ConflictException("Could not generate a unique team code; please try again");
    }

    private Team saveTeam(Team team) {
        try {
            return teamRepository.saveAndFlush(team);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException(
                    "A team with this name or code already exists in this hackathon");
        }
    }

    private TeamMember saveMember(TeamMember member) {
        try {
            return teamMemberRepository.saveAndFlush(member);
        } catch (DataIntegrityViolationException exception) {
            throw new ConflictException("This user already belongs to a team in this hackathon");
        }
    }

    private Team loadTeam(UUID teamId) {
        return teamRepository.findById(teamId)
                .orElseThrow(() -> new ResourceNotFoundException("Team not found"));
    }

    private Hackathon loadHackathon(UUID hackathonId) {
        return hackathonRepository.findById(hackathonId)
                .orElseThrow(() -> new ResourceNotFoundException("Hackathon not found"));
    }

    private static String cleanRequired(String value, String fieldName) {
        if (value == null || value.trim().isEmpty()) {
            throw new BadRequestException(fieldName + " cannot be blank");
        }
        return value.trim();
    }
}
