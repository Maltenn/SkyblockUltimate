// The caller's account, their SkyBlock profiles, and self-service privacy (docs/backend.md §8).

import { ACTIVITIES } from './activities.js';
import { FLAG_BANNED, FLAG_BOARD_OPT_IN, FLAG_SHADOW, confirmJoin, requireSession } from './auth.js';
import { HttpError, json, normalizeUuid, now, readJson } from './http.js';
import { limitRare } from './limits.js';
import { forgetEverywhere } from './party.js';
import { exportReports } from './reports.js';

/** More than any real account has; stops a client from filling the table. */
const MAX_PROFILES = 12;
const PURCHASE_KEPT =
  'If you bought the client, deleting your account keeps that purchase record (your UUID, the order reference and its dates), so you do not lose what you paid for.';
const BAN_KEPT =
  'Your account is blocked from the online features. Deleting your data does not lift that: your UUID and the block stay, and our moderation log keeps its lines for up to two years.';
const GAME_MODES = new Set(['normal', 'ironman', 'stranded', 'bingo']);

/**
 * For the WHERE of an INSERT with the uuid as ?1: the account is still there. The session was checked a moment
 * earlier, and a privacy delete may have run since; without this the insert would leave rows of a player who is
 * gone, which no cleanup ever finds. A moderation marker has no name.
 */
export const ACCOUNT_EXISTS = "EXISTS (SELECT 1 FROM accounts WHERE uuid = ?1 AND name <> '')";

/** After an insert that stored nothing: ends the request when the account is gone. */
export async function requireAccount(env, uuid) {
  const row = await env.DB.prepare(`SELECT 1 AS x WHERE ${ACCOUNT_EXISTS}`).bind(uuid).first();
  if (!row) throw new HttpError(401, 'unauthorized', 'sign in again');
}

