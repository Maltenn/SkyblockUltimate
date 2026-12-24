// Fixed pool of Discord voice channels for the party finder (decision 6.4, docs/backend.md §7).
// Marc creates "Party 1" to "Party N" in Discord and registers them with PUT /v1/admin/voice-channels.
// A listing with voice leases a free channel until it expires; the cron frees leases that ran out.

const DISCORD_API = 'https://discord.com/api/v10';

/** Leases a free channel to a listing. Returns {channelId, name, invite, until} or null when the pool is empty. */
export async function lease(env, listingId, maxUses, until) {
  const t = Date.now();
  const row = await env.DB.prepare(
    `UPDATE voice_channels SET listing_id = ?1, leased_until = ?2
     WHERE channel_id = (
       SELECT channel_id FROM voice_channels WHERE listing_id IS NULL OR leased_until <= ?3
       ORDER BY name LIMIT 1)
     RETURNING channel_id, name`,
  )
    .bind(listingId, until, t)
    .first();
  if (!row) return null;
  const invite = await createInvite(env, row.channel_id, maxUses, Math.ceil((until - t) / 1000));
  return { channelId: row.channel_id, name: row.name, invite, until };
}

export async function renew(env, listingId, until) {
  await env.DB.prepare('UPDATE voice_channels SET leased_until = ?2 WHERE listing_id = ?1').bind(listingId, until).run();
}

export async function release(env, listingId) {
  await env.DB.prepare('UPDATE voice_channels SET listing_id = NULL, leased_until = NULL WHERE listing_id = ?1')
    .bind(listingId)
    .run();
}

export async function releaseExpired(env) {
  await env.DB.prepare('UPDATE voice_channels SET listing_id = NULL, leased_until = NULL WHERE leased_until <= ?1')
    .bind(Date.now())
    .run();
}

/**
 * A unique, short-lived invite (max_uses = party size). Without DISCORD_BOT_TOKEN, or when Discord
 * fails, there is no invite and the mod shows the channel name only.
 */
export async function createInvite(env, channelId, maxUses, maxAgeSeconds) {
  if (!env.DISCORD_BOT_TOKEN) return null;
  try {
    const res = await fetch(`${DISCORD_API}/channels/${channelId}/invites`, {
      method: 'POST',
      headers: { authorization: `Bot ${env.DISCORD_BOT_TOKEN}`, 'content-type': 'application/json' },
      body: JSON.stringify({ max_age: Math.min(Math.max(maxAgeSeconds, 60), 3600), max_uses: maxUses, unique: true }),
    });
    if (!res.ok) return null;
    const { code } = await res.json();
    return typeof code === 'string' ? `https://discord.gg/${code}` : null;
  } catch {
    return null;
  }
}
