package com.smarthackathon.service;

import com.smarthackathon.dto.InviteTeamMemberRequest;
import com.smarthackathon.dto.JoinTeamRequest;
import com.smarthackathon.dto.TeamMemberResponse;
import com.smarthackathon.dto.TeamResponse;
import com.smarthackathon.dto.TransferLeaderRequest;
import com.smarthackathon.entity.Hackathon;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.entity.Registration;
import com.smarthackathon.entity.Team;
import com.smarthackathon.entity.TeamMember;
import com.smarthackathon.entity.TeamMemberStatus;
import com.smarthackathon.entity.User;
import com.smarthackathon.exception.BadRequestException;
import com.smarthackathon.exception.ConflictException;
import com.smarthackathon.repository.HackathonRepository;
import com.smarthackathon.repository.RegistrationRepository;
import com.smarthackathon.repository.TeamMemberRepository;
import com.smarthackathon.repository.TeamRepository;
import com.smarthackathon.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamServiceTest {

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private HackathonRepository hackathonRepository;

    @Mock
    private RegistrationRepository registrationRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TeamService teamService;

    private UUID hackathonId;
    private UUID teamId;
    private UUID organizerId;
    private UUID leaderId;
    private UUID memberId;
    private UUID joinerId;

    private Hackathon hackathon;
    private Team team;
    private User leader;
    private User member;
    private User joiner;
    private TeamMember leaderMembership;

    @BeforeEach
    void setUp() {
        hackathonId = UUID.randomUUID();
        teamId = UUID.randomUUID();
        organizerId = UUID.randomUUID();
        leaderId = UUID.randomUUID();
        memberId = UUID.randomUUID();
        joinerId = UUID.randomUUID();

        User organizer = user(organizerId, "Organizer");
        leader = user(leaderId, "Leader");
        member = user(memberId, "Member");
        joiner = user(joinerId, "Joiner");

        hackathon = new Hackathon("Hack", "hack", organizer);
        hackathon.setStatus(HackathonStatus.UPCOMING);
        hackathon.setTeamMaxSize(4);
        ReflectionTestUtils.setField(hackathon, "id", hackathonId);

        team = new Team("Alpha", "CODE1234", hackathon, leader);
        ReflectionTestUtils.setField(team, "id", teamId);
        leaderMembership = new TeamMember(team, leader, TeamMemberStatus.ACTIVE);

        lenient().when(hackathonRepository.findById(hackathonId)).thenReturn(Optional.of(hackathon));
        lenient().when(teamRepository.findById(teamId)).thenReturn(Optional.of(team));
        lenient().when(teamMemberRepository.findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(
                eq(teamId), any())).thenReturn(List.of(leaderMembership));
    }

    private static User user(UUID id, String name) {
        User user = mock(User.class);
        lenient().when(user.getId()).thenReturn(id);
        lenient().when(user.getName()).thenReturn(name);
        return user;
    }

    private void stubRegistered(User user) {
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, user.getId()))
                .thenReturn(Optional.of(new Registration(hackathon, user)));
    }

    @Test
    void createsATeamWithTheCreatorAsActiveLeader() {
        stubRegistered(leader);
        when(userRepository.findById(leaderId)).thenReturn(Optional.of(leader));
        when(teamRepository.existsByHackathonIdAndNameIgnoreCase(hackathonId, "Alpha")).thenReturn(false);
        when(teamRepository.existsByTeamCode(any())).thenReturn(false);
        when(teamRepository.saveAndFlush(any(Team.class))).thenAnswer(invocation -> {
            Team saved = invocation.getArgument(0);
            ReflectionTestUtils.setField(saved, "id", teamId);
            return saved;
        });
        when(teamMemberRepository.saveAndFlush(any(TeamMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TeamResponse response = teamService.createTeam(
                hackathonId,
                new com.smarthackathon.dto.CreateTeamRequest("Alpha"),
                leaderId,
                false);

        assertThat(response.name()).isEqualTo("Alpha");
        assertThat(response.leaderId()).isEqualTo(leaderId);
        assertThat(response.teamCode()).hasSize(8);
        assertThat(response.activeMemberCount()).isEqualTo(1);
        assertThat(response.members()).hasSize(1);
        assertThat(response.members().get(0).leader()).isTrue();
    }

    @Test
    void rejectsTeamCreationWithoutRegistration() {
        when(userRepository.findById(leaderId)).thenReturn(Optional.of(leader));
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, leaderId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> teamService.createTeam(
                hackathonId,
                new com.smarthackathon.dto.CreateTeamRequest("Alpha"),
                leaderId,
                false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("must register");

        verify(teamRepository, never()).saveAndFlush(any(Team.class));
    }

    @Test
    void rejectsTeamCreationWhenAlreadyInAnotherTeam() {
        stubRegistered(leader);
        when(userRepository.findById(leaderId)).thenReturn(Optional.of(leader));

        Team otherTeam = new Team("Other", "OTHER123", hackathon, member);
        when(teamMemberRepository.findByUserIdAndTeamHackathonIdAndStatusIn(
                eq(leaderId), eq(hackathonId), any()))
                .thenReturn(List.of(new TeamMember(otherTeam, leader, TeamMemberStatus.ACTIVE)));

        assertThatThrownBy(() -> teamService.createTeam(
                hackathonId,
                new com.smarthackathon.dto.CreateTeamRequest("Alpha"),
                leaderId,
                false))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("another team");
    }

    @Test
    void leaderCanInviteARegisteredUser() {
        stubRegistered(member);
        when(userRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(teamMemberRepository.saveAndFlush(any(TeamMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TeamMemberResponse response = teamService.invite(
                teamId, new InviteTeamMemberRequest(memberId, null), leaderId, false);

        assertThat(response.status()).isEqualTo(TeamMemberStatus.INVITED);
        assertThat(response.userId()).isEqualTo(memberId);
        assertThat(response.leader()).isFalse();
    }

    @Test
    void inviteRejectsAnUnregisteredUser() {
        when(userRepository.findById(memberId)).thenReturn(Optional.of(member));
        when(registrationRepository.findByHackathonIdAndUserId(hackathonId, memberId))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> teamService.invite(
                teamId, new InviteTeamMemberRequest(memberId, null), leaderId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not registered");

        verify(teamMemberRepository, never()).saveAndFlush(any(TeamMember.class));
    }

    @Test
    void nonLeaderCannotInvite() {
        assertThatThrownBy(() -> teamService.invite(
                teamId, new InviteTeamMemberRequest(memberId, null), memberId, false))
                .isInstanceOf(AccessDeniedException.class);
    }

    @Test
    void invitedUserCanAccept() {
        TeamMember invited = new TeamMember(team, member, TeamMemberStatus.INVITED);
        stubRegistered(member);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, memberId))
                .thenReturn(Optional.of(invited));
        when(teamMemberRepository.saveAndFlush(any(TeamMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(teamMemberRepository.findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(eq(teamId), any()))
                .thenReturn(List.of(leaderMembership, invited));

        TeamResponse response = teamService.acceptInvitation(teamId, memberId, false);

        assertThat(invited.getStatus()).isEqualTo(TeamMemberStatus.ACTIVE);
        assertThat(response.activeMemberCount()).isEqualTo(2);
        assertThat(response.teamCode()).isEqualTo("CODE1234");
    }

    @Test
    void invitedUserCanReject() {
        TeamMember invited = new TeamMember(team, member, TeamMemberStatus.INVITED);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, memberId))
                .thenReturn(Optional.of(invited));
        when(teamMemberRepository.saveAndFlush(any(TeamMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        TeamMemberResponse response = teamService.rejectInvitation(teamId, memberId);

        assertThat(response.status()).isEqualTo(TeamMemberStatus.REJECTED);
    }

    @Test
    void userCanJoinWithATeamCode() {
        TeamMember joined = new TeamMember(team, joiner, TeamMemberStatus.ACTIVE);
        stubRegistered(joiner);
        when(userRepository.findById(joinerId)).thenReturn(Optional.of(joiner));
        when(teamRepository.findByTeamCodeIgnoreCase("CODE1234")).thenReturn(Optional.of(team));
        when(teamMemberRepository.saveAndFlush(any(TeamMember.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(teamMemberRepository.findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(eq(teamId), any()))
                .thenReturn(List.of(leaderMembership, joined));

        TeamResponse response = teamService.joinByCode(
                new JoinTeamRequest("code1234"), joinerId, false);

        assertThat(response.activeMemberCount()).isEqualTo(2);
        assertThat(response.members())
                .extracting(TeamMemberResponse::userId)
                .contains(leaderId, joinerId);
    }

    @Test
    void joinIsRejectedWhenTheTeamIsFull() {
        stubRegistered(joiner);
        when(userRepository.findById(joinerId)).thenReturn(Optional.of(joiner));
        when(teamRepository.findByTeamCodeIgnoreCase("CODE1234")).thenReturn(Optional.of(team));
        when(teamMemberRepository.countByTeamIdAndStatus(teamId, TeamMemberStatus.ACTIVE))
                .thenReturn(4L);

        assertThatThrownBy(() -> teamService.joinByCode(
                new JoinTeamRequest("CODE1234"), joinerId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("full");
    }

    @Test
    void leaderCannotLeaveTheirOwnTeam() {
        assertThatThrownBy(() -> teamService.leaveTeam(teamId, leaderId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("transfer leadership");
    }

    @Test
    void leaderCannotBeRemoved() {
        assertThatThrownBy(() -> teamService.removeMember(teamId, leaderId, leaderId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("transfer leadership");
    }

    @Test
    void leadershipCanBeTransferredToAnActiveMember() {
        TeamMember activeMember = new TeamMember(team, member, TeamMemberStatus.ACTIVE);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, memberId))
                .thenReturn(Optional.of(activeMember));
        when(teamRepository.saveAndFlush(any(Team.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(teamMemberRepository.findByTeamIdAndStatusInOrderByJoinedAtAscIdAsc(eq(teamId), any()))
                .thenReturn(List.of(leaderMembership, activeMember));

        TeamResponse response = teamService.transferLeader(
                teamId, new TransferLeaderRequest(memberId), leaderId, false);

        assertThat(response.leaderId()).isEqualTo(memberId);
        assertThat(response.members())
                .filteredOn(TeamMemberResponse::leader)
                .extracting(TeamMemberResponse::userId)
                .containsExactly(memberId);
    }

    @Test
    void leadershipCannotBeTransferredToAnInvitedUser() {
        TeamMember invited = new TeamMember(team, member, TeamMemberStatus.INVITED);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, memberId))
                .thenReturn(Optional.of(invited));

        assertThatThrownBy(() -> teamService.transferLeader(
                teamId, new TransferLeaderRequest(memberId), leaderId, false))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("active team member");
    }
}
