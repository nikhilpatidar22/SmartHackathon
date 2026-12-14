# main-backend (Spring Boot 3 / Java 21)

Business backend for the Smart Hackathon Management System.

**Phase 1 responsibilities:** validate JWTs issued by the Express auth service,
enforce role-based authorization, expose the current user's profile API, run
Flyway migrations, and serve a public health endpoint.

## Stack

- Java 21, Spring Boot 3.3.5, Maven (wrapper included)
- Spring Web, Spring Security, OAuth2 Resource Server (JWT validation)
- Spring Data JPA / Hibernate (schema validation only)
- Flyway (`flyway-core` + PostgreSQL module)
- PostgreSQL JDBC driver
- Bean Validation

## Endpoints

| Method | Path | Access | Description |
| ------ | ---- | ------ | ----------- |
| GET | `/api/v1/health` | public | Service + database health |
| GET | `/api/v1/profile/me` | bearer | Current user and profile |
| PUT | `/api/v1/profile/me` | bearer | Partial profile update |
| GET | `/api/v1/hackathons` | bearer | Paginated list with `q`, `status`, `mode`, `organizerId` filters |
| GET | `/api/v1/hackathons/mine` | bearer | Hackathons owned by the caller (includes drafts) |
| GET | `/api/v1/hackathons/{id}` | bearer | Single hackathon (drafts hidden unless owned) |
| GET | `/api/v1/hackathons/slug/{slug}` | bearer | Single hackathon by slug |
| POST | `/api/v1/hackathons` | ORGANIZER/ADMIN | Create; slug auto-generated when omitted |
| PUT | `/api/v1/hackathons/{id}` | owner/ADMIN | Partial update |
| DELETE | `/api/v1/hackathons/{id}` | owner/ADMIN | Delete (children cascade) |
| POST | `/api/v1/hackathons/{id}/problem-statements` | owner/ADMIN | Create a problem statement |
| GET | `/api/v1/hackathons/{id}/problem-statements` | bearer | Paginated problem statements |
| GET | `/api/v1/problem-statements/{id}` | bearer | Single problem statement |
| PUT | `/api/v1/problem-statements/{id}` | owner/ADMIN | Partial update |
| DELETE | `/api/v1/problem-statements/{id}` | owner/ADMIN | Delete |
| POST | `/api/v1/hackathons/{id}/registrations` | bearer | Register (only when registration is open) |
| POST | `/api/v1/hackathons/{id}/registrations/cancel` | bearer | Cancel own registration |
| POST | `/api/v1/hackathons/{id}/registrations/{userId}/cancel` | ORGANIZER/ADMIN | Cancel a participant |
| GET | `/api/v1/hackathons/{id}/registrations/me` | bearer | Own registration |
| GET | `/api/v1/hackathons/{id}/registrations` | bearer | Participant list (cancelled: organizer only) |
| GET | `/api/v1/registrations/me` | bearer | My registrations across hackathons |
| POST | `/api/v1/hackathons/{id}/teams` | registered | Create team; creator becomes leader |
| GET | `/api/v1/hackathons/{id}/teams` | bearer | Paginated team list (`q` name search) |
| GET | `/api/v1/teams/{id}` | bearer | Team detail with members |
| GET | `/api/v1/teams/code/{teamCode}` | bearer | Team detail by join code |
| PUT | `/api/v1/teams/{id}` | leader/ADMIN | Rename team |
| DELETE | `/api/v1/teams/{id}` | leader/organizer/ADMIN | Delete team (members cascade) |
| POST | `/api/v1/teams/join` | registered | Join a team with its code |
| GET | `/api/v1/teams/{id}/members` | bearer | Members (optional `status` filter) |
| POST | `/api/v1/teams/{id}/members/invite` | leader/ADMIN | Invite by `userId` or `email` |
| GET | `/api/v1/teams/invitations/me` | bearer | My pending invitations |
| POST | `/api/v1/teams/{id}/invitations/accept` | invited user | Accept invitation |
| POST | `/api/v1/teams/{id}/invitations/reject` | invited user | Reject invitation |
| POST | `/api/v1/teams/{id}/members/me/leave` | active member | Leave team (leader must transfer first) |
| DELETE | `/api/v1/teams/{id}/members/{userId}` | leader/ADMIN | Remove a member |
| PUT | `/api/v1/teams/{id}/leader` | leader/ADMIN | Transfer leadership to an active member |
| POST | `/api/v1/teams/{id}/projects` | active member | Create the team's single project |
| GET | `/api/v1/teams/{id}/project` | bearer | Project of a team |
| GET | `/api/v1/hackathons/{id}/projects` | bearer | Paginated projects (`q` title search) |
| GET | `/api/v1/projects/{id}` | bearer | Single project (incl. submission count/latest version) |
| PUT | `/api/v1/projects/{id}` | active member | Partial update |
| DELETE | `/api/v1/projects/{id}` | leader/organizer/ADMIN | Delete project (submissions cascade) |
| POST | `/api/v1/projects/{id}/submissions` | active member | URL submission (auto-versioned) |
| POST | `/api/v1/projects/{id}/submissions/upload` | active member | Multipart file upload to Supabase Storage |
| GET | `/api/v1/projects/{id}/submissions` | bearer | Submissions, newest version first |
| GET | `/api/v1/projects/{id}/submissions/latest` | bearer | Highest submission version |
| GET | `/api/v1/submissions/{id}` | bearer | Single submission |
| POST | `/api/v1/hackathons/{id}/evaluation-criteria` | ORGANIZER/ADMIN | Create rubric criterion |
| GET | `/api/v1/hackathons/{id}/evaluation-criteria` | bearer | Paginated rubric |
| GET | `/api/v1/evaluation-criteria/{id}` | bearer | Single criterion |
| PUT | `/api/v1/evaluation-criteria/{id}` | ORGANIZER/ADMIN | Partial update (maxScore protected) |
| DELETE | `/api/v1/evaluation-criteria/{id}` | ORGANIZER/ADMIN | Delete (scores cascade) |
| POST | `/api/v1/hackathons/{id}/judge-assignments` | ORGANIZER/ADMIN | Assign a JUDGE user to a project |
| GET | `/api/v1/hackathons/{id}/judge-assignments` | ORGANIZER/ADMIN | Assignments for a hackathon |
| GET | `/api/v1/judge-assignments/me` | bearer | My assignments as a judge |
| GET | `/api/v1/judge-assignments/{id}` | judge/organizer/ADMIN | Single assignment |
| GET | `/api/v1/projects/{id}/judge-assignments` | organizer/ADMIN or own | Assignments for a project |
| DELETE | `/api/v1/judge-assignments/{id}` | ORGANIZER/ADMIN | Delete (scores cascade) |
| POST | `/api/v1/judge-assignments/{id}/scores` | assigned judge | Create score |
| PUT | `/api/v1/judge-assignments/{id}/scores/{criterionId}` | assigned judge | Upsert score |
| DELETE | `/api/v1/judge-assignments/{id}/scores/{criterionId}` | judge/ADMIN | Delete a score |
| GET | `/api/v1/judge-assignments/{id}/scores` | judge/organizer/ADMIN | Scores of an assignment |
| GET | `/api/v1/projects/{id}/scores` | organizer/ADMIN, assigned judge | All scores for a project |
| GET | `/api/v1/scores/{id}` | judge/organizer/ADMIN | Single score |
| GET | `/api/v1/hackathons/{id}/leaderboard` | published or organizer preview | Weighted, ranked leaderboard (paginated after ranking) |
| GET | `/api/v1/projects/{id}/score-summary` | published, or organizer/judge preview | One project's weighted summary + breakdown |
| POST | `/api/v1/hackathons/{id}/results/publish` | ORGANIZER/ADMIN | Publish results (idempotent) |
| POST | `/api/v1/hackathons/{id}/results/unpublish` | ORGANIZER/ADMIN | Unpublish results (idempotent) |
| POST | `/api/v1/hackathons/{id}/announcements` | ORGANIZER/ADMIN | Create announcement |
| GET | `/api/v1/hackathons/{id}/announcements` | bearer | Announcements, newest first |
| GET | `/api/v1/announcements/{id}` | bearer | Single announcement |
| PUT | `/api/v1/announcements/{id}` | ORGANIZER/ADMIN | Partial update |
| DELETE | `/api/v1/announcements/{id}` | ORGANIZER/ADMIN | Delete announcement |

