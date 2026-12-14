import { Router } from 'express';
import { verifyDatabaseConnection } from '../config/database.js';
import { sendError, sendSuccess } from '../utils/response.js';

export const healthRouter = Router();

/**
 * Liveness + readiness endpoint. Returns 503 when PostgreSQL is unreachable so
 * a platform health check can restart or stop routing traffic.
 */
healthRouter.get('/', async (_req, res) => {
  try {
    const db = await verifyDatabaseConnection();
    return sendSuccess(res, {
      statusCode: 200,
      message: 'Auth service is healthy',
      data: {
        service: 'auth-service',
        status: 'UP',
        database: { status: 'UP', name: db.database },
        timestamp: new Date().toISOString(),
      },
    });
  } catch (error) {
    return sendError(res, {
      statusCode: 503,
      message: 'Auth service is unhealthy',
      errors: [
        {
          code: 'DATABASE_UNAVAILABLE',
          message: 'PostgreSQL is not reachable',
        },
      ],
    });
  }
});