export async function me(request, env) {
  const account = await requireSession(request, env);
  const row = await env.DB.prepare('SELECT created FROM accounts WHERE uuid = ?1').bind(account.uuid).first();
  // Deleted since the session was checked.
  if (!row) throw new HttpError(401, 'unauthorized', 'sign in again');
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
  // The limit is part of the insert: counted beforehand, two requests at once could both pass.
  const stored = await env.DB.prepare(
    `INSERT INTO profiles (uuid, profile_id, cute_name, game_mode, created, last_seen)
     SELECT ?1, ?2, ?3, ?4, ?5, ?5
     WHERE ${ACCOUNT_EXISTS} AND (
       EXISTS (SELECT 1 FROM profiles WHERE uuid = ?1 AND profile_id = ?2)
       OR (SELECT COUNT(*) FROM profiles WHERE uuid = ?1) < ${MAX_PROFILES})
     ON CONFLICT (uuid, profile_id) DO UPDATE SET
       cute_name = COALESCE(excluded.cute_name, cute_name),
       game_mode = COALESCE(excluded.game_mode, game_mode),
       last_seen = excluded.last_seen
     RETURNING profile_id`,
  )
    .bind(account.uuid, profileId, cuteName, gameMode, t)
    .first();
  if (!stored) {
    await requireAccount(env, account.uuid);
    throw new HttpError(409, 'too_many_profiles');
  }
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

/** The caller's open listings in every lobby, as they see them: with the voice channel, and also a hidden one. */
async function openListings(env, uuid) {
  const lists = await Promise.all(
    Object.keys(ACTIVITIES).map(async (activity) => {
      const { body } = await env.LOBBIES.get(env.LOBBIES.idFromName(activity)).list(uuid);
      return body.listings.filter((l) => l.leaderUuid === uuid).map((l) => ({ activity, ...l }));
    }),
  );
  return lists.flat();
}

/** GET /v1/privacy/export: what we keep about the caller (/sbu privacy export). */
export async function exportData(request, env) {
  const { uuid } = await requireSession(request, env);
  const data = await everythingAbout(env, uuid);
  // Deleted since the session was checked.
  if (!data.account) throw new HttpError(401, 'unauthorized', 'sign in again');
  return json(data);
}

/**
 * POST /v1/privacy/export {name, nonce}: the same without a session, for a player who gets none because of a ban.
 * The nonce comes from /v1/auth/start and the join at Mojang is the same as for signing in. It answers this one
 * question and opens nothing else: no session, and the account is not touched.
 */
export async function exportByJoin(request, env) {
  return json(await everythingAbout(env, await ownerByJoin(request, env)));
}

async function ownerByJoin(request, env) {
  const { uuid } = await confirmJoin(request, env);
  await limitRare(env, 'privacy', uuid);
  return uuid;
}

/**
 * The account part of the export. Null without one, and also when only a shadow marker is left: a shadow flag must
 * not show here. A ban does, because the player was told about it when signing in.
 */
function accountPart(a) {
  const banned = a ? (a.flags & FLAG_BANNED) !== 0 : false;
  if (!a || (a.name === '' && !banned)) return null;
  if (a.name === '') return { uuid: a.uuid, banned };
  return {
    uuid: a.uuid,
    name: a.name,
    created: a.created,
    lastSeen: a.last_seen,
    leaderboardOptIn: (a.flags & FLAG_BOARD_OPT_IN) !== 0,
    ...(banned && { banned }),
  };
}

/** The note names what is left out, in the same words for everyone who is not banned: a shadow flag must not show. */
async function everythingAbout(env, uuid) {
  const one = (sql) => env.DB.prepare(sql).bind(uuid);
  const [acc, profiles, unlocks, equipped, quests, history, purchases] = await env.DB.batch([
    one('SELECT uuid, name, created, last_seen, flags FROM accounts WHERE uuid = ?1'),
    one('SELECT profile_id, cute_name, game_mode, created, last_seen FROM profiles WHERE uuid = ?1'),
    one('SELECT cosmetic_id, source, at FROM unlocks WHERE uuid = ?1'),
    one('SELECT slot, cosmetic_id FROM equipped WHERE uuid = ?1'),
    one('SELECT profile_id, quest_id, via, at FROM quest_done WHERE uuid = ?1'),
    one("SELECT action, detail, at FROM audit_log WHERE target = ?1 AND action LIKE 'unlock.%' ORDER BY id"),
    one('SELECT order_ref, granted, revoked, changed FROM client_access WHERE uuid = ?1'),
  ]);
  const [partyListings, reports] = await Promise.all([openListings(env, uuid), exportReports(env, uuid)]);
  const account = accountPart(acc.results[0]);
  return {
    exported: now(),
    account,
    profiles: profiles.results,
    unlocks: unlocks.results,
    equipped: equipped.results,
    quests: quests.results,
    unlockHistory: history.results.map((h) => ({ action: h.action, detail: h.detail ? JSON.parse(h.detail) : null, at: h.at })),
    clientPurchases: purchases.results,
    partyListings,
    reports,
    note:
      'Party listings are kept while they are open and up to 2 hours after, for reports. Reports about you appear ' +
      'here once they are handled, without who sent them. Not in this file: your requests to join other parties ' +
      '(deleted together with that listing) and moderation records, if there are any (kept for up to two years). ' +
      'The privacy notice says whom to ask about them. ' +
      PURCHASE_KEPT +
      (account?.banned ? ` ${BAN_KEPT}` : ''),
  };
}

/**
 * Another request of the player can open a listing or send a report after the lobbies were cleared and before the
 * session ended. Then they are cleared once more. The account is gone by now, so a failure is only logged.
 */
async function forgetLate(env, uuid) {
  try {
    const late = await env.DB.prepare(
      'SELECT EXISTS (SELECT 1 FROM party_open WHERE uuid = ?1) OR EXISTS (SELECT 1 FROM reports WHERE reporter = ?1) AS late',
    )
      .bind(uuid)
      .first('late');
    if (late) await forgetEverywhere(env, uuid);
  } catch (e) {
    console.error('party data after a privacy delete', e?.message ?? e);
  }
}

/** DELETE /v1/privacy/account: deletes the caller's account and everything tied to it (/sbu privacy delete). */
export async function deleteAccount(request, env) {
  const { uuid } = await requireSession(request, env);
  return forget(env, uuid);
}

/** POST /v1/privacy/delete {name, nonce}: the same without a session, as with exportByJoin. */
export async function deleteByJoin(request, env) {
  return forget(env, await ownerByJoin(request, env));
}

/**
 * A ban or shadow flag is kept as a bare marker (uuid, those two flags, the session counter), so deleting cannot be
 * used to escape moderation. The admin log keeps its lines, with the uuid, for two years. A purchase of the client
 * is kept too. The answer names a ban or purchase that stays (200 with a note instead of an empty 204); a shadow
 * flag is never told.
 */
async function forget(env, uuid) {
  // The lobbies first: if one does not answer, the account and the session still stand and the player can try
  // again. The other way round they would be signed out with a listing left open.
  await forgetEverywhere(env, uuid);
  const stmts = [
    env.DB.prepare('DELETE FROM profiles WHERE uuid = ?1').bind(uuid),
    env.DB.prepare('DELETE FROM unlocks WHERE uuid = ?1').bind(uuid),
    env.DB.prepare('DELETE FROM equipped WHERE uuid = ?1').bind(uuid),
    env.DB.prepare('DELETE FROM quest_done WHERE uuid = ?1').bind(uuid),
    // The flags as they are now, not as they were when the request came in: a ban can arrive in between.
    env.DB.prepare('DELETE FROM accounts WHERE uuid = ?1 AND (flags & ?2) = 0').bind(uuid, FLAG_BANNED | FLAG_SHADOW),
    env.DB.prepare(
      "UPDATE accounts SET name = '', created = 0, last_seen = 0, flags = flags & ?2, session_gen = session_gen + 1 WHERE uuid = ?1",
    ).bind(uuid, FLAG_BANNED | FLAG_SHADOW),
  ];
  await env.DB.batch(stmts);
  await forgetLate(env, uuid);
  const { bought, banned } = await env.DB.prepare(
    `SELECT EXISTS (SELECT 1 FROM client_access WHERE uuid = ?1) AS bought,
       EXISTS (SELECT 1 FROM accounts WHERE uuid = ?1 AND (flags & ${FLAG_BANNED}) <> 0) AS banned`,
  )
    .bind(uuid)
    .first();
  const kept = [...(bought ? ['clientPurchases'] : []), ...(banned ? ['ban'] : [])];
  if (kept.length > 0) {
    return json({ kept, note: [bought && PURCHASE_KEPT, banned && BAN_KEPT].filter(Boolean).join(' ') });
  }
  return new Response(null, { status: 204 });
}
