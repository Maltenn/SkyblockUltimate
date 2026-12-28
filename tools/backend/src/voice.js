// Fixed pool of Discord voice channels for the party finder (decision 6.4, docs/backend.md §7).
// Marc creates "Party 1" to "Party N" in Discord and registers them with PUT /v1/admin/voice-channels.
// A listing with voice leases a free channel for as long as it would be open. The channel stays the party's for
// that time, also when the listing closes early because the party is full. After it, the cron looks who is still
// inside (gateway.js; Marc, 2026-12-28): a party that talks keeps its channel, an empty channel goes back to the pool,
// and where nobody talks on two looks in a row, whoever is left is moved to the server's AFK channel first.
//
// Discord does not say who speaks or who is away from the keyboard. "Talking" here means: at least two people who are
// not deafened. People who fall asleep in a call are moved by Discord itself, when the server has an inactive channel.

import { lookInside } from './gateway.js';

const DISCORD_API = 'https://discord.com/api/v10';
/** An invite this close to its end is replaced when somebody needs it. */
const RENEW_MS = 5 * 60 * 1000;
/** After Discord failed, wait this long before the next try for the same listing. */
const RETRY_MS = 60 * 1000;
/** How long one caller has to make a new invite before another one may try. */
const RENEWING_MS = 15 * 1000;
/** People the cron moves in one run; each is a call to Discord. The others wait for the next run. */
const MOVES_PER_RUN = 20;
/** Invites the cron deletes in one run; the rest end by themselves within the hour. */
const REVOKES_PER_RUN = 10;

/**
 * Leases a channel to a listing: the one the same leader's `previous` listing still holds, since their party may sit
 * in it, or else the one that was free the longest. Returns {channelId, name, invite} or null when all are taken.
 */
export async function lease(env, listingId, maxUses, until, previous = null) {
  const t = Date.now();
  // `invite` is still the one of the listing before, so it can be deleted below.
  const take = (where, value) => env.DB.prepare(
    `UPDATE voice_channels SET listing_id = ?1, leased_until = ?2, quiet = 0 WHERE ${where} RETURNING channel_id, name, invite, invite_expires`,
  ).bind(listingId, until, ...value).first();
  const row = (previous && (await take('listing_id = ?3', [previous])))
    ?? (await take(`channel_id = (SELECT channel_id FROM voice_channels WHERE listing_id IS NULL ORDER BY COALESCE(released_at, 0), name LIMIT 1)`, []));
  if (!row) return null;
  // Both at once: the player waits for this, and Discord can take seconds.
  const [code] = await Promise.all([
    newInvite(env, row.channel_id, listingId, maxUses, until),
    row.invite && row.invite_expires > t ? revoke(env, row.invite) : null,
  ]);
  return answer(row, code);
}

/** Keeps the lease for a renewed listing. Does nothing when the channel is no longer this listing's. */
export async function renew(env, listingId, until) {
  await env.DB.prepare('UPDATE voice_channels SET leased_until = ?2, quiet = 0 WHERE listing_id = ?1').bind(listingId, until).run();
}

/**
 * The channel a listing holds, with an invite that still works: an invite lasts as long as the listing did
 * when it was made, and a renewed listing lives longer. Null when the listing holds no channel.
 */
export async function current(env, listingId, maxUses, until) {
  const row = await env.DB.prepare('SELECT channel_id, name, invite, invite_expires FROM voice_channels WHERE listing_id = ?1')
    .bind(listingId)
    .first();
  if (!row) return null;
  if (!env.DISCORD_BOT_TOKEN || (row.invite_expires ?? 0) - Date.now() > RENEW_MS) return answer(row, row.invite);
  // Only one of several callers makes the new invite: just one can be noted, and deleted when the party ends.
  const { meta } = await env.DB.prepare('UPDATE voice_channels SET invite_expires = ?3 WHERE listing_id = ?1 AND invite_expires IS ?2')
    .bind(listingId, row.invite_expires, Date.now() + RENEW_MS + RENEWING_MS)
    .run();
  if (meta.changes === 0) return answer(row, row.invite);
  return answer(row, await newInvite(env, row.channel_id, listingId, maxUses, until));
}

/**
 * Ends a lease before its time: after a ban, or when the listing never opened. The invite stops working at once; the
 * next cron run frees the channel once nobody talks in it.
 */
export async function end(env, listingId) {
  const t = Date.now();
  // One batch is one transaction: the invite read is the one removed.
  const [held] = await env.DB.batch([
    env.DB.prepare('SELECT invite FROM voice_channels WHERE listing_id = ?1 AND invite IS NOT NULL AND invite_expires > ?2').bind(listingId, t),
    env.DB.prepare('UPDATE voice_channels SET leased_until = ?2, invite = NULL, invite_expires = NULL WHERE listing_id = ?1').bind(listingId, t),
  ]);
  for (const { invite } of held.results) await revoke(env, invite);
}

