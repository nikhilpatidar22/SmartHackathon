package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateEvaluationCriterionRequest;
import com.smarthackathon.dto.EvaluationCriterionResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.UpdateEvaluationCriterionRequest;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.EvaluationCriterionService;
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
 * Evaluation criteria (rubric) endpoints. Writes are organizer/ADMIN;
 * reads follow hackathon visibility so participants and judges can see the rubric.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class EvaluationCriterionController {

    private final EvaluationCriterionService criterionService;

    public EvaluationCriterionController(EvaluationCriterionService criterionService) {
        this.criterionService = criterionService;
    }

    @PostMapping("/hackathons/{hackathonId}/evaluation-criteria")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<EvaluationCriterionResponse> create(
            @PathVariable UUID hackathonId,
            @Valid @RequestBody CreateEvaluationCriterionRequest request) {

        EvaluationCriterionResponse criterion = criterionService.create(
                hackathonId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Evaluation criterion created successfully", criterion);
    }

    @GetMapping("/hackathons/{hackathonId}/evaluation-criteria")
    public ApiResponse<PageResponse<EvaluationCriterionResponse>> list(
            @PathVariable UUID hackathonId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<EvaluationCriterionResponse> criteria = criterionService.list(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Evaluation criteria fetched successfully", criteria);
    }

    @GetMapping("/evaluation-criteria/{id}")
    public ApiResponse<EvaluationCriterionResponse> get(@PathVariable UUID id) {
        EvaluationCriterionResponse criterion = criterionService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Evaluation criterion fetched successfully", criterion);
    }

    @PutMapping("/evaluation-criteria/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<EvaluationCriterionResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateEvaluationCriterionRequest request) {

        EvaluationCriterionResponse criterion = criterionService.update(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Evaluation criterion updated successfully", criterion);
    }

    @DeleteMapping("/evaluation-criteria/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        criterionService.delete(id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Evaluation criterion deleted successfully", null);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
