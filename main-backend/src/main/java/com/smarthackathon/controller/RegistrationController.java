package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.RegistrationResponse;
import com.smarthackathon.entity.RegistrationStatus;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.RegistrationService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Registration endpoints. Participants register and cancel themselves;
 * organizers/ADMINs can additionally view all registrations and cancel a
 * participant's registration.
 */
@RestController
@RequestMapping("/api/v1")
@Validated
public class RegistrationController {

    private final RegistrationService registrationService;

    public RegistrationController(RegistrationService registrationService) {
        this.registrationService = registrationService;
    }

    @PostMapping("/hackathons/{hackathonId}/registrations")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<RegistrationResponse> register(@PathVariable UUID hackathonId) {
        RegistrationResponse registration = registrationService.register(
                hackathonId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Registered successfully", registration);
    }

    @PostMapping("/hackathons/{hackathonId}/registrations/cancel")
    public ApiResponse<RegistrationResponse> cancelMine(@PathVariable UUID hackathonId) {
        RegistrationResponse registration = registrationService.cancelMine(
                hackathonId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Registration cancelled successfully", registration);
    }

    @PostMapping("/hackathons/{hackathonId}/registrations/{userId}/cancel")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<RegistrationResponse> cancelParticipant(
            @PathVariable UUID hackathonId,
            @PathVariable UUID userId) {

        RegistrationResponse registration = registrationService.cancelParticipant(
                hackathonId, userId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Registration cancelled successfully", registration);
    }

    @GetMapping("/hackathons/{hackathonId}/registrations/me")
    public ApiResponse<RegistrationResponse> getMine(@PathVariable UUID hackathonId) {
        RegistrationResponse registration = registrationService.getMine(
                hackathonId, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Registration fetched successfully", registration);
    }

    @GetMapping("/hackathons/{hackathonId}/registrations")
    public ApiResponse<PageResponse<RegistrationResponse>> listForHackathon(
            @PathVariable UUID hackathonId,
            @RequestParam(required = false) RegistrationStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<RegistrationResponse> registrations = registrationService.listForHackathon(
                hackathonId, SecurityUtils.currentUserId(), isAdmin(), status, page, size);
        return ApiResponse.success("Registrations fetched successfully", registrations);
    }

    @GetMapping("/registrations/me")
    public ApiResponse<PageResponse<RegistrationResponse>> listMine(
            @RequestParam(required = false) RegistrationStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {

        PageResponse<RegistrationResponse> registrations = registrationService.listMine(
                SecurityUtils.currentUserId(), status, page, size);
        return ApiResponse.success("Your registrations fetched successfully", registrations);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
