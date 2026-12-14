package com.smarthackathon.dto;

import com.smarthackathon.entity.ProblemDifficulty;
import jakarta.validation.constraints.Size;

/**
 * Partial update. null leaves a field unchanged; "" clears an optional text
 * field. Difficulty cannot be cleared once set (send a new value instead).
 */
public record UpdateProblemStatementRequest(
        @Size(max = 200, message = "Title must be at most 200 characters")
        String title,

        @Size(max = 20000, message = "Description must be at most 20000 characters")
        String description,

        @Size(max = 100, message = "Category must be at most 100 characters")
        String category,

        ProblemDifficulty difficulty
) {
}