File uploads require `SUPABASE_URL` + `SUPABASE_SERVICE_ROLE_KEY` in
`main-backend/.env` (see `.env.example`); the `submissions` bucket is
auto-created on first upload. Without them the upload endpoint returns
**503 `STORAGE_UNAVAILABLE`** and URL submissions remain available.

Phase 3 rules: only registered participants can create/join/be invited to a
team, a user belongs to one team per hackathon, invitations reserve capacity
against `team_max_size`, and `teamCode` is only returned to the leader,
members, the hackathon organizer and ADMINs.

`DRAFT` hackathons (and their problem statements) return **404** to users who
do not own them; modifying someone else's hackathon returns **403**.

JWT validation covers signature (RS256), expiration, issuer, audience,
required claims, role value, subject/user-id consistency and the revocation
blacklist written by the auth service.

## Configuration

`application.yml` reads environment variables. Copy `.env.example` for
reference, then set the values in your shell before starting the app.

| Variable | Purpose | Default |
| -------- | ------- | ------- |
| `SERVER_PORT` | HTTP port | `8080` |
| `DATABASE_URL` | JDBC URL (Supabase: `?sslmode=require`, port 5432) | local `smart_hackathon` |
| `DATABASE_USERNAME` | DB user | `postgres` |
| `DATABASE_PASSWORD` | DB password | `postgres` (local only) |
| `DB_POOL_SIZE` | Hikari max pool size | `10` |
| `JPA_SHOW_SQL` | Log SQL | `false` |
| `JWT_PUBLIC_KEY_PATH` | RSA public key (PEM) | `../auth-service/keys/jwt-public.pem` |
| `JWT_ISSUER` | Must equal the Express issuer | `smart-hackathon-auth` |
| `JWT_AUDIENCE` | Must equal the Express audience | `smart-hackathon-api` |
| `CORS_ORIGINS` | Comma-separated browser origins | `http://localhost:3000,http://localhost:5173` |
| `RATE_LIMIT_MAX_REQUESTS` | Per-IP requests per window | `300` |
| `RATE_LIMIT_WINDOW_SECONDS` | Rate-limit window | `900` |

