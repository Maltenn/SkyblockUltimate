// Who owns the client (issue #700, docs/decisions.md 2026-12-19): one purchase gives one Minecraft
// account access, checked by UUID because names change. A person grants, moves, takes back and
// restores access here. Nothing in this file knows about a store, a price or a payment.

import { audit, requireAdmin } from './admin.js';
import { hasJoined, requireSession, serverIdOf } from './auth.js';
import { HttpError, isMinecraftName, json, normalizeUuid, now, readJson } from './http.js';

const PROFILE_LOOKUP = 'https://api.minecraftservices.com/minecraft/profile/lookup/name/';
const LOOKUP_TIMEOUT_MS = 4000;
/** No spaces and no @, so an email address cannot end up here by mistake. */
const ORDER_REF = /^[A-Za-z0-9._:-]{1,100}$/;
/** How long the launcher may trust a signed statement without asking again. */
export const STATEMENT_TTL_MS = 7 * 24 * 60 * 60 * 1000;

// ---- Mojang: name to UUID

/** The account that has this name right now: {uuid, name}, spelled as Mojang spells it. */
export async function resolveName(name) {
  if (!isMinecraftName(name)) throw new HttpError(400, 'bad_name');
  let status;
  let body = null;
  try {
    const res = await fetch(PROFILE_LOOKUP + name, {
      headers: { accept: 'application/json' },
      signal: AbortSignal.timeout(LOOKUP_TIMEOUT_MS),
    });
    status = res.status;
    if (status === 200) body = await res.json();
  } catch {
    throw new HttpError(502, 'mojang_unreachable', 'Mojang did not answer; try again, or use the UUID');
  }
  if (status === 404 || status === 204) throw new HttpError(404, 'unknown_name', 'no Minecraft account has that name');
  // The limit counts per IP address, and Workers share theirs, so this can happen on a quiet day.
  if (status === 429) throw new HttpError(503, 'mojang_busy', 'Mojang limits lookups; try again in a few minutes, or use the UUID');
  const uuid = normalizeUuid(body?.id);
  if (!uuid || typeof body.name !== 'string' || body.name.toLowerCase() !== name.toLowerCase()) {
    throw new HttpError(502, 'mojang_error', `unexpected answer from Mojang (${status})`);
  }
  return { uuid, name: body.name };
}

/** The account named in {uuid} or {name}. The name is null when only the UUID was given. */
async function accountIn({ uuid: rawUuid, name }) {
  if ((rawUuid == null) === (name == null)) throw new HttpError(400, 'bad_request', 'give either uuid or name');
  if (name != null) return resolveName(name);
  const uuid = normalizeUuid(rawUuid);
  if (!uuid) throw new HttpError(400, 'bad_uuid');
  return { uuid, name: null };
}

function orderIn(value) {
  if (typeof value !== 'string' || !ORDER_REF.test(value)) throw new HttpError(400, 'bad_order_ref');
  return value;
}

// ---- Admin endpoints

const view = (row) => ({
  orderRef: row.order_ref,
  uuid: row.uuid,
  active: row.revoked === null,
  granted: row.granted,
  revoked: row.revoked,
  changed: row.changed,
});

/**
 * Runs one change and its audit entry together, and reads the order as it is right after.
 * The change is a single statement that carries its own conditions, so two requests at once cannot
 * both pass a check made earlier. The entry says whether anything changed: a retry shows as such.
 */
async function change(env, actor, action, orderRef, target, detail, statement) {
  const [done, , after] = await env.DB.batch([
    statement,
    // changes() is the row count of the statement just before this one.
    env.DB.prepare(
      `INSERT INTO audit_log (actor, action, target, detail, at)
       SELECT ?1, ?2, COALESCE(?3, uuid), json_set(?4, '$.changed', json(iif(changes() > 0, 'true', 'false'))), ?5
       FROM (SELECT (SELECT uuid FROM client_access WHERE order_ref = ?6) AS uuid)`,
    ).bind(actor, action, target, JSON.stringify({ orderRef, ...detail }), now(), orderRef),
    env.DB.prepare('SELECT * FROM client_access WHERE order_ref = ?1').bind(orderRef),
  ]);
  return { changed: done.results.length > 0, row: after.results[0] ?? null };
}

