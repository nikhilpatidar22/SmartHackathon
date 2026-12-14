# Authentication flow

## 1. Overview

Authentication is implemented manually in `auth-service` (Express.js) with
PostgreSQL, bcrypt and RS256 JWTs. Supabase Auth is **not** used.

- The auth service owns credentials, sessions and token issuance.
- The main backend never sees passwords and never issues tokens.
- Both services share the same PostgreSQL database.
- Logout is implemented with server-side revocation, not just client-side token
  deletion.

## 2. Token model

| Token | Format | Lifetime | Storage | Revocable |
| ----- | ------ | -------- | ------- | --------- |
| Access token | RS256 JWT | 15 min (`JWT_ACCESS_TTL_SECONDS`) | Client only | Yes: `jti` blacklist |
| Refresh token | 48 random bytes, base64url | 30 days (`REFRESH_TTL_DAYS`) | Client + SHA-256 hash in `auth_sessions` | Yes: session revoked |

### Access token claims

```json
{
  "userId": "2fb0a224-d99f-41f8-9618-f96a06908bac",
  "email": "ada@example.com",
  "role": "PARTICIPANT",
  "iss": "smart-hackathon-auth",
  "aud": "smart-hackathon-api",
  "sub": "2fb0a224-d99f-41f8-9618-f96a06908bac",
  "iat": 1780000000,
  "exp": 1780000900,
  "jti": "6039f2fd-dce0-4278-8d6d-c79ae3192db5"
}
```

Header: `alg = RS256`, `kid = smart-hackathon-auth-key-1`.

## 3. Key management

```
auth-service/keys/jwt-private.pem   (signing key, NEVER committed)
auth-service/keys/jwt-public.pem    (verification key, shared with Spring Boot)
```

Generate with:

```bash
cd auth-service
npm run keys:generate
```

- Paths are configurable via `JWT_PRIVATE_KEY_PATH` and
  `JWT_PUBLIC_KEY_PATH`.
- `keys/` and `*.pem` are in `.gitignore`.
- Rotating the key pair invalidates all access tokens; refresh tokens remain in
  the database but new access tokens will be signed with the new key. Plan key
  rotation outside an event.
- Spring Boot loads only the public key. If the private key leaks, an attacker
  can mint tokens for any user, so treat it as a top-level secret.

## 4. Signup

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Express
    participant D as PostgreSQL

    C->>A: POST /api/auth/signup {name,email,password}
    A->>A: Zod validation; email = trim + lowercase
    A->>D: SELECT user by email
    alt email exists
        A-->>C: 409 EMAIL_ALREADY_REGISTERED
    else new email
        A->>A: bcrypt.hash(password, 12)
        A->>D: BEGIN
        A->>D: INSERT users (role = PARTICIPANT)
        A->>D: INSERT profiles (empty)
        A->>D: INSERT auth_sessions (refresh hash)
        A->>D: COMMIT
        A->>A: sign RS256 access token
        A-->>C: 201 {user, tokens}
    end
```

Notes:

- Role is hardcoded to `PARTICIPANT`; request schema is `.strict()` so a
  `role` field is rejected outright.
- The unique index on `users.email` plus a 409 mapping closes the race between
  the existence check and the insert.
- The response never contains `password_hash`.

## 5. Login

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Express
    participant D as PostgreSQL

    C->>A: POST /api/auth/login {email,password}
    A->>D: SELECT * FROM users WHERE email = $1
    A->>A: bcrypt.compare(password, hash or DUMMY_HASH)
    alt invalid
        A-->>C: 401 Invalid email or password
    else valid
        A->>A: sign access JWT (jti)
        A->>A: generate refresh token + SHA-256 hash
        A->>D: INSERT auth_sessions
        A-->>C: 200 {user, tokens}
    end
```

- Unknown emails still run a bcrypt comparison against a precomputed dummy hash
  so response timing does not reveal account existence.
- The error message and status are identical for unknown email and wrong
  password.

## 6. Using tokens with Spring Boot

```
Authorization: Bearer <accessToken>
```

Spring Security's resource server filter runs:

