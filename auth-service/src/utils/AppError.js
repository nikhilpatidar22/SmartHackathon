/**
 * Application error with an HTTP status, a stable machine-readable code and
 * optional field-level details. The global error handler serialises it into
 * the shared API error format.
 */
export class AppError extends Error {
  constructor(
    message,
    {
      statusCode = 500,
      code = 'INTERNAL_ERROR',
      details = null,
      meta = null,
      expose = statusCode < 500,
    } = {},
  ) {
    super(message);
    this.name = 'AppError';
    this.statusCode = statusCode;
    this.code = code;
    this.details = details;
    this.meta = meta;
    this.expose = expose;
  }

  static badRequest(message, code = 'BAD_REQUEST', details = null) {
    return new AppError(message, { statusCode: 400, code, details });
  }

  static unauthorized(message = 'Authentication required', code = 'UNAUTHORIZED') {
    return new AppError(message, { statusCode: 401, code });
  }

  static forbidden(message = 'You do not have permission to perform this action', code = 'FORBIDDEN') {
    return new AppError(message, { statusCode: 403, code });
  }

  static notFound(message = 'Resource not found', code = 'NOT_FOUND') {
    return new AppError(message, { statusCode: 404, code });
  }

  static conflict(message, code = 'CONFLICT') {
    return new AppError(message, { statusCode: 409, code });
  }
}
