package com.smarthackathon.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateProjectRequest(
        @NotBlank(message = "Title is required")
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 20000, message = "Description must be at most 20000 characters")
        String description,

        @Size(max = 2000, message = "GitHub URL must be at most 2000 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "GitHub URL must be a valid http(s) URL")
        String githubUrl,

        @Size(max = 2000, message = "Demo URL must be at most 2000 characters")
        @Pattern(regexp = "^(https?://\\S+)?$", message = "Demo URL must be a valid http(s) URL")
        String demoUrl,

        UUID problemStatementId
) {
}
