package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateSubmissionRequest;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.SubmissionResponse;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.SubmissionService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

/**
 * Submission endpoints: JSON URL submissions and multipart file uploads to
 * Supabase Storage. Submissions are immutable versions; there are
 * deliberately no update/delete endpoints.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class SubmissionController {

    private final SubmissionService submissionService;

    public SubmissionController(SubmissionService submissionService) {
        this.submissionService = submissionService;
    }

    @PostMapping("/projects/{projectId}/submissions")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SubmissionResponse> createUrlSubmission(
            @PathVariable UUID projectId,
            @Valid @RequestBody CreateSubmissionRequest request) {

        SubmissionResponse submission = submissionService.createUrlSubmission(
                projectId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Submission created successfully", submission);
    }

    @PostMapping(
            value = "/projects/{projectId}/submissions/upload",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<SubmissionResponse> uploadFile(
            @PathVariable UUID projectId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false)
            @Size(max = 5000, message = "Additional notes must be at most 5000 characters")
            String additionalNotes) {

        SubmissionResponse submission = submissionService.createFileSubmission(
                projectId, file, additionalNotes, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Submission uploaded successfully", submission);
    }

    @GetMapping("/projects/{projectId}/submissions")
    public ApiResponse<PageResponse<SubmissionResponse>> listForProject(
            @PathVariable UUID projectId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<SubmissionResponse> submissions = submissionService.listForProject(
                projectId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Submissions fetched successfully", submissions);
    }

    @GetMapping("/projects/{projectId}/submissions/latest")
    public ApiResponse<SubmissionResponse> getLatest(@PathVariable UUID projectId) {
        SubmissionResponse submission = submissionService.getLatest(
                projectId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Latest submission fetched successfully", submission);
    }

    @GetMapping("/submissions/{id}")
    public ApiResponse<SubmissionResponse> get(@PathVariable UUID id) {
        SubmissionResponse submission = submissionService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Submission fetched successfully", submission);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
