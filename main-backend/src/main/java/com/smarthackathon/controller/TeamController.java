package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateTeamRequest;
import com.smarthackathon.dto.InvitationResponse;
import com.smarthackathon.dto.InviteTeamMemberRequest;
import com.smarthackathon.dto.JoinTeamRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.TeamMemberResponse;
import com.smarthackathon.dto.TeamResponse;
import com.smarthackathon.dto.TeamSummaryResponse;
import com.smarthackathon.dto.TransferLeaderRequest;
import com.smarthackathon.dto.UpdateTeamRequest;
import com.smarthackathon.entity.TeamMemberStatus;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.TeamService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Team endpoints: creation under a hackathon, join-by-code, invitations and
 * leader-managed membership. Role/ownership rules live in {@link TeamService}.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class TeamController {

    private final TeamService teamService;

    public TeamController(TeamService teamService) {
        this.teamService = teamService;
    }

    @PostMapping("/hackathons/{hackathonId}/teams")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TeamResponse> createTeam(
            @PathVariable UUID hackathonId,
            @Valid @RequestBody CreateTeamRequest request) {

        TeamResponse team = teamService.createTeam(
                hackathonId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Team created successfully", team);
    }

    @GetMapping("/hackathons/{hackathonId}/teams")
    public ApiResponse<PageResponse<TeamSummaryResponse>> listTeams(
            @PathVariable UUID hackathonId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<TeamSummaryResponse> teams = teamService.listTeams(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), q, page, size);
        return ApiResponse.success("Teams fetched successfully", teams);
    }

    @GetMapping("/teams/invitations/me")
    public ApiResponse<List<InvitationResponse>> listMyInvitations() {
        List<InvitationResponse> invitations =
                teamService.listMyInvitations(SecurityUtils.currentUserId());
        return ApiResponse.success("Invitations fetched successfully", invitations);
    }

    @PostMapping("/teams/join")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TeamResponse> joinByCode(@Valid @RequestBody JoinTeamRequest request) {
        TeamResponse team = teamService.joinByCode(
                request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Joined team successfully", team);
    }

    @GetMapping("/teams/{id}")
    public ApiResponse<TeamResponse> getTeam(@PathVariable UUID id) {
        TeamResponse team = teamService.getTeam(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Team fetched successfully", team);
    }

    @GetMapping("/teams/code/{teamCode}")
    public ApiResponse<TeamResponse> getByCode(@PathVariable String teamCode) {
        TeamResponse team = teamService.getByCode(
                teamCode, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Team fetched successfully", team);
    }

    @PutMapping("/teams/{id}")
    public ApiResponse<TeamResponse> updateTeam(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateTeamRequest request) {

        TeamResponse team = teamService.updateTeam(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Team updated successfully", team);
    }

    @DeleteMapping("/teams/{id}")
    public ApiResponse<Void> deleteTeam(@PathVariable UUID id) {
        teamService.deleteTeam(id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Team deleted successfully", null);
    }

    @GetMapping("/teams/{id}/members")
    public ApiResponse<List<TeamMemberResponse>> listMembers(
            @PathVariable UUID id,
            @RequestParam(required = false) TeamMemberStatus status) {

        List<TeamMemberResponse> members = teamService.listMembers(
                id, SecurityUtils.currentUserId(), isAdmin(), status);
        return ApiResponse.success("Team members fetched successfully", members);
    }

    @PostMapping("/teams/{id}/members/invite")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<TeamMemberResponse> inviteMember(
            @PathVariable UUID id,
            @Valid @RequestBody InviteTeamMemberRequest request) {

        TeamMemberResponse member = teamService.invite(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Invitation sent successfully", member);
    }

    @PostMapping("/teams/{id}/invitations/accept")
    public ApiResponse<TeamResponse> acceptInvitation(@PathVariable UUID id) {
        TeamResponse team = teamService.acceptInvitation(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Invitation accepted successfully", team);
    }

    @PostMapping("/teams/{id}/invitations/reject")
    public ApiResponse<TeamMemberResponse> rejectInvitation(@PathVariable UUID id) {
        TeamMemberResponse member = teamService.rejectInvitation(
                id, SecurityUtils.currentUserId());
        return ApiResponse.success("Invitation rejected successfully", member);
    }

    @PostMapping("/teams/{id}/members/me/leave")
    public ApiResponse<TeamResponse> leaveTeam(@PathVariable UUID id) {
        TeamResponse team = teamService.leaveTeam(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Left team successfully", team);
    }

    @DeleteMapping("/teams/{id}/members/{userId}")
    public ApiResponse<TeamResponse> removeMember(
            @PathVariable UUID id,
            @PathVariable UUID userId) {

        TeamResponse team = teamService.removeMember(
                id, userId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Team member removed successfully", team);
    }

    @PutMapping("/teams/{id}/leader")
    public ApiResponse<TeamResponse> transferLeader(
            @PathVariable UUID id,
            @Valid @RequestBody TransferLeaderRequest request) {

        TeamResponse team = teamService.transferLeader(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Team leader transferred successfully", team);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
