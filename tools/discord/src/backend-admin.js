// Slash commands for the online backend's admin API (tools/backend/README.md, "Admin").
//
// Who may use them is checked here on every command and every button press. Discord's own command
// permissions only decide who sees them, and a server admin can change those.
//
// Settings, all from the Worker's environment (never in the repository). One missing = every
// command refuses:
//   BACKEND_URL            the backend's https address
//   ADMIN_TOKEN            the same value as the backend's secret
//   BACKEND_ADMIN_USERS    Discord user ids that may use the commands, separated by commas
//   BACKEND_ADMIN_CHANNEL  the id of the one channel they work in
//
// A new endpoint is one entry in ADMIN. `args` turns the options into short strings, `run` calls
// the backend with them. With `confirm`, the strings travel in the button and `run` waits for it:
//
//   { name: 'listing-remove', description: 'Take down a party listing',
//     options: [{ type: STRING, name: 'id', description: 'Listing id', required: true }],
//     args: (o) => [o.id],
//     confirm: { label: 'Remove', text: async ([id]) => `Remove listing \`${plain(id)}\`?` },
//     run: async ({ api }, [id]) => { await api('DELETE', '/v1/admin/...'); return 'Removed.'; } }
//
// Everything that comes from a player or from the backend goes through plain().
import { plain } from './text.js';

const STRING = 3, INTEGER = 4, BOOLEAN = 5, CHANNEL = 7;
const VOICE_CHANNEL = 2;
const ROW = 1, BUTTON = 2, SECONDARY = 2, DANGER = 4;

const BACKEND_TIMEOUT_MS = 8000;
const MOJANG_TIMEOUT_MS = 3000;
export const CONFIRM_SECONDS = 120;
const PREFIX = 'ba';
const CANCEL = 'cancel';
const CUSTOM_ID_MAX = 100; // Discord's limit

/** A problem the person can act on. Its text is written by us and is safe to show. */
class AdminError extends Error {}

const PLAYER = {
  type: STRING, name: 'uuid', description: 'The player\'s Minecraft UUID (names cannot be looked up yet)',
  required: true, min_length: 32, max_length: 36,
};
const COSMETIC = { type: STRING, name: 'cosmetic', description: 'Item id, like hat.party_hat', required: true, max_length: 64 };

function uuidOf(value) {
  const s = String(value ?? '').trim().replaceAll('-', '').toLowerCase();
  if (!/^[0-9a-f]{32}$/.test(s)) {
    throw new AdminError('That is not a UUID. The backend cannot look up player names yet, so give the UUID (32 letters and digits, dashes are fine).');
  }
  return s;
}

function cosmeticOf(value) {
  const s = String(value ?? '').trim();
  if (!/^[A-Za-z0-9_.:-]{1,64}$/.test(s)) throw new AdminError('That is not an item id. It looks like `hat.party_hat`.');
  return s;
}

const flagsText = (r) => `banned: **${r.banned === true ? 'yes' : 'no'}**, shadow: **${r.shadow === true ? 'yes' : 'no'}**`;

function auditLine(e) {
  const at = Number.isFinite(e.at) ? `<t:${Math.floor(e.at / 1000)}:f>` : '';
  return [at, `**${plain(e.action, 40)}**`, e.target ? plain(e.target, 40) : '', e.detail ? plain(e.detail, 120) : '', `by ${plain(e.actor, 64)}`]
    .filter(Boolean).join(' · ');
}

/** As many whole lines as fit in one Discord message. */
export function fit(lines, max = 1900) {
  const out = [];
  let used = 0;
  for (const line of lines) {
    if (used + line.length + 1 > max) {
      out.push(`...and ${lines.length - out.length} more`);
      break;
    }
    out.push(line);
    used += line.length + 1;
  }
  return out.join('\n');
}

