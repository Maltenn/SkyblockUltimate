// Fixed pool of Discord voice channels for the party finder (decision 6.4, docs/backend.md §7).
// Marc creates "Party 1" to "Party N" in Discord and registers them with PUT /v1/admin/voice-channels.
// A listing with voice leases a free channel until it expires; the cron frees leases that ran out.
//
// We cannot see who is in a channel. So the invite is deleted when a party ends, and the channel
// that was free the longest is lent next, to give the last party time to leave.

const DISCORD_API = 'https://discord.com/api/v10';
/** An invite this close to its end is replaced when somebody needs it. */
const RENEW_MS = 5 * 60 * 1000;
/** After Discord failed, wait this long before the next try for the same listing. */
const RETRY_MS = 60 * 1000;
/** How long one caller has to make a new invite before another one may try. */
const RENEWING_MS = 15 * 1000;
/** Invites the cron deletes in one run; the rest end by themselves within the hour. */
const REVOKES_PER_RUN = 10;

/** Leases a free channel to a listing. Returns {channelId, name, invite} or null when the pool is empty. */
export async function lease(env, listingId, maxUses, until) {
  const t = Date.now();
  // `invite` is still the one of the party before, so it can be deleted below.
  const row = await env.DB.prepare(
    `UPDATE voice_channels SET listing_id = ?1, leased_until = ?2
     WHERE channel_id = (
       SELECT channel_id FROM voice_channels WHERE listing_id IS NULL OR leased_until <= ?3
       ORDER BY COALESCE(leased_until, released_at, 0), name LIMIT 1)
     RETURNING channel_id, name, invite, invite_expires`,
  )
    .bind(listingId, until, t)
    .first();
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
  await env.DB.prepare('UPDATE voice_channels SET leased_until = ?2 WHERE listing_id = ?1').bind(listingId, until).run();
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

export async function release(env, listingId) {
  // One batch is one transaction: nobody can lease the channel between the two.
  const [held] = await env.DB.batch([
    env.DB.prepare('SELECT invite FROM voice_channels WHERE listing_id = ?1 AND invite IS NOT NULL AND invite_expires > ?2').bind(listingId, Date.now()),
    env.DB.prepare(
      `UPDATE voice_channels SET listing_id = NULL, leased_until = NULL, invite = NULL, invite_expires = NULL, released_at = ?2
       WHERE listing_id = ?1`,
    ).bind(listingId, Date.now()),
  ]);
  for (const { invite } of held.results) await revoke(env, invite);
}

export async function releaseExpired(env) {
  const t = Date.now();
  const [held] = await env.DB.batch([
    env.DB.prepare('SELECT invite FROM voice_channels WHERE leased_until <= ?1 AND invite IS NOT NULL AND invite_expires > ?1 LIMIT ?2').bind(t, REVOKES_PER_RUN),
    env.DB.prepare(
      `UPDATE voice_channels SET released_at = leased_until, listing_id = NULL, leased_until = NULL, invite = NULL, invite_expires = NULL
       WHERE leased_until <= ?1`,
    ).bind(t),
  ]);
  for (const { invite } of held.results) await revoke(env, invite);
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
