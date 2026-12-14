import { AppError } from '../utils/AppError.js';

/**
 * Validates an Express request part against a Zod schema.
 * The parsed value replaces req.body so controllers only see normalised data
 * (for example a lower-cased email).
 */
export function validate(schema, source = 'body') {
  return (req, _res, next) => {
    const result = schema.safeParse(req[source] ?? {});

    if (!result.success) {
      const details = result.error.issues.map((issue) => ({
        code: 'VALIDATION_ERROR',
        field: issue.path.join('.') || null,
        message: issue.message,
      }));
      return next(
        new AppError('Request validation failed', {
          statusCode: 400,
          code: 'VALIDATION_ERROR',
          details,
        }),
      );
    }

    if (source === 'body') {
      req.body = result.data;
    } else {
      req.validated = { ...(req.validated ?? {}), [source]: result.data };
    }

    return next();
  };
}
