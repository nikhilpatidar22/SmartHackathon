import { env } from '../config/env.js';
import { AppError } from '../utils/AppError.js';
import { sendError } from '../utils/response.js';
import { logger } from '../utils/logger.js';

/**
 * Centralised error handler. Every route funnels errors here so clients always
 * receive the documented error envelope.
 */
// eslint-disable-next-line no-unused-vars
export function errorHandler(error, req, res, _next) {
  if (res.headersSent) {
    return res.end();
  }

  // JSON body parse failures from express.json()
  if (error?.type === 'entity.parse.failed') {
    return sendError(res, {
      statusCode: 400,
      message: 'Malformed JSON request body',
      errors: [{ code: 'INVALID_JSON', message: 'Request body must be valid JSON' }],
    });
  }

  if (error instanceof AppError) {
    if (error.statusCode >= 500) {
      logger.error(error.message, {
        requestId: req.id,
        code: error.code,
        stack: error.stack,
      });
    }

    const errors =
      error.details ??
      [{ code: error.code, message: error.message }];

    return sendError(res, {
      statusCode: error.statusCode,
      message: error.message,
      errors,
    });
  }

  // PostgreSQL unique violation that was not handled at the service layer.
  if (error?.code === '23505') {
    return sendError(res, {
      statusCode: 409,
      message: 'The request conflicts with existing data',
      errors: [{ code: 'CONFLICT', message: 'A record with the same unique value already exists' }],
    });
  }

  if (error?.code === '23503') {
    return sendError(res, {
      statusCode: 409,
      message: 'The request references a record that does not exist',
      errors: [{ code: 'FOREIGN_KEY_VIOLATION', message: 'Related record not found' }],
    });
  }

  logger.error('Unhandled error', {
    requestId: req.id,
    error: error?.message,
    stack: error?.stack,
  });

  return sendError(res, {
    statusCode: 500,
    message: 'Internal server error',
    errors: [
      {
        code: 'INTERNAL_ERROR',
        message: env.isProduction ? 'An unexpected error occurred' : String(error?.message ?? error),
      },
    ],
  });
}

export function notFoundHandler(req, res) {
  return sendError(res, {
    statusCode: 404,
    message: `Route ${req.method} ${req.originalUrl} not found`,
    errors: [{ code: 'ROUTE_NOT_FOUND', message: 'The requested endpoint does not exist' }],
  });
}
