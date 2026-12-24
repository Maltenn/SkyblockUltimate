// The caller's account, their SkyBlock profiles, and self-service privacy (docs/backend.md §8).

import { FLAG_BANNED, FLAG_BOARD_OPT_IN, FLAG_SHADOW, requireSession } from './auth.js';
import { HttpError, json, normalizeUuid, now, readJson } from './http.js';
import { forgetEverywhere } from './party.js';

/** More than any real account has; stops a client from filling the table. */
const MAX_PROFILES = 12;
const PURCHASE_KEPT =
  'If you bought the client, deleting your account keeps that purchase record (your UUID, the order reference and its dates), so you do not lose what you paid for.';
const GAME_MODES = new Set(['normal', 'ironman', 'stranded', 'bingo']);

export async function me(request, env) {
  const account = await requireSession(request, env);
  const row = await env.DB.prepare('SELECT created FROM accounts WHERE uuid = ?1').bind(account.uuid).first();
  const { results: profiles } = await env.DB.prepare(
    'SELECT profile_id, cute_name, game_mode, last_seen FROM profiles WHERE uuid = ?1 ORDER BY last_seen DESC',
  )
    .bind(account.uuid)
    .all();
  return json({
    uuid: account.uuid,
    name: account.name,
    created: row.created,
    leaderboardOptIn: (account.flags & FLAG_BOARD_OPT_IN) !== 0,
    profiles,
  });
}

/**
 * PUT /v1/profiles/:profileId {cuteName?, gameMode?}: registers or touches a SkyBlock profile.
 * The mod reads the profile id from the game (Mod API / profile menu); the server cannot check it,
 * so nothing here unlocks anything.
 */
export async function putProfile(request, env, profileIdRaw) {
  const account = await requireSession(request, env);
  const profileId = normalizeUuid(profileIdRaw);
  if (!profileId) throw new HttpError(400, 'bad_profile_id');
  const body = await readJson(request);
  const cuteName = body.cuteName == null ? null : String(body.cuteName);
  if (cuteName !== null && !/^[A-Za-z]{1,16}$/.test(cuteName)) throw new HttpError(400, 'bad_cute_name');
  const gameMode = body.gameMode == null ? null : String(body.gameMode);
  if (gameMode !== null && !GAME_MODES.has(gameMode)) throw new HttpError(400, 'bad_game_mode');
  const t = now();
  const existing = await env.DB.prepare('SELECT 1 AS x FROM profiles WHERE uuid = ?1 AND profile_id = ?2')
    .bind(account.uuid, profileId)
    .first();
  if (!existing) {
    const count = await env.DB.prepare('SELECT COUNT(*) AS n FROM profiles WHERE uuid = ?1').bind(account.uuid).first('n');
    if (count >= MAX_PROFILES) throw new HttpError(409, 'too_many_profiles');
  }
  await env.DB.prepare(
    `INSERT INTO profiles (uuid, profile_id, cute_name, game_mode, created, last_seen) VALUES (?1, ?2, ?3, ?4, ?5, ?5)
     ON CONFLICT (uuid, profile_id) DO UPDATE SET
       cute_name = COALESCE(excluded.cute_name, cute_name),
       game_mode = COALESCE(excluded.game_mode, game_mode),
       last_seen = excluded.last_seen`,
  )
    .bind(account.uuid, profileId, cuteName, gameMode, t)
    .run();
  return json({ profileId, cuteName, gameMode }, existing ? 200 : 201);
}

/** DELETE /v1/profiles/:profileId: forgets one profile (for a deleted SkyBlock profile). */
export async function deleteProfile(request, env, profileIdRaw) {
  const account = await requireSession(request, env);
  const profileId = normalizeUuid(profileIdRaw);
  if (!profileId) throw new HttpError(400, 'bad_profile_id');
  await env.DB.batch([
    env.DB.prepare('DELETE FROM profiles WHERE uuid = ?1 AND profile_id = ?2').bind(account.uuid, profileId),
    env.DB.prepare('DELETE FROM quest_done WHERE uuid = ?1 AND profile_id = ?2').bind(account.uuid, profileId),
  ]);
  return new Response(null, { status: 204 });
}

