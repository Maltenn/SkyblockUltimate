// Cloudflare Worker: Discord "interactions endpoint" for the project's slash commands.
// Discord POSTs each command here; we verify the signature, answer "thinking...",
// do the GitHub work in the background, then edit the reply with the result.
import { github, LABELS } from './github.js';
import { buildBoard } from './board.js';

const PING = 1, APPLICATION_COMMAND = 2;
const PONG = 1, DEFERRED = 5;

function hexToBytes(hex) {
  const out = new Uint8Array(hex.length / 2);
  for (let i = 0; i < out.length; i++) out[i] = parseInt(hex.substr(i * 2, 2), 16);
  return out;
}

export async function verify(request, body, publicKeyHex) {
  const sig = request.headers.get('X-Signature-Ed25519');
  const ts = request.headers.get('X-Signature-Timestamp');
  if (!sig || !ts || !/^[0-9a-f]+$/i.test(sig)) return false;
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
  return { id: u.id, name: u.global_name || u.username };
}

const link = (issue) => `[#${issue.number} ${issue.title}](<${issue.html_url}>)`;
const labelNames = (issue) => issue.labels.map((l) => (typeof l === 'string' ? l : l.name));

// Returns the message to show in Discord. Throws on failure.
export async function runCommand(interaction, env, fetchImpl = fetch) {
  const gh = github(env.GITHUB_TOKEN, env.GITHUB_REPO, fetchImpl);
  const o = opts(interaction);
  const user = who(interaction);
  const footer = `\n\n_Added from Discord by ${user.name}._`;
  const userMap = JSON.parse(env.USER_MAP || '{}');

  switch (interaction.data.name) {
    case 'idea': {
      const issue = await gh.createIssue(o.title, (o.details ?? '') + footer, [LABELS.idea.name]);
      return { content: `💡 Idea saved: ${link(issue)}` };
    }
    case 'todo': {
      if (o.from_idea) {
        const issue = await gh.getIssue(o.from_idea);
        const labels = labelNames(issue).filter((l) => l !== LABELS.idea.name).concat(LABELS.todo.name);
        const updated = await gh.updateIssue(o.from_idea, { labels: [...new Set(labels)] });
        return { content: `📋 Idea promoted to a to-do: ${link(updated)}` };
      }
      if (!o.title) return { content: 'Give a `title` for a new to-do, or `from_idea` with an idea number.' };
      const issue = await gh.createIssue(o.title, (o.details ?? '') + footer, [LABELS.todo.name]);
      return { content: `📋 To-do added: ${link(issue)}` };
    }
    case 'start': {
      const issue = await gh.getIssue(o.number);
      const labels = labelNames(issue).filter((l) => l !== LABELS.idea.name && l !== LABELS.todo.name);
      const patch = { labels: [...new Set([...labels, LABELS.doing.name])], state: 'open' };
      if (userMap[user.id]) patch.assignees = [userMap[user.id]];
      const updated = await gh.updateIssue(o.number, patch);
      await gh.comment(o.number, `🔨 ${user.name} started on this (from Discord).`);
      return { content: `🔨 ${user.name} is on ${link(updated)}` };
    }
    case 'done': {
      const issue = await gh.getIssue(o.number);
      const labels = labelNames(issue).filter((l) => l !== LABELS.doing.name);
      await gh.comment(o.number, `✅ Done${o.note ? `: ${o.note}` : '.'} (${user.name}, from Discord)`);
      const updated = await gh.updateIssue(o.number, { state: 'closed', state_reason: 'completed', labels });
      return { content: `✅ Closed ${link(updated)}${o.note ? `\n> ${o.note}` : ''}` };
    }
    case 'status':
      return buildBoard(gh, env.GITHUB_REPO);
    default:
      return { content: `Unknown command: ${interaction.data.name}` };
  }
}

async function finish(interaction, env, fetchImpl) {
  let message;
  try {
    message = await runCommand(interaction, env, fetchImpl);
  } catch (err) {
    console.error(err);
    message = { content: `⚠️ That did not work: ${String(err.message).slice(0, 300)}` };
  }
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
      ctx.waitUntil(finish(interaction, env, fetchImpl));
      return json({ type: DEFERRED });
    }
    return new Response('Unsupported interaction', { status: 400 });
  };
}

export default { fetch: makeHandler() };
