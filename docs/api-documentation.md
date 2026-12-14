# API documentation — Phase 1 to 6

## Base URLs

| Service | Base URL |
| ------- | -------- |
| Authentication | `http://localhost:4000` |
| Main backend | `http://localhost:8080` |

All bodies are JSON (`Content-Type: application/json`). Protected endpoints
require:

```
Authorization: Bearer <accessToken>
```

## Response envelope

Success:

```json
{
  "success": true,
  "message": "Operation successful",
  "data": {}
}
```

Error:

```json
{
  "success": false,
  "message": "Request validation failed",
  "errors": [
    {
      "code": "VALIDATION_ERROR",
      "field": "email",
      "message": "A valid email address is required"
    }
  ]
}
```

`field` is present only for validation errors. Null members are omitted by the
Spring Boot service; Express may include explicit `null` values.

## Status codes

| Code | Meaning |
| ---- | ------- |
| 200 | OK |
| 201 | Created |
| 204 | No content (CORS preflight) |
| 400 | Validation / malformed JSON |
| 401 | Missing, invalid, expired or revoked token; bad credentials |
| 403 | Authenticated but not allowed (role/ownership/CORS) |
| 404 | Resource or route not found |
| 409 | Conflict (duplicate email, data integrity) |
| 429 | Rate limit exceeded |
| 500 | Unexpected server error |
| 503 | Database unavailable (health) |

---

# Authentication service (`:4000`)

## POST `/api/auth/signup`

Creates a PARTICIPANT account, an empty profile row, and an initial session.
Public endpoint. Rate limited (20 failed attempts / 15 min per IP).

### Request

```json
{
  "name": "Ada Lovelace",
  "email": "ada@example.com",
  "password": "SecurePass123"
}
```

Rules:

- `name`: 2–120 characters, trimmed.
- `email`: valid address, trimmed and lower-cased; must be unique.
- `password`: 8–72 characters, at least one letter and one number.
- Unknown fields are rejected. Sending `"role": "ADMIN"` returns 400; role is
  never accepted from the client.

### 201 Created

```json
{
  "success": true,
  "message": "Account created successfully",
  "data": {
    "user": {
      "id": "2fb0a224-d99f-41f8-9618-f96a06908bac",
      "name": "Ada Lovelace",
      "email": "ada@example.com",
      "role": "PARTICIPANT",
      "createdAt": "2026-12-05T15:38:22.000Z",
      "updatedAt": "2026-12-05T15:38:22.000Z",
      "profile": {
        "id": "8a9f...",
        "bio": null,
        "college": null,
        "course": null,
        "skills": null,
        "githubUrl": null,
        "linkedinUrl": null,
        "profileImageUrl": null,
        "createdAt": "2026-12-05T15:38:22.000Z",
        "updatedAt": "2026-12-05T15:38:22.000Z"
      }
    },
    "tokens": {
      "accessToken": "eyJhbGciOiJSUzI1NiIsImtpZCI6...",
      "refreshToken": "Fc9...opaque...",
      "tokenType": "Bearer",
      "expiresIn": 900,
      "refreshExpiresIn": 2592000
    }
  }
}
```

`password_hash` is never serialized.

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 400 | `VALIDATION_ERROR` | Missing/invalid fields or unknown fields |
| 409 | `EMAIL_ALREADY_REGISTERED` | Email already exists |
| 429 | `RATE_LIMITED` | Too many attempts |
| 500 | `INTERNAL_ERROR` | Unexpected error |

Example 409:

```json
{
  "success": false,
  "message": "An account with this email already exists",
  "errors": [{ "code": "EMAIL_ALREADY_REGISTERED", "message": "An account with this email already exists" }]
}
```

## POST `/api/auth/login`

Public endpoint. Rate limited. Generic error for both unknown email and wrong
password.

### Request

```json
{ "email": "ada@example.com", "password": "SecurePass123" }
```

### 200 OK

Same shape as signup:

```json
{
  "success": true,
  "message": "Login successful",
  "data": { "user": { "...": "..." }, "tokens": { "...": "..." } }
}
```

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 400 | `VALIDATION_ERROR` | Missing/invalid fields |
| 401 | `INVALID_CREDENTIALS` | Wrong email or password (same message) |
| 429 | `RATE_LIMITED` | Brute-force protection |

