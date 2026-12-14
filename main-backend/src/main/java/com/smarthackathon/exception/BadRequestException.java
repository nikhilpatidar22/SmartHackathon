package com.smarthackathon.exception;

/**
 * Maps to HTTP 400. Used for business-rule violations that Bean Validation
 * cannot express (date windows, team-size ranges, unsupported sort fields).
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
