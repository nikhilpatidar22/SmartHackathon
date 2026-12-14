package com.smarthackathon.dto;

import com.smarthackathon.entity.HackathonMode;
import com.smarthackathon.entity.HackathonStatus;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/**
 * Payload for creating a hackathon.
 *
 * Optional fields fall back to the database defaults: mode ONLINE,
 * status DRAFT, team size 1..4. When slug is omitted it is generated from the
 * title and made unique automatically.
 */
public record CreateHackathonRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 220, message = "Slug must be at most 220 characters")
        @Pattern(
                regexp = "^[a-z0-9]+(?:-[a-z0-9]+)*$",
                message = "Slug may only contain lowercase letters, numbers and single hyphens")
        String slug,

        @Size(max = 20000, message = "Description must be at most 20000 characters")
        String description,

        HackathonMode mode,

        @Size(max = 255, message = "Location must be at most 255 characters")
        String location,

        @Size(max = 2000, message = "Banner URL must be at most 2000 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "Banner URL must be a valid http(s) URL")
        String bannerUrl,

        Instant registrationStart,
        Instant registrationEnd,
        Instant startDate,
        Instant endDate,

        @Min(value = 1, message = "Minimum team size must be at least 1")
        @Max(value = 100, message = "Minimum team size must be at most 100")
        Integer teamMinSize,

        @Min(value = 1, message = "Maximum team size must be at least 1")
        @Max(value = 100, message = "Maximum team size must be at most 100")
        Integer teamMaxSize,

        HackathonStatus status
) {
}