/** PUT /v1/privacy/leaderboard {optIn: boolean}. Off by default; boards come later. */
export async function setLeaderboardOptIn(request, env) {
  const account = await requireSession(request, env);
  const { optIn } = await readJson(request);
  if (typeof optIn !== 'boolean') throw new HttpError(400, 'bad_request');
  const sql = optIn
    ? 'UPDATE accounts SET flags = flags | ?2 WHERE uuid = ?1'
    : 'UPDATE accounts SET flags = flags & ~?2 WHERE uuid = ?1';
  await env.DB.prepare(sql).bind(account.uuid, FLAG_BOARD_OPT_IN).run();
  return json({ leaderboardOptIn: optIn });
}

/** GET /v1/privacy/export: everything we keep about the caller (/sbu privacy export). */
export async function exportData(request, env) {
  const account = await requireSession(request, env);
  const one = (sql) => env.DB.prepare(sql).bind(account.uuid);
  const [acc, profiles, unlocks, equipped, quests, purchases] = await env.DB.batch([
    one('SELECT uuid, name, created, last_seen, flags FROM accounts WHERE uuid = ?1'),
    one('SELECT profile_id, cute_name, game_mode, created, last_seen FROM profiles WHERE uuid = ?1'),
    one('SELECT cosmetic_id, source, at FROM unlocks WHERE uuid = ?1'),
    one('SELECT slot, cosmetic_id FROM equipped WHERE uuid = ?1'),
    one('SELECT profile_id, quest_id, via, at FROM quest_done WHERE uuid = ?1'),
    one('SELECT order_ref, granted, revoked, changed FROM client_access WHERE uuid = ?1'),
  ]);
  const a = acc.results[0];
  return json({
    exported: now(),
    account: {
      uuid: a.uuid,
      name: a.name,
      created: a.created,
      lastSeen: a.last_seen,
      leaderboardOptIn: (a.flags & FLAG_BOARD_OPT_IN) !== 0,
    },
    profiles: profiles.results,
    unlocks: unlocks.results,
    equipped: equipped.results,
    quests: quests.results,
    clientPurchases: purchases.results,
    note:
      'Party listings are kept only while they are open (at most 30 minutes) and are not part of this export. ' +
      PURCHASE_KEPT,
  });
}

/**
 * DELETE /v1/privacy/account: deletes the caller's account and everything tied to it
 * (/sbu privacy delete). A ban or shadow flag is kept as a bare marker so deleting cannot be used
 * to escape moderation; it holds no other data. A purchase of the client is kept too, and then the
 * answer says so (200 with a note instead of an empty 204).
 */
export async function deleteAccount(request, env) {
  const account = await requireSession(request, env);
  const keepMarker = (account.flags & (FLAG_BANNED | FLAG_SHADOW)) !== 0;
  const stmts = [
    env.DB.prepare('DELETE FROM profiles WHERE uuid = ?1').bind(account.uuid),
    env.DB.prepare('DELETE FROM unlocks WHERE uuid = ?1').bind(account.uuid),
    env.DB.prepare('DELETE FROM equipped WHERE uuid = ?1').bind(account.uuid),
    env.DB.prepare('DELETE FROM quest_done WHERE uuid = ?1').bind(account.uuid),
    keepMarker
      ? env.DB.prepare("UPDATE accounts SET name = '', session_gen = session_gen + 1 WHERE uuid = ?1").bind(account.uuid)
      : env.DB.prepare('DELETE FROM accounts WHERE uuid = ?1').bind(account.uuid),
  ];
  await env.DB.batch(stmts);
  await forgetEverywhere(env, account.uuid);
  const bought = await env.DB.prepare('SELECT 1 AS x FROM client_access WHERE uuid = ?1').bind(account.uuid).first();
  if (bought) return json({ kept: ['clientPurchases'], note: PURCHASE_KEPT });
  return new Response(null, { status: 204 });
}
