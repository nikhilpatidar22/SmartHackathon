import test from 'node:test';
import assert from 'node:assert/strict';
import { loginSchema, refreshSchema, signupSchema } from '../src/validators/authValidators.js';

test('signup normalises the email (trim + lower case)', () => {
  const parsed = signupSchema.parse({
    name: '  Ada Lovelace  ',
    email: '  ADA@Example.COM ',
    password: 'Password123',
  });

  assert.equal(parsed.email, 'ada@example.com');
  assert.equal(parsed.name, 'Ada Lovelace');
});

test('signup rejects an attempt to choose a privileged role', () => {
  const result = signupSchema.safeParse({
    name: 'Mallory',
    email: 'mallory@example.com',
    password: 'Password123',
    role: 'ADMIN',
  });

  assert.equal(result.success, false);
  assert.ok(result.error.issues.some((issue) => issue.code === 'unrecognized_keys'));
});

test('signup enforces password strength and length limits', () => {
  const base = { name: 'Test User', email: 'test@example.com' };

  assert.equal(signupSchema.safeParse({ ...base, password: 'short1' }).success, false);
  assert.equal(signupSchema.safeParse({ ...base, password: 'alllettersonly' }).success, false);
  assert.equal(signupSchema.safeParse({ ...base, password: '1234567890' }).success, false);
  assert.equal(signupSchema.safeParse({ ...base, password: 'ValidPass123' }).success, true);
});

test('signup rejects invalid email addresses', () => {
  const result = signupSchema.safeParse({
    name: 'Test User',
    email: 'not-an-email',
    password: 'ValidPass123',
  });

  assert.equal(result.success, false);
});

test('login accepts any non-empty password (no strength rules at login)', () => {
  const parsed = loginSchema.parse({ email: 'USER@Example.com', password: 'x' });
  assert.equal(parsed.email, 'user@example.com');
  assert.equal(parsed.password, 'x');
});

test('refresh token validation rejects short values', () => {
  assert.equal(refreshSchema.safeParse({ refreshToken: 'too-short' }).success, false);
  assert.equal(
    refreshSchema.safeParse({ refreshToken: 'a'.repeat(64) }).success,
    true,
  );
});
