# Smart Hackathon Management System

A production-oriented backend for managing hackathons from creation to final
results. Four roles are supported: **PARTICIPANT**, **ORGANIZER**, **JUDGE** and
**ADMIN**.

> **Current status: Phase 6 complete — all planned backend phases done.**
> Authentication, profile management, hackathon management, registrations,
> teams, invitations, projects, versioned submissions, judging, the weighted
> leaderboard with result publication, and announcements are implemented and
> tested. No frontend code exists yet; the REST API is frontend-independent
> and can later be consumed by React Native or Flutter.

## Architecture

```
Frontend clients (added later)
        |
        |  REST / JSON
        |
        +---------------------------+----------------------------+
        |                                                       |
  Express auth service  :4000                          Spring Boot :8080
  signup / login / refresh / logout / me               hackathons, teams, projects,
  bcrypt + RS256 JWT issuance                          submissions, judging, results
        |                                                       |
        +----------------------+--------------------------------+
                               |
                    Supabase PostgreSQL (same database)
                               |
                    Supabase Storage (submission uploads)
```

The auth service signs RS256 tokens with a private key. Spring Boot validates
those tokens with the matching public key, including signature, expiry, issuer,
audience, required claims, role and the access-token revocation list. Logout is
effective in **both** services because revoked JWT IDs are stored in PostgreSQL.

## Repository structure

```
smart-hackathon-management/            <- this repository (C:\SmartHackathon)
├── auth-service/                      Express.js authentication service
│   ├── src/
│   │   ├── config/                    env validation, PostgreSQL pool
│   │   ├── controllers/              HTTP layer
│   │   ├── services/                 auth business logic
│   │   ├── repositories/             parameterised SQL
│   │   ├── middleware/               JWT auth, Zod validation, rate limit, errors
│   │   ├── validators/               Zod schemas
│   │   ├── routes/                   route definitions
│   │   └── utils/                    JWT, bcrypt, tokens, response, logger
│   ├── scripts/generate-keys.js      RS256 key pair generation
│   ├── test/                         node:test unit tests
│   ├── package.json
│   ├── .env.example
│   └── README.md
├── main-backend/                      Spring Boot 3 / Java 21 business backend
│   ├── src/main/java/com/smarthackathon/
│   │   ├── config/                   security, JWT, CORS
│   │   ├── security/                 validators, revocation, entry points
│   │   ├── controller/               REST controllers
│   │   ├── service/                  business logic
│   │   ├── repository/               Spring Data JPA repositories
│   │   ├── entity/                   JPA entities
│   │   ├── dto/                      request/response records
│   │   ├── mapper/                   entity -> DTO mapping
│   │   └── exception/                @ControllerAdvice error handling
│   ├── src/main/resources/application.yml
│   ├── src/test/                     JUnit unit tests
│   ├── pom.xml
│   ├── mvnw / mvnw.cmd               Maven wrapper (no Maven install needed)
│   ├── .env.example
│   └── README.md
├── supabase/migrations/               canonical Flyway SQL migrations
├── docs/                              architecture, schema, API, auth flow
├── postman/                           Postman collection (Phase 1–6)
├── .gitignore
└── README.md
```

## Prerequisites

- Node.js 20+ (tested with 22)
- Java 21 (`JAVA_HOME` set)
- A Supabase project (or a local PostgreSQL 13+ instance)
- Postman (optional, for manual API testing)

Maven is **not** required: use the included wrapper (`mvnw.cmd` on Windows,
`./mvnw` on macOS/Linux).

## Quick start

### 1. Create the database and migrations

