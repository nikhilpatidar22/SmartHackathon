package com.smarthackathon.exception;

/** Maps to HTTP 409. Used for uniqueness conflicts such as a duplicate slug. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