## POST `/api/auth/refresh`

Exchanges a valid refresh token for a new access token **and a new refresh
token**. Refresh tokens are single use.

### Request

```json
{ "refreshToken": "<refreshToken>" }
```

### 200 OK

```json
{
  "success": true,
  "message": "Token refreshed successfully",
  "data": { "user": { "...": "..." }, "tokens": { "...": "..." } }
}
```

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 400 | `VALIDATION_ERROR` | Token missing/too short |
| 401 | `INVALID_REFRESH_TOKEN` | Unknown token |
| 401 | `REFRESH_TOKEN_EXPIRED` | Past `expires_at` |
| 401 | `REFRESH_TOKEN_REUSED` | Token already rotated → **all sessions revoked** |

## POST `/api/auth/logout`

Requires a bearer access token. The access token's `jti` is added to the
revocation table (immediately rejected by Express **and** Spring Boot). If the
matching refresh token is supplied, its session is revoked too. Idempotent.

### Request

```json
{ "refreshToken": "<optional refreshToken>" }
```

### 200 OK

```json
{ "success": true, "message": "Logged out successfully", "data": null }
```

The previously issued access token stops working right away (unlike a
plain stateless JWT). The refresh token cannot be used afterwards.

## GET `/api/auth/me`

Requires bearer token. Returns the current user and profile.

### 200 OK

```json
{
  "success": true,
  "message": "Current user fetched successfully",
  "data": {
    "user": {
      "id": "2fb0a224-...",
      "name": "Ada Lovelace",
      "email": "ada@example.com",
      "role": "PARTICIPANT",
      "createdAt": "2026-12-05T15:38:22.000Z",
      "updatedAt": "2026-12-05T15:38:22.000Z",
      "profile": { "...": "..." }
    }
  }
}
```

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 401 | `MISSING_TOKEN` | No/malformed Authorization header |
| 401 | `INVALID_TOKEN` | Bad signature/claims/algorithm |
| 401 | `TOKEN_EXPIRED` | JWT past `exp` |
| 401 | `TOKEN_REVOKED` | Logged out |

## GET `/health`

Public. Checks PostgreSQL connectivity.

```json
{
  "success": true,
  "message": "Auth service is healthy",
  "data": {
    "service": "auth-service",
    "status": "UP",
    "database": { "status": "UP", "name": "postgres" },
    "timestamp": "2026-12-05T15:38:21.000Z"
  }
}
```

Returns 503 with `DATABASE_UNAVAILABLE` when the database is unreachable.

---

# Main backend (`:8080`)

## GET `/api/v1/health`

Public. Returns 200/UP or 503/DOWN.

```json
{
  "success": true,
  "message": "Main backend is healthy",
  "data": {
    "service": "main-backend",
    "status": "UP",
    "database": { "status": "UP" },
    "timestamp": "2026-12-05T15:38:22.000Z"
  }
}
```

## GET `/api/v1/profile/me`

Requires bearer token. The user is taken from the validated JWT, so a caller
cannot request another user's profile.

### 200 OK

```json
{
  "success": true,
  "message": "Profile fetched successfully",
  "data": {
    "profileId": "8a9f...",
    "userId": "2fb0a224-...",
    "name": "Ada Lovelace",
    "email": "ada@example.com",
    "role": "PARTICIPANT",
    "bio": "Building a hackathon platform.",
    "college": "Example Institute of Technology",
    "course": "B.Tech Computer Science",
    "skills": "Java, Spring Boot, Node.js, PostgreSQL",
    "githubUrl": "https://github.com/example",
    "linkedinUrl": "https://linkedin.com/in/example",
    "profileImageUrl": "https://example.com/avatar.png",
    "profileCreatedAt": "2026-12-05T15:38:22.000Z",
    "profileUpdatedAt": "2026-12-05T15:39:04.000Z",
    "userCreatedAt": "2026-12-05T15:38:22.000Z"
  }
}
```

Optional fields with `null` values are omitted from the JSON response.

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 401 | `INVALID_TOKEN` / `UNAUTHORIZED` | Missing, invalid, expired or revoked token |
| 404 | `RESOURCE_NOT_FOUND` | Token valid but the user row no longer exists |

