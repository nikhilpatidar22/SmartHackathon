# auth-service (Express.js)

Custom authentication service for the Smart Hackathon Management System.

**Responsibilities:** signup, login, refresh, logout, current user, request
validation, bcrypt password hashing, RS256 JWT issuance, refresh-token rotation
and access-token revocation. It is **not** a proxy for Spring Boot.

## Endpoints

| Method | Path | Auth | Description |
| ------ | ---- | ---- | ----------- |
| POST | `/api/auth/signup` | public | Create a PARTICIPANT account |
| POST | `/api/auth/login` | public | Authenticate and receive tokens |
| POST | `/api/auth/refresh` | refresh token | Rotate refresh token / get a new access token |
| POST | `/api/auth/logout` | bearer | Revoke access token and refresh session |
| GET | `/api/auth/me` | bearer | Current user + profile |
| GET | `/health` | public | Liveness/readiness (checks PostgreSQL) |

Full request/response examples are in `../docs/api-documentation.md`.

## Setup

```bash
cd auth-service
npm install
copy .env.example .env        # Windows
# cp .env.example .env        # macOS/Linux
npm run keys:generate
```

Edit `.env`:

1. Set `DATABASE_URL` to your Supabase PostgreSQL connection string.
2. Keep `DB_SSL=true` for Supabase.
3. Leave `JWT_*` values as they are unless you know both services need updating.

The schema must exist before signup works. Start Spring Boot once (it runs
Flyway), or apply `../supabase/migrations/*.sql` in order.

## Run

```bash
npm run dev     # watch mode
npm start       # normal
```

Health check: <http://localhost:4000/health>

## Tests

```bash
npm test
```

These are fast unit tests (Zod schemas, token hashing, bcrypt). Full HTTP/database
flows are covered by the Postman collection in `../postman/`.

## Files

```
src/
  config/        environment validation + PostgreSQL pool
  controllers/   HTTP request/response handling
  services/      business logic (signup, login, logout, refresh)
  repositories/  parameterised SQL
  middleware/    JWT auth, Zod validation, rate limiting, error handling
  validators/    Zod schemas
  routes/        route definitions
  utils/         JWT, bcrypt, refresh tokens, response envelope, logger
scripts/         RS256 key generation
test/            node:test unit tests
```

## Security notes

- Passwords: bcrypt, cost factor from `BCRYPT_ROUNDS` (default 12).
- Access token: RS256, 15 minutes, claims `userId`, `email`, `role`, `iss`,
  `aud`, `iat`, `exp`, `jti`, `sub`.
- Refresh token: 48 random bytes, only its SHA-256 hash is stored, single-use
  with rotation and reuse detection.
- Logout records the access token's `jti` in `revoked_access_tokens`, so the
  token stops working immediately in both Express and Spring Boot.
- Rate limiting: 300 requests/15 min per IP globally, 20 failed attempts/15 min
  on credential endpoints.
- Helmet security headers, strict CORS allow-list, 100 kB JSON body limit.
