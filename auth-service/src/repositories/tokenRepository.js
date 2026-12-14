import { pool } from '../config/database.js';

/**
 * Data access for refresh sessions and access-token revocation.
 *
 * Some helpers accept an optional `client` so the service can run several
 * statements atomically inside a transaction.
 */

export async function createSession(client, { id, userId, refreshTokenHash, userAgent, ipAddress, expiresAt }) {
  await client.query(
    `INSERT INTO auth_sessions
       (id, user_id, refresh_token_hash, user_agent, ip_address, expires_at)
     VALUES ($1, $2, $3, $4, $5, $6)`,
    [id, userId, refreshTokenHash, userAgent, ipAddress, expiresAt],
  );
}

export async function findSessionByHash(refreshTokenHash) {
  const result = await pool.query(
    `SELECT id, user_id, refresh_token_hash, created_at, expires_at, revoked_at
     FROM auth_sessions
     WHERE refresh_token_hash = $1`,
    [refreshTokenHash],
  );
  return result.rows[0] ?? null;
}

/** Locks the session row until the surrounding transaction ends. */
export async function findSessionByHashForUpdate(client, refreshTokenHash) {
  const result = await client.query(
    `SELECT id, user_id, refresh_token_hash, created_at, expires_at, revoked_at
     FROM auth_sessions
     WHERE refresh_token_hash = $1
     FOR UPDATE`,
    [refreshTokenHash],
  );
  return result.rows[0] ?? null;
}

export async function revokeSession(client, sessionId, userId) {
  const result = await client.query(
    `UPDATE auth_sessions
     SET revoked_at = now()
     WHERE id = $1 AND user_id = $2 AND revoked_at IS NULL`,
    [sessionId, userId],
  );
  return result.rowCount > 0;
}

/** Used both on logout-all and when refresh-token reuse is detected. */
export async function revokeAllSessionsForUser(userId) {
  const result = await pool.query(
    `UPDATE auth_sessions
     SET revoked_at = now()
     WHERE user_id = $1 AND revoked_at IS NULL`,
    [userId],
  );
  return result.rowCount;
}

export async function registerAccessTokenRevocation({ jti, userId, expiresAt }) {
  await pool.query(
    `INSERT INTO revoked_access_tokens (jti, user_id, expires_at)
     VALUES ($1, $2, $3)
     ON CONFLICT (jti) DO NOTHING`,
    [jti, userId, expiresAt],
  );
}

export async function isAccessTokenRevoked(jti) {
  const result = await pool.query(
    `SELECT 1 FROM revoked_access_tokens
     WHERE jti = $1 AND expires_at > now()`,
    [jti],
  );
  return result.rowCount > 0;
}

/**
 * Housekeeping: expired access-token revocation rows are useless, and expired
 * refresh sessions are kept for a grace period only (so that reuse detection
 * still works shortly after expiry).
 */
export async function deleteExpiredArtifacts() {
  const revoked = await pool.query(
    `DELETE FROM revoked_access_tokens WHERE expires_at < now() - interval '1 day'`,
  );
  const sessions = await pool.query(
    `DELETE FROM auth_sessions WHERE expires_at < now() - interval '7 days'`,
  );
  return { revokedAccessTokens: revoked.rowCount, sessions: sessions.rowCount };
}
