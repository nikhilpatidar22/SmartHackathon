/**
 * Tiny structured logger. Keeping it dependency-free makes local setup and
 * reading the code easier; swap it for pino/winston later if log aggregation
 * becomes necessary.
 */
function write(level, message, meta) {
  const entry = {
    level,
    time: new Date().toISOString(),
    service: 'auth-service',
    message,
    ...(meta && Object.keys(meta).length > 0 ? { meta } : {}),
  };
  const line = JSON.stringify(entry);
  if (level === 'error') {
    // eslint-disable-next-line no-console
    console.error(line);
  } else {
    // eslint-disable-next-line no-console
    console.log(line);
  }
}

export const logger = {
  info: (message, meta) => write('info', message, meta),
  warn: (message, meta) => write('warn', message, meta),
  error: (message, meta) => write('error', message, meta),
};
