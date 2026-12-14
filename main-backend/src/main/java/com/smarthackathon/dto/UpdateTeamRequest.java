package com.smarthackathon.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record UpdateTeamRequest(
        @NotBlank(message = "Team name is required")
        @Size(max = 120, message = "Team name must be at most 120 characters")
        String name
) {
}
