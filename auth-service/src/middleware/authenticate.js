import { AppError } from '../utils/AppError.js';
import { asyncHandler } from '../utils/asyncHandler.js';
import { verifyAccessToken } from '../utils/jwt.js';
import { isAccessTokenRevoked } from '../repositories/tokenRepository.js';

const VALID_ROLES = new Set(['PARTICIPANT', 'ORGANIZER', 'JUDGE', 'ADMIN']);
const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Verifies the bearer access token, then checks the jti blacklist so that
 * logout takes effect immediately even though the JWT itself is stateless.
 */
export const authenticate = asyncHandler(async (req, _res, next) => {
  const header = req.get('authorization') ?? '';
  const [scheme, token] = header.split(' ');

  if (!token || scheme?.toLowerCase() !== 'bearer') {
    throw AppError.unauthorized(
      'Missing bearer token. Send "Authorization: Bearer <accessToken>".',
      'MISSING_TOKEN',
    );
  }

  let payload;
  try {
    payload = verifyAccessToken(token);
  } catch (error) {
    if (error.name === 'TokenExpiredError') {
      throw new AppError('Access token has expired', {
        statusCode: 401,
        code: 'TOKEN_EXPIRED',
      });
    }
    throw AppError.unauthorized('Invalid access token', 'INVALID_TOKEN');
  }

  if (!payload.jti || !payload.userId || !payload.email || !payload.role) {
    throw AppError.unauthorized('Access token is missing required claims', 'INVALID_TOKEN');
  }

  if (!Number.isInteger(payload.iat) || !Number.isInteger(payload.exp)) {
    throw AppError.unauthorized('Access token is missing timing claims', 'INVALID_TOKEN');
  }

  if (!UUID_PATTERN.test(payload.userId) || !UUID_PATTERN.test(payload.jti)) {
    throw AppError.unauthorized('Access token contains an invalid identifier', 'INVALID_TOKEN');
  }

  if (!VALID_ROLES.has(payload.role)) {
    throw AppError.unauthorized('Access token contains an unknown role', 'INVALID_TOKEN');
  }

  if (!payload.sub || payload.sub !== payload.userId) {
    throw AppError.unauthorized('Access token identity mismatch', 'INVALID_TOKEN');
  }

  if (await isAccessTokenRevoked(payload.jti)) {
    throw new AppError('Access token has been revoked', {
      statusCode: 401,
      code: 'TOKEN_REVOKED',
    });
  }

  req.auth = {
    userId: payload.userId,
    email: payload.email,
    role: payload.role,
    jti: payload.jti,
    expiresAt: new Date(payload.exp * 1000),
  };
  req.accessToken = token;

  return next();
});

/**
 * Role guard for future phases. Kept here now so all role checks use one
 * implementation instead of ad-hoc string comparisons in controllers.
 */
export function requireRole(...roles) {
  return (req, _res, next) => {
    if (!req.auth) {
      return next(AppError.unauthorized());
    }
    if (!roles.includes(req.auth.role)) {
      return next(
        AppError.forbidden(
          `This action requires one of the following roles: ${roles.join(', ')}`,
          'INSUFFICIENT_ROLE',
        ),
      );
    }
    return next();
  };
}
