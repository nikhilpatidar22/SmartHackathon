/**
 * Shared API envelope used by both services:
 *   success: { success: true, message, data }
 *   error:   { success: false, message, errors: [{ code, field?, message }] }
 */

export function sendSuccess(res, { statusCode = 200, message = 'Operation successful', data = null } = {}) {
  return res.status(statusCode).json({
    success: true,
    message,
    data,
  });
}

export function sendError(res, { statusCode = 500, message = 'Internal server error', errors = [] } = {}) {
  return res.status(statusCode).json({
    success: false,
    message,
    errors,
  });
}
