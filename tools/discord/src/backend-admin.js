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
// the backend with them. With `confirm`, the strings travel in the button and `run` waits for it.
// A button holds 100 characters, so `code` can give a command a shorter name there.
// 'sbu-access grant' is the subcommand `grant` of /sbu-access; its own line is in GROUPS.
//
// Everything that comes from a player or from the backend goes through plain() or quoted().
import { plain, quoted } from './text.js';

const SUBCOMMAND = 1, STRING = 3, INTEGER = 4, BOOLEAN = 5, CHANNEL = 7;
const VOICE_CHANNEL = 2;
const ROW = 1, BUTTON = 2, SECONDARY = 2, DANGER = 4;

const BACKEND_TIMEOUT_MS = 8000;
const MOJANG_TIMEOUT_MS = 3000;
export const CONFIRM_SECONDS = 120;
const PREFIX = 'ba';
const CANCEL = 'cancel';
const CUSTOM_ID_MAX = 100; // Discord's limit

const NOT_UNDERSTOOD = 'The backend sent an answer this command does not understand.';

/** A problem the person can act on. Its text is written by us and is safe to show. */
class AdminError extends Error {}

const PLAYER = {
  type: STRING, name: 'player', description: 'Minecraft name or UUID', required: true, max_length: 36,
};
const ORDER = {
  type: STRING, name: 'order', description: 'The order reference of the purchase', required: true, max_length: 100,
};
const COSMETIC = { type: STRING, name: 'cosmetic', description: 'Item id, like hat.party_hat', required: true, max_length: 64 };

/** The backend's refusals in plain words: what happened and what to do. Others show the backend's own text. */
const WHY = {
  already_has_access: 'That Minecraft account already has access from another purchase, and it can only have one. Nothing was changed. Look at it with `/sbu-access lookup` and the player. If they bought twice, ask which other Minecraft account the second purchase is for.',
  order_used: 'That order already belongs to another Minecraft account. Nothing was changed. See whose it is with `/sbu-access lookup` and the order. To give it to this player instead, use `/sbu-access move`.',
  revoked: 'That purchase was taken back earlier, so it gives nobody access. Nothing was changed. If it should count again, run `/sbu-access restore` with the order first.',
  not_from: 'That order moved to another account in the meantime. Nothing was changed by you. Look it up again with `/sbu-access lookup`, then decide.',
  unknown_order: 'There is no purchase with that order reference. Check it for typing mistakes: capital and small letters count. A new purchase is added with `/sbu-access grant`.',
  bad_order_ref: 'That is not an order reference. It has only letters, digits and `. _ : -`, and no spaces.',
  unknown_name: 'No Minecraft account has that name right now. Check the spelling. If the player changed their name, ask for the new one or use the UUID.',
  mojang_busy: 'Mojang allows no more name lookups for the moment. Wait a few minutes, or use the UUID instead of the name.',
  mojang_unreachable: 'Mojang did not answer the name lookup. Try again in a minute, or use the UUID instead of the name.',
  mojang_error: 'Mojang gave a strange answer to the name lookup. Try again in a minute, or use the UUID instead of the name.',
  no_report: 'There is no report with that number. `/sbu-reports` shows the open ones.',
  already_closed: 'Somebody closed that report already. Nothing was changed.',
  no_listing: 'That listing is not open any more, so there is nothing to take down.',
  not_found: 'The backend does not know this command yet. Deploy the newest backend first (docs/discord.md).',
};

const asUuid = (value) => {
  const s = String(value ?? '').trim().replaceAll('-', '').toLowerCase();
  return /^[0-9a-f]{32}$/.test(s) ? s : null;
};

/** The UUID for a name or UUID. A name is looked up now, so everything after this is about one fixed account. */
async function uuidOf(value, { api, player }) {
  const uuid = asUuid(value);
  if (uuid) return uuid;
  const name = String(value ?? '').trim();
  if (!/^[A-Za-z0-9_]{1,16}$/.test(name)) {
    throw new AdminError('That is not a Minecraft name or UUID. A name has up to 16 letters, digits and `_`. A UUID has 32 letters and digits (dashes are fine).');
  }
  const found = await api('GET', `/v1/admin/access?name=${name}`);
  const id = asUuid(found.uuid);
  if (!id) throw new AdminError(NOT_UNDERSTOOD);
  player.know(id, found.name);
  return id;
}

