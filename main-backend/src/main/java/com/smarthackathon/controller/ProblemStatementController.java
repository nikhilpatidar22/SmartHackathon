package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateProblemStatementRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.ProblemStatementResponse;
import com.smarthackathon.dto.UpdateProblemStatementRequest;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.ProblemStatementService;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Problem statements are created and listed under their hackathon, but read,
 * updated and deleted by their own id. Write access follows hackathon
 * ownership; reads follow hackathon visibility.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class ProblemStatementController {

    private final ProblemStatementService problemStatementService;

    public ProblemStatementController(ProblemStatementService problemStatementService) {
        this.problemStatementService = problemStatementService;
    }

    @PostMapping("/hackathons/{hackathonId}/problem-statements")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<ProblemStatementResponse> create(
            @PathVariable UUID hackathonId,
            @Valid @RequestBody CreateProblemStatementRequest request) {

        ProblemStatementResponse statement = problemStatementService.create(
                hackathonId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Problem statement created successfully", statement);
    }

    @GetMapping("/hackathons/{hackathonId}/problem-statements")
    public ApiResponse<PageResponse<ProblemStatementResponse>> list(
            @PathVariable UUID hackathonId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<ProblemStatementResponse> statements = problemStatementService.list(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Problem statements fetched successfully", statements);
    }

    @GetMapping("/problem-statements/{id}")
    public ApiResponse<ProblemStatementResponse> get(@PathVariable UUID id) {
        ProblemStatementResponse statement = problemStatementService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Problem statement fetched successfully", statement);
    }

    @PutMapping("/problem-statements/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<ProblemStatementResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateProblemStatementRequest request) {

        ProblemStatementResponse statement = problemStatementService.update(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Problem statement updated successfully", statement);
    }

    @DeleteMapping("/problem-statements/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        problemStatementService.delete(id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Problem statement deleted successfully", null);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
