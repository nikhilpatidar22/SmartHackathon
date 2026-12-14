package com.smarthackathon.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * Shared success/error envelope:
 *   success: { "success": true,  "message": "...", "data": {...} }
 *   error:   { "success": false, "message": "...", "errors": [...] }
 *
 * Null members are omitted so success responses do not include an empty
 * "errors" field and error responses do not include "data".
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ApiResponse<T>(
        boolean success,
        String message,
        T data,
        List<ErrorDetail> errors
) {

    public static <T> ApiResponse<T> success(String message, T data) {
        return new ApiResponse<>(true, message, data, null);
    }

    public static ApiResponse<Void> error(String message, List<ErrorDetail> errors) {
        return new ApiResponse<>(false, message, null, errors);
    }

    public static ApiResponse<Void> error(String message, String code, String detail) {
        return error(message, List.of(new ErrorDetail(code, null, detail)));
    }
}