const conflict = (code, message) => new HttpError(409, code, message);
const HAS_ACCESS = 'that account already has access from another order';

/**
 * GET /v1/admin/access?uuid= | ?name= | ?orderRef=: the purchase records. With a name it asks Mojang
 * first, so a person can check the account before granting anything.
 */
export async function lookup(request, env) {
  const actor = requireAdmin(request, env);
  const q = new URL(request.url).searchParams;
  const orderRef = q.get('orderRef');
  if (orderRef !== null) {
    if (q.has('uuid') || q.has('name')) throw new HttpError(400, 'bad_request', 'give uuid, name or orderRef');
    orderIn(orderRef);
  }
  const account = orderRef === null ? await accountIn({ uuid: q.get('uuid'), name: q.get('name') }) : null;
  const [{ results }] = await env.DB.batch([
    env.DB.prepare(
      `SELECT * FROM client_access WHERE ${account ? 'uuid' : 'order_ref'} = ?1 ORDER BY revoked IS NOT NULL, changed DESC`,
    ).bind(account?.uuid ?? orderRef),
    audit(env, actor, 'access.lookup', account?.uuid, orderRef === null ? null : { orderRef }),
  ]);
  return json({ ...account, access: results.map(view) });
}

/** POST /v1/admin/access {orderRef, uuid | name}. Sending the same grant again changes nothing. */
export async function grant(request, env) {
  const actor = requireAdmin(request, env);
  const body = await readJson(request);
  const orderRef = orderIn(body.orderRef);
  const { uuid, name } = await accountIn(body);
  const { changed, row } = await change(env, actor, 'access.grant', orderRef, uuid, {},
    // Does nothing when the order was used before or the account already has access.
    env.DB.prepare(
      'INSERT INTO client_access (order_ref, uuid, granted, changed) VALUES (?1, ?2, ?3, ?3) ON CONFLICT DO NOTHING RETURNING uuid',
    ).bind(orderRef, uuid, now()),
  );
  if (!row) throw conflict('already_has_access', HAS_ACCESS);
  if (row.uuid !== uuid) throw conflict('order_used', 'that order belongs to another account; move it instead');
  if (row.revoked !== null) throw conflict('revoked', 'that order was taken back; restore it instead');
  return json({ ...view(row), name }, changed ? 201 : 200);
}

/**
 * POST /v1/admin/access/move {orderRef, from, uuid | name}: gives the purchase to another account.
 * `from` is the UUID it belongs to now, so an old request cannot undo a newer move.
 */
export async function move(request, env) {
  const actor = requireAdmin(request, env);
  const body = await readJson(request);
  const orderRef = orderIn(body.orderRef);
  const from = normalizeUuid(body.from);
  if (!from) throw new HttpError(400, 'bad_uuid', 'from must be the UUID that has access now');
  const { uuid, name } = await accountIn(body);
  const { row } = await change(env, actor, 'access.move', orderRef, uuid, { from },
    env.DB.prepare(
      `UPDATE client_access SET uuid = ?2, changed = ?4 WHERE order_ref = ?1 AND uuid = ?3 AND revoked IS NULL
         AND NOT EXISTS (SELECT 1 FROM client_access WHERE uuid = ?2 AND revoked IS NULL) RETURNING uuid`,
    ).bind(orderRef, uuid, from, now()),
  );
  if (!row) throw new HttpError(404, 'unknown_order');
  if (row.revoked !== null) throw conflict('revoked', 'that order was taken back; restore it first');
  // Also the answer to a retry: the order is where it should be.
  if (row.uuid === uuid) return json({ ...view(row), name });
  if (row.uuid !== from) throw conflict('not_from', 'that order belongs to another account by now; look it up again');
  throw conflict('already_has_access', HAS_ACCESS);
}

/** POST /v1/admin/access/revoke {orderRef}: takes access back. The record stays. */
export async function revoke(request, env) {
  const actor = requireAdmin(request, env);
  const orderRef = orderIn((await readJson(request)).orderRef);
  const { row } = await change(env, actor, 'access.revoke', orderRef, null, {},
    env.DB.prepare(
      'UPDATE client_access SET revoked = ?2, changed = ?2 WHERE order_ref = ?1 AND revoked IS NULL RETURNING uuid',
    ).bind(orderRef, now()),
  );
  if (!row) throw new HttpError(404, 'unknown_order');
  return json(view(row));
}

