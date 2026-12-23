// Mojang join sign-in (docs/backend.md §3) and signed session tokens.
//
//   1. POST /v1/auth/start  {name}        -> {nonce, expires}       nonce: single use, ~60 s, bound to name
//   2. the mod calls Mojang's /session/minecraft/join with serverIdOf(nonce) as serverId
//      (the player's access token goes only to Mojang, never to us)
//   3. POST /v1/auth/finish {name, nonce} -> {token, uuid, name, expires}
//      we ask Mojang's hasJoined and take the UUID from Mojang's answer, never from the client.

import { HttpError, isMinecraftName, json, now, randomHex, readJson } from './http.js';

export const NONCE_TTL_MS = 60_000;
export const SESSION_TTL_MS = 12 * 60 * 60 * 1000;
/** Sign-in attempts per name per minute (Mojang itself allows only a few joins per 30 s). */
const STARTS_PER_MINUTE = 5;

export const FLAG_BANNED = 1;
export const FLAG_SHADOW = 2;
export const FLAG_BOARD_OPT_IN = 4;

export async function start(request, env) {
  const { name } = await readJson(request);
  if (!isMinecraftName(name)) throw new HttpError(400, 'bad_name');
  const t = now();
  const recent = await env.DB.prepare(
    'SELECT COUNT(*) AS n FROM auth_nonces WHERE name = ?1 AND expires > ?2',
  )
    .bind(name, t)
    .first('n');
  if (recent >= STARTS_PER_MINUTE) throw new HttpError(429, 'too_many_attempts');
  // 20 bytes = 40 hex characters, the same shape as the server hash vanilla sends to Mojang.
  const nonce = randomHex(20);
  const expires = t + NONCE_TTL_MS;
  await env.DB.prepare('INSERT INTO auth_nonces (nonce, name, expires) VALUES (?1, ?2, ?3)')
    .bind(nonce, name, expires)
    .run();
  return json({ nonce, expires });
}

export async function finish(request, env) {
  const { name, nonce } = await readJson(request);
  if (!isMinecraftName(name) || typeof nonce !== 'string' || !/^[0-9a-f]{40}$/.test(nonce)) {
    throw new HttpError(400, 'bad_request');
  }
  // Single use: the row is gone whatever happens next.
  const row = await env.DB.prepare('DELETE FROM auth_nonces WHERE nonce = ?1 RETURNING name, expires')
    .bind(nonce)
    .first();
  if (!row || row.expires < now() || row.name.toLowerCase() !== name.toLowerCase()) {
    throw new HttpError(401, 'bad_nonce', 'unknown, used or expired nonce; start again');
  }
  const profile = await hasJoined(env, name, await serverIdOf(nonce));
  if (!profile) throw new HttpError(401, 'not_joined', 'Mojang did not confirm the join');
  const t = now();
  const account = await env.DB.prepare(
    `INSERT INTO accounts (uuid, name, created, last_seen) VALUES (?1, ?2, ?3, ?3)
     ON CONFLICT (uuid) DO UPDATE SET name = excluded.name, last_seen = excluded.last_seen
     RETURNING uuid, name, flags, session_gen`,
  )
    .bind(profile.uuid, profile.name, t)
    .first();
  if (account.flags & FLAG_BANNED) throw new HttpError(403, 'banned');
  const expires = t + SESSION_TTL_MS;
  const token = await signToken(env, { u: account.uuid, n: account.name, g: account.session_gen, e: expires });
  return json({ token, uuid: account.uuid, name: account.name, expires });
}

/** Also in SessionServiceJoin.java in the mod: change both together. */
const JOIN_PREFIX = 'skyblockultimate-auth:';

/**
 * The serverId of a sign-in: SHA-1 of our prefix and the nonce. A Minecraft login has an id of the same shape, so the
 * mod never joins with the bare nonce: a hijacked backend could hand out the id of a login on another server.
 */
export async function serverIdOf(nonce) {
  const hash = await crypto.subtle.digest('SHA-1', enc.encode(JOIN_PREFIX + nonce));
  return Array.from(new Uint8Array(hash), (b) => b.toString(16).padStart(2, '0')).join('');
}

/**
 * Asks Mojang whether `name` joined with `serverId`. Returns {uuid, name} or null.
 * Mojang answers 200 with the profile, or 204 when there was no such join.
 */