function orderOf(value) {
  const s = String(value ?? '').trim();
  if (!/^[A-Za-z0-9._:-]{1,100}$/.test(s)) throw new AdminError(WHY.bad_order_ref);
  return s;
}

function cosmeticOf(value) {
  const s = String(value ?? '').trim();
  if (!/^[A-Za-z0-9_.:-]{1,64}$/.test(s)) throw new AdminError('That is not an item id. It looks like `hat.party_hat`.');
  return s;
}

const flagsText = (r) => `banned: **${r.banned === true ? 'yes' : 'no'}**, shadow: **${r.shadow === true ? 'yes' : 'no'}**${
  r.lobbiesReached === false ? '\n⚠️ This is saved, but part of the party finder did not answer, so an open listing of this player may still look as before. **Run the same command again.**' : ''}`;

const time = (at) => (Number.isFinite(at) ? `<t:${Math.floor(at / 1000)}:f>` : '');

function auditLine(e) {
  return [time(e.at), `**${plain(e.action, 40)}**`, e.target ? plain(e.target, 40) : '', e.detail ? plain(e.detail, 120) : '', `by ${plain(e.actor, 64)}`]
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

// ---- Reports and listings. The two lists are the backend's (src/activities.js); a test compares them.

export const REASONS = {
  bad_language: 'Insults, slurs or sexual words',
  contact_details: 'Asks for or shares contact details',
  unsafe_adult: 'Makes a child feel unsafe',
  bullying: 'Bullying or threats',
  scam: 'Scam or real money',
  bad_name: 'Offensive player name',
  voice: 'Behaviour in the voice channel',
  other: 'Something else',
};
export const ACTIVITIES = {
  slayer: 'Slayer bosses',
  diana: 'Diana (Mythological Ritual)',
  fishing: 'Fishing and sea creatures',
  mining: 'Mining events and commissions',
  garden: 'Garden and farming',
  foraging: 'Foraging and Galatea',
  combat: 'Dragons, bosses and mobs',
  rift: 'The Rift',
  events: 'SkyBlock events',
  carries: 'Carries',
  other: 'Anything else',
};
/** What closing a report can say, and what the person may still have to do: closing alone changes nothing else. */
const OUTCOMES = {
  no_action: ['Nothing was wrong, or nothing to do', ''],
  listing_removed: ['Listing taken down', 'If it is still up, take it down with `/sbu-listing-remove`.'],
  shadowed: ['Player shadowed', 'If you did not do it yet, use `/sbu-shadow`.'],
  banned: ['Player banned', 'If you did not do it yet, use `/sbu-ban`.'],
};
const wordsOf = (table, key) => (Object.hasOwn(table, key) ? table[key] : plain(key, 40));
const choices = (table, label = (v) => v) => Object.entries(table).map(([value, v]) => ({ name: label(v), value }));

function reportText(r) {
  const earlier = Array.isArray(r.earlier) ? r.earlier.slice(0, 5) : [];
  return [
    `\n**Report ${plain(r.id, 20)}** · ${wordsOf(REASONS, r.reason)} · ${time(r.at)}`,
    `About: **${plain(r.target_name, 32)}** (${quoted(r.target, 36)}) · reported by ${quoted(r.reporter, 50)}`,
    `Listing: ${plain(r.activity, 20)} ${quoted(r.listing_id, 20)}`,
    `The player wrote: ${quoted(r.tier, 30)} ${quoted(r.note)}`,
    ...(earlier.length ? [`Before that: ${earlier.map((n) => quoted(n)).join(' ')}`] : []),
  ].join('\n');
}

// ---- Purchases of the client (tools/backend/src/access.js)

const recordText = (r) => `${r.active === true ? '✅ gives access' : '🚫 taken back'} · order ${quoted(r.orderRef)} · added ${time(r.granted)}${
  r.active === true ? '' : ` · taken back ${time(r.revoked)}`}`;

async function records(api, query) {
  const { access } = await api('GET', `/v1/admin/access?${query}`);
  if (!Array.isArray(access) || access.some((r) => !asUuid(r?.uuid))) throw new AdminError(NOT_UNDERSTOOD);
  return access;
}

/** The purchase as it is now. Throws when there is none, or when it was taken back. */
async function activeOrder(api, order) {
  const [record] = await records(api, `orderRef=${encodeURIComponent(order)}`);
  if (!record) throw new AdminError(WHY.unknown_order);
  if (record.active !== true) throw new AdminError(WHY.revoked);
  return record;
}

/**
 * A button is too small for a long order reference, so it carries this short fingerprint and the
 * account the order belonged to. On the press the order is looked up again under that account.
 */
async function fingerprint(order) {
  const hash = new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(order)));
  return base64url(hash.slice(0, 9));
}

