package com.smarthackathon.entity;

/**
 * Matches the team_members_status_check constraint in V2.
 *
 * INVITED -> ACTIVE (accepted or joined by code), INVITED -> REJECTED,
 * ACTIVE/INVITED -> REMOVED (left or removed by the leader).
 */
public enum TeamMemberStatus {
    INVITED,
    ACTIVE,
    REJECTED,
    REMOVED
}
