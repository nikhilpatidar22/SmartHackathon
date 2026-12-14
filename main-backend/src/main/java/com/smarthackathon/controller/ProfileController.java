package com.smarthackathon.controller;

import com.smarthackathon.dto.ApiResponse;
import com.smarthackathon.dto.ProfileResponse;
import com.smarthackathon.dto.UpdateProfileRequest;
import com.smarthackathon.security.SecurityUtils;
import com.smarthackathon.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Profile API for the authenticated user.
 *
 * The user id always comes from the verified JWT, so there is no way for a
 * caller to read or modify somebody else's profile by changing an id in URL.
 */
@RestController
@RequestMapping("/api/v1/profile")
public class ProfileController {

    private final ProfileService profileService;

    public ProfileController(ProfileService profileService) {
        this.profileService = profileService;
    }

    @GetMapping("/me")
    public ApiResponse<ProfileResponse> getMyProfile() {
        ProfileResponse profile = profileService.getCurrentUserProfile(SecurityUtils.currentUserId());
        return ApiResponse.success("Profile fetched successfully", profile);
    }

    @PutMapping("/me")
    public ApiResponse<ProfileResponse> updateMyProfile(@Valid @RequestBody UpdateProfileRequest request) {
        ProfileResponse profile = profileService.updateCurrentUserProfile(
                SecurityUtils.currentUserId(),
                request);
        return ApiResponse.success("Profile updated successfully", profile);
    }
}
