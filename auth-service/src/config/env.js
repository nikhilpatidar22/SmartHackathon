import 'dotenv/config';
import { z } from 'zod';

/**
 * Environment configuration for the auth service.
 *
 * Everything is validated at boot so the service fails fast with a readable
 * message instead of throwing confusing errors later (for example, a missing
 * database URL only surfacing on the first signup).
 */
const booleanString = z
  .enum(['true', 'false'])
  .transform((value) => value === 'true');

const envSchema = z.object({
  NODE_ENV: z
    .enum(['development', 'test', 'production'])
    .default('development'),
  PORT: z.coerce.number().int().min(1).max(65535).default(4000),

  DATABASE_URL: z
    .string()
    .min(1, 'DATABASE_URL is required')
    .startsWith('postgres', 'DATABASE_URL must be a PostgreSQL connection string'),
  DB_SSL: booleanString.default('true'),

  JWT_PRIVATE_KEY_PATH: z.string().min(1).default('./keys/jwt-private.pem'),
  JWT_PUBLIC_KEY_PATH: z.string().min(1).default('./keys/jwt-public.pem'),
  JWT_KEY_ID: z.string().min(1).default('smart-hackathon-auth-key-1'),
  JWT_ISSUER: z.string().min(1).default('smart-hackathon-auth'),
  JWT_AUDIENCE: z.string().min(1).default('smart-hackathon-api'),
  JWT_ACCESS_TTL_SECONDS: z.coerce.number().int().min(60).max(86400).default(900),
  REFRESH_TTL_DAYS: z.coerce.number().int().min(1).max(365).default(30),

  BCRYPT_ROUNDS: z.coerce.number().int().min(4).max(15).default(12),

  CORS_ORIGINS: z
    .string()
    .default('http://localhost:3000,http://localhost:5173'),
});

const parsed = envSchema.safeParse(process.env);

if (!parsed.success) {
  const problems = parsed.error.issues
    .map((issue) => `  - ${issue.path.join('.')}: ${issue.message}`)
    .join('\n');
  // eslint-disable-next-line no-console
  console.error(`Invalid environment configuration:\n${problems}`);
  process.exit(1);
}

export const env = {
  ...parsed.data,
  isProduction: parsed.data.NODE_ENV === 'production',
  isTest: parsed.data.NODE_ENV === 'test',
  corsOrigins: parsed.data.CORS_ORIGINS.split(',')
    .map((origin) => origin.trim())
    .filter(Boolean),
};
