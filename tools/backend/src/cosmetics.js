// Cosmetics sync (docs/backend.md §6): what the caller owns and wears, and the batched
// "what do these nearby players wear" lookup.

import { ACCOUNT_EXISTS, requireAccount } from './accounts.js';
import { requireSession } from './auth.js';
import { COSMETICS, SLOTS, cosmetic } from './catalogue.js';
import { HttpError, json, normalizeUuid, readJson } from './http.js';

/** D1 binds at most 100 parameters per query. */
export const MAX_LOOKUP = 100;

/**
 * Whether a worn item may be shown. The catalogue changes over time: an item can be retired, or a free one can
 * become one that has to be granted, while players still wear it. `owned` is 1 when it was granted.
 */
function showable({ slot, cosmetic_id: id, owned }) {
  const item = cosmetic(id);
  return item !== undefined && item.slot === slot && (item.unlock === 'free' || owned === 1);
}

const WORN = `SELECT e.uuid, e.slot, e.cosmetic_id, u.uuid IS NOT NULL AS owned FROM equipped e
  LEFT JOIN unlocks u ON u.uuid = e.uuid AND u.cosmetic_id = e.cosmetic_id`;

export function catalogue() {
  return json({ slots: SLOTS, cosmetics: COSMETICS }, 200, { 'cache-control': 'public, max-age=300' });
}

/** GET /v1/cosmetics/mine */
export async function mine(request, env) {
  const account = await requireSession(request, env);
  const [unlocks, equipped] = await env.DB.batch([
    env.DB.prepare('SELECT cosmetic_id, source, at FROM unlocks WHERE uuid = ?1').bind(account.uuid),
    env.DB.prepare(`${WORN} WHERE e.uuid = ?1`).bind(account.uuid),
  ]);
  const owned = new Set([
    ...COSMETICS.filter((c) => c.unlock === 'free').map((c) => c.id),
    ...unlocks.results.map((u) => u.cosmetic_id).filter((id) => cosmetic(id)),
  ]);
  return json({
    owned: [...owned].sort(),
    unlocks: unlocks.results,
    equipped: Object.fromEntries(equipped.results.filter(showable).map((e) => [e.slot, e.cosmetic_id])),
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
  // Owning it is part of the insert: checked beforehand, an item taken back in between would stay on.
  const worn = await env.DB.prepare(
    `INSERT INTO equipped (uuid, slot, cosmetic_id) SELECT ?1, ?2, ?3
     WHERE ${ACCOUNT_EXISTS} AND (?4 = 1 OR EXISTS (SELECT 1 FROM unlocks WHERE uuid = ?1 AND cosmetic_id = ?3))
     ON CONFLICT (uuid, slot) DO UPDATE SET cosmetic_id = excluded.cosmetic_id
     RETURNING slot`,
  )
    .bind(account.uuid, slot, cosmeticId, item.unlock === 'free' ? 1 : 0)
    .first();
  if (!worn) {
    await requireAccount(env, account.uuid);
    throw new HttpError(403, 'not_unlocked');
  }
  return json({ slot, cosmeticId });
}

/**
 * POST /v1/cosmetics/lookup {uuids: [...≤100]} -> {players: {uuid: {slot: id}}}.
 * Only mod users who wear something appear; everyone else is simply absent. Needs a session so
 * the endpoint cannot be scraped anonymously. Banned and shadow-flagged accounts are left out, except for
 * the caller: the own shadow flag must not show.
 *
 * Not cached on the server on purpose. Cloudflare's Cache API works per data centre and cannot be cleared
 * everywhere, so a ban or a privacy delete would keep showing; and it would save only D1 reads, the cheapest part
 * of a call. The mod keeps answers for 5 to 10 minutes, which is what saves whole calls.
 */
export async function lookup(request, env) {
  const me = await requireSession(request, env);
  const { uuids } = await readJson(request);
  if (!Array.isArray(uuids)) throw new HttpError(400, 'bad_request');
  if (uuids.length > MAX_LOOKUP) throw new HttpError(400, 'too_many', `at most ${MAX_LOOKUP} uuids`);
  const wanted = [...new Set(uuids.map(normalizeUuid).filter(Boolean))];
  const players = {};
  if (wanted.length > 0) {
    const own = wanted.indexOf(me.uuid) + 1;
    const marks = wanted.map((_, i) => `?${i + 1}`).join(',');
    const { results } = await env.DB.prepare(
      `${WORN} JOIN accounts a ON a.uuid = e.uuid
       WHERE e.uuid IN (${marks}) AND ((a.flags & 3) = 0${own ? ` OR a.uuid = ?${own}` : ''})`,
    )
      .bind(...wanted)
      .all();
    for (const r of results.filter(showable)) (players[r.uuid] ??= {})[r.slot] = r.cosmetic_id;
  }
  return json({ players }, 200, { 'cache-control': 'private, max-age=60' });
}
