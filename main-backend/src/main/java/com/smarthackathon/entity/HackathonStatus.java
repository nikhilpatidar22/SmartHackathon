package com.smarthackathon.entity;

/**
 * Matches the hackathons_status_check constraint in V2.
 *
 * DRAFT hackathons are only visible to their organizer and to ADMIN users.
 */
public enum HackathonStatus {
    DRAFT,
    UPCOMING,
    REGISTRATION_OPEN,
    REGISTRATION_CLOSED,
    ONGOING,
    COMPLETED,
    CANCELLED
}
