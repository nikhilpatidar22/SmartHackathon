package com.smarthackathon.entity;

/**
 * Platform roles. The database stores these as VARCHAR with a CHECK
 * constraint (see supabase/migrations/V1). Spring Security authorities are
 * derived as ROLE_PARTICIPANT, ROLE_ORGANIZER, ROLE_JUDGE, ROLE_ADMIN.
 */
public enum Role {
    PARTICIPANT,
    ORGANIZER,
    JUDGE,
    ADMIN
}