/** POST /v1/admin/access/restore {orderRef}: undoes a revoke. */
export async function restore(request, env) {
  const actor = requireAdmin(request, env);
  const orderRef = orderIn((await readJson(request)).orderRef);
  const { row } = await change(env, actor, 'access.restore', orderRef, null, {},
    env.DB.prepare(
      `UPDATE client_access SET revoked = NULL, changed = ?2 WHERE order_ref = ?1 AND revoked IS NOT NULL
         AND NOT EXISTS (SELECT 1 FROM client_access AS other WHERE other.uuid = client_access.uuid AND other.revoked IS NULL)
       RETURNING uuid`,
    ).bind(orderRef, now()),
  );
  if (!row) throw new HttpError(404, 'unknown_order');
  if (row.revoked !== null) throw conflict('already_has_access', HAS_ACCESS);
  return json(view(row));
}

// ---- For the launcher

/** GET /v1/access: whether the signed-in account owns the client. */
export async function mine(request, env) {
  const { uuid } = await requireSession(request, env);
  return json(await answer(env, uuid));
}

/**
 * POST /v1/access/check {name, nonce}: the same answer without a session. The nonce comes from
 * /v1/auth/start and the join at Mojang is the same as for signing in. A ban ends sessions and
 * refuses new ones, but it is about the online features and must not take away a bought client.
 * This also leaves no account behind for a buyer who never uses the online features.
 */
export async function check(request, env) {
  const { name, nonce } = await readJson(request);
  if (!isMinecraftName(name) || typeof nonce !== 'string' || !/^[0-9a-f]{40}$/.test(nonce)) {
    throw new HttpError(400, 'bad_request');
  }
  // Single use, as in auth.js finish.
  const row = await env.DB.prepare('DELETE FROM auth_nonces WHERE nonce = ?1 RETURNING name, expires').bind(nonce).first();
  if (!row || row.expires < now() || row.name.toLowerCase() !== name.toLowerCase()) {
    throw new HttpError(401, 'bad_nonce', 'unknown, used or expired nonce; start again');
  }
  const profile = await hasJoined(env, name, await serverIdOf(nonce));
  if (!profile) throw new HttpError(401, 'not_joined', 'Mojang did not confirm the join');
  return json(await answer(env, profile.uuid));
}

async function answer(env, uuid) {
  const row = await env.DB.prepare('SELECT 1 AS x FROM client_access WHERE uuid = ?1 AND revoked IS NULL').bind(uuid).first();
  return { uuid, ownsClient: row !== null, statement: row ? await statement(env, uuid) : null };
}

const b64url = (bytes) =>
  btoa(String.fromCharCode(...bytes)).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');

/**
 * "This account owns the client, until then", signed with Ed25519: base64url(JSON) + "." +
 * base64url(signature over the first part's characters). The launcher checks it with a built-in public key,
 * so a proxy on the PC cannot make one up, and keeps it to work offline until it expires.
 * ACCESS_SIGNING_KEY (base64 PKCS#8) is optional: without it the answer has no statement.
 */
async function statement(env, uuid) {
  const secret = env.ACCESS_SIGNING_KEY?.trim();
  if (!secret) return null;
  try {
    const der = Uint8Array.from(atob(secret), (c) => c.charCodeAt(0));
    const key = await crypto.subtle.importKey('pkcs8', der, { name: 'Ed25519' }, false, ['sign']);
    const issued = now();
    // `type` keeps this signature from ever passing as another kind of message.
    const payload = { type: 'client-access', uuid, issued, expires: issued + STATEMENT_TTL_MS };
    const enc = new TextEncoder();
    const body = b64url(enc.encode(JSON.stringify(payload)));
    return `${body}.${b64url(new Uint8Array(await crypto.subtle.sign('Ed25519', key, enc.encode(body))))}`;
  } catch {
    // A bad key must not lock buyers out: the plain answer still works. Never log the key.
    console.error('ACCESS_SIGNING_KEY cannot be used; answering without a statement');
    return null;
  }
}
