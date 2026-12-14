import fs from 'node:fs';
import path from 'node:path';
import { randomUUID } from 'node:crypto';
import jwt from 'jsonwebtoken';
import { env } from '../config/env.js';

/**
 * RS256 access tokens.
 *
 * The auth service signs with the private key. Spring Boot only ever needs the
 * public key, so the signing key is not copied into the main backend. Keys are
 * read from disk once at boot and never hardcoded or committed.
 */
function readKey(filePath, variableName, kind) {
  const resolved = path.resolve(process.cwd(), filePath);
  try {
    const key = fs.readFileSync(resolved, 'utf8');
    if (!key.includes('BEGIN')) {
      throw new Error('file does not look like a PEM key');
    }
    return key;
  } catch (error) {
    throw new Error(
      `Unable to load the ${kind} JWT key from ${resolved} (${variableName}): ${error.message}. ` +
        'Run "npm run keys:generate" in auth-service/, or set the path to an existing PEM file.',
    );
  }
}

export const privateKey = readKey(env.JWT_PRIVATE_KEY_PATH, 'JWT_PRIVATE_KEY_PATH', 'private');
export const publicKey = readKey(env.JWT_PUBLIC_KEY_PATH, 'JWT_PUBLIC_KEY_PATH', 'public');

/**
 * Build a signed access token.
 * Claims required by the project: userId, email, role, issuer, issuedAt, expiry.
 * `sub` mirrors userId and `jti` is used for revocation.
 */
export function signAccessToken(user) {
  const jti = randomUUID();
  const expiresIn = env.JWT_ACCESS_TTL_SECONDS;

  const token = jwt.sign(
    {
      userId: user.id,
      email: user.email,
      role: user.role,
    },
    privateKey,
    {
      algorithm: 'RS256',
      issuer: env.JWT_ISSUER,
      audience: env.JWT_AUDIENCE,
      subject: user.id,
      jwtid: jti,
      expiresIn,
      keyid: env.JWT_KEY_ID,
    },
  );

  return {
    token,
    jti,
    expiresIn,
    expiresAt: new Date(Date.now() + expiresIn * 1000),
  };
}

/**
 * Verify signature, algorithm, issuer and audience. Throws jsonwebtoken
 * errors (TokenExpiredError, JsonWebTokenError, NotBeforeError) which the
 * authentication middleware translates into 401 responses.
 */
export function verifyAccessToken(token) {
  return jwt.verify(token, publicKey, {
    algorithms: ['RS256'],
    issuer: env.JWT_ISSUER,
    audience: env.JWT_AUDIENCE,
  });
}
