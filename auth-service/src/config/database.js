import pg from 'pg';
import { env } from './env.js';

const { Pool } = pg;

/**
 * Shared PostgreSQL pool. SSL is required by Supabase, but a local Docker
 * PostgreSQL usually has no certificate, hence the DB_SSL switch.
 *
 * Supabase's pooler certificate is signed by a public CA in recent projects;
 * `rejectUnauthorized: false` keeps the setup working for both the direct
 * connection and older pooler hostnames. Traffic is still encrypted. If your
 * Supabase project requires CA verification, replace this with
 * `ssl: { ca: fs.readFileSync('path/to/prod-ca-2021.crt') }`.
 */
export const pool = new Pool({
  connectionString: env.DATABASE_URL,
  ssl: env.DB_SSL ? { rejectUnauthorized: false } : false,
  max: 10,
  idleTimeoutMillis: 30_000,
  connectionTimeoutMillis: 10_000,
  application_name: 'smart-hackathon-auth-service',
});

pool.on('error', (error) => {
  // A backend crash / network drop must never take down the API process.
  // eslint-disable-next-line no-console
  console.error('[db] idle client error:', error.message);
});

/** Run `fn` inside a single transaction and release the client afterwards. */
export async function withTransaction(fn) {
  const client = await pool.connect();
  try {
    await client.query('BEGIN');
    const result = await fn(client);
    await client.query('COMMIT');
    return result;
  } catch (error) {
    try {
      await client.query('ROLLBACK');
    } catch {
      // The original error is more useful than a rollback failure.
    }
    throw error;
  } finally {
    client.release();
  }
}

export async function verifyDatabaseConnection() {
  const result = await pool.query('SELECT current_database() AS database, now() AS server_time');
  return result.rows[0];
}

export async function closePool() {
  await pool.end();
}
