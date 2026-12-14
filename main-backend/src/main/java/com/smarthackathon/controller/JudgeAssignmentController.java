package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateJudgeAssignmentRequest;
import com.smarthackathon.dto.JudgeAssignmentResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.JudgeAssignmentService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Judge assignment management. Creating/listing/deleting assignments for a
 * hackathon is organizer/ADMIN work; judges see their own assignments via
 * `/judge-assignments/me`.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class JudgeAssignmentController {

    private final JudgeAssignmentService assignmentService;

    public JudgeAssignmentController(JudgeAssignmentService assignmentService) {
        this.assignmentService = assignmentService;
    }

    @PostMapping("/hackathons/{hackathonId}/judge-assignments")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<JudgeAssignmentResponse> assign(
            @PathVariable UUID hackathonId,
            @Valid @RequestBody CreateJudgeAssignmentRequest request) {

        JudgeAssignmentResponse assignment = assignmentService.assign(
                hackathonId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Judge assigned successfully", assignment);
    }

    @GetMapping("/hackathons/{hackathonId}/judge-assignments")
    public ApiResponse<PageResponse<JudgeAssignmentResponse>> listForHackathon(
            @PathVariable UUID hackathonId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<JudgeAssignmentResponse> assignments = assignmentService.listForHackathon(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Judge assignments fetched successfully", assignments);
    }

    @GetMapping("/judge-assignments/me")
    public ApiResponse<PageResponse<JudgeAssignmentResponse>> listMine(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<JudgeAssignmentResponse> assignments = assignmentService.listMine(
                SecurityUtils.currentUserId(), page, size);
        return ApiResponse.success("Your judge assignments fetched successfully", assignments);
    }

    @GetMapping("/judge-assignments/{id}")
    public ApiResponse<JudgeAssignmentResponse> get(@PathVariable UUID id) {
        JudgeAssignmentResponse assignment = assignmentService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Judge assignment fetched successfully", assignment);
    }

    @GetMapping("/projects/{projectId}/judge-assignments")
    public ApiResponse<PageResponse<JudgeAssignmentResponse>> listForProject(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<JudgeAssignmentResponse> assignments = assignmentService.listForProject(
                projectId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Judge assignments fetched successfully", assignments);
    }

    @DeleteMapping("/judge-assignments/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        assignmentService.delete(id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Judge assignment deleted successfully", null);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
