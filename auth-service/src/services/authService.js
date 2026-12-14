import { randomUUID } from 'node:crypto';
import { env } from '../config/env.js';
import { withTransaction } from '../config/database.js';
import * as userRepository from '../repositories/userRepository.js';
import * as tokenRepository from '../repositories/tokenRepository.js';
import { DUMMY_PASSWORD_HASH, hashPassword, verifyPassword } from '../utils/password.js';
import { signAccessToken } from '../utils/jwt.js';
import { generateRefreshToken, hashRefreshToken } from '../utils/tokens.js';
import { AppError } from '../utils/AppError.js';

const REFRESH_TTL_MS = env.REFRESH_TTL_DAYS * 24 * 60 * 60 * 1000;
const DEFAULT_ROLE = 'PARTICIPANT';

/**
 * Authentication business logic.
 *
 * Token model:
 *  - short-lived RS256 access JWT (15 min by default) used by both services
 *  - long-lived opaque refresh token stored hashed in auth_sessions
 *  - logout revokes the refresh session and blacklists the access token jti
 */
export async function signup({ name, email, password, userAgent, ipAddress }) {
  const passwordHash = await hashPassword(password);

  let user;
  try {
    user = await withTransaction((client) =>
      userRepository.createUserWithProfile(client, {
        name,
        email,
        passwordHash,
        // Hardcoded on purpose: public signup must never be able to choose a
        // privileged role. Organizer/Judge/Admin accounts are promoted by an
        // administrator through a protected flow.
        role: DEFAULT_ROLE,
      }),
    );
  } catch (error) {
    if (userRepository.isUniqueViolation(error)) {
      throw AppError.conflict(
        'An account with this email already exists',
        'EMAIL_ALREADY_REGISTERED',
      );
    }
    throw error;
  }

  const tokens = await createSessionTokens(user, { userAgent, ipAddress });

  return {
    user: toPublicUser(user),
    tokens: toPublicTokens(tokens),
  };
}

export async function login({ email, password, userAgent, ipAddress }) {
  const userRow = await userRepository.findUserByEmail(email);

  // Always run a bcrypt comparison, even for unknown emails, so response
  // time does not reveal whether the account exists.
  const passwordMatches = await verifyPassword(
    password,
    userRow?.password_hash ?? DUMMY_PASSWORD_HASH,
  );

  if (!userRow || !passwordMatches) {
    throw AppError.unauthorized('Invalid email or password', 'INVALID_CREDENTIALS');
  }

  const user = await userRepository.findUserWithProfileById(userRow.id);
  if (!user) {
    throw AppError.unauthorized('Invalid email or password', 'INVALID_CREDENTIALS');
  }

  const tokens = await createSessionTokens(user, { userAgent, ipAddress });

  return {
    user: toPublicUser(user),
    tokens: toPublicTokens(tokens),
  };
}

/**
 * Rotates a refresh token. Refresh tokens are single-use: the old session is
 * revoked in the same transaction that stores the new one. Reusing an already
 * revoked token is treated as theft, so every session for that user is
 * revoked and the caller must sign in again.
 */
export async function refresh({ refreshToken, userAgent, ipAddress }) {
  const refreshTokenHash = hashRefreshToken(refreshToken);

  try {
    return await withTransaction(async (client) => {
      const session = await tokenRepository.findSessionByHashForUpdate(client, refreshTokenHash);

      if (!session) {
        throw AppError.unauthorized('Invalid refresh token', 'INVALID_REFRESH_TOKEN');
      }

      if (session.revoked_at) {
        throw new AppError('This refresh token has already been used. Please sign in again.', {
          statusCode: 401,
          code: 'REFRESH_TOKEN_REUSED',
          meta: { userId: session.user_id },
        });
      }

      if (new Date(session.expires_at).getTime() <= Date.now()) {
        throw AppError.unauthorized(
          'Refresh token has expired. Please sign in again.',
          'REFRESH_TOKEN_EXPIRED',
        );
      }

      const user = await userRepository.findUserWithProfileById(session.user_id);
      if (!user) {
        throw AppError.unauthorized('Account no longer exists', 'INVALID_REFRESH_TOKEN');
      }

      await tokenRepository.revokeSession(client, session.id, user.id);
      const tokens = buildTokenSet(user);
      await persistSession(client, user.id, tokens, { userAgent, ipAddress });

      return {
        user: toPublicUser(user),
        tokens: toPublicTokens(tokens),
      };
    });
  } catch (error) {
    if (error instanceof AppError && error.code === 'REFRESH_TOKEN_REUSED') {
      await tokenRepository.revokeAllSessionsForUser(error.meta.userId);
    }
    throw error;
  }
}

/**
 * Revokes the presented access token (jti blacklist) and, when supplied, the
 * refresh session. Idempotent: logging out twice is not an error.
 */
export async function logout({ userId, jti, expiresAt, refreshToken }) {
  await tokenRepository.registerAccessTokenRevocation({ jti, userId, expiresAt });

  if (refreshToken) {
    const session = await tokenRepository.findSessionByHash(hashRefreshToken(refreshToken));
    // Only revoke a session that belongs to the caller. Silently ignore other
    // cases so logout cannot be used to probe token validity.
    if (session && session.user_id === userId) {
      await withTransaction((client) => tokenRepository.revokeSession(client, session.id, userId));
    }
  }

  return { message: 'Logged out successfully' };
}

export async function getCurrentUser(userId) {
  const user = await userRepository.findUserWithProfileById(userId);
  if (!user) {
    throw AppError.unauthorized('Account no longer exists', 'ACCOUNT_NOT_FOUND');
  }
  return toPublicUser(user);
}

// ---------------------------------------------------------------------------
// Internals
// ---------------------------------------------------------------------------

async function createSessionTokens(user, { userAgent, ipAddress }) {
  const tokens = buildTokenSet(user);
  await withTransaction((client) => persistSession(client, user.id, tokens, { userAgent, ipAddress }));
  return tokens;
}

function buildTokenSet(user) {
  const access = signAccessToken(user);
  const refreshToken = generateRefreshToken();

  return {
    accessToken: access.token,
    refreshToken,
    refreshTokenHash: hashRefreshToken(refreshToken),
    jti: access.jti,
    expiresIn: access.expiresIn,
    refreshExpiresIn: Math.floor(REFRESH_TTL_MS / 1000),
    refreshExpiresAt: new Date(Date.now() + REFRESH_TTL_MS),
  };
}

async function persistSession(client, userId, tokens, { userAgent, ipAddress }) {
  await tokenRepository.createSession(client, {
    id: randomUUID(),
    userId,
    refreshTokenHash: tokens.refreshTokenHash,
    userAgent: userAgent ? userAgent.slice(0, 512) : null,
    ipAddress: ipAddress ? String(ipAddress).slice(0, 64) : null,
    expiresAt: tokens.refreshExpiresAt,
  });
}

function toPublicTokens(tokens) {
  return {
    accessToken: tokens.accessToken,
    refreshToken: tokens.refreshToken,
    tokenType: 'Bearer',
    expiresIn: tokens.expiresIn,
    refreshExpiresIn: tokens.refreshExpiresIn,
  };
}

function toPublicUser(user) {
  return {
    id: user.id,
    name: user.name,
    email: user.email,
    role: user.role,
    createdAt: user.createdAt,
    updatedAt: user.updatedAt,
    profile: user.profile ?? null,
  };
}
