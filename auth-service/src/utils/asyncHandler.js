/**
 * Wraps an async Express handler so rejected promises reach the global error
 * handler. Without this, Express 4 would leave the request hanging.
 */
export const asyncHandler = (handler) => (req, res, next) => {
  Promise.resolve(handler(req, res, next)).catch(next);
};
