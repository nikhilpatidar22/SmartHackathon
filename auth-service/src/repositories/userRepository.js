import { pool } from '../config/database.js';

/**
 * Data access for `users` and `profiles`.
 *
 * All queries are parameterised ($1, $2, ...) which is the node-postgres way
 * of preventing SQL injection. No user input is ever concatenated into SQL.
 */

const USER_WITH_PROFILE_SELECT = `
  SELECT
    u.id,
    u.name,
    u.email,
    u.role,
    u.created_at,
    u.updated_at,
    p.id                AS profile_id,
    p.bio,
    p.college,
    p.course,
    p.skills,
    p.github_url,
    p.linkedin_url,
    p.profile_image_url,
    p.created_at        AS profile_created_at,
    p.updated_at        AS profile_updated_at
  FROM users u
  LEFT JOIN profiles p ON p.user_id = u.id
`;

/** Internal use only: includes password_hash. Never serialize this object. */
export async function findUserByEmail(email) {
  const result = await pool.query(
    `SELECT id, name, email, password_hash, role, created_at, updated_at
     FROM users
     WHERE email = $1`,
    [email],
  );
  return result.rows[0] ?? null;
}

/** Safe user (no password_hash) with an optional nested profile. */
export async function findUserWithProfileById(userId) {
  const result = await pool.query(`${USER_WITH_PROFILE_SELECT} WHERE u.id = $1`, [userId]);
  return mapUserWithProfile(result.rows[0]);
}

/**
 * Creates the user and their empty profile in one transaction so a signup can
 * never leave a user without a profile row.
 */
export async function createUserWithProfile(client, { name, email, passwordHash, role }) {
  const userResult = await client.query(
    `INSERT INTO users (name, email, password_hash, role)
     VALUES ($1, $2, $3, $4)
     RETURNING id, name, email, role, created_at, updated_at`,
    [name, email, passwordHash, role],
  );
  const user = userResult.rows[0];

  const profileResult = await client.query(
    `INSERT INTO profiles (user_id)
     VALUES ($1)
     RETURNING id, bio, college, course, skills, github_url, linkedin_url,
               profile_image_url, created_at, updated_at`,
    [user.id],
  );

  return {
    ...user,
    profile: mapProfile(profileResult.rows[0]),
  };
}

/** True when the unique index on users.email would reject the insert. */
export function isUniqueViolation(error) {
  return error?.code === '23505';
}

function mapUserWithProfile(row) {
  if (!row) return null;
  return {
    id: row.id,
    name: row.name,
    email: row.email,
    role: row.role,
    createdAt: row.created_at,
    updatedAt: row.updated_at,
    profile: row.profile_id ? mapProfile(row) : null,
  };
}

function mapProfile(row) {
  return {
    id: row.profile_id ?? row.id,
    bio: row.bio,
    college: row.college,
    course: row.course,
    skills: row.skills,
    githubUrl: row.github_url,
    linkedinUrl: row.linkedin_url,
    profileImageUrl: row.profile_image_url,
    createdAt: row.profile_created_at ?? row.created_at,
    updatedAt: row.profile_updated_at ?? row.updated_at,
  };
}
