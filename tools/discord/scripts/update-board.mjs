// Posts or edits the live board message in Discord through a channel webhook.
// Runs in GitHub Actions (.github/workflows/discord-board.yml) on every issue change and push to main.
// Needs: GITHUB_TOKEN, GITHUB_REPO, DISCORD_BOARD_WEBHOOK, and DISCORD_BOARD_MESSAGE_ID (empty on first run).
import { appendFileSync } from 'node:fs';
import { github } from '../src/github.js';
import { buildBoard } from '../src/board.js';

const { GITHUB_TOKEN, GITHUB_REPO, DISCORD_BOARD_WEBHOOK: hook, DISCORD_BOARD_MESSAGE_ID: messageId } = process.env;
if (!hook) {
  console.log('DISCORD_BOARD_WEBHOOK is not set; skipping the board update.');
  process.exit(0);
}
const board = await buildBoard(github(GITHUB_TOKEN, GITHUB_REPO), GITHUB_REPO);
const base = hook.replace(/\/+$/, '').replace(/\/github$/, '');

if (messageId) {
  const res = await fetch(`${base}/messages/${messageId}`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(board),
  });
  if (!res.ok) {
    console.error(`Editing the board failed: ${res.status} ${await res.text()}`);
    process.exit(1);
  }
  console.log('Board updated.');
} else {
  const res = await fetch(`${base}?wait=true`, {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ username: 'Skyblock Ultimate Board', ...board }),
  });
  if (!res.ok) {
    console.error(`Posting the board failed: ${res.status} ${await res.text()}`);
    process.exit(1);
  }
  const { id } = await res.json();
  const note = `Board posted as message ${id}. Pin it in Discord, then add a repository variable DISCORD_BOARD_MESSAGE_ID = ${id} (Settings > Secrets and variables > Actions > Variables) so later runs edit it instead of posting a new one.`;
  console.log(note);
  if (process.env.GITHUB_STEP_SUMMARY) appendFileSync(process.env.GITHUB_STEP_SUMMARY, `### Discord board\n${note}\n`);
}
