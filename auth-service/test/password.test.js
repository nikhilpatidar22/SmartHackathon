import test from 'node:test';
import assert from 'node:assert/strict';

// The config module validates the whole environment at import time, so test
// values must be present before loading password.js. This file does not touch
// the database; the URL only satisfies validation.
process.env.NODE_ENV = 'test';
process.env.DATABASE_URL = 'postgresql://test:test@localhost:5432/test';
process.env.DB_SSL = 'false';
process.env.BCRYPT_ROUNDS = '4';

const { hashPassword, verifyPassword } = await import('../src/utils/password.js');

test('password hashing never returns the plaintext and verifies correctly', async () => {
  const plain = 'CorrectHorse123';
  const hash = await hashPassword(plain);

  assert.notEqual(hash, plain);
  assert.match(hash, /^\$2[aby]\$04\$/);
  assert.equal(await verifyPassword(plain, hash), true);
  assert.equal(await verifyPassword('WrongHorse123', hash), false);
});

test('same password produces different hashes (salt)', async () => {
  const first = await hashPassword('SamePassword1');
  const second = await hashPassword('SamePassword1');
  assert.notEqual(first, second);
});

test('verification fails safely for missing or malformed hashes', async () => {
  assert.equal(await verifyPassword('anything', null), false);
  assert.equal(await verifyPassword('anything', 'not-a-bcrypt-hash'), false);
});