## PUT `/api/v1/profile/me`

Requires bearer token. Partial update semantics:

- Omitted (`null`) → unchanged.
- Empty string → field cleared (stored as `NULL`).
- Value → trimmed and stored.
- `role` cannot be changed; unknown fields such as `role` are ignored.

### Request

```json
{
  "bio": "Building a hackathon platform.",
  "college": "Example Institute of Technology",
  "course": "B.Tech Computer Science",
  "skills": "Java, Spring Boot, Node.js, PostgreSQL",
  "githubUrl": "https://github.com/example",
  "linkedinUrl": "https://linkedin.com/in/example",
  "profileImageUrl": "https://example.com/avatar.png"
}
```

Validation: `bio` ≤ 2000, `college`/`course` ≤ 200, `skills` ≤ 500, URLs ≤ 500
and must start with `http://` or `https://`.

### 200 OK

Returns the updated `ProfileResponse` with message `Profile updated successfully`.

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 400 | `VALIDATION_ERROR` | Field too long or invalid URL |
| 400 | `INVALID_JSON` | Malformed body |
| 401 | `UNAUTHORIZED` | Missing/invalid token |
| 404 | `RESOURCE_NOT_FOUND` | User does not exist |

Example validation error:

```json
{
  "success": false,
  "message": "Request validation failed",
  "errors": [
    {
      "code": "VALIDATION_ERROR",
      "field": "githubUrl",
      "message": "GitHub URL must be a valid http(s) URL"
    }
  ]
}
```

---

# Hackathon management (`:8080`)

Every endpoint below requires a bearer token issued by the auth service. All
write endpoints additionally require the `ORGANIZER` or `ADMIN` role.

## Authorization model

| Action | Allowed for |
| ------ | ----------- |
| List / read published hackathons | any authenticated user |
| Read a `DRAFT` hackathon | its organizer or `ADMIN`; everyone else gets **404** |
| Create a hackathon | `ORGANIZER` or `ADMIN` |
| Update / delete a hackathon | its organizer or `ADMIN` |
| Read problem statements | same visibility as their hackathon |
| Create / update / delete problem statements | the hackathon's organizer or `ADMIN` |

`DRAFT` is hidden with **404 rather than 403** so the existence of unpublished
hackathons is not leaked. Attempting to modify somebody else's hackathon returns
**403** because the resource is already public knowledge.

## Pagination, sorting and filters

`GET /api/v1/hackathons` accepts:

| Parameter | Default | Notes |
| --------- | ------- | ----- |
| `page` | `0` | zero-based |
| `size` | `20` | 1–100 |
| `sortBy` | `createdAt` | `createdAt`, `updatedAt`, `startDate`, `registrationEnd`, `title` |
| `direction` | `desc` | `asc` or `desc` |
| `q` | – | case-insensitive substring over title and description |
| `status` | – | `DRAFT`, `UPCOMING`, `REGISTRATION_OPEN`, `REGISTRATION_CLOSED`, `ONGOING`, `COMPLETED`, `CANCELLED` |
| `mode` | – | `ONLINE`, `OFFLINE`, `HYBRID` |
| `organizerId` | – | UUID |

Unsupported sort fields return **400** instead of a 500, because the field is
checked against an allow-list before reaching JPA.

```json
{
  "success": true,
  "message": "Hackathons fetched successfully",
  "data": {
    "content": [ { "id": "…", "title": "Smart Hackathon 2026", "slug": "smart-hackathon-2026" } ],
    "page": 0,
    "size": 20,
    "totalElements": 1,
    "totalPages": 1,
    "first": true,
    "last": true
  }
}
```

## `HackathonResponse`

| Field | Notes |
| ----- | ----- |
| `id`, `title`, `slug`, `description` | `slug` is unique and URL-safe |
| `organizerId`, `organizerName` | organizer email is never exposed |
| `mode` | `ONLINE` / `OFFLINE` / `HYBRID` |
| `location`, `bannerUrl` | optional |
| `registrationStart`, `registrationEnd` | ISO-8601 instants |
| `startDate`, `endDate` | ISO-8601 instants |
| `teamMinSize`, `teamMaxSize` | defaults 1 and 4 |
| `status` | defaults to `DRAFT` |
| `resultsPublishedAt` | reserved for Phase 6 |
| `createdAt`, `updatedAt` | server-managed |

