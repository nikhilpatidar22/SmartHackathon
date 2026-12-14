-- ============================================================================
-- Smart Hackathon Management System
-- V1: users, profiles and authentication support tables
-- ============================================================================
-- This migration is the single source of truth for the auth part of the
-- schema. Spring Boot's Flyway copies and runs it (see main-backend/pom.xml),
-- so the same SQL is applied for local PostgreSQL and Supabase PostgreSQL.
-- ============================================================================

CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ----------------------------------------------------------------------------
-- Reusable updated_at trigger function (also used by V2).
-- ----------------------------------------------------------------------------
CREATE OR REPLACE FUNCTION set_updated_at()
RETURNS TRIGGER
LANGUAGE plpgsql
AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$;

-- ----------------------------------------------------------------------------
-- users
-- Owned by the Express auth service (password hashing + JWT issuance).
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name          VARCHAR(120)  NOT NULL,
    email         VARCHAR(320)  NOT NULL,
    password_hash TEXT          NOT NULL,
    role          VARCHAR(20)   NOT NULL DEFAULT 'PARTICIPANT',
    created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT users_role_check
        CHECK (role IN ('PARTICIPANT', 'ORGANIZER', 'JUDGE', 'ADMIN')),
    CONSTRAINT users_email_not_blank CHECK (length(btrim(email)) > 0)
);

-- Emails are normalised to lower-case by the auth service. The unique
-- constraint is the last line of defence against duplicate accounts.
CREATE UNIQUE INDEX uq_users_email ON users (email);

CREATE TRIGGER trg_users_updated_at
    BEFORE UPDATE ON users
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------------------------
-- profiles
-- One optional profile per user. Kept separate from users so that the
-- authentication table stays small and sensitive columns stay isolated.
-- ----------------------------------------------------------------------------
CREATE TABLE profiles (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id           UUID NOT NULL UNIQUE REFERENCES users (id) ON DELETE CASCADE,
    bio               TEXT,
    college           VARCHAR(200),
    course            VARCHAR(200),
    skills            TEXT,
    github_url        TEXT,
    linkedin_url      TEXT,
    profile_image_url TEXT,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_profiles_user_id ON profiles (user_id);

CREATE TRIGGER trg_profiles_updated_at
    BEFORE UPDATE ON profiles
    FOR EACH ROW EXECUTE FUNCTION set_updated_at();

-- ----------------------------------------------------------------------------
-- auth_sessions
-- Opaque refresh tokens (SHA-256 hashed) are stored here. This is what makes
-- "logout" and token rotation meaningful for short-lived JWT access tokens.
-- ----------------------------------------------------------------------------
CREATE TABLE auth_sessions (
    id                 UUID PRIMARY KEY,
    user_id            UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    refresh_token_hash CHAR(64) NOT NULL UNIQUE,
    user_agent         VARCHAR(512),
    ip_address         VARCHAR(64),
    created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at         TIMESTAMPTZ NOT NULL,
    revoked_at         TIMESTAMPTZ
);

CREATE INDEX idx_auth_sessions_user_id ON auth_sessions (user_id);
CREATE INDEX idx_auth_sessions_expires_at ON auth_sessions (expires_at);

-- ----------------------------------------------------------------------------
-- revoked_access_tokens
-- Access JWT IDs (jti) are recorded here on logout. Both Express and
-- Spring Boot check this table before trusting a token, which gives us real
-- revocation instead of pretending stateless JWTs can be "logged out".
-- Rows can be deleted once expires_at has passed.
-- ----------------------------------------------------------------------------
CREATE TABLE revoked_access_tokens (
    jti        UUID PRIMARY KEY,
    user_id    UUID NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX idx_revoked_access_tokens_expires_at ON revoked_access_tokens (expires_at);
