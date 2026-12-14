-- ============================================================================
-- Smart Hackathon Management System
-- V3: Phase 3 indexes (registrations & teams)
-- ============================================================================
-- No new columns are needed: registrations/teams/team_members already exist
-- in V2. These indexes support the Phase 3 list/filter/member-capacity queries
-- and enforce one team name per hackathon at the database level.

-- Organizer participant lists are usually filtered by status.
CREATE INDEX idx_registrations_hackathon_status
    ON registrations (hackathon_id, status);

CREATE INDEX idx_registrations_user_registered
    ON registrations (user_id, registered_at DESC);

-- One team name per hackathon (case-insensitive).
CREATE UNIQUE INDEX uq_teams_hackathon_name_lower
    ON teams (hackathon_id, lower(name));

-- "My teams / invitations" and one-team-per-hackathon checks.
CREATE INDEX idx_team_members_user_status
    ON team_members (user_id, status);

CREATE INDEX idx_team_members_team_status
    ON team_members (team_id, status);
