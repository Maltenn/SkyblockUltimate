// Cloudflare Worker: Discord "interactions endpoint" for the project's slash commands and the
// /review menu. Discord POSTs each command or button press here; we verify the signature, answer
// at once ("thinking..."), do the GitHub work in the background, then edit the reply.
import { github, LABELS, PRIORITIES } from './github.js';
import { buildBoard } from './board.js';
import { link, setPriority, makeTodo, start, done } from './actions.js';
import { renderReview, handleReview } from './review.js';
import { isAdminButton, isAdminCommand, runAdminButton, runAdminCommand } from './backend-admin.js';
import { hideSecrets, plain } from './text.js';
import { discordNext, loadQueue, nextFor, personFor, personForLogin } from './next.js';

const PING = 1, APPLICATION_COMMAND = 2, MESSAGE_COMPONENT = 3;
const PONG = 1, DEFERRED = 5, DEFERRED_UPDATE = 6;
const EPHEMERAL = 64;
// Discord sends a request within seconds. An older one is a copy somebody kept.
const MAX_AGE_SECONDS = 300;

function hexToBytes(hex) {
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) out[i] = parseInt(hex.substr(i * 2, 2), 16);
  return out;
}

export async function verify(request, body, publicKeyHex) {
  const sig = request.headers.get('X-Signature-Ed25519');
  const ts = request.headers.get('X-Signature-Timestamp');
  if (!sig || !ts || !/^[0-9a-f]+$/i.test(sig)) return false;
  if (!/^\d{1,12}$/.test(ts) || Math.abs(Date.now() / 1000 - Number(ts)) > MAX_AGE_SECONDS) return false;
  try {
    const key = await crypto.subtle.importKey('raw', hexToBytes(publicKeyHex), { name: 'Ed25519' }, false, ['verify']);
    return await crypto.subtle.verify('Ed25519', key, hexToBytes(sig), new TextEncoder().encode(ts + body));
  } catch {
    return false;
  }
}

const json = (obj, status = 200) =>
  new Response(JSON.stringify(obj), { status, headers: { 'Content-Type': 'application/json' } });

function opts(interaction) {
  const o = {};
  for (const x of interaction.data.options ?? []) o[x.name] = x.value;
  return o;
}

function who(interaction) {
  const u = interaction.member?.user ?? interaction.user;
  return { id: u.id, name: plain(u.global_name || u.username, 40) };
}

const NOT_ALLOWED = { content: 'These commands are for Developers only.' };

/**
 * The to-do commands write to GitHub with our token, so only Developers may use them (Marc, 2026-12-28). A Developer is
 * somebody in USER_MAP, whose Discord id is the same on every server, or has a role from DEVELOPER_ROLES. Checked here
 * and not in Discord's settings: those must be set by hand again on a new server and never cover the buttons.
 */
export function isDeveloper(interaction, env) {
  const { id } = who(interaction);
  if (Object.hasOwn(JSON.parse(env.USER_MAP || '{}'), id)) return true;
  const roles = String(env.DEVELOPER_ROLES ?? '').split(',').map((s) => s.trim()).filter((s) => /^\d{17,20}$/.test(s));
  return roles.some((role) => interaction.member?.roles?.includes(role));
}

const withPriority = (labels, p) => (p && PRIORITIES[p] ? [...labels, PRIORITIES[p].name] : labels);
const prioText = (p) => (p && PRIORITIES[p] ? ` ${PRIORITIES[p].emoji} ${p} priority` : '');

