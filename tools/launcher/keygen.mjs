// Makes the launcher's content-signing key with Node alone (no Rust needed); the same format as
// `manifest_tool keygen`: the private file holds the base64 32-byte Ed25519 seed, and the printed
// line is the base64 public key for launcher/app/keys/content-keys.txt (docs/guides/marc-steps.md §3).
//
//   node tools/launcher/keygen.mjs [out-file]      default: sbu-content.key in your home folder
import { generateKeyPairSync } from 'node:crypto';
import { existsSync, writeFileSync } from 'node:fs';
import { homedir } from 'node:os';
import { join } from 'node:path';

const out = process.argv[2] || join(homedir(), 'sbu-content.key');
if (existsSync(out)) {
  console.error(`${out} exists; refusing to overwrite a key.`);
  process.exit(1);
}
const jwk = generateKeyPairSync('ed25519').privateKey.export({ format: 'jwk' });
const b64 = (b64url) => Buffer.from(b64url, 'base64url').toString('base64');
writeFileSync(out, b64(jwk.d), { mode: 0o600 });
console.log(`Private key (the secret's value) saved to: ${out}`);
console.log(`Public key (safe to share): ${b64(jwk.x)}`);
