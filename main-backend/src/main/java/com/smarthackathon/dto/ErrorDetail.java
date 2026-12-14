package com.smarthackathon.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * One error entry. `field` is only present for validation failures.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ErrorDetail(
        String code,
        String field,
        String message
) {
}
