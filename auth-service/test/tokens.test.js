import test from 'node:test';
import assert from 'node:assert/strict';
import {
  generateRefreshToken,
  hashRefreshToken,
} from '../src/utils/tokens.js';

test('refresh tokens are random and long enough', () => {
  const first = generateRefreshToken();
  const second = generateRefreshToken();

  assert.notEqual(first, second);
  assert.ok(first.length >= 64);
  assert.match(first, /^[A-Za-z0-9_-]+$/);
});

test('refresh token hash is a deterministic SHA-256 hex digest', () => {
  const token = 'a-test-refresh-token-value';
  const hash = hashRefreshToken(token);

  assert.match(hash, /^[a-f0-9]{64}$/);
  assert.equal(hash, hashRefreshToken(token));
  assert.notEqual(hash, hashRefreshToken(`${token}-other`));
});