## POST `/api/v1/hackathons`

`ORGANIZER` or `ADMIN`. The organizer is taken from the JWT, never from the
body. When `slug` is omitted it is generated from the title and made unique by
appending `-2`, `-3`, … on collision.

### Request

```json
{
  "title": "Smart Hackathon 2026",
  "description": "48 hours to build something useful",
  "mode": "HYBRID",
  "location": "Indore",
  "registrationStart": "2026-01-10T00:00:00Z",
  "registrationEnd": "2026-02-10T00:00:00Z",
  "startDate": "2026-02-20T00:00:00Z",
  "endDate": "2026-02-22T00:00:00Z",
  "teamMinSize": 2,
  "teamMaxSize": 4,
  "status": "DRAFT"
}
```

### 201 Created

Returns the created `HackathonResponse`.

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 400 | `VALIDATION_ERROR` | Missing title, invalid enum/date, team size or date-window violation |
| 401 | `UNAUTHORIZED` | Missing/invalid/revoked token |
| 403 | `FORBIDDEN` | Caller is not `ORGANIZER`/`ADMIN` |
| 409 | `CONFLICT` | Slug already exists |

## GET `/api/v1/hackathons/{id}`

Returns one hackathon. `GET /api/v1/hackathons/slug/{slug}` does the same by
slug. `GET /api/v1/hackathons/mine` lists only the caller's hackathons
(including drafts).

## PUT `/api/v1/hackathons/{id}`

Organizer or `ADMIN`. Partial update with the same semantics as the profile API:

- Omitted (`null`) → unchanged.
- Empty string → optional text field cleared.
- Value → trimmed and stored.

Dates cannot be cleared through this endpoint because a `null` instant is
indistinguishable from an omitted field.

### Request

```json
{
  "title": "Smart Hackathon 2026 (Live)",
  "status": "UPCOMING",
  "location": "Remote"
}
```

### Errors

| Status | Code | Cause |
| ------ | ---- | ----- |
| 400 | `VALIDATION_ERROR` | Blank title, invalid dates, team size or window |
| 403 | `FORBIDDEN` | Not the organizer and not `ADMIN` |
| 404 | `RESOURCE_NOT_FOUND` | No such hackathon |
| 409 | `CONFLICT` | New slug already taken |

## DELETE `/api/v1/hackathons/{id}`

Organizer or `ADMIN`. Returns 200. Problem statements, registrations, teams and
other children are removed by `ON DELETE CASCADE` in the schema.

## Problem statements

| Method | Endpoint | Access |
| ------ | -------- | ------ |
| POST | `/api/v1/hackathons/{hackathonId}/problem-statements` | organizer/`ADMIN` |
| GET | `/api/v1/hackathons/{hackathonId}/problem-statements` | any user who can see the hackathon |
| GET | `/api/v1/problem-statements/{id}` | same visibility as its hackathon |
| PUT | `/api/v1/problem-statements/{id}` | organizer/`ADMIN` |
| DELETE | `/api/v1/problem-statements/{id}` | organizer/`ADMIN` |

### Request

```json
{
  "title": "AI for good",
  "description": "Build something useful for your community",
  "category": "AI",
  "difficulty": "HARD"
}
```

`difficulty` is `EASY`, `MEDIUM` or `HARD` (optional). List responses use the
same pagination envelope as hackathons.

---

# Registration & teams (`:8080`)

## Registrations

Registration is immediate — the schema models only `REGISTERED` / `CANCELLED`
(no approval step). Cancelling keeps the row for audit; registering again
reactivates it.

| Method | Endpoint | Access |
| ------ | -------- | ------ |
| POST | `/api/v1/hackathons/{hackathonId}/registrations` | any user, when registration is open |
| POST | `/api/v1/hackathons/{hackathonId}/registrations/cancel` | bearer (own) |
| POST | `/api/v1/hackathons/{hackathonId}/registrations/{userId}/cancel` | hackathon organizer / ADMIN |
| GET | `/api/v1/hackathons/{hackathonId}/registrations/me` | bearer |
| GET | `/api/v1/hackathons/{hackathonId}/registrations` | bearer |
| GET | `/api/v1/registrations/me` | bearer |

