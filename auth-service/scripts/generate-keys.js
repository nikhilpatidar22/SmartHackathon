import fs from 'node:fs';
import path from 'node:path';
import { generateKeyPairSync } from 'node:crypto';

/**
 * Generates the RS256 key pair used for access tokens.
 *
 * - private key: stays only in auth-service/keys/ and is git-ignored
 * - public key: shared with Spring Boot via JWT_PUBLIC_KEY_PATH
 *
 * Usage: npm run keys:generate [-- --force]
 */
const force = process.argv.includes('--force');
const keysDirectory = path.resolve(process.cwd(), 'keys');
const privateKeyPath = path.join(keysDirectory, 'jwt-private.pem');
const publicKeyPath = path.join(keysDirectory, 'jwt-public.pem');

if (!force && (fs.existsSync(privateKeyPath) || fs.existsSync(publicKeyPath))) {
  console.error(
    'Key files already exist in auth-service/keys/.\n' +
      'Refusing to overwrite them: rotating keys invalidates all issued tokens.\n' +
      'Run "npm run keys:generate -- --force" only if you intend to rotate them.',
  );
  process.exit(1);
}

const { privateKey, publicKey } = generateKeyPairSync('rsa', {
  modulusLength: 2048,
  publicKeyEncoding: { type: 'spki', format: 'pem' },
  privateKeyEncoding: { type: 'pkcs8', format: 'pem' },
});

fs.mkdirSync(keysDirectory, { recursive: true, mode: 0o700 });
fs.writeFileSync(privateKeyPath, privateKey, { mode: 0o600 });
fs.writeFileSync(publicKeyPath, publicKey, { mode: 0o644 });

console.log('RS256 key pair generated:');
console.log(`  private: ${privateKeyPath}`);
console.log(`  public:  ${publicKeyPath}`);
console.log('\nThe keys/ directory is git-ignored. Never commit or share the private key.');
console.log(
  'Point JWT_PUBLIC_KEY_PATH in main-backend to this public key (default: ../auth-service/keys/jwt-public.pem).',
);