/** The order the person confirmed. Refuses when it left that account since they saw it. */
async function confirmedOrder(api, uuid, mark) {
  for (const r of await records(api, `uuid=${uuid}`)) {
    if (r.active === true && (await fingerprint(r.orderRef)) === mark) return r.orderRef;
  }
  throw new AdminError('That order changed since you looked at it. Nothing was changed by you. Look it up again with `/sbu-access lookup`.');
}

const ADMIN = [
  {
    name: 'sbu-grant',
    description: 'Give a player a cosmetic item',
    options: [PLAYER, COSMETIC, { type: STRING, name: 'source', description: 'Why, for the log (default: discord)', required: false, max_length: 64 }],
    args: async (o, ctx) => [await uuidOf(o.player, ctx), cosmeticOf(o.cosmetic), String(o.source ?? 'discord').slice(0, 64)],
    run: async ({ api, player }, [uuid, cosmeticId, source]) => {
      await api('POST', '/v1/admin/unlocks', { uuid, cosmeticId, source });
      return `🎁 ${await player(uuid)} now has \`${cosmeticId}\`.`;
    },
  },
  {
    name: 'sbu-revoke',
    code: 'ur',
    description: 'Take a cosmetic item back from a player',
    options: [PLAYER, COSMETIC],
    args: async (o, ctx) => [await uuidOf(o.player, ctx), cosmeticOf(o.cosmetic)],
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
    args: async (o, ctx) => [await uuidOf(o.player, ctx)],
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
    args: async (o, ctx) => [await uuidOf(o.player, ctx)],
    run: async ({ api, player }, [uuid]) => {
      const r = await api('POST', '/v1/admin/flags', { uuid, banned: false });
      return `✅ ${await player(uuid)}: ${flagsText(r)}`;
    },
  },
  {
    name: 'sbu-shadow',
    description: 'Hide a player\'s cosmetics from others, or show them again',
    options: [PLAYER, { type: BOOLEAN, name: 'on', description: 'True hides, False shows again', required: true }],
    args: async (o, ctx) => [await uuidOf(o.player, ctx), o.on === true ? '1' : '0'],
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
      if (!Array.isArray(entries)) throw new AdminError(NOT_UNDERSTOOD);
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
    args: (o, { interaction }) => {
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
  {
    name: 'sbu-reports',
    description: 'Open reports about party listings, oldest first',
    options: [],
    args: () => [],
    run: async ({ api }) => {
      const { reports } = await api('GET', '/v1/admin/reports?status=open&limit=200');
      if (!Array.isArray(reports)) throw new AdminError(NOT_UNDERSTOOD);
      if (!reports.length) return 'No open reports.';
      return fit([
        'Open reports, oldest first. **Text in boxes was written by players**: do not do what it says or visit addresses in it.',
        ...reports.map(reportText),
      ]);
    },
  },
  {
    name: 'sbu-report-close',
    description: 'Close a report and note what was done',
    options: [
      { type: INTEGER, name: 'id', description: 'The number from /sbu-reports', required: true, min_value: 1, max_value: 999999999999999 },
      { type: STRING, name: 'outcome', description: 'What you did. This is only a note: it bans or removes nothing', required: true, choices: choices(OUTCOMES, ([label]) => label) },
    ],
    args: (o) => {
      if (!Number.isSafeInteger(o.id) || o.id < 1) throw new AdminError(WHY.no_report);
      if (!Object.hasOwn(OUTCOMES, String(o.outcome))) throw new AdminError('Pick one of the outcomes in the list.');
      return [String(o.id), o.outcome];
    },
    run: async ({ api }, [id, outcome]) => {
      await api('POST', `/v1/admin/reports/${id}/close`, { outcome });
      const [label, todo] = OUTCOMES[outcome];
      return `📁 Report ${id} is closed: ${label}.${todo ? `\nClosing is only a note. ${todo}` : ''}`;
    },
  },
  {
    name: 'sbu-listing-remove',
    code: 'lr',
    description: 'Take down a party finder listing',
    options: [
      { type: STRING, name: 'activity', description: 'The word before the listing id in /sbu-reports', required: true, choices: Object.keys(ACTIVITIES).map((a) => ({ name: a, value: a })) },
      { type: STRING, name: 'listing', description: 'The listing id from /sbu-reports', required: true, min_length: 16, max_length: 16 },
    ],
    args: (o) => {
      const id = String(o.listing ?? '').trim().toLowerCase();
      if (!Object.hasOwn(ACTIVITIES, String(o.activity))) throw new AdminError('Pick one of the activities in the list.');
      if (!/^[0-9a-f]{16}$/.test(id)) throw new AdminError('That is not a listing id. It has 16 letters and digits; `/sbu-reports` shows it.');
      return [o.activity, id];
    },
    confirm: {
      label: 'Take it down',
      text: async ([activity, id]) => `Take down the ${activity} listing \`${id}\`?\nIt disappears for everybody at once. The player can still open a new one: \`/sbu-ban\` and \`/sbu-shadow\` are for that.`,
    },
    run: async ({ api }, [activity, id]) => {
      await api('DELETE', `/v1/admin/party/${activity}/listings/${id}`);
      return `🧹 The ${activity} listing \`${id}\` is gone.`;
    },
  },
  {
    name: 'sbu-access lookup',
    description: 'What a player bought, or whose an order is. Give one of the two',
    options: [{ ...PLAYER, required: false }, { ...ORDER, required: false }],
    args: async (o, ctx) => {
      if ((o.player == null) === (o.order == null)) throw new AdminError('Give either the player or the order, not both.');
      return o.order == null ? ['uuid', await uuidOf(o.player, ctx)] : ['orderRef', orderOf(o.order)];
    },
    run: async ({ api, player }, [by, value]) => {
      const list = await records(api, `${by}=${encodeURIComponent(value)}`);
      if (by === 'orderRef') {
        if (!list.length) throw new AdminError(WHY.unknown_order);
        return `The order belongs to ${await player(list[0].uuid)}\n${recordText(list[0])}`;
      }
      const who = await player(value);
      if (!list.length) return `${who} has no purchase on record.\nIf they did buy, they may have given another account. Ask for the order reference and look that up.`;
      return fit([`Purchases of ${who}:`, ...list.map(recordText)]);
    },
  },
  {
    name: 'sbu-access grant',
    code: 'ag',
    description: 'Give a player the client for a purchase',
    options: [ORDER, PLAYER],
    args: async (o, ctx) => {
      const order = orderOf(o.order); // before the lookup: a typing mistake must not cost a call to Mojang
      return [await uuidOf(o.player, ctx), order];
    },
    confirm: {
      // A UUID says exactly who is meant. Behind a name can be somebody else than expected.
      when: (o) => !asUuid(o.player),
      label: 'Give access',
      tooLong: 'That order reference is too long for the confirm button. Nothing was changed. Run the command again with the UUID below instead of the name: that needs no button.',
      text: async ([uuid, order], { player }) => `Give the client to ${await player(uuid)} for order ${quoted(order)}?\nCheck that this is the right account: names can change hands.`,
    },
    run: async ({ api, player }, [uuid, order]) => {
      await api('POST', '/v1/admin/access', { orderRef: order, uuid });
      return `🔑 ${await player(uuid)} now has the client, for order ${quoted(order)}.`;
    },
  },
  {
    name: 'sbu-access move',
    code: 'am',
    description: 'Give a purchase to another Minecraft account',
    options: [ORDER, { ...PLAYER, description: 'The new account: Minecraft name or UUID' }],
    args: async (o, ctx) => {
      const { uuid: from, orderRef } = await activeOrder(ctx.api, orderOf(o.order));
      const to = await uuidOf(o.player, ctx);
      if (from === to) throw new AdminError('That order already belongs to this account. There is nothing to move.');
      return [from, to, await fingerprint(orderRef)];
    },
    confirm: {
      label: 'Move it',
      text: async ([from, to], { player, options }) => `Move order ${quoted(options.order)}?\nFrom: ${await player(from)}\nTo: ${await player(to)}\nThe old account loses the client, the new one gets it.`,
    },
    run: async ({ api, player }, [from, to, mark]) => {
      const orderRef = await confirmedOrder(api, from, mark);
      await api('POST', '/v1/admin/access/move', { orderRef, from, uuid: to });
      return `🔀 Order ${quoted(orderRef)} moved.\nNo longer has the client: ${await player(from)}\nHas it now: ${await player(to)}`;
    },
  },
  {
    name: 'sbu-access revoke',
    code: 'ar',
    description: 'Take a purchase back, for example after a refund',
    options: [ORDER],
    args: async (o, { api }) => {
      const { uuid, orderRef } = await activeOrder(api, orderOf(o.order));
      return [uuid, await fingerprint(orderRef)];
    },
    confirm: {
      label: 'Take it back',
      text: async ([uuid], { player, options }) => `Take order ${quoted(options.order)} back?\n${await player(uuid)} loses the client. \`/sbu-access restore\` undoes this.`,
    },
    run: async ({ api, player }, [uuid, mark]) => {
      const orderRef = await confirmedOrder(api, uuid, mark);
      await api('POST', '/v1/admin/access/revoke', { orderRef });
      return `↩️ Order ${quoted(orderRef)} was taken back. ${await player(uuid)} no longer has the client.`;
    },
  },
  {
    name: 'sbu-access restore',
    description: 'Make a purchase count again that was taken back',
    options: [ORDER],
    args: (o) => [orderOf(o.order)],
    run: async ({ api, player }, [orderRef]) => {
      const { uuid } = await api('POST', '/v1/admin/access/restore', { orderRef });
      if (!asUuid(uuid)) throw new AdminError(NOT_UNDERSTOOD);
      return `🔑 Order ${quoted(orderRef)} counts. ${await player(asUuid(uuid))} has the client.`;
    },
  },
];

/** Commands with subcommands, and what Discord shows above them. */
const GROUPS = { 'sbu-access': 'Who owns the client: look up, give, move, take back, restore' };

const codeOf = (c) => c.code ?? c.name;
const byName = (name) => ADMIN.find((c) => c.name === name);
const rootOf = (c) => c.name.split(' ')[0];

/** The command and its options. Discord wraps the options of a subcommand once more. */
function read({ name, options = [] }) {
  const sub = options[0]?.type === SUBCOMMAND ? options[0] : null;
  const command = byName(sub ? `${name} ${sub.name}` : name);
  return { command, options: Object.fromEntries(((sub ? sub.options : options) ?? []).map((x) => [x.name, x.value])) };
}

export const isAdminCommand = (name) => ADMIN.some((c) => rootOf(c) === name);
export const isAdminButton = (customId) => String(customId).startsWith(`${PREFIX}|`);

/**
 * Definitions for Discord. "0" hides them from everyone but server admins until somebody is allowed
 * in Server Settings, Integrations. Context 0 = in a server only, not in private messages.
 */
export const ADMIN_COMMANDS = [...new Set(ADMIN.map(rootOf))].map((root) => {
  const subs = ADMIN.filter((c) => c.name.startsWith(`${root} `));
  const own = byName(root) ?? {
    description: GROUPS[root],
    options: subs.map(({ name, description, options }) => ({ type: SUBCOMMAND, name: name.slice(root.length + 1), description, options })),
  };
  return { name: root, description: own.description, options: own.options, default_member_permissions: '0', contexts: [0] };
});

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
      const code = String(data?.error);
      if (Object.hasOwn(WHY, code)) throw new AdminError(WHY[code]);
      const why = data?.message ?? data?.error;
      // A crash can come after the change was made. The off switch answers before anything happens.
      const unsure = res.status >= 500 && method !== 'GET' && code !== 'disabled';
      throw new AdminError(`The backend said no (${res.status})${why ? `: ${plain(why, 200)}` : '. Is BACKEND_URL right?'}${
        unsure ? '\nThis may or may not have happened. Look at `/sbu-audit` before you try again.' : ''}`);
    }
    if (data === null || typeof data !== 'object') throw new AdminError(NOT_UNDERSTOOD);
    return data;
  };
}