Rules:

- Registration is only accepted when the hackathon status is `UPCOMING` or
  `REGISTRATION_OPEN` **and** the current time is inside
  `registration_start`/`registration_end` when those are set. Otherwise **400**.
- Registering twice returns **409**. Re-registering after cancelling returns
  **201** with status `REGISTERED` again.
- A user who is an `ACTIVE` or `INVITED` team member cannot cancel their
  registration (**400**) — they must leave/respond to invitations first; a
  team leader must transfer leadership or delete the team. This applies to
  organizer-initiated cancellations too.
- The participant list (`GET .../registrations`) defaults to `REGISTERED`
  users for non-organizers; `?status=CANCELLED` is organizer/ADMIN-only.
  Participant emails are never exposed.
- Lists are paginated (`page`, `size`), ordered by `registered_at`.

## Teams

| Method | Endpoint | Access |
| ------ | -------- | ------ |
| POST | `/api/v1/hackathons/{hackathonId}/teams` | registered participant |
| GET | `/api/v1/hackathons/{hackathonId}/teams` | bearer |
| GET | `/api/v1/teams/{id}` | bearer |
| GET | `/api/v1/teams/code/{teamCode}` | bearer |
| PUT | `/api/v1/teams/{id}` | team leader / ADMIN |
| DELETE | `/api/v1/teams/{id}` | leader, hackathon organizer / ADMIN |
| POST | `/api/v1/teams/join` | registered participant + team code |
| GET | `/api/v1/teams/{id}/members` | bearer |
| POST | `/api/v1/teams/{id}/members/invite` | team leader / ADMIN |
| GET | `/api/v1/teams/invitations/me` | bearer |
| POST | `/api/v1/teams/{id}/invitations/accept` | invited user |
| POST | `/api/v1/teams/{id}/invitations/reject` | invited user |
| POST | `/api/v1/teams/{id}/members/me/leave` | active member |
| DELETE | `/api/v1/teams/{id}/members/{userId}` | team leader / ADMIN |
| PUT | `/api/v1/teams/{id}/leader` | team leader / ADMIN |

Rules:

- Only users with an active (`REGISTERED`) registration for the hackathon can
  create a team, join one, or be invited. Teams cannot be changed while the
  hackathon is `DRAFT`, `COMPLETED` or `CANCELLED` (**400**).
- A user belongs to at most one team per hackathon while `ACTIVE` or
  `INVITED`; violations return **409**.
- Team names are unique per hackathon (case-insensitive, enforced by the V3
  index). The creator is the leader and an `ACTIVE` member.
- Join codes are 8 unambiguous characters (no `0/O/1/I/L`). Codes are
  case-insensitive on lookup and are **only returned** to the leader, team
  members, the hackathon organizer and ADMINs — never in public lists.
- Invitations reserve capacity: `ACTIVE + INVITED` may not exceed the
  hackathon's `team_max_size`. Accepting/joining checks `ACTIVE` capacity.
- Inviting accepts exactly one of `userId` or `email`. Rejecting, leaving or
  being removed sets the membership status (`REJECTED`/`REMOVED`) instead of
  deleting the row, so re-invitation and re-joining reactivate it.
