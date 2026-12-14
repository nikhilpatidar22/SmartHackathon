package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.CreateHackathonRequest;
import com.smarthackathon.dto.HackathonResponse;
import com.smarthackathon.dto.PageResponse;
import com.smarthackathon.dto.UpdateHackathonRequest;
import com.smarthackathon.entity.HackathonMode;
import com.smarthackathon.entity.HackathonStatus;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.HackathonService;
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
 * Hackathon CRUD.
 *
 * Reads are open to any authenticated user (DRAFT rows stay hidden unless the
 * caller organizes them or is an ADMIN). Writes require ORGANIZER or ADMIN and
 * are additionally checked for ownership in the service layer.
 */
@RestController
@RequestMapping("/api/v1/hackathons")
@Validated
public class HackathonController {

    private final HackathonService hackathonService;

    public HackathonController(HackathonService hackathonService) {
        this.hackathonService = hackathonService;
    }

    @GetMapping
    public ApiResponse<PageResponse<HackathonResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) HackathonStatus status,
            @RequestParam(required = false) HackathonMode mode,
            @RequestParam(required = false) UUID organizerId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        PageResponse<HackathonResponse> hackathons = hackathonService.list(
                SecurityUtils.currentUserId(),
                isAdmin(),
                q,
                status,
                mode,
                organizerId,
                page,
                size,
                sortBy,
                direction);

        return ApiResponse.success("Hackathons fetched successfully", hackathons);
    }

    @GetMapping("/mine")
    public ApiResponse<PageResponse<HackathonResponse>> listMine(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String direction) {

        PageResponse<HackathonResponse> hackathons = hackathonService.listMine(
                SecurityUtils.currentUserId(), page, size, sortBy, direction);

        return ApiResponse.success("Your hackathons fetched successfully", hackathons);
    }

    @GetMapping("/{id}")
    public ApiResponse<HackathonResponse> get(@PathVariable UUID id) {
        HackathonResponse hackathon = hackathonService.get(
                id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Hackathon fetched successfully", hackathon);
    }

    @GetMapping("/slug/{slug}")
    public ApiResponse<HackathonResponse> getBySlug(@PathVariable String slug) {
        HackathonResponse hackathon = hackathonService.getBySlug(
                slug, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Hackathon fetched successfully", hackathon);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<HackathonResponse> create(@Valid @RequestBody CreateHackathonRequest request) {
        HackathonResponse hackathon = hackathonService.create(request, SecurityUtils.currentUserId());
        return ApiResponse.success("Hackathon created successfully", hackathon);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<HackathonResponse> update(
            @PathVariable UUID id,
            @Valid @RequestBody UpdateHackathonRequest request) {

        HackathonResponse hackathon = hackathonService.update(
                id, request, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Hackathon updated successfully", hackathon);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    public ApiResponse<Void> delete(@PathVariable UUID id) {
        hackathonService.delete(id, SecurityUtils.currentUserId(), isAdmin());
        return ApiResponse.success("Hackathon deleted successfully", null);
    }

    private static boolean isAdmin() {
        return "ADMIN".equals(SecurityUtils.currentUserRole());
    }
}
