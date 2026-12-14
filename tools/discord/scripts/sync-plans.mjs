// Run by .github/workflows/discord-plans.yml from the repo root after a push to main.
// Needs DISCORD_PLANS_WEBHOOK, GITHUB_REPOSITORY, GITHUB_SHA; CHANGED_FILES (newline list) and
// COMMIT_MESSAGE are optional. Writes thread ids back to docs/plans-discord.json.
import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { syncPlans } from '../src/plans.js';

const env = process.env;
if (!env.DISCORD_PLANS_WEBHOOK) {
  console.log('DISCORD_PLANS_WEBHOOK is not set; skipping.');
  process.exit(0);
}
const manifest = JSON.parse(readFileSync('docs/plans.json', 'utf8'));
const idsPath = 'docs/plans-discord.json';
const threads = existsSync(idsPath) ? JSON.parse(readFileSync(idsPath, 'utf8')) : {};
const before = JSON.stringify(threads);
await syncPlans({
  plans: manifest.plans,
  threads,
  exists: (f) => existsSync(f),
  read: (f) => readFileSync(f, 'utf8'),
  changed: (env.CHANGED_FILES ?? '').split('\n').map((s) => s.trim()).filter(Boolean),
  webhook: env.DISCORD_PLANS_WEBHOOK,
  repo: env.GITHUB_REPOSITORY,
  sha: env.GITHUB_SHA,
  message: env.COMMIT_MESSAGE ?? '',
  date: new Date().toISOString().slice(0, 10),
});
if (JSON.stringify(threads) !== before) {
  writeFileSync(idsPath, JSON.stringify(threads, null, 2) + '\n');
  console.log('New threads recorded in docs/plans-discord.json.');
}
