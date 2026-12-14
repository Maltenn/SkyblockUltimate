// Cosmetics sync (docs/backend.md §6): what the caller owns and wears, and the batched
// "what do these nearby players wear" lookup.

import { requireSession } from './auth.js';
import { COSMETICS, SLOTS, cosmetic } from './catalogue.js';
import { HttpError, json, normalizeUuid, readJson } from './http.js';

/** D1 binds at most 100 parameters per query. */
export const MAX_LOOKUP = 100;

export function catalogue() {
  return json({ slots: SLOTS, cosmetics: COSMETICS }, 200, { 'cache-control': 'public, max-age=300' });
}

/** GET /v1/cosmetics/mine */
export async function mine(request, env) {
  const account = await requireSession(request, env);
  const [unlocks, equipped] = await env.DB.batch([
    env.DB.prepare('SELECT cosmetic_id, source, at FROM unlocks WHERE uuid = ?1').bind(account.uuid),
    env.DB.prepare('SELECT slot, cosmetic_id FROM equipped WHERE uuid = ?1').bind(account.uuid),
  ]);
  const owned = new Set([
    ...COSMETICS.filter((c) => c.unlock === 'free').map((c) => c.id),
    ...unlocks.results.map((u) => u.cosmetic_id),
  ]);
  return json({
    owned: [...owned].sort(),
    unlocks: unlocks.results,
    equipped: Object.fromEntries(equipped.results.map((e) => [e.slot, e.cosmetic_id])),
  });
}

/** PUT /v1/cosmetics/equipped {slot, cosmeticId | null}: wear something owned, or clear a slot. */
export async function equip(request, env) {
  const account = await requireSession(request, env);
  const { slot, cosmeticId } = await readJson(request);
  if (!SLOTS.includes(slot)) throw new HttpError(400, 'bad_slot');
  if (cosmeticId === null) {
    await env.DB.prepare('DELETE FROM equipped WHERE uuid = ?1 AND slot = ?2').bind(account.uuid, slot).run();
    return json({ slot, cosmeticId: null });
  }
  const item = cosmetic(cosmeticId);
  if (!item) throw new HttpError(404, 'unknown_cosmetic');
  if (item.slot !== slot) throw new HttpError(400, 'wrong_slot');
  if (item.unlock !== 'free') {
    const owned = await env.DB.prepare('SELECT 1 AS x FROM unlocks WHERE uuid = ?1 AND cosmetic_id = ?2')
      .bind(account.uuid, cosmeticId)
      .first();
    if (!owned) throw new HttpError(403, 'not_unlocked');
  }
  await env.DB.prepare(
    `INSERT INTO equipped (uuid, slot, cosmetic_id) VALUES (?1, ?2, ?3)
     ON CONFLICT (uuid, slot) DO UPDATE SET cosmetic_id = excluded.cosmetic_id`,
  )
    .bind(account.uuid, slot, cosmeticId)
    .run();
  return json({ slot, cosmeticId });
}

/**
 * POST /v1/cosmetics/lookup {uuids: [...≤100]} -> {players: {uuid: {slot: id}}}.
 * Only mod users who wear something appear; everyone else is simply absent. Needs a session so
 * the endpoint cannot be scraped anonymously. Banned and shadow-flagged accounts are left out.
 */
export async function lookup(request, env) {
  await requireSession(request, env);
  const { uuids } = await readJson(request);
  if (!Array.isArray(uuids)) throw new HttpError(400, 'bad_request');
  if (uuids.length > MAX_LOOKUP) throw new HttpError(400, 'too_many', `at most ${MAX_LOOKUP} uuids`);
  const wanted = [...new Set(uuids.map(normalizeUuid).filter(Boolean))];
  const players = {};
  if (wanted.length > 0) {
    const marks = wanted.map((_, i) => `?${i + 1}`).join(',');
    const { results } = await env.DB.prepare(
      `SELECT e.uuid, e.slot, e.cosmetic_id FROM equipped e JOIN accounts a ON a.uuid = e.uuid
       WHERE e.uuid IN (${marks}) AND (a.flags & 3) = 0`,
    )
      .bind(...wanted)
      .all();
    for (const r of results) (players[r.uuid] ??= {})[r.slot] = r.cosmetic_id;
  }
  return json({ players }, 200, { 'cache-control': 'private, max-age=60' });
}