**Important:** `JWT_PUBLIC_KEY_PATH` is resolved relative to the working
directory. Start the app from `main-backend/`, or use an absolute path.

## Run

```powershell
cd main-backend
$env:DATABASE_URL="jdbc:postgresql://aws-0-region.pooler.supabase.com:5432/postgres?sslmode=require"
$env:DATABASE_USERNAME="postgres.your-project-ref"
$env:DATABASE_PASSWORD="your-password"
.\mvnw.cmd spring-boot:run
```

Or load `main-backend/.env` automatically:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\run-dev.ps1
```

Build a runnable jar:

```powershell
.\mvnw.cmd clean package
java -jar target\main-backend-1.0.0.jar
```

Tests:

```powershell
.\mvnw.cmd test
```

## How migrations work

`pom.xml` copies `../supabase/migrations/V*.sql` into the application classpath
as `db/migration`. Flyway applies them on startup and records them in
`flyway_schema_history`. There is exactly **one** copy of the SQL.

- `spring.jpa.hibernate.ddl-auto=validate` – Hibernate never modifies the
  schema; a mismatch stops startup.
- Add new migrations as `V3__...sql`, `V4__...sql` in `supabase/migrations/`.
  Never edit an already-applied migration.
- Use the Supabase session pooler (`5432`) or direct connection for Flyway.

## Package layout

```
com.smarthackathon
├── config/       SecurityConfig, JwtConfig, JwtProperties
├── security/     JWT validators, revocation checker, JSON 401/403 handlers
├── controller/   REST controllers (thin)
├── service/      business logic + transactions
├── repository/   Spring Data JPA repositories
├── entity/       JPA entities (never returned directly)
├── dto/          request/response records + API envelope
├── mapper/       entity -> DTO
└── exception/    GlobalExceptionHandler
```

## Troubleshooting

| Symptom | Cause / fix |
| ------- | ----------- |
| `UnsupportedClassVersionError: ... class file version 65.0 ... up to 61.0` | Maven is running on Java 17. `mvnw` uses `JAVA_HOME`, not `java` on PATH. Point `JAVA_HOME` at a JDK 21; `scripts/run-dev.ps1` now selects one automatically |
| `JWT public key not found` | Run `npm run keys:generate` in `auth-service/`, or set `JWT_PUBLIC_KEY_PATH` to the PEM file |
| `Schema-validation: missing table` | Migrations were not applied; check `DATABASE_URL` and Flyway logs |
| JWT rejected with 401 in Spring but works in Express | Issuer/audience/public-key mismatch between both `.env` files |
| `SSL connection is required` | Add `?sslmode=require` to the Supabase JDBC URL |
| Flyway hangs/locks | You are using transaction-mode pooler (6543); switch to session mode (5432) |