/** The cron: frees the channels whose time is over, unless people are talking in them. */
export async function releaseExpired(env) {
  const { results: due } = await env.DB.prepare(
    'SELECT channel_id, listing_id, quiet, invite, invite_expires FROM voice_channels WHERE listing_id IS NOT NULL AND leased_until <= ?1',
  ).bind(Date.now()).all();
  if (due.length === 0) return;
  // When Discord does not answer, this throws: the channels stay taken until a later run knows who is in them.
  const { rooms, complete } = env.DISCORD_BOT_TOKEN
    ? await lookInside(env.DISCORD_BOT_TOKEN, due.map((row) => row.channel_id))
    : { rooms: new Map(), complete: true };
  let moves = MOVES_PER_RUN;
  let revokes = REVOKES_PER_RUN;
  for (const row of due) {
    const room = rooms.get(row.channel_id);
    if (!room && !complete) continue;
    const people = room?.people ?? [];
    const talking = people.filter((p) => !p.deaf).length >= 2;
    if (talking || (people.length > 0 && !row.quiet)) {
      await note(env, row, talking ? 0 : 1);
      continue;
    }
    if (people.length > moves) continue;
    moves -= people.length;
    if (!(await emptyRoom(env, room, people))) continue;
    if ((await free(env, row)) && row.invite && row.invite_expires > Date.now() && revokes-- > 0) await revoke(env, row.invite);
  }
}

/** The leader may have opened a new listing with the same channel meanwhile, so each change names the lease it means. */
const SAME_LEASE = 'channel_id = ?1 AND listing_id = ?2 AND leased_until <= ?3';

const note = (env, row, quiet) => (row.quiet === quiet ? null : env.DB.prepare(`UPDATE voice_channels SET quiet = ?4 WHERE ${SAME_LEASE}`)
  .bind(row.channel_id, row.listing_id, Date.now(), quiet).run());

async function free(env, row) {
  const { meta } = await env.DB.prepare(
    `UPDATE voice_channels SET released_at = ?3, listing_id = NULL, leased_until = NULL, invite = NULL, invite_expires = NULL, quiet = 0
     WHERE ${SAME_LEASE}`,
  ).bind(row.channel_id, row.listing_id, Date.now()).run();
  return meta.changes > 0;
}

/**
 * Moves everybody to the server's AFK channel, or out of voice when it has none. False when somebody could not be
 * moved: the next party must not find a stranger in its channel, so it stays taken.
 */
async function emptyRoom(env, room, people) {
  for (const { id } of people) {
    const res = await fetch(`${DISCORD_API}/guilds/${room.guild}/members/${id}`, {
      method: 'PATCH',
      headers: { authorization: `Bot ${env.DISCORD_BOT_TOKEN}`, 'content-type': 'application/json' },
      body: JSON.stringify({ channel_id: room.afk }),
      signal: AbortSignal.timeout(5000),
    });
    // 400: they left voice since we looked. 403: the bot lacks "Move Members" or "Connect" (README, step 7).
    if (!res.ok && res.status !== 400) {
      console.error('could not empty a voice channel, Discord answered', res.status);
      return false;
    }
  }
  return true;
}

const answer = (row, code) => ({ channelId: row.channel_id, name: row.name, invite: code ? `https://discord.gg/${code}` : null });

/** Makes an invite and notes it beside the lease. Returns its code, or null when Discord gave none. */
async function newInvite(env, channelId, listingId, maxUses, until) {
  const t = Date.now();
  const seconds = Math.min(Math.max(Math.ceil((until - t) / 1000), 60), 3600);
  const code = await createInvite(env, channelId, maxUses, seconds);
  const expires = code ? t + seconds * 1000 : t + RENEW_MS + RETRY_MS;
  const { meta } = await env.DB.prepare('UPDATE voice_channels SET invite = ?3, invite_expires = ?4 WHERE channel_id = ?1 AND listing_id = ?2')
    .bind(channelId, listingId, code, expires)
    .run();
  if (code && meta.changes === 0) {
    // The listing ended while Discord was answering.
    await revoke(env, code);
    return null;
  }
  return code;
}

/**
 * A unique, short-lived invite (max_uses = party size). Without DISCORD_BOT_TOKEN, or when Discord
 * fails, there is no invite and the mod shows the channel name only.
 */
async function createInvite(env, channelId, maxUses, maxAgeSeconds) {
  if (!env.DISCORD_BOT_TOKEN) return null;
  try {
    const res = await fetch(`${DISCORD_API}/channels/${channelId}/invites`, {
      method: 'POST',
      headers: { authorization: `Bot ${env.DISCORD_BOT_TOKEN}`, 'content-type': 'application/json' },
      body: JSON.stringify({ max_age: maxAgeSeconds, max_uses: maxUses, unique: true }),
      signal: AbortSignal.timeout(5000),
    });
    if (!res.ok) return null;
    const { code } = await res.json();
    return typeof code === 'string' && /^[A-Za-z0-9-]{1,64}$/.test(code) ? code : null;
  } catch {
    return null;
  }
}

/** Deletes an invite. Needs "Manage Channels" on the voice channels; without it the invite ends by age. */
async function revoke(env, code) {
  if (!env.DISCORD_BOT_TOKEN) return;
  try {
    await fetch(`${DISCORD_API}/invites/${code}`, {
      method: 'DELETE',
      headers: { authorization: `Bot ${env.DISCORD_BOT_TOKEN}` },
      signal: AbortSignal.timeout(5000),
    });
  } catch {
    // It ends by itself within the hour.
  }
}
