import { createHash, randomBytes } from 'node:crypto';

/**
 * Refresh tokens are opaque random strings. Only their SHA-256 hash is stored
 * in PostgreSQL, so a database leak cannot be replayed against the API.
 * SHA-256 is sufficient here because the token itself has 384 bits of entropy
 * (unlike user passwords, which need bcrypt).
 */
export function generateRefreshToken() {
  return randomBytes(48).toString('base64url');
}

export function hashRefreshToken(token) {
  return createHash('sha256').update(token, 'utf8').digest('hex');
}
