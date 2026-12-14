package com.smarthackathon.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record TransferLeaderRequest(
        @NotNull(message = "New leader user id is required")
        UUID userId
) {
}