// Returns the message to show in Discord. Throws on failure.
export async function runCommand(interaction, env, fetchImpl = fetch) {
  if (isAdminCommand(interaction.data.name)) return runAdminCommand(interaction, env, fetchImpl);
  if (!isDeveloper(interaction, env)) return NOT_ALLOWED;
  const gh = github(env.GITHUB_TOKEN, env.GITHUB_REPO, fetchImpl);
  const o = opts(interaction);
  const user = who(interaction);
  const footer = `\n\n_Added from Discord by ${user.name}._`;
  const userMap = JSON.parse(env.USER_MAP || '{}');

  switch (interaction.data.name) {
    case 'idea': {
      const issue = await gh.createIssue(o.title, (o.details ?? '') + footer, withPriority([LABELS.idea.name], o.priority));
      return { content: `💡 Idea saved:${prioText(o.priority)} ${link(issue)}` };
    }
    case 'todo': {
      if (o.from_idea) {
        let updated = await makeTodo(gh, o.from_idea);
        if (o.priority) updated = await setPriority(gh, o.from_idea, o.priority);
        return { content: `📋 Idea promoted to a to-do:${prioText(o.priority)} ${link(updated)}` };
      }
      if (!o.title) return { content: 'Give a `title` for a new to-do, or `from_idea` with an idea number.' };
      const issue = await gh.createIssue(o.title, (o.details ?? '') + footer, withPriority([LABELS.todo.name], o.priority));
      return { content: `📋 To-do added:${prioText(o.priority)} ${link(issue)}` };
    }
    case 'start': {
      const updated = await start(gh, o.number, user, userMap);
      return { content: `🔨 ${user.name} is on ${link(updated)}` };
    }
    case 'done': {
      const updated = await done(gh, o.number, user, o.note);
      return { content: `✅ Closed ${link(updated)}${o.note ? `\n> ${o.note}` : ''}` };
    }
    case 'priority': {
      const updated = await setPriority(gh, o.number, o.priority);
      return { content: o.priority === 'none' ? `⚪ Cleared the priority of ${link(updated)}` : `${PRIORITIES[o.priority].emoji} ${link(updated)} is now **${o.priority}** priority` };
    }
    case 'review':
      return renderReview(await gh.openIssues(), o.list ?? 'all', 0);
    case 'status':
      return buildBoard(gh, env.GITHUB_REPO);
    case 'next': {
      const person = personFor(o.for) ?? personForLogin(userMap[user.id]);
      if (!person) return { content: 'Whose list? Use `/next for:Lucas` or `/next for:Marc` (or ask Marc to map your Discord account in USER_MAP).' };
      const [open, queue] = await Promise.all([gh.openIssues(), loadQueue(gh)]);
      const entries = nextFor(person, open, queue);
      return {
        embeds: [{
          title: `👉 Next for ${person.person}`,
          description: `${discordNext(person, entries, { max: 10 })}\n\nClaim one with \`/start <number>\`, or in the repo: \`node tools/todo.mjs next\`.`.slice(0, 4000),
          color: 0x1f6feb,
        }],
      };
    }
    default:
      return { content: `Unknown command: ${interaction.data.name}` };
  }
}

export async function runComponent(interaction, env, fetchImpl = fetch) {
  if (isAdminButton(interaction.data.custom_id)) return runAdminButton(interaction, env, fetchImpl);
  // The message with the buttons may be somebody else's, so a refused press leaves it as it is.
  if (!isDeveloper(interaction, env)) return null;
  const gh = github(env.GITHUB_TOKEN, env.GITHUB_REPO, fetchImpl);
  if (!interaction.data.custom_id.startsWith('rv|')) return { content: 'This button is no longer supported.' };
  return handleReview(interaction, gh, who(interaction), JSON.parse(env.USER_MAP || '{}'));
}

async function finish(interaction, env, fetchImpl, run) {
  let message;
  try {
    message = await run(interaction, env, fetchImpl);
  } catch (err) {
    const why = hideSecrets(err.message, env);
    console.error(why);
    message = { content: `⚠️ That did not work: ${why.slice(0, 300)}` };
  }
  if (!message) return;
  await fetchImpl(`https://discord.com/api/v10/webhooks/${interaction.application_id}/${interaction.token}/messages/@original`, {
    method: 'PATCH',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ allowed_mentions: { parse: [] }, ...message }),
  });
}

export function makeHandler(fetchImpl = (...a) => fetch(...a)) {
  return async function fetchHandler(request, env, ctx) {
    if (request.method !== 'POST') return new Response('Skyblock Ultimate Discord endpoint', { status: 200 });
    const body = await request.text();
    if (!(await verify(request, body, env.DISCORD_PUBLIC_KEY))) return new Response('Bad signature', { status: 401 });
    const interaction = JSON.parse(body);
    if (interaction.type === PING) return json({ type: PONG });
    if (interaction.type === APPLICATION_COMMAND) {
      ctx.waitUntil(finish(interaction, env, fetchImpl, runCommand));
      // The review menu is personal, and admin answers are private: only the person who asked sees them.
      const hidden = interaction.data.name === 'review' || isAdminCommand(interaction.data.name) || !isDeveloper(interaction, env);
      return json(hidden ? { type: DEFERRED, data: { flags: EPHEMERAL } } : { type: DEFERRED });
    }
    if (interaction.type === MESSAGE_COMPONENT) {
      ctx.waitUntil(finish(interaction, env, fetchImpl, runComponent));
      return json({ type: DEFERRED_UPDATE });
    }
    return new Response('Unsupported interaction', { status: 400 });
  };
}

export default { fetch: makeHandler() };