export async function hasJoined(env, name, serverId) {
  const base = env.MOJANG_SESSION_URL || 'https://sessionserver.mojang.com';
  const url = `${base}/session/minecraft/hasJoined?username=${encodeURIComponent(name)}&serverId=${encodeURIComponent(serverId)}`;
  let res;
  try {
    res = await fetch(url, { headers: { accept: 'application/json' } });
  } catch {
    throw new HttpError(502, 'mojang_unreachable');
  }
  if (res.status === 204 || res.status === 404) return null;
  if (!res.ok) throw new HttpError(502, 'mojang_error', `Mojang answered ${res.status}`);
  const body = await res.json().catch(() => null);
  const uuid = typeof body?.id === 'string' ? body.id.toLowerCase() : null;
  if (!uuid || !/^[0-9a-f]{32}$/.test(uuid) || typeof body.name !== 'string') {
    throw new HttpError(502, 'mojang_error', 'unexpected answer from Mojang');
  }
  return { uuid, name: body.name };
}

// Tokens: base64url(JSON payload) + "." + base64url(HMAC-SHA256). Stateless, but every
// request also checks the account's session_gen, so a ban or a privacy delete ends them at once.

const enc = new TextEncoder();

function b64url(bytes) {
  let s = '';
  for (const b of bytes) s += String.fromCharCode(b);
  return btoa(s).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '');
}

function fromB64url(s) {
  const bin = atob(s.replaceAll('-', '+').replaceAll('_', '/'));
  return Uint8Array.from(bin, (c) => c.charCodeAt(0));
}

async function hmacKey(env) {
  // Trimmed: a value piped in from a Windows shell can end in a line break.
  const secret = env.SESSION_SECRET?.trim();
  if (!secret || secret.length < 32) throw new HttpError(500, 'not_configured', 'SESSION_SECRET is missing or short');
  return crypto.subtle.importKey('raw', enc.encode(secret), { name: 'HMAC', hash: 'SHA-256' }, false, [
    'sign',
    'verify',
  ]);
}

export async function signToken(env, payload) {
  const body = b64url(enc.encode(JSON.stringify(payload)));
  const sig = await crypto.subtle.sign('HMAC', await hmacKey(env), enc.encode(body));
  return `${body}.${b64url(new Uint8Array(sig))}`;
}

/** Returns the payload of a valid, unexpired token, or null. */
export async function verifyToken(env, token) {
  if (typeof token !== 'string') return null;
  const [body, sig, extra] = token.split('.');
  if (!body || !sig || extra !== undefined) return null;
  let ok;
  try {
    ok = await crypto.subtle.verify('HMAC', await hmacKey(env), fromB64url(sig), enc.encode(body));
  } catch (e) {
    if (e instanceof HttpError) throw e;
    return null;
  }
  if (!ok) return null;
  const payload = JSON.parse(new TextDecoder().decode(fromB64url(body)));
  if (typeof payload.e !== 'number' || payload.e < now()) return null;
  return payload;
}

/**
 * The signed-in caller: {uuid, name, flags}. Throws 401 without a valid session, 403 when banned.
 * Touches last_seen at most every 10 minutes.
 */
export async function requireSession(request, env) {
  const header = request.headers.get('authorization') ?? '';
  const token = header.startsWith('Bearer ') ? header.slice(7) : null;
  const payload = await verifyToken(env, token);
  if (!payload) throw new HttpError(401, 'unauthorized', 'sign in again');
  const account = await env.DB.prepare('SELECT uuid, name, flags, session_gen, last_seen FROM accounts WHERE uuid = ?1')
    .bind(payload.u)
    .first();
  if (!account || account.session_gen !== payload.g) throw new HttpError(401, 'unauthorized', 'sign in again');
  if (account.flags & FLAG_BANNED) throw new HttpError(403, 'banned');
  const t = now();
  if (t - account.last_seen > 10 * 60 * 1000) {
    await env.DB.prepare('UPDATE accounts SET last_seen = ?2 WHERE uuid = ?1').bind(account.uuid, t).run();
  }
  return { uuid: account.uuid, name: account.name, flags: account.flags };
}

/** POST /v1/auth/logout: ends every session of the caller. */
export async function logout(request, env) {
  const me = await requireSession(request, env);
  await env.DB.prepare('UPDATE accounts SET session_gen = session_gen + 1 WHERE uuid = ?1').bind(me.uuid).run();
  return new Response(null, { status: 204 });
}