const ADMIN = [
  {
    name: 'sbu-grant',
    description: 'Give a player a cosmetic item',
    options: [PLAYER, COSMETIC, { type: STRING, name: 'source', description: 'Why, for the log (default: discord)', required: false, max_length: 64 }],
    args: (o) => [uuidOf(o.uuid), cosmeticOf(o.cosmetic), String(o.source ?? 'discord').slice(0, 64)],
    run: async ({ api, player }, [uuid, cosmeticId, source]) => {
      await api('POST', '/v1/admin/unlocks', { uuid, cosmeticId, source });
      return `🎁 ${await player(uuid)} now has \`${cosmeticId}\`.`;
    },
  },
  {
    name: 'sbu-revoke',
    description: 'Take a cosmetic item back from a player',
    options: [PLAYER, COSMETIC],
    args: (o) => [uuidOf(o.uuid), cosmeticOf(o.cosmetic)],
    confirm: {
      label: 'Take it back',
      text: async ([uuid, cosmeticId], { player }) => `Take \`${cosmeticId}\` back from ${await player(uuid)}?\nIt is also taken off if they wear it.`,
    },
    run: async ({ api, player }, [uuid, cosmeticId]) => {
      await api('DELETE', '/v1/admin/unlocks', { uuid, cosmeticId });
      return `↩️ ${await player(uuid)} no longer has \`${cosmeticId}\`.`;
    },
  },
  {
    name: 'sbu-ban',
    description: 'Ban a player from the online features',
    options: [PLAYER],
    args: (o) => [uuidOf(o.uuid)],
    confirm: {
      label: 'Ban',
      text: async ([uuid], { player }) => `Ban ${await player(uuid)} from the online features?\nThey are signed out at once.`,
    },
    run: async ({ api, player }, [uuid]) => {
      const r = await api('POST', '/v1/admin/flags', { uuid, banned: true });
      return `🔨 ${await player(uuid)}: ${flagsText(r)}`;
    },
  },
  {
    name: 'sbu-unban',
    description: 'Lift a ban',
    options: [PLAYER],
    args: (o) => [uuidOf(o.uuid)],
    run: async ({ api, player }, [uuid]) => {
      const r = await api('POST', '/v1/admin/flags', { uuid, banned: false });
      return `✅ ${await player(uuid)}: ${flagsText(r)}`;
    },
  },
  {
    name: 'sbu-shadow',
    description: 'Hide a player\'s cosmetics from others, or show them again',
    options: [PLAYER, { type: BOOLEAN, name: 'on', description: 'True hides, False shows again', required: true }],
    args: (o) => [uuidOf(o.uuid), o.on === true ? '1' : '0'],
    run: async ({ api, player }, [uuid, on]) => {
      const r = await api('POST', '/v1/admin/flags', { uuid, shadow: on === '1' });
      return `👻 ${await player(uuid)}: ${flagsText(r)}`;
    },
  },
  {
    name: 'sbu-audit',
    description: 'The latest admin actions',
    options: [{ type: INTEGER, name: 'count', description: 'How many (default 10)', required: false, min_value: 1, max_value: 25 }],
    args: (o) => [String(Math.min(Math.max(Number(o.count) || 10, 1), 25))],
    run: async ({ api }, [count]) => {
      const { entries } = await api('GET', `/v1/admin/audit?limit=${count}`);
      if (!Array.isArray(entries)) throw new AdminError('The backend sent an answer this command does not understand.');
      return entries.length ? fit(entries.map(auditLine)) : 'No admin actions yet.';
    },
  },
  {
    name: 'sbu-voice',
    description: 'Set the party voice channels: the ones you pick replace the whole pool',
    options: Array.from({ length: 25 }, (_, i) => ({
      type: CHANNEL, name: `channel${i + 1}`, description: 'A voice channel for parties', required: i === 0, channel_types: [VOICE_CHANNEL],
    })),
    // Names come from Discord with the command, so nobody has to type them.
    args: (o, interaction) => {
      const known = interaction.data.resolved?.channels ?? {};
      const ids = [...new Set(Object.values(o).map(String))];
      if (!ids.length) throw new AdminError('Pick at least one voice channel.');
      return ids.map((id) => {
        const c = known[id];
        if (!c?.name || c.type !== VOICE_CHANNEL) throw new AdminError('Only voice channels can go in the pool.');
        return JSON.stringify({ id, name: c.name });
      });
    },
    run: async ({ api }, args) => {
      const channels = args.map((a) => JSON.parse(a));
      await api('PUT', '/v1/admin/voice-channels', { channels });
      return fit([`🔊 The pool now has ${channels.length} channel${channels.length === 1 ? '' : 's'}:`, ...channels.map((c) => `- ${plain(c.name, 64)}`)]);
    },
  },
];

