// One-time (re-runnable) setup of the Discord server: roles, categories, channels, forums,
// pinned guides, and the two webhooks the GitHub feed and the board use.
//
//   npm run server              shows what it would do, changes nothing
//   npm run server -- --apply   does it
//   add --community             also turns on Community, so ideas/research/bug-reports are real forums
//
// Reads tools/discord/.env: DISCORD_BOT_TOKEN, DISCORD_GUILD_ID, optional DISCORD_DEVELOPER_IDS and
// DISCORD_TESTER_IDS (comma-separated user ids), optional GITHUB_TOKEN + GITHUB_REPO (with the
// "Webhooks: read and write" permission, it also connects the GitHub feed for you).
import { readFileSync, writeFileSync, existsSync } from 'node:fs';
import { fileURLToPath } from 'node:url';
import { setupServer } from '../src/server-setup.js';
import { github } from '../src/github.js';
import { buildBoard } from '../src/board.js';
import { discord } from '../src/server-setup.js';

const args = new Set(process.argv.slice(2));
const apply = args.has('--apply');
const env = process.env;
if (!env.DISCORD_BOT_TOKEN || !env.DISCORD_GUILD_ID) {
  console.error('Set DISCORD_BOT_TOKEN and DISCORD_GUILD_ID in tools/discord/.env first (see docs/discord.md).');
  process.exit(1);
}
const ids = (v) => (v ?? '').split(',').map((s) => s.trim()).filter(Boolean);

const { actions, webhooks, channelIds } = await setupServer({
  token: env.DISCORD_BOT_TOKEN,
  guildId: env.DISCORD_GUILD_ID,
  apply,
  community: args.has('--community'),
  developerIds: ids(env.DISCORD_DEVELOPER_IDS),
  testerIds: ids(env.DISCORD_TESTER_IDS),
});

if (!apply) {
  console.log(actions.length ? `\n${actions.length} changes planned. Run again with --apply to make them.` : '\nNothing to change.');
  process.exit(0);
}

// Save the webhook URLs into .env so they never have to be copied by hand or pasted anywhere else.
const envPath = fileURLToPath(new URL('../.env', import.meta.url));
let text = existsSync(envPath) ? readFileSync(envPath, 'utf8') : '';
const put = (key, value) => {
  const line = `${key}=${value}`;
  text = new RegExp(`^${key}=.*$`, 'm').test(text) ? text.replace(new RegExp(`^${key}=.*$`, 'm'), line) : `${text.trimEnd()}\n${line}\n`;
};
if (webhooks.Board) put('DISCORD_BOARD_WEBHOOK', webhooks.Board);
if (webhooks.GitHub) put('DISCORD_ACTIVITY_WEBHOOK', webhooks.GitHub);
if (webhooks.Plans) put('DISCORD_PLANS_WEBHOOK', webhooks.Plans);
writeFileSync(envPath, text);
console.log('\nSaved the #board, #activity and #plans webhook URLs in tools/discord/.env.');

// Connect the GitHub activity feed if the token is allowed to manage repo webhooks.
if (webhooks.GitHub && env.GITHUB_TOKEN && env.GITHUB_REPO) {
  const gh = github(env.GITHUB_TOKEN, env.GITHUB_REPO);
  const target = `${webhooks.GitHub}/github`;
  try {
    const hooks = await gh.call('GET', `/repos/${env.GITHUB_REPO}/hooks`);
    if (hooks.some((h) => h.config?.url?.startsWith('https://discord.com/api/webhooks/'))) {
      console.log('GitHub already sends to a Discord webhook; left it as it is.');
    } else {
      await gh.call('POST', `/repos/${env.GITHUB_REPO}/hooks`, {
        name: 'web',
        active: true,
        events: ['push', 'pull_request', 'pull_request_review', 'issues', 'issue_comment', 'release'],
        config: { url: target, content_type: 'json' },
      });
      console.log('Connected GitHub to #activity.');
    }
  } catch (err) {
    console.log(`Could not connect GitHub to #activity automatically (${err.message.split(':')[0]}). Do step 2 of "Activity feed" in docs/discord.md by hand, using DISCORD_ACTIVITY_WEBHOOK from .env plus /github.`);
  }
}
// Post the first board message and pin it, so the GitHub Action only ever edits it.
if (webhooks.Board && env.GITHUB_TOKEN && env.GITHUB_REPO && !env.DISCORD_BOARD_MESSAGE_ID) {
  try {
    const board = await buildBoard(github(env.GITHUB_TOKEN, env.GITHUB_REPO), env.GITHUB_REPO);
    const res = await fetch(`${webhooks.Board}?wait=true`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({ username: 'Skyblock Ultimate Board', ...board }),
    });
    if (!res.ok) throw new Error(`${res.status} ${await res.text()}`);
    const { id } = await res.json();
    await discord(env.DISCORD_BOT_TOKEN)('PUT', `/channels/${channelIds.board}/messages/pins/${id}`);
    put('DISCORD_BOARD_MESSAGE_ID', id);
    writeFileSync(envPath, text);
    console.log(`Posted and pinned the board in #board (message ${id}, saved in .env).`);
  } catch (err) {
    console.log(`Could not post the first board message: ${err.message}`);
  }
}
console.log('Last step for the board: on GitHub, add the secret DISCORD_BOARD_WEBHOOK and the variable DISCORD_BOARD_MESSAGE_ID with the values now in .env (docs/discord.md, step 7).');
