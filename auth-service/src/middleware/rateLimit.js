import rateLimit from 'express-rate-limit';
import { env } from '../config/env.js';
import { sendError } from '../utils/response.js';

const rateLimitHandler = (req, res) =>
  sendError(res, {
    statusCode: 429,
    message: 'Too many requests. Please try again later.',
    errors: [
      {
        code: 'RATE_LIMITED',
        message: 'Request limit exceeded for this IP address',
      },
    ],
  });

/** Broad protection for every endpoint. */
export const globalLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 300,
  standardHeaders: 'draft-7',
  legacyHeaders: false,
  skip: () => env.isTest,
  handler: rateLimitHandler,
});

/**
 * Stricter limit for credential endpoints to slow down brute force attempts.
 * Successful logins are not counted, so a legitimate user is never locked out
 * by normal usage.
 */
export const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  limit: 20,
  standardHeaders: 'draft-7',
  legacyHeaders: false,
  skipSuccessfulRequests: true,
  skip: () => env.isTest,
  handler: rateLimitHandler,
});
