#!/usr/bin/env node
// Creates the backend's secrets and stores them in Cloudflare without showing them on screen.
//
//   npm run secrets                  both secrets (first setup)
//   npm run secrets -- SESSION_SECRET    only one of them (rotating it)
//
// SESSION_SECRET is never shown or saved anywhere but Cloudflare (changing it signs everyone out).
// ADMIN_TOKEN is also written to tools/backend/.admin-token (git-ignored) because you need it for
// admin calls: move it into your password manager, then delete the file.
import { spawnSync } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const root = join(here, '..');
const wrangler = process.env.SBU_WRANGLER ?? join(root, 'node_modules', 'wrangler', 'bin', 'wrangler.js');
const ALL = ['SESSION_SECRET', 'ADMIN_TOKEN'];

const wanted = process.argv.slice(2);
for (const name of wanted) {
  if (!ALL.includes(name)) {
    console.error(`Unknown secret ${name}. Use one of: ${ALL.join(', ')}`);
    process.exit(2);
  }
}

for (const name of wanted.length ? wanted : ALL) {
  const value = randomBytes(48).toString('base64url');
  // The value goes to wrangler on stdin, with no newline, so it never appears on screen.
  const r = spawnSync(process.execPath, [wrangler, 'secret', 'put', name], {
    cwd: root,
    input: value,
    stdio: ['pipe', 'inherit', 'inherit'],
  });
  if (r.status !== 0) {
    console.error(`\nSetting ${name} failed (see above). Did you run "npx wrangler login" and "npm run deploy" once?`);
    process.exit(1);
  }
  if (name === 'ADMIN_TOKEN') {
    const file = join(root, '.admin-token');
    writeFileSync(file, value, { mode: 0o600 });
    console.log(`\nADMIN_TOKEN is set. A copy is in ${file}: put it in your password manager, then delete that file.`);
  } else {
    console.log(`\n${name} is set (not shown anywhere).`);
  }
}
