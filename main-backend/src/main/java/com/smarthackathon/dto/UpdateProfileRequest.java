package com.smarthackathon.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Partial-update payload for the current user's profile.
 *
 * Semantics:
 *  - null  -> field is left unchanged
 *  - ""    -> field is cleared (stored as NULL)
 *  - value -> field is trimmed and stored
 *
 * URLs must start with http:// or https:// and contain no whitespace.
 * Role is intentionally absent: it can never be changed through this API.
 */
public record UpdateProfileRequest(
        @Size(max = 2000, message = "Bio must be at most 2000 characters")
        String bio,

        @Size(max = 200, message = "College must be at most 200 characters")
        String college,

        @Size(max = 200, message = "Course must be at most 200 characters")
        String course,

        @Size(max = 500, message = "Skills must be at most 500 characters")
        String skills,

        @Size(max = 500, message = "GitHub URL must be at most 500 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "GitHub URL must be a valid http(s) URL")
        String githubUrl,

        @Size(max = 500, message = "LinkedIn URL must be at most 500 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "LinkedIn URL must be a valid http(s) URL")
        String linkedinUrl,

        @Size(max = 500, message = "Profile image URL must be at most 500 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "Profile image URL must be a valid http(s) URL")
        String profileImageUrl
) {
}
