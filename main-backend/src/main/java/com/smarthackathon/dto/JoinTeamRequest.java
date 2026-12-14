package com.smarthackathon.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record JoinTeamRequest(
        @NotBlank(message = "Team code is required")
        @Size(max = 12, message = "Team code must be at most 12 characters")
        @Pattern(regexp = "^[A-Za-z0-9]+$", message = "Team code may only contain letters and numbers")
        String teamCode
) {
}