const byName = (name) => ADMIN.find((c) => c.name === name);

export const isAdminCommand = (name) => byName(name) !== undefined;
export const isAdminButton = (customId) => String(customId).startsWith(`${PREFIX}|`);

/**
 * Definitions for Discord. "0" hides them from everyone but server admins until somebody is allowed
 * in Server Settings, Integrations. Context 0 = in a server only, not in private messages.
 */
export const ADMIN_COMMANDS = ADMIN.map(({ name, description, options }) => ({
  name, description, options, default_member_permissions: '0', contexts: [0],
}));

/** Checks the settings and the person. Returns the backend's address and token, or throws. */
function gate(interaction, env) {
  const users = String(env.BACKEND_ADMIN_USERS ?? '').split(',').map((s) => s.trim()).filter((s) => /^\d{17,20}$/.test(s));
  const channel = String(env.BACKEND_ADMIN_CHANNEL ?? '').trim();
  const token = String(env.ADMIN_TOKEN ?? '').trim();
  let base = null;
  try {
    base = new URL(String(env.BACKEND_URL ?? '').trim());
  } catch { /* reported below, without the value */ }
  // The address is only used as an origin, and never without encryption: the token travels with it.
  if (base && (base.protocol !== 'https:' || base.username || base.password)) base = null;
  const missing = [
    !users.length && 'BACKEND_ADMIN_USERS',
    !/^\d{17,20}$/.test(channel) && 'BACKEND_ADMIN_CHANNEL',
    !/^[\x21-\x7e]+$/.test(token) && 'ADMIN_TOKEN',
    !base && 'BACKEND_URL (it must start with https://)',
  ].filter(Boolean);
  if (missing.length) throw new AdminError(`These commands are not set up. Missing or not valid: ${missing.join(', ')}.`);
  const user = interaction.member?.user;
  if (!user || !users.includes(user.id) || interaction.channel_id !== channel) {
    throw new AdminError('You cannot use this here.');
  }
  return { origin: base.origin, token, user };
}

/** For the audit log: the id first, because a name can change. Headers take plain ASCII only. */
const actorOf = (user) => `discord:${user.id} ${String(user.username ?? '').replace(/[^\x20-\x7e]/g, '?')}`.trim().slice(0, 64);

function client({ origin, token, user }, fetchImpl) {
  return async function api(method, path, body) {
    let res, text;
    try {
      res = await fetchImpl(origin + path, {
        method,
        headers: {
          Authorization: `Bearer ${token}`,
          'X-Admin-Actor': actorOf(user),
          ...(body ? { 'Content-Type': 'application/json' } : {}),
        },
        body: body ? JSON.stringify(body) : undefined,
        redirect: 'manual', // never carry the token to another address
        signal: AbortSignal.timeout(BACKEND_TIMEOUT_MS),
      });
      text = await res.text();
    } catch {
      // The original error is dropped on purpose: it can quote the headers.
      throw new AdminError(method === 'GET'
        ? 'The backend did not answer. Try again in a minute.'
        : 'The backend did not answer, so this may or may not have happened. Look at `/sbu-audit` before you try again.');
    }
    if (res.status === 204) return null;
    let data = null;
    try {
      data = JSON.parse(text);
    } catch { /* handled below */ }
    if (res.status === 401) throw new AdminError('The backend refused the admin token. Set ADMIN_TOKEN again (docs/discord.md).');
    if (!res.ok) {
      const why = data?.message ?? data?.error;
      throw new AdminError(`The backend said no (${res.status})${why ? `: ${plain(why, 200)}` : '. Is BACKEND_URL right?'}`);
    }
    if (data === null || typeof data !== 'object') throw new AdminError('The backend sent an answer this command does not understand.');
    return data;
  };
}

