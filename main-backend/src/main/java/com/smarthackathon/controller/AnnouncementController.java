package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateAnnouncementRequest;
import com.smarthackathon.dto.AnnouncementResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.UpdateAnnouncementRequest;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.AnnouncementService;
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
 * Announcement endpoints. Writes are organizer/ADMIN of the hackathon;
 * reads follow hackathon visibility.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class AnnouncementController {

    private final AnnouncementService announcementService;

    public AnnouncementController(AnnouncementService announcementService) {
        this.announcementService = announcementService;
    }

    @PostMapping("/hackathons/{hackathonId}/announcements")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<AnnouncementResponse> create(
            @PathVariable UUID hackathonId,
            @Valid @RequestBody CreateAnnouncementRequest request) {

        AnnouncementResponse announcement = announcementService.create(
                hackathonId, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Announcement created successfully", announcement);
    }

    @GetMapping("/hackathons/{hackathonId}/announcements")
    public ApiResponse<PageResponse<AnnouncementResponse>> list(
            @PathVariable UUID hackathonId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<AnnouncementResponse> announcements = announcementService.list(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), page, size);
        return ApiResponse.success("Announcements fetched successfully", announcements);
    }

    @GetMapping("/announcements/{id}")
    public ApiResponse<AnnouncementResponse> get(@PathVariable UUID id) {
        AnnouncementResponse announcement = announcementService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Announcement fetched successfully", announcement);
    }

    @PutMapping("/announcements/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<AnnouncementResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateAnnouncementRequest request) {

        AnnouncementResponse announcement = announcementService.update(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Announcement updated successfully", announcement);
    }

    @DeleteMapping("/announcements/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        announcementService.delete(id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Announcement deleted successfully", null);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
