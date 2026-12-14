import bcrypt from 'bcrypt';
import { env } from '../config/env.js';

/**
 * Hash a plaintext password with bcrypt. The cost factor comes from the
 * environment so tests can use a cheap factor while production stays at 12.
 */
export function hashPassword(plainPassword) {
  return bcrypt.hash(plainPassword, env.BCRYPT_ROUNDS);
}

/**
 * Compare a plaintext password with a stored hash.
 * Returns false for malformed hashes instead of throwing.
 */
export async function verifyPassword(plainPassword, passwordHash) {
  if (!passwordHash) return false;
  try {
    return await bcrypt.compare(plainPassword, passwordHash);
  } catch {
    return false;
  }
}

/**
 * A bcrypt hash used when the email does not exist. Comparing against it keeps
 * the login response time similar for existing and non-existing accounts,
 * which makes user enumeration harder.
 *
 * It is generated once at boot from a value that is not a real password, using
 * the same cost factor as real hashes.
 */
export const DUMMY_PASSWORD_HASH = bcrypt.hashSync(
  'dummy-password-for-timing-equalisation',
  env.BCRYPT_ROUNDS,
);