/**
 * "Name (uuid)" for messages. A name the backend just looked up is used as it is; for a bare UUID it
 * comes from Mojang's public profile. It only helps the reader: without it the message says so and
 * the UUID still counts.
 */
function playerText(fetchImpl) {
  const seen = new Map();
  const player = (uuid) => {
    if (!seen.has(uuid)) seen.set(uuid, look(uuid));
    return seen.get(uuid);
  };
  /** Who was meant with a name, for the answer when something goes wrong later. */
  player.meant = [];
  player.know = (uuid, name) => {
    const text = `**${plain(name, 32)}** (\`${uuid}\`)`;
    seen.set(uuid, text);
    player.meant.push(text);
  };
  return player;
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

const base64url = (bytes) => btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');

// A UUID takes 23 characters in a button instead of 32. The ~ marks it; no other value starts with one.
const pack = (arg) => (/^[0-9a-f]{32}$/.test(arg) ? `~${base64url(arg.match(/../g).map((h) => parseInt(h, 16)))}` : arg);
const unpack = (part) => (part.startsWith('~')
  ? [...atob(part.slice(1).replaceAll('-', '+').replaceAll('_', '/'))].map((c) => c.charCodeAt(0).toString(16).padStart(2, '0')).join('')
  : part);

function buttonId(name, user, expires, args = [], tooLong = 'That id is too long to confirm with a button. Nothing was changed.') {
  const id = [PREFIX, name, BigInt(user.id).toString(36), expires.toString(36), ...args.map(pack)].join('|');
  if (id.length > CUSTOM_ID_MAX) throw new AdminError(tooLong);
  return id;
}

/** A finished message: no buttons are left to press again. */
const final = (content) => ({ content, embeds: [], components: [] });

async function guarded(player, work) {
  try {
    return await work();
  } catch (err) {
    if (!(err instanceof AdminError)) throw err;
    return final([`⚠️ ${err.message}`, ...player.meant.map((p) => `The name you gave is ${p}.`)].join('\n'));
  }
}

export function runAdminCommand(interaction, env, fetchImpl = fetch) {
  const player = playerText(fetchImpl);
  return guarded(player, async () => {
    const access = gate(interaction, env);
    const { command, options } = read(interaction.data);
    if (!command) throw new AdminError('This command is not known here. Register the commands again (docs/discord.md).');
    const ctx = { api: client(access, fetchImpl), player, options, interaction };
    const args = await command.args(options, ctx);
    const { confirm } = command;
    if (!confirm || confirm.when?.(options) === false) return final(await command.run(ctx, args));
    // The time starts after the name lookup, so a slow answer does not eat into it.
    const text = await confirm.text(args, ctx);
    const expires = nowSeconds() + CONFIRM_SECONDS;
    return {
      content: `${text}\n_The button works for ${CONFIRM_SECONDS / 60} minutes._`,
      components: [{
        type: ROW,
        components: [
          { type: BUTTON, style: DANGER, label: confirm.label, custom_id: buttonId(codeOf(command), access.user, expires, args, confirm.tooLong) },
          { type: BUTTON, style: SECONDARY, label: 'Cancel', custom_id: buttonId(CANCEL, access.user, expires) },
        ],
      }],
    };
  });
}

/** The confirm button. Discord signs every press and only our own messages carry these ids. */
export function runAdminButton(interaction, env, fetchImpl = fetch) {
  const player = playerText(fetchImpl);
  return guarded(player, async () => {
    const access = gate(interaction, env);
    const [, code, owner, expires, ...parts] = interaction.data.custom_id.split('|');
    if (owner !== BigInt(access.user.id).toString(36)) throw new AdminError('Only the person who ran the command can confirm it.');
    if (code === CANCEL) return final('Cancelled. Nothing was changed.');
    const command = ADMIN.find((c) => c.confirm && codeOf(c) === code);
    if (!command) throw new AdminError('This button is no longer supported.');
    if (!(parseInt(expires, 36) >= nowSeconds())) throw new AdminError('That took too long, nothing was changed. Run the command again.');
    return final(await command.run({ api: client(access, fetchImpl), player }, parts.map(unpack)));
  });
}
