package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateScoreRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.ScoreResponse;
import com.smarthackathon.dto.UpdateScoreRequest;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.ScoreService;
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

import java.util.UUID;

/**
 * Score endpoints. Recording/updating scores is restricted to the assigned
 * judge in the service layer; viewing is limited to the assigned judge, the
 * hackathon organizer, or ADMIN.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class ScoreController {

    private final ScoreService scoreService;

    public ScoreController(ScoreService scoreService) {
        this.scoreService = scoreService;
    }

    @PostMapping("/judge-assignments/{assignmentId}/scores")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ScoreResponse> create(
            @PathVariable UUID assignmentId,
            @Valid @RequestBody CreateScoreRequest request) {

        ScoreResponse score = scoreService.create(
                assignmentId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Score recorded successfully", score);
    }

    @PutMapping("/judge-assignments/{assignmentId}/scores/{criterionId}")
    public ApiResponse<ScoreResponse> upsert(
            @PathVariable UUID assignmentId,
            @PathVariable UUID criterionId,
            @Valid @RequestBody UpdateScoreRequest request) {

        ScoreResponse score = scoreService.upsert(
                assignmentId, criterionId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Score saved successfully", score);
    }

    @DeleteMapping("/judge-assignments/{assignmentId}/scores/{criterionId}")
    public ApiResponse<Void> delete(
            @PathVariable UUID assignmentId,
            @PathVariable UUID criterionId) {

        scoreService.delete(assignmentId, criterionId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Score deleted successfully", null);
    }

    @GetMapping("/judge-assignments/{assignmentId}/scores")
    public ApiResponse<PageResponse<ScoreResponse>> listForAssignment(
            @PathVariable UUID assignmentId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<ScoreResponse> scores = scoreService.listForAssignment(
                assignmentId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Scores fetched successfully", scores);
    }

    @GetMapping("/projects/{projectId}/scores")
    public ApiResponse<PageResponse<ScoreResponse>> listForProject(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<ScoreResponse> scores = scoreService.listForProject(
                projectId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Project scores fetched successfully", scores);
    }

    @GetMapping("/scores/{id}")
    public ApiResponse<ScoreResponse> get(@PathVariable UUID id) {
        ScoreResponse score = scoreService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Score fetched successfully", score);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
