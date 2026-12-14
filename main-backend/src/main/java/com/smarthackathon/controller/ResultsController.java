package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.HackathonResponse;
import com.smarthackathon.dto.LeaderboardEntryResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.ResultsService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Leaderboard and result-publication endpoints.
 *
 * The leaderboard is visible to the organizer/ADMIN at any time (preview)
 * and to everyone else only after results are published.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class ResultsController {

    private final ResultsService resultsService;

    public ResultsController(ResultsService resultsService) {
        this.resultsService = resultsService;
    }

    @GetMapping("/hackathons/{hackathonId}/leaderboard")
    public ApiResponse<PageResponse<LeaderboardEntryResponse>> leaderboard(
            @PathVariable UUID hackathonId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<LeaderboardEntryResponse> entries = resultsService.leaderboard(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Leaderboard fetched successfully", entries);
    }

    @GetMapping("/projects/{projectId}/score-summary")
    public ApiResponse<LeaderboardEntryResponse> projectSummary(@PathVariable UUID projectId) {
        LeaderboardEntryResponse summary = resultsService.projectSummary(
                projectId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Project score summary fetched successfully", summary);
    }

    @PostMapping("/hackathons/{hackathonId}/results/publish")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<HackathonResponse> publish(@PathVariable UUID hackathonId) {
        HackathonResponse hackathon = resultsService.publish(
                hackathonId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Results published successfully", hackathon);
    }

    @PostMapping("/hackathons/{hackathonId}/results/unpublish")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<HackathonResponse> unpublish(@PathVariable UUID hackathonId) {
        HackathonResponse hackathon = resultsService.unpublish(
                hackathonId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Results unpublished successfully", hackathon);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