1. Parse the bearer token.
2. Verify the RS256 signature with `jwt-public.pem`.
3. Validate `exp`/`nbf` (clock skew handled by Spring's default validator).
4. Validate `iss == app.jwt.issuer`.
5. Validate `aud` contains `app.jwt.audience`.
6. Validate required claims (`userId`, `email`, `role`, `jti`) and
   `sub == userId`; reject unknown roles and malformed UUIDs.
7. Check `revoked_access_tokens` for the `jti`; reject if present. Database
   errors fail **closed** (token denied).
8. Map `role` to `ROLE_<ROLE>` authority for authorization rules.

The resulting `JwtAuthenticationToken` is the only trusted identity source.
Controllers use `SecurityUtils.currentUserId()`, never a request parameter.

## 7. Refresh rotation and reuse detection

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Express
    participant D as PostgreSQL

    C->>A: POST /api/auth/refresh {refreshToken: RT1}
    A->>A: SHA-256(RT1)
    A->>D: BEGIN; SELECT session FOR UPDATE
    alt valid and active
        A->>D: UPDATE old session SET revoked_at = now()
        A->>D: INSERT new session (RT2 hash)
        A->>D: COMMIT
        A-->>C: 200 {new access token, RT2}
    else already revoked (reuse)
        Note over A: treat as token theft
        A->>D: ROLLBACK
        A->>D: UPDATE all user sessions SET revoked_at = now()
        A-->>C: 401 REFRESH_TOKEN_REUSED
    else unknown/expired
        A-->>C: 401
    end
```

Why: a stolen refresh token can only be used once. If both the attacker and the
real user try to use it, the second use triggers family revocation, forcing a
fresh login and limiting the attack window.

## 8. Logout and revocation

```
POST /api/auth/logout
Authorization: Bearer <accessToken>
Body: { "refreshToken": "<optional>" }
```

1. Insert `{jti, userId, expiresAt}` into `revoked_access_tokens`
   (`ON CONFLICT DO NOTHING`, so logout is idempotent).
2. If a refresh token is supplied and belongs to the caller, mark its
   `auth_sessions` row as revoked.
3. Return 200.

Both services query the blacklist on every authenticated request:

- Express: `authenticate` middleware checks `revoked_access_tokens`.
- Spring Boot: `RevokedTokenValidator` runs as part of JWT validation.

**Honest limitation:** this is revocation on top of JWTs, not "logout deletes
the token". The JWT remains cryptographically valid, but it is rejected by both
services while its `jti` is on the blacklist. If a deployment disables the
blacklist check, the token would work again until expiry. The blacklist row is
cleaned up after `expires_at + 1 day`, at which point the token is expired
anyway.

Single logout revokes one refresh session plus the current access token. The
`auth_sessions` table already supports a future "logout all devices" endpoint.

## 9. Password handling

- bcrypt with cost 12 (`BCRYPT_ROUNDS`), a unique per-password salt.
- Passwords max 72 characters (bcrypt truncation boundary) and require at least
  one letter and one number on signup.
- Hashing and comparison happen only in Express.
- `password_hash` never appears in any DTO or API response.
- No password reset flow yet; that is future work.

## 10. Configuration checklist

| Setting | Express | Spring Boot | Must match |
| ------- | ------- | ----------- | ---------- |
| Issuer | `JWT_ISSUER` | `JWT_ISSUER` | Yes |
| Audience | `JWT_AUDIENCE` | `JWT_AUDIENCE` | Yes |
| Public key | `JWT_PUBLIC_KEY_PATH` (also used to sign) | `JWT_PUBLIC_KEY_PATH` | Same file |
| Private key | `JWT_PRIVATE_KEY_PATH` | – | Never shared |
| Access TTL | `JWT_ACCESS_TTL_SECONDS` | – | – |
| Database | `DATABASE_URL`, `DB_SSL` | `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | Same database |

## 11. Failure behaviour

| Scenario | Express | Spring Boot |
| -------- | ------- | ----------- |
| Missing token | 401 `MISSING_TOKEN` | 401 `UNAUTHORIZED` |
| Tampered signature | 401 `INVALID_TOKEN` | 401 `INVALID_TOKEN` |
| Expired token | 401 `TOKEN_EXPIRED` | 401 `INVALID_TOKEN` (description mentions expiry) |
| Wrong issuer/audience | 401 on `/me` | 401 `INVALID_TOKEN` |
| Revoked token | 401 `TOKEN_REVOKED` | 401 `INVALID_TOKEN` (description mentions revocation) |
| Revocation DB down | 500 from the check | 401 (fail closed) |

## 12. Future hardening

- Add email verification and password reset with single-use hashed tokens.
- Track token sessions per device and expose "logout all devices".
- Add a cleanup job in both environments or a scheduled SQL job for expired
  blacklist rows (Express already does it hourly).
- Consider asymmetric key rotation with multiple `kid`s and a JWKS endpoint.
- Add MFA for organizer/admin accounts before production use.