Create a Supabase project (see [Supabase configuration](#supabase-configuration))
or start a local PostgreSQL database named `smart_hackathon`.

The SQL migrations live in `supabase/migrations/`. Spring Boot's Flyway runs
them automatically on startup, so simply starting the backend creates the
schema. Nothing needs to be pasted into the Supabase SQL editor.

### 2. Generate the JWT key pair

```powershell
cd auth-service
npm install
npm run keys:generate
```

This creates `auth-service/keys/jwt-private.pem` (git-ignored, used only by
Express) and `jwt-public.pem` (shared with Spring Boot).

### 3. Configure the auth service

```powershell
cd auth-service
Copy-Item .env.example .env
notepad .env
```

Set `DATABASE_URL` to your Supabase connection string and keep `DB_SSL=true`
for Supabase. Start the service:

```powershell
npm run dev
# Health: http://localhost:4000/health
```

### 4. Configure and start the main backend

```powershell
cd main-backend
Copy-Item .env.example .env   # reference file only
```

Spring Boot reads real environment variables. In the same PowerShell window set
them (use your Supabase values), then start the app:

```powershell
$env:DATABASE_URL="jdbc:postgresql://aws-0-your-region.pooler.supabase.com:5432/postgres?sslmode=require"
$env:DATABASE_USERNAME="postgres.your-project-ref"
$env:DATABASE_PASSWORD="your-database-password"
$env:JWT_PUBLIC_KEY_PATH="..\auth-service\keys\jwt-public.pem"

.\mvnw.cmd spring-boot:run
# Health: http://localhost:8080/api/v1/health
```

On the first start Flyway creates all tables and Hibernate validates the
entities against them. Alternatively load a local `main-backend/.env` file:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-dev.ps1
```

### 5. Test with Postman

Import `postman/smart-hackathon-collection.json` and run the folders in order
(Health → Signup → Login → Me → Profile → Refresh → Logout). Tokens and IDs are
stored automatically as collection variables.

Phase 2 folders need an organizer token: sign up a user, promote it with
`UPDATE users SET role = 'ORGANIZER' WHERE email = '...'`, log in again and paste
the new access token into the `organizerToken` variable.

Phase 3 folders need a second participant: sign up and log in as another user
and paste its token/id into `memberToken`/`memberUserId`. That member must be
registered for the hackathon (folder 10 registers the first participant; invite
only registered users).

## Supabase configuration

1. Create a project at <https://supabase.com> and wait for provisioning.
2. Open **Project Settings → Database → Connection string → URI**.
3. Use the **session mode pooler** (port `5432`) or the direct connection for
   Flyway. Do not use transaction mode (port `6543`) for migrations.
4. Split the URI into the values the services need:

   ```
   postgresql://postgres.<project-ref>:<password>@<host>:5432/postgres
   ```

   | Value | auth-service | main-backend |
   | ----- | ------------ | ------------ |
   | Host | inside `DATABASE_URL` | inside `DATABASE_URL` |
   | User | inside `DATABASE_URL` | `DATABASE_USERNAME` |
   | Password | inside `DATABASE_URL` | `DATABASE_PASSWORD` |
   | JDBC URL | – | `jdbc:postgresql://<host>:5432/postgres?sslmode=require` |

5. If the password contains special URL characters, percent-encode it in
   `DATABASE_URL` (for example `@` → `%40`).
6. TLS is mandatory for Supabase: `DB_SSL=true` in Express and
   `sslmode=require` in the JDBC URL.
7. Supabase **Auth is not used**. All authentication is implemented in Express.
   Supabase Storage handles submission file uploads (Phase 4); configure it
   with `SUPABASE_URL` + `SUPABASE_SERVICE_ROLE_KEY` in `main-backend/.env`.

Least privilege: for deployment, create a dedicated database role that owns
only the application schema instead of using the `postgres` superuser. Flyway
needs DDL rights; the runtime role ideally only needs DML rights.

### Creating organizer / judge / admin accounts

Public signup always creates a `PARTICIPANT`. To bootstrap a privileged account
for local testing, sign up normally and promote the row with a trusted SQL
connection (Supabase SQL editor or `psql`):

```sql
UPDATE users SET role = 'ORGANIZER' WHERE email = 'organizer@example.com';
-- allowed values: PARTICIPANT, ORGANIZER, JUDGE, ADMIN
```

The user must log in again (or call `/api/auth/refresh`) to receive a new
access token containing the updated role. There is deliberately no public API
to change roles; admin user management arrives in a later phase.

## Running the services

| Service | Command | URL |
| ------- | ------- | --- |
| Express auth | `cd auth-service && npm run dev` | <http://localhost:4000> |
| Spring Boot | `cd main-backend && .\mvnw.cmd spring-boot:run` | <http://localhost:8080> |

Production-style commands:

```powershell
cd auth-service && npm start
cd main-backend && .\mvnw.cmd clean package && java -jar target\main-backend-1.0.0.jar
```

## Tests

```powershell
# Express unit tests (Zod schemas, bcrypt, refresh-token hashing)
cd auth-service
npm test

# Spring Boot unit tests (JWT claim and audience validation)
cd main-backend
.\mvnw.cmd test
```

An end-to-end run against a real PostgreSQL was performed during development:
38 HTTP checks covering signup, duplicate email, role-injection rejection,
login, profile update, JWT acceptance/rejection (wrong audience, wrong issuer,
expired, HS256 confusion), refresh rotation/reuse detection, logout revocation
in both services and CORS. See `docs/api-documentation.md` for the request
matrix.

## API summary

| Service | Method | Endpoint | Access |
| ------- | ------ | -------- | ------ |
| Auth | POST | `/api/auth/signup` | public |
| Auth | POST | `/api/auth/login` | public |
| Auth | POST | `/api/auth/refresh` | refresh token |
| Auth | POST | `/api/auth/logout` | bearer |
| Auth | GET | `/api/auth/me` | bearer |
| Backend | GET | `/api/v1/health` | public |
| Backend | GET | `/api/v1/profile/me` | bearer |
| Backend | PUT | `/api/v1/profile/me` | bearer |
| Backend | GET | `/api/v1/hackathons` | bearer (DRAFT hidden) |
| Backend | GET | `/api/v1/hackathons/mine` | bearer |
| Backend | GET | `/api/v1/hackathons/{id}` | bearer (DRAFT hidden) |
| Backend | GET | `/api/v1/hackathons/slug/{slug}` | bearer (DRAFT hidden) |
| Backend | POST | `/api/v1/hackathons` | ORGANIZER / ADMIN |
| Backend | PUT | `/api/v1/hackathons/{id}` | owner / ADMIN |
| Backend | DELETE | `/api/v1/hackathons/{id}` | owner / ADMIN |
| Backend | POST | `/api/v1/hackathons/{id}/problem-statements` | owner / ADMIN |
| Backend | GET | `/api/v1/hackathons/{id}/problem-statements` | bearer (DRAFT hidden) |
| Backend | GET | `/api/v1/problem-statements/{id}` | bearer (DRAFT hidden) |
| Backend | PUT | `/api/v1/problem-statements/{id}` | owner / ADMIN |
| Backend | DELETE | `/api/v1/problem-statements/{id}` | owner / ADMIN |
| Backend | POST | `/api/v1/hackathons/{id}/registrations` | bearer (registration open) |
| Backend | POST | `/api/v1/hackathons/{id}/registrations/cancel` | bearer |
| Backend | POST | `/api/v1/hackathons/{id}/registrations/{userId}/cancel` | ORGANIZER / ADMIN |
| Backend | GET | `/api/v1/hackathons/{id}/registrations/me` | bearer |
| Backend | GET | `/api/v1/hackathons/{id}/registrations` | bearer (cancelled: organizer only) |
| Backend | GET | `/api/v1/registrations/me` | bearer |
| Backend | POST | `/api/v1/hackathons/{id}/teams` | registered participant |
| Backend | GET | `/api/v1/hackathons/{id}/teams` | bearer |
| Backend | GET | `/api/v1/teams/{id}` | bearer (DRAFT hidden) |
| Backend | GET | `/api/v1/teams/code/{teamCode}` | bearer |
| Backend | PUT | `/api/v1/teams/{id}` | team leader / ADMIN |
| Backend | DELETE | `/api/v1/teams/{id}` | leader, organizer / ADMIN |
| Backend | POST | `/api/v1/teams/join` | registered participant + team code |
| Backend | GET | `/api/v1/teams/{id}/members` | bearer |
| Backend | POST | `/api/v1/teams/{id}/members/invite` | team leader / ADMIN |
| Backend | GET | `/api/v1/teams/invitations/me` | bearer |
| Backend | POST | `/api/v1/teams/{id}/invitations/accept` | invited user |
| Backend | POST | `/api/v1/teams/{id}/invitations/reject` | invited user |
| Backend | POST | `/api/v1/teams/{id}/members/me/leave` | active member |
| Backend | DELETE | `/api/v1/teams/{id}/members/{userId}` | team leader / ADMIN |
| Backend | PUT | `/api/v1/teams/{id}/leader` | team leader / ADMIN |
| Backend | POST | `/api/v1/teams/{id}/projects` | active team member |
| Backend | GET | `/api/v1/teams/{id}/project` | bearer |
| Backend | GET | `/api/v1/hackathons/{id}/projects` | bearer |
| Backend | GET | `/api/v1/projects/{id}` | bearer |
| Backend | PUT | `/api/v1/projects/{id}` | active team member |
| Backend | DELETE | `/api/v1/projects/{id}` | leader / organizer / ADMIN |
| Backend | POST | `/api/v1/projects/{id}/submissions` | active team member |
| Backend | POST | `/api/v1/projects/{id}/submissions/upload` | active team member (multipart) |
| Backend | GET | `/api/v1/projects/{id}/submissions` | bearer |
| Backend | GET | `/api/v1/projects/{id}/submissions/latest` | bearer |
| Backend | GET | `/api/v1/submissions/{id}` | bearer |
| Backend | POST | `/api/v1/hackathons/{id}/evaluation-criteria` | ORGANIZER / ADMIN |
| Backend | GET | `/api/v1/hackathons/{id}/evaluation-criteria` | bearer |
| Backend | GET | `/api/v1/evaluation-criteria/{id}` | bearer |
| Backend | PUT | `/api/v1/evaluation-criteria/{id}` | ORGANIZER / ADMIN |
| Backend | DELETE | `/api/v1/evaluation-criteria/{id}` | ORGANIZER / ADMIN |
| Backend | POST | `/api/v1/hackathons/{id}/judge-assignments` | ORGANIZER / ADMIN |
| Backend | GET | `/api/v1/hackathons/{id}/judge-assignments` | ORGANIZER / ADMIN |
| Backend | GET | `/api/v1/judge-assignments/me` | bearer (own) |
| Backend | GET | `/api/v1/judge-assignments/{id}` | judge / organizer / ADMIN |
| Backend | GET | `/api/v1/projects/{id}/judge-assignments` | organizer / ADMIN, or own |
| Backend | DELETE | `/api/v1/judge-assignments/{id}` | ORGANIZER / ADMIN |
| Backend | POST | `/api/v1/judge-assignments/{id}/scores` | assigned judge |
| Backend | PUT | `/api/v1/judge-assignments/{id}/scores/{criterionId}` | assigned judge |
| Backend | DELETE | `/api/v1/judge-assignments/{id}/scores/{criterionId}` | assigned judge / ADMIN |
| Backend | GET | `/api/v1/judge-assignments/{id}/scores` | judge / organizer / ADMIN |
| Backend | GET | `/api/v1/projects/{id}/scores` | organizer / ADMIN, assigned judge |
| Backend | GET | `/api/v1/scores/{id}` | judge / organizer / ADMIN |
| Backend | GET | `/api/v1/hackathons/{id}/leaderboard` | published, or organizer preview |
| Backend | GET | `/api/v1/projects/{id}/score-summary` | published, or organizer/judge preview |
| Backend | POST | `/api/v1/hackathons/{id}/results/publish` | ORGANIZER / ADMIN |
| Backend | POST | `/api/v1/hackathons/{id}/results/unpublish` | ORGANIZER / ADMIN |
| Backend | POST | `/api/v1/hackathons/{id}/announcements` | ORGANIZER / ADMIN |
| Backend | GET | `/api/v1/hackathons/{id}/announcements` | bearer |
| Backend | GET | `/api/v1/announcements/{id}` | bearer |
| Backend | PUT | `/api/v1/announcements/{id}` | ORGANIZER / ADMIN |
| Backend | DELETE | `/api/v1/announcements/{id}` | ORGANIZER / ADMIN |

Detailed contracts: [docs/api-documentation.md](docs/api-documentation.md).

## Documentation

- [Architecture](docs/architecture.md)
- [Database schema](docs/database-schema.md)
- [API documentation](docs/api-documentation.md)
- [Authentication flow](docs/authentication-flow.md)
- [Auth service README](auth-service/README.md)
- [Main backend README](main-backend/README.md)

## Security highlights

- bcrypt password hashing (cost 12 by default), passwords never returned.
- RS256 JWTs with issuer, audience, `jti`, `sub` and short lifetimes.
- Refresh tokens are opaque, hashed at rest, single-use and rotated; reuse
  revokes the whole token family.
- Access-token revocation is stored in PostgreSQL and checked by **both**
  services, so logout is immediate.
- Spring Security stateless resource server with role authorities and
  ownership-ready DTO/service design.
- Zod validation on Express, Bean Validation on Spring Boot.
- Helmet, strict CORS allow-list, rate limiting, JSON body size limits,
  centralised error handling, generic auth errors and no stack traces in
  responses.
- No secrets committed: `.env`, `*.pem` and `keys/` are git-ignored.

## Known limitations (Phase 1–6)

- Result publication is a visibility gate, not a snapshot: editing scores
  after publishing changes the leaderboard immediately. Freeze results with
  a snapshot table if that ever needs to be immutable.
- Email verification and password reset are not implemented yet.
- Organizer/Judge/Admin creation is an administrative task; there is no public
  API to promote roles (by design). It must be done by an admin flow added in a
  later phase (or directly in the database during bootstrapping).
- Logout revokes one session plus the current access token. A "logout all
  devices" endpoint can be added later using the existing session table.
- The revocation check adds one indexed query per authenticated request. This
  is an intentional trade-off for immediate logout; caching can be added if
  needed.
- Rate limiting is per-process in memory. For multiple replicas, move limits
  to a shared store (e.g. Redis).
- Spring Boot exposes the complete planned API surface: profile, hackathons,
  problem statements, registrations, teams, projects, submissions, judging,
  leaderboard/results and announcements.
- File uploads need `SUPABASE_URL` + `SUPABASE_SERVICE_ROLE_KEY` in
  `main-backend/.env` (see `.env.example`). Without them uploads return 503
  and URL submissions are used instead. The storage bucket is public;
  object paths contain a random UUID so URLs are unguessable. Deleting a
  project deletes its database rows but not the storage objects (orphan
  cleanup is a later ops task).
- Registrations are immediate (REGISTERED/CANCELLED only — the schema has no
  approval state). If organizer approval is ever required, add a PENDING
  status with a new migration.
- The one-team-per-hackathon rule is enforced in the service layer; concurrent
  requests could still race because `team_members` has no hackathon column for
  a database constraint. Team-name uniqueness per hackathon is enforced by
  the V3 unique index.
- No automated integration tests with a database yet (manual end-to-end and
  unit tests were used). Testcontainers coverage is planned for Phase 7.

## Next phase

**Phase 7 — Hardening & deployment:** Testcontainers integration tests for
both services, a full cross-service regression run, production deployment
docs (containers, secrets, least-privilege DB roles), and cleanup of the
known limitations above. Not started yet — say the word when you want it.
