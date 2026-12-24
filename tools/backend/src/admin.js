// Admin endpoints (docs/backend.md §10). Bearer ADMIN_TOKEN; every action is written to audit_log.
// Later these are wrapped by Discord slash commands on the existing Worker.

import { FLAG_BANNED, FLAG_SHADOW } from './auth.js';
import { cosmetic } from './catalogue.js';
import { HttpError, json, normalizeUuid, now, readJson, safeEqual } from './http.js';
import { forgetEverywhere } from './party.js';

function requireAdmin(request, env) {
  const header = request.headers.get('authorization') ?? '';
  const expected = env.ADMIN_TOKEN?.trim();
  if (!expected || !header.startsWith('Bearer ') || !safeEqual(header.slice(7).trim(), expected)) {
    throw new HttpError(401, 'unauthorized');
  }
  const actor = (request.headers.get('x-admin-actor') ?? 'admin').slice(0, 64);
  return actor;
}

function audit(env, actor, action, target, detail) {
  return env.DB.prepare('INSERT INTO audit_log (actor, action, target, detail, at) VALUES (?1, ?2, ?3, ?4, ?5)').bind(
    actor,
    action,
    target ?? null,
    detail == null ? null : JSON.stringify(detail),
    now(),
  );
}

async function existingAccount(env, uuidRaw) {
  const uuid = normalizeUuid(uuidRaw);
  if (!uuid) throw new HttpError(400, 'bad_uuid');
  const row = await env.DB.prepare('SELECT uuid FROM accounts WHERE uuid = ?1').bind(uuid).first();
  if (!row) throw new HttpError(404, 'no_account', 'that player has not signed in to the mod yet');
  return uuid;
}

/** POST /v1/admin/unlocks {uuid, cosmeticId, source} */
export async function grant(request, env) {
  const actor = requireAdmin(request, env);
  const body = await readJson(request);
  const uuid = await existingAccount(env, body.uuid);
  if (!cosmetic(body.cosmeticId)) throw new HttpError(404, 'unknown_cosmetic');
  const source = typeof body.source === 'string' && body.source ? body.source.slice(0, 64) : 'admin';
  await env.DB.batch([
    env.DB.prepare('INSERT INTO unlocks (uuid, cosmetic_id, source, at) VALUES (?1, ?2, ?3, ?4) ON CONFLICT DO NOTHING').bind(
      uuid,
      body.cosmeticId,
      source,
      now(),
    ),
    audit(env, actor, 'unlock.grant', uuid, { cosmeticId: body.cosmeticId, source }),
  ]);
  return json({ uuid, cosmeticId: body.cosmeticId, source }, 201);
}

/** DELETE /v1/admin/unlocks {uuid, cosmeticId}: also takes it off. */
export async function revoke(request, env) {
  const actor = requireAdmin(request, env);
  const body = await readJson(request);
  const uuid = await existingAccount(env, body.uuid);
  await env.DB.batch([
    env.DB.prepare('DELETE FROM unlocks WHERE uuid = ?1 AND cosmetic_id = ?2').bind(uuid, body.cosmeticId),
    env.DB.prepare('DELETE FROM equipped WHERE uuid = ?1 AND cosmetic_id = ?2').bind(uuid, body.cosmeticId),
    audit(env, actor, 'unlock.revoke', uuid, { cosmeticId: body.cosmeticId }),
  ]);
  return new Response(null, { status: 204 });
}

/** POST /v1/admin/flags {uuid, banned?, shadow?}. A ban also ends every session and takes down party listings at once. */
export async function setFlags(request, env) {
  const actor = requireAdmin(request, env);
  const body = await readJson(request);
  const uuid = await existingAccount(env, body.uuid);
  const stmts = [];
  for (const [key, bit] of [
    ['banned', FLAG_BANNED],
    ['shadow', FLAG_SHADOW],
  ]) {
    if (body[key] === undefined) continue;
    if (typeof body[key] !== 'boolean') throw new HttpError(400, 'bad_request');
    stmts.push(
      env.DB.prepare(`UPDATE accounts SET flags = ${body[key] ? 'flags | ?2' : 'flags & ~?2'} WHERE uuid = ?1`).bind(uuid, bit),
    );
  }
  if (body.banned === true) stmts.push(env.DB.prepare('UPDATE accounts SET session_gen = session_gen + 1 WHERE uuid = ?1').bind(uuid));
  stmts.push(audit(env, actor, 'flags', uuid, { banned: body.banned, shadow: body.shadow }));
  await env.DB.batch(stmts);
  if (body.banned === true) await forgetEverywhere(env, uuid);
  const row = await env.DB.prepare('SELECT flags FROM accounts WHERE uuid = ?1').bind(uuid).first();
  return json({ uuid, banned: (row.flags & FLAG_BANNED) !== 0, shadow: (row.flags & FLAG_SHADOW) !== 0 });
}

/**
 * PUT /v1/admin/voice-channels {channels: [{id, name}]}: sets the pool. Channels already in the
 * pool keep their lease; channels left out are removed.
 */
export async function setVoiceChannels(request, env) {
  const actor = requireAdmin(request, env);
  const { channels } = await readJson(request);
  if (!Array.isArray(channels) || channels.length > 100) throw new HttpError(400, 'bad_request');
  for (const c of channels) {
    if (typeof c?.id !== 'string' || !/^\d{17,20}$/.test(c.id) || typeof c.name !== 'string' || !c.name) {
      throw new HttpError(400, 'bad_channel', 'each channel needs a Discord id and a name');
    }
  }
  const ids = channels.map((c) => c.id);
  const stmts = channels.map((c) =>
    env.DB.prepare(
      'INSERT INTO voice_channels (channel_id, name) VALUES (?1, ?2) ON CONFLICT (channel_id) DO UPDATE SET name = excluded.name',
    ).bind(c.id, c.name.slice(0, 64)),
  );
  stmts.push(
    ids.length
      ? env.DB.prepare(`DELETE FROM voice_channels WHERE channel_id NOT IN (SELECT value FROM json_each(?1))`).bind(JSON.stringify(ids))
      : env.DB.prepare('DELETE FROM voice_channels'),
  );
  stmts.push(audit(env, actor, 'voice.pool', null, { count: ids.length }));
  await env.DB.batch(stmts);
  return json({ channels: ids.length });
}

/** GET /v1/admin/audit?limit=50 */
export async function auditLog(request, env) {
  requireAdmin(request, env);
  const limit = Math.min(Math.max(Number(new URL(request.url).searchParams.get('limit')) || 50, 1), 500);
  const { results } = await env.DB.prepare('SELECT * FROM audit_log ORDER BY id DESC LIMIT ?1').bind(limit).all();
  return json({ entries: results });
}
