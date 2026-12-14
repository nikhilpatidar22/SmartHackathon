-- ============================================================================
-- Smart Hackathon Management System
-- V2: core domain schema (hackathons -> results)
-- ============================================================================
-- The tables below are created now because the database is designed first,
-- but their REST APIs are implemented phase by phase (Phase 2 onwards).
-- ============================================================================

-- ----------------------------------------------------------------------------
-- hackathons
-- ----------------------------------------------------------------------------
CREATE TABLE hackathons (
    id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    title              VARCHAR(200) NOT NULL,
    slug               VARCHAR(220) NOT NULL UNIQUE,
    description        TEXT,
    organizer_id       UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    mode               VARCHAR(20) NOT NULL DEFAULT 'ONLINE',
    location           VARCHAR(255),
    banner_url         TEXT,
    registration_start TIMESTAMPTZ,
    registration_end   TIMESTAMPTZ,
    start_date         TIMESTAMPTZ,
    end_date           TIMESTAMPTZ,
    team_min_size      INTEGER NOT NULL DEFAULT 1,
    team_max_size      INTEGER NOT NULL DEFAULT 4,
    status             VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    -- Set by organizers when final results may be shown publicly (Phase 6).
    results_published_at TIMESTAMPTZ,
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT hackathons_mode_check
        CHECK (mode IN ('ONLINE', 'OFFLINE', 'HYBRID')),
    CONSTRAINT hackathons_status_check
        CHECK (status IN ('DRAFT', 'UPCOMING', 'REGISTRATION_OPEN',
                          'REGISTRATION_CLOSED', 'ONGOING', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT hackathons_team_size_check
        CHECK (team_min_size >= 1 AND team_max_size >= team_min_size),
    CONSTRAINT hackathons_registration_window_check
        CHECK (registration_start IS NULL OR registration_end IS NULL
               OR registration_start <= registration_end),
    CONSTRAINT hackathons_event_window_check
        CHECK (start_date IS NULL OR end_date IS NULL OR start_date <= end_date)
);

CREATE INDEX idx_hackathons_organizer_id ON hackathons (organizer_id);
CREATE INDEX idx_hackathons_status ON hackathons (status);
CREATE INDEX idx_hackathons_mode ON hackathons (mode);
CREATE INDEX idx_hackathons_start_date ON hackathons (start_date);

CREATE TRIGGER trg_hackathons_updated_at
    BEFORE UPDATE ON hackathons
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------------------------
-- problem_statements
-- ----------------------------------------------------------------------------
CREATE TABLE problem_statements (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    hackathon_id UUID NOT NULL REFERENCES hackathons (id) ON DELETE CASCADE,
    title        VARCHAR(200) NOT NULL,
    description  TEXT,
    category     VARCHAR(100),
    difficulty   VARCHAR(20),
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT problem_statements_difficulty_check
        CHECK (difficulty IS NULL OR difficulty IN ('EASY', 'MEDIUM', 'HARD'))
);

CREATE INDEX idx_problem_statements_hackathon_id
    ON problem_statements (hackathon_id);
CREATE INDEX idx_problem_statements_category
    ON problem_statements (category);

CREATE TRIGGER trg_problem_statements_updated_at
    BEFORE UPDATE ON problem_statements
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------------------------
-- registrations
-- ----------------------------------------------------------------------------
CREATE TABLE registrations (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    hackathon_id  UUID NOT NULL REFERENCES hackathons (id) ON DELETE CASCADE,
    user_id       UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status        VARCHAR(20) NOT NULL DEFAULT 'REGISTERED',
    registered_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT registrations_status_check
        CHECK (status IN ('REGISTERED', 'CANCELLED')),
    CONSTRAINT registrations_unique_participant
        UNIQUE (hackathon_id, user_id)
);

CREATE INDEX idx_registrations_hackathon_id ON registrations (hackathon_id);
CREATE INDEX idx_registrations_user_id ON registrations (user_id);

-- ----------------------------------------------------------------------------
-- teams
-- ----------------------------------------------------------------------------
CREATE TABLE teams (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    hackathon_id UUID NOT NULL REFERENCES hackathons (id) ON DELETE CASCADE,
    name         VARCHAR(120) NOT NULL,
    team_code    VARCHAR(12) NOT NULL UNIQUE,
    leader_id    UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_teams_hackathon_id ON teams (hackathon_id);
CREATE INDEX idx_teams_leader_id ON teams (leader_id);

CREATE TRIGGER trg_teams_updated_at
    BEFORE UPDATE ON teams
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------------------------
-- team_members
-- status supports invitations in Phase 3 (INVITED -> ACTIVE / REJECTED).
-- ----------------------------------------------------------------------------
CREATE TABLE team_members (
    id        UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id   UUID NOT NULL REFERENCES teams (id) ON DELETE CASCADE,
    user_id   UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    status    VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    joined_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT team_members_status_check
        CHECK (status IN ('INVITED', 'ACTIVE', 'REJECTED', 'REMOVED')),
    CONSTRAINT team_members_unique_member
        UNIQUE (team_id, user_id)
);

CREATE INDEX idx_team_members_team_id ON team_members (team_id);
CREATE INDEX idx_team_members_user_id ON team_members (user_id);

-- ----------------------------------------------------------------------------
-- projects
-- One project per team; a problem statement is optional at creation time.
-- ----------------------------------------------------------------------------
CREATE TABLE projects (
    id                   UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    team_id              UUID NOT NULL UNIQUE REFERENCES teams (id) ON DELETE CASCADE,
    hackathon_id         UUID NOT NULL REFERENCES hackathons (id) ON DELETE CASCADE,
    problem_statement_id UUID REFERENCES problem_statements (id) ON DELETE SET NULL,
    title                VARCHAR(200) NOT NULL,
    description          TEXT,
    github_url           TEXT,
    demo_url             TEXT,
    created_at           TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at           TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_projects_hackathon_id ON projects (hackathon_id);
CREATE INDEX idx_projects_problem_statement_id
    ON projects (problem_statement_id);

CREATE TRIGGER trg_projects_updated_at
    BEFORE UPDATE ON projects
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------------------------
-- submissions
-- Every submission is an immutable version; the highest version wins.
-- ----------------------------------------------------------------------------
CREATE TABLE submissions (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    project_id        UUID NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    submitted_by      UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    submission_version INTEGER NOT NULL,
    document_url      TEXT,
    additional_notes  TEXT,
    submitted_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT submissions_version_positive CHECK (submission_version >= 1),
    CONSTRAINT submissions_unique_version
        UNIQUE (project_id, submission_version)
);

CREATE INDEX idx_submissions_project_id
    ON submissions (project_id, submission_version DESC);
CREATE INDEX idx_submissions_submitted_by
    ON submissions (submitted_by);

-- ----------------------------------------------------------------------------
-- judge_assignments
-- A judge evaluates a specific project in a specific hackathon.
-- ----------------------------------------------------------------------------
CREATE TABLE judge_assignments (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    hackathon_id UUID NOT NULL REFERENCES hackathons (id) ON DELETE CASCADE,
    judge_id     UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    project_id   UUID NOT NULL REFERENCES projects (id) ON DELETE CASCADE,
    assigned_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT judge_assignments_unique_project
        UNIQUE (judge_id, project_id)
);

CREATE INDEX idx_judge_assignments_hackathon_id
    ON judge_assignments (hackathon_id);
CREATE INDEX idx_judge_assignments_judge_id
    ON judge_assignments (judge_id);
CREATE INDEX idx_judge_assignments_project_id
    ON judge_assignments (project_id);

-- ----------------------------------------------------------------------------
-- evaluation_criteria
-- ----------------------------------------------------------------------------
CREATE TABLE evaluation_criteria (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    hackathon_id UUID NOT NULL REFERENCES hackathons (id) ON DELETE CASCADE,
    name         VARCHAR(150) NOT NULL,
    description  TEXT,
    max_score    DECIMAL(6, 2) NOT NULL,
    weight       DECIMAL(6, 2) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT evaluation_criteria_max_score_positive CHECK (max_score > 0),
    CONSTRAINT evaluation_criteria_weight_positive CHECK (weight > 0),
    CONSTRAINT evaluation_criteria_unique_name
        UNIQUE (hackathon_id, name)
);

CREATE INDEX idx_evaluation_criteria_hackathon_id
    ON evaluation_criteria (hackathon_id);

-- ----------------------------------------------------------------------------
-- scores
-- ----------------------------------------------------------------------------
CREATE TABLE scores (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    judge_assignment_id UUID NOT NULL REFERENCES judge_assignments (id) ON DELETE CASCADE,
    criterion_id        UUID NOT NULL REFERENCES evaluation_criteria (id) ON DELETE CASCADE,
    score               DECIMAL(6, 2) NOT NULL,
    feedback            TEXT,
    evaluated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT scores_score_non_negative CHECK (score >= 0),
    CONSTRAINT scores_unique_criterion
        UNIQUE (judge_assignment_id, criterion_id)
);

CREATE INDEX idx_scores_judge_assignment_id
    ON scores (judge_assignment_id);

-- ----------------------------------------------------------------------------
-- announcements
-- ----------------------------------------------------------------------------
CREATE TABLE announcements (
    id           UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    hackathon_id UUID NOT NULL REFERENCES hackathons (id) ON DELETE CASCADE,
    organizer_id UUID NOT NULL REFERENCES users (id) ON DELETE RESTRICT,
    title        VARCHAR(200) NOT NULL,
    message      TEXT NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_announcements_hackathon_created
    ON announcements (hackathon_id, created_at DESC);