- The leader cannot leave or be removed; transfer leadership first
  (`PUT /api/v1/teams/{id}/leader` with an active member's `userId`).
- Reads follow hackathon visibility: teams of a `DRAFT` hackathon return
  **404** to non-organizers.

Example — create team:

```json
{ "name": "Kernel Panic" }
```

Example — invite:

```json
{ "email": "teammate@example.com" }
```

Example — join by code:

```json
{ "teamCode": "K7PX2Q9A" }
```

---

# Projects & submissions (`:8080`)

Each team has exactly one project. Any **active team member** may create/edit
it and submit; the team leader, hackathon organizer or ADMIN may delete it.
Reads follow hackathon visibility (`DRAFT` hidden from non-organizers).

| Method | Endpoint | Access |
| ------ | -------- | ------ |
| POST | `/api/v1/teams/{teamId}/projects` | active team member |
| GET | `/api/v1/teams/{teamId}/project` | bearer |
| GET | `/api/v1/hackathons/{hackathonId}/projects` | bearer |
| GET | `/api/v1/projects/{id}` | bearer |
| PUT | `/api/v1/projects/{id}` | active team member |
| DELETE | `/api/v1/projects/{id}` | leader / organizer / ADMIN |
| POST | `/api/v1/projects/{id}/submissions` | active team member |
| POST | `/api/v1/projects/{id}/submissions/upload` | active team member |
| GET | `/api/v1/projects/{id}/submissions` | bearer |
| GET | `/api/v1/projects/{id}/submissions/latest` | bearer |
| GET | `/api/v1/submissions/{id}` | bearer |

Project rules:

- Creating a second project for the same team returns **409**.
- `problemStatementId` is optional; when given it must belong to the same
  hackathon, otherwise **400**.
- Partial updates follow profile semantics (`null` unchanged, `""` clears
  optional text). Responses include `submissionCount` and
  `latestSubmissionVersion`.

Submission rules:

- Submissions are **immutable versions**: the server assigns
  `submissionVersion` = latest + 1. There are no update/delete endpoints —
  submit a new version to fix a mistake. The highest version wins.
- Submissions are rejected (**400**) for `DRAFT`/`COMPLETED`/`CANCELLED`
  hackathons and after `end_date` when set.
- URL submissions (`POST .../submissions`) need a `documentUrl` and/or
  `additionalNotes`; empty submissions return **400**.

```json
{ "documentUrl": "https://example.com/deck.pdf", "additionalNotes": "First cut" }
```

- File uploads (`POST .../submissions/upload`, multipart `file` +
  optional `additionalNotes`) store the file in Supabase Storage and save
  the public storage URL as `documentUrl`. Allowed types: pdf, ppt, pptx,
  zip, txt, md, mp4, mov, png, jpg, jpeg, webp. Max size **20MB**
  (larger → **413 FILE_TOO_LARGE**).
- Storage is configured with `SUPABASE_URL` +
  `SUPABASE_SERVICE_ROLE_KEY` (+ optional `SUPABASE_STORAGE_BUCKET`,
  default `submissions`). The bucket is auto-created on first upload.
  Without those variables the upload endpoint returns
  **503 STORAGE_UNAVAILABLE** and URL submissions keep working. The
  bucket is public, but object paths contain a random UUID segment
  (`hackathons/{id}/projects/{id}/v{version}-{uuid}-{filename}`), so URLs
  are unguessable. **Never expose the service-role key to a frontend.**

---

# Judging (`:8080`)

Organizers define the rubric, assign `JUDGE` users to projects, and judges
record one score per criterion. Participants never see scores (only the
assigned judge, the organizer and ADMINs do) until results are published in
Phase 6.

| Method | Endpoint | Access |
| ------ | -------- | ------ |
| POST | `/api/v1/hackathons/{id}/evaluation-criteria` | organizer / ADMIN |
| GET | `/api/v1/hackathons/{id}/evaluation-criteria` | bearer |
| GET | `/api/v1/evaluation-criteria/{id}` | bearer |
| PUT | `/api/v1/evaluation-criteria/{id}` | organizer / ADMIN |
| DELETE | `/api/v1/evaluation-criteria/{id}` | organizer / ADMIN |
| POST | `/api/v1/hackathons/{id}/judge-assignments` | organizer / ADMIN |
| GET | `/api/v1/hackathons/{id}/judge-assignments` | organizer / ADMIN |
| GET | `/api/v1/judge-assignments/me` | bearer (own) |
| GET | `/api/v1/judge-assignments/{id}` | judge / organizer / ADMIN |
| GET | `/api/v1/projects/{id}/judge-assignments` | organizer / ADMIN, or own |
| DELETE | `/api/v1/judge-assignments/{id}` | organizer / ADMIN |
| POST | `/api/v1/judge-assignments/{id}/scores` | assigned judge |
| PUT | `/api/v1/judge-assignments/{id}/scores/{criterionId}` | assigned judge |
| DELETE | `/api/v1/judge-assignments/{id}/scores/{criterionId}` | assigned judge / ADMIN |
| GET | `/api/v1/judge-assignments/{id}/scores` | judge / organizer / ADMIN |
| GET | `/api/v1/projects/{id}/scores` | organizer / ADMIN, assigned judge |
| GET | `/api/v1/scores/{id}` | judge / organizer / ADMIN |

Rules:

- The assigned user must currently hold the `JUDGE` role in the database,
  the project must belong to the hackathon, and duplicates return **409**.
- Criterion names are unique per hackathon (case-insensitive).
  `maxScore`/`weight` must be > 0 with at most 2 decimal places.
- A criterion's `maxScore` cannot be lowered below any already-awarded
  score (**400**). Partial updates follow the usual semantics.
- Scores must satisfy `0 <= score <= criterion.maxScore` (**400** otherwise)
  and the criterion must belong to the assignment's hackathon.
- There is at most one score per (assignment, criterion): `POST` creates
  (**409** if present), `PUT .../scores/{criterionId}` upserts.
- Deleting an assignment or a criterion cascade-deletes its scores.

```json
{ "criterionId": "<uuid>", "score": 8.5, "feedback": "Strong idea" }
```

---

# Leaderboard, results & announcements (`:8080`)

## Weighted totals

For each project and criterion, scores are averaged across the judges who
scored that criterion, then weighted:

```
contribution   = (averageScore / maxScore) * weight
weightedTotal  = sum of contributions            (rounded to 2 decimals)
percentage     = weightedTotal / sum(weights) * 100
```

Ranks use competition ranking ("1224") on the rounded total among projects
with at least one score; unscored projects have `rank: null` and sort last.
Totals are recomputed from live scores on every request.

## Endpoints

| Method | Endpoint | Access |
| ------ | -------- | ------ |
| GET | `/api/v1/hackathons/{id}/leaderboard` | published results, or organizer/ADMIN preview |
| GET | `/api/v1/projects/{id}/score-summary` | published, or organizer/ADMIN/assigned judge |
| POST | `/api/v1/hackathons/{id}/results/publish` | organizer / ADMIN |
| POST | `/api/v1/hackathons/{id}/results/unpublish` | organizer / ADMIN |
| POST | `/api/v1/hackathons/{id}/announcements` | organizer / ADMIN |
| GET | `/api/v1/hackathons/{id}/announcements` | bearer |
| GET | `/api/v1/announcements/{id}` | bearer |
| PUT | `/api/v1/announcements/{id}` | organizer / ADMIN |
| DELETE | `/api/v1/announcements/{id}` | organizer / ADMIN |

- Before publication (`results_published_at` is null) everyone except the
  organizer/ADMIN gets **403** from the leaderboard; assigned judges may
  preview their own project's summary.
- `publish` sets `results_published_at = now()` and `unpublish` clears it.
  Both are idempotent (repeating them changes nothing). Publish/unpublish
  responses return the updated hackathon.
- The leaderboard is paginated (`page`, `size`) **after** ranking.
- Each entry includes a per-criterion `breakdown` (`judgeCount`,
  `averageScore`, `contribution`), `scoredCriterionCount`,
  `judgeAssignmentCount` and `lastEvaluatedAt`.
- Editing scores after publication changes the leaderboard immediately —
  publication is a visibility gate, not a snapshot/freeze.

Example entry (Innovation 8/10 weight 2 + Presentation 4/5 weight 1):

```json
{
  "rank": 1,
  "projectId": "…",
  "projectTitle": "Project A",
  "weightedTotal": 2.40,
  "percentage": 80.00,
  "scoredCriterionCount": 2,
  "totalCriterionCount": 2,
  "breakdown": [
    { "criterionName": "Innovation", "judgeCount": 1, "averageScore": 8.0, "contribution": 1.60 },
    { "criterionName": "Presentation", "judgeCount": 1, "averageScore": 4.0, "contribution": 0.80 }
  ]
}
```

Announcements are newest-first, paginated, and follow hackathon visibility
for reads.

---

# Cross-cutting behaviour

## CORS

Allowed origins come from `CORS_ORIGINS` (Express) and
`app.cors.allowed-origins` / `CORS_ORIGINS` (Spring). Requests from unknown
browser origins are rejected with 403. Requests without an `Origin` header
(curl, Postman, server-to-server) are allowed.

## Rate limiting

| Service | Scope | Limit |
| ------- | ----- | ----- |
| Express | All routes | 300 requests / 15 min / IP |
| Express | Signup, login, refresh | 20 failed requests / 15 min / IP |
| Spring Boot | All routes (per instance) | 300 requests / 15 min / IP (`RATE_LIMIT_*`) |

Express responses use `RateLimit-*` headers. Spring Boot returns 429 with a
`Retry-After` header and code `RATE_LIMITED`. In a multi-replica deployment,
enforce limits at the gateway or with a shared store as well.

## Security notes for clients

- Send the access token in the `Authorization` header; never in a URL.
- Persist the refresh token in secure storage on mobile; never in `localStorage`
  on the web if XSS is a concern.
- Refresh before expiry; on 401 `TOKEN_EXPIRED`, call `/api/auth/refresh` once,
  then retry the original request.
- A 401 `REFRESH_TOKEN_REUSED` means the session family was revoked; force a
  new login.
- Do not trust role values stored client-side; the server derives role from the
  JWT.

## Postman testing steps

1. Import `postman/smart-hackathon-collection.json`.
2. Keep `authUrl = http://localhost:4000` and
   `apiUrl = http://localhost:8080`.
3. Confirm both health requests return 200.
4. Run **Signup** — it generates a unique email and saves
   `accessToken`, `refreshToken`, `userId`.
5. Run **Login** — saves a fresh token pair.
6. Run **Get current user** and both **Profile** requests.
7. Run **Refresh token** — saves the rotated pair.
8. Run **Logout** — revokes the session.
9. Run **Get current user after logout** — expect 401 `TOKEN_REVOKED`.
10. Run **Profile without token** — expect 401.
11. Run **Signup with injected role** — expect 400.
12. Run **Wrong password** — expect 401 `INVALID_CREDENTIALS`.
13. Run **08 - Hackathons (participant)** — the list returns 200 and creating a
    hackathon returns 403.
14. Promote a signed-up user to organizer and log in again:

    ```sql
    UPDATE users SET role = 'ORGANIZER' WHERE email = '<email>';
    ```

    Copy the new access token into the `organizerToken` collection variable.
15. Run **09 - Hackathons (organizer)** top to bottom. It creates a hackathon,
    reads it by id and slug, updates it, adds a problem statement, then deletes
    both and confirms the 404.

    Note: folder 09 deletes its hackathon, so for Phase 3 either re-run folder
    09 up to **Create hackathon** (keep that hackathon, status must be
    `UPCOMING`/`REGISTRATION_OPEN` — folder 09 creates a `DRAFT`, so update its
    status first) or set `hackathonId` manually to an existing open hackathon.
16. Sign up a second participant, log in, and paste its token/id into
    `memberToken`/`memberUserId`. Register that member too
    (`POST /api/v1/hackathons/{{hackathonId}}/registrations` with the member
    token) — only registered users can be invited.
17. Run **10 - Registration & Teams**, then **11 - Teams: invitations &
    members**. Together they cover duplicate registration (409), team
    creation with a join code, invite → accept, leave → rejoin by code,
    leadership transfer and team deletion.
18. Run **12 - Projects & Submissions**. It creates a fresh team (folder 11
    deleted the previous one), invites/accepts the member, creates a project
    linked to a problem statement, submits v1 and v2 by URL, and attempts a
    file upload. The upload step passes with **201** when Storage is
    configured, or correctly expects **503 `STORAGE_UNAVAILABLE`** when
    `SUPABASE_SERVICE_ROLE_KEY` is blank.
19. Promote a judge account and log in again:

    ```sql
    UPDATE users SET role = 'JUDGE' WHERE email = '<email>';
    ```

    Paste its token/id into `judgeToken`/`judgeId`, then run
    **13 - Judging**. It creates two criteria, assigns the judge (folder 12
    leaves the project in place), scores via POST + PUT upsert, verifies the
    over-max 400 and max-score protection, then deletes the assignment.
20. Run **14 - Leaderboard, Results & Announcements**. It re-assigns the
    judge, re-scores the two criteria (Innovation 8/10 weight 2 +
    Presentation 4/5 weight 1 = **2.40 / 80%**), verifies the pre-publish
    403 and organizer preview, publishes results, exercises announcements,
    and finally unpublishes.

Note: the Refresh request rotates tokens. If you run it twice with the old
token, the second call returns 401 `REFRESH_TOKEN_REUSED` and revokes all
sessions — log in again.
