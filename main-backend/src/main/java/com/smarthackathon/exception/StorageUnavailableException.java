package com.smarthackathon.exception;

/**
 * Maps to HTTP 503. Raised when file upload is attempted but Supabase Storage
 * is not configured (missing SUPABASE_URL / SUPABASE_SERVICE_ROLE_KEY), or the
 * storage service cannot be reached.
 */
public class StorageUnavailableException extends RuntimeException {

    public StorageUnavailableException(String message) {
        super(message);
    }
}
