package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateProjectRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.ProjectResponse;
import com.smarthackathon.dto.UpdateProjectRequest;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.ProjectService;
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
 * Project endpoints. Writes require active team membership (enforced in the
 * service); reads follow hackathon visibility.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class ProjectController {

    private final ProjectService projectService;

    public ProjectController(ProjectService projectService) {
        this.projectService = projectService;
    }

    @PostMapping("/teams/{teamId}/projects")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ProjectResponse> create(
            @PathVariable UUID teamId,
            @Valid @RequestBody CreateProjectRequest request) {

        ProjectResponse project = projectService.create(
                teamId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Project created successfully", project);
    }

    @GetMapping("/teams/{teamId}/project")
    public ApiResponse<ProjectResponse> getByTeam(@PathVariable UUID teamId) {
        ProjectResponse project = projectService.getByTeam(
                teamId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Project fetched successfully", project);
    }

    @GetMapping("/hackathons/{hackathonId}/projects")
    public ApiResponse<PageResponse<ProjectResponse>> listForHackathon(
            @PathVariable UUID hackathonId,
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<ProjectResponse> projects = projectService.listForHackathon(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), q, page, size);
        return ApiResponse.success("Projects fetched successfully", projects);
    }

    @GetMapping("/projects/{id}")
    public ApiResponse<ProjectResponse> get(@PathVariable UUID id) {
        ProjectResponse project = projectService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Project fetched successfully", project);
    }

    @PutMapping("/projects/{id}")
    public ApiResponse<ProjectResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateProjectRequest request) {

        ProjectResponse project = projectService.update(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Project updated successfully", project);
    }

    @DeleteMapping("/projects/{id}")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        projectService.delete(id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Project deleted successfully", null);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