/**
 * "Name (uuid)" for messages. The backend has no lookup yet, so the name comes from Mojang's public
 * profile. It only helps the reader: without it the message says so and the UUID still counts.
 */
function playerText(fetchImpl) {
  const seen = new Map();
  return (uuid) => {
    if (!seen.has(uuid)) seen.set(uuid, look(uuid));
    return seen.get(uuid);
  };
  async function look(uuid) {
    try {
      const res = await fetchImpl(`https://sessionserver.mojang.com/session/minecraft/profile/${uuid}`, { signal: AbortSignal.timeout(MOJANG_TIMEOUT_MS) });
      if (res.status === 200) {
        const { name } = await res.json();
        if (typeof name === 'string' && name) return `**${plain(name, 32)}** (\`${uuid}\`)`;
      }
      if (res.status === 204 || res.status === 404) return `\`${uuid}\` (Mojang knows no such player)`;
    } catch { /* same as no answer */ }
    return `\`${uuid}\` (name unknown: Mojang did not answer)`;
  }
}

const nowSeconds = () => Math.floor(Date.now() / 1000);

function buttonId(name, user, expires, args = []) {
  const id = [PREFIX, name, BigInt(user.id).toString(36), expires.toString(36), ...args].join('|');
  if (id.length > CUSTOM_ID_MAX) throw new AdminError('That id is too long to confirm with a button.');
  return id;
}

/** A finished message: no buttons are left to press again. */
const final = (content) => ({ content, embeds: [], components: [] });

async function guarded(work) {
  try {
    return await work();
  } catch (err) {
    if (err instanceof AdminError) return final(`⚠️ ${err.message}`);
    throw err;
  }
}

export function runAdminCommand(interaction, env, fetchImpl = fetch) {
  return guarded(async () => {
    const access = gate(interaction, env);
    const command = byName(interaction.data.name);
    const options = Object.fromEntries((interaction.data.options ?? []).map((x) => [x.name, x.value]));
    const args = command.args(options, interaction);
    const player = playerText(fetchImpl);
    if (!command.confirm) return final(await command.run({ api: client(access, fetchImpl), player }, args));
    // The time starts after the name lookup, so a slow answer does not eat into it.
    const text = await command.confirm.text(args, { player });
    const expires = nowSeconds() + CONFIRM_SECONDS;
    return {
      content: `${text}\n_The button works for ${CONFIRM_SECONDS / 60} minutes._`,
      components: [{
        type: ROW,
        components: [
          { type: BUTTON, style: DANGER, label: command.confirm.label, custom_id: buttonId(command.name, access.user, expires, args) },
          { type: BUTTON, style: SECONDARY, label: 'Cancel', custom_id: buttonId(CANCEL, access.user, expires) },
        ],
      }],
    };
  });
}

/** The confirm button. Discord signs every press and only our own messages carry these ids. */
export function runAdminButton(interaction, env, fetchImpl = fetch) {
  return guarded(async () => {
    const access = gate(interaction, env);
    const [, name, owner, expires, ...args] = interaction.data.custom_id.split('|');
    if (owner !== BigInt(access.user.id).toString(36)) throw new AdminError('Only the person who ran the command can confirm it.');
    if (name === CANCEL) return final('Cancelled. Nothing was changed.');
    const command = byName(name);
    if (!command?.confirm) throw new AdminError('This button is no longer supported.');
    if (!(parseInt(expires, 36) >= nowSeconds())) throw new AdminError('That took too long, nothing was changed. Run the command again.');
    return final(await command.run({ api: client(access, fetchImpl), player: playerText(fetchImpl) }, args));
  });
}
