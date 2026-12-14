import { app } from './app.js';
import { env } from './config/env.js';
import { closePool, verifyDatabaseConnection } from './config/database.js';
import { deleteExpiredArtifacts } from './repositories/tokenRepository.js';
import { logger } from './utils/logger.js';

const CLEANUP_INTERVAL_MS = 60 * 60 * 1000; // hourly

async function start() {
  try {
    const db = await verifyDatabaseConnection();
    logger.info('database.connected', { database: db.database });
  } catch (error) {
    logger.error(
      'database.connection_failed. Check DATABASE_URL/DB_SSL and that migrations have been applied.',
      { error: error.message },
    );
    process.exitCode = 1;
    return;
  }

  const server = app.listen(env.PORT, () => {
    logger.info(`auth-service listening on http://localhost:${env.PORT}`, {
      environment: env.NODE_ENV,
      issuer: env.JWT_ISSUER,
      audience: env.JWT_AUDIENCE,
    });
  });

  const cleanupTimer = setInterval(async () => {
    try {
      const stats = await deleteExpiredArtifacts();
      logger.info('tokens.cleanup', stats);
    } catch (error) {
      logger.error('tokens.cleanup_failed', { error: error.message });
    }
  }, CLEANUP_INTERVAL_MS);
  cleanupTimer.unref();

  const shutdown = async (signal) => {
    logger.info('shutdown.started', { signal });
    clearInterval(cleanupTimer);
    server.close(async () => {
      try {
        await closePool();
        logger.info('shutdown.completed', { signal });
        process.exit(0);
      } catch (error) {
        logger.error('shutdown.failed', { error: error.message });
        process.exit(1);
      }
    });

    // Do not wait forever for keep-alive connections.
    setTimeout(() => process.exit(1), 10_000).unref();
  };

  process.on('SIGINT', () => shutdown('SIGINT'));
  process.on('SIGTERM', () => shutdown('SIGTERM'));

  process.on('unhandledRejection', (reason) => {
    logger.error('unhandled_rejection', { error: String(reason) });
  });
  process.on('uncaughtException', (error) => {
    logger.error('uncaught_exception', { error: error.message, stack: error.stack });
    process.exit(1);
  });
}

start();
