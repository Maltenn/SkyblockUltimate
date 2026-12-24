// Routing and housekeeping for the backend Worker (entry point: index.js).

import * as accounts from './accounts.js';
import * as admin from './admin.js';
import * as auth from './auth.js';
import * as cosmetics from './cosmetics.js';
import { HttpError, errorResponse, json } from './http.js';
import * as moderation from './moderation.js';
import * as party from './party.js';
import * as progress from './progress.js';
import { refreshQuests } from './datarepo.js';
import { cleanReports, report } from './reports.js';
import { releaseExpired } from './voice.js';

export const API_VERSION = 1;
/** Accounts unused this long are deleted with their data (docs/backend.md §8). */
const INACTIVE_MS = 548 * 24 * 60 * 60 * 1000;

/** [method, pattern, handler(request, env, ...params)] */
const ROUTES = [
  ['POST', /^\/v1\/auth\/start$/, auth.start],
  ['POST', /^\/v1\/auth\/finish$/, auth.finish],
  ['POST', /^\/v1\/auth\/logout$/, auth.logout],
  ['GET', /^\/v1\/me$/, accounts.me],
  ['PUT', /^\/v1\/profiles\/([^/]+)$/, accounts.putProfile],
  ['DELETE', /^\/v1\/profiles\/([^/]+)$/, accounts.deleteProfile],
  ['GET', /^\/v1\/profiles\/([^/]+)\/progress$/, progress.get],
  ['PUT', /^\/v1\/profiles\/([^/]+)\/quests\/([^/]+)$/, progress.complete],
  ['GET', /^\/v1\/privacy\/export$/, accounts.exportData],
  ['DELETE', /^\/v1\/privacy\/account$/, accounts.deleteAccount],
  ['PUT', /^\/v1\/privacy\/leaderboard$/, accounts.setLeaderboardOptIn],
  ['GET', /^\/v1\/cosmetics\/catalogue$/, cosmetics.catalogue],
  ['GET', /^\/v1\/cosmetics\/mine$/, cosmetics.mine],
  ['PUT', /^\/v1\/cosmetics\/equipped$/, cosmetics.equip],
  ['POST', /^\/v1\/cosmetics\/lookup$/, cosmetics.lookup],
  ['GET', /^\/v1\/party\/activities$/, party.activities],
  ['GET', /^\/v1\/party\/([a-z]+)\/listings$/, party.list],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings$/, party.create],
  ['PATCH', /^\/v1\/party\/([a-z]+)\/listings\/mine$/, party.update],
  ['DELETE', /^\/v1\/party\/([a-z]+)\/listings\/mine$/, party.remove],
  ['GET', /^\/v1\/party\/([a-z]+)\/listings\/mine\/requests$/, party.requests],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings\/mine\/requests\/([^/]+)\/accept$/, party.accept],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/join$/, party.join],
  ['DELETE', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/join$/, party.withdraw],
  ['GET', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/voice$/, party.voiceChannel],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/report$/, report],
  ['GET', /^\/v1\/party\/([a-z]+)\/ws$/, party.socket],
  ['POST', /^\/v1\/admin\/unlocks$/, admin.grant],
  ['DELETE', /^\/v1\/admin\/unlocks$/, admin.revoke],
  ['POST', /^\/v1\/admin\/flags$/, admin.setFlags],
  ['PUT', /^\/v1\/admin\/voice-channels$/, admin.setVoiceChannels],
  ['GET', /^\/v1\/admin\/audit$/, admin.auditLog],
  ['GET', /^\/v1\/admin\/reports$/, moderation.reports],
  ['POST', /^\/v1\/admin\/reports\/(\d{1,15})\/close$/, moderation.closeReport],
  ['DELETE', /^\/v1\/admin\/party\/([a-z]+)\/listings\/([0-9a-f]+)$/, moderation.removeListing],
];

export async function handle(request, env) {
  const { pathname } = new URL(request.url);
  if (pathname === '/v1/health') {
    return json({ ok: true, version: API_VERSION, enabled: env.BACKEND_ENABLED === 'true' });
  }
  if (env.BACKEND_ENABLED !== 'true') {
    return json({ error: 'disabled', message: 'the online features are switched off for now' }, 503, { 'retry-after': '600' });
  }
  let pathMatched = false;
  for (const [method, pattern, handler] of ROUTES) {
    const m = pattern.exec(pathname);
    if (!m) continue;
    pathMatched = true;
    if (method !== request.method) continue;
    try {
      return await handler(request, env, ...m.slice(1).map(decodeURIComponent));
    } catch (e) {
      if (e instanceof HttpError) return errorResponse(e);
      console.error('unhandled', pathname, e?.stack ?? e);
      return json({ error: 'internal' }, 500);
    }
  }
  return pathMatched ? json({ error: 'method_not_allowed' }, 405) : json({ error: 'not_found' }, 404);
}

/** Every 10 minutes: expired nonces, voice leases, accounts unused for 18 months, the quest catalogue. */
export async function housekeeping(env, at = Date.now()) {
  const old = at - INACTIVE_MS;
  // Moderation markers (banned, shadow) stay; they hold no data besides the uuid.
  await env.DB.batch([
    env.DB.prepare('DELETE FROM auth_nonces WHERE expires <= ?1').bind(at),
    env.DB.prepare('DELETE FROM profiles WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)').bind(old),
    env.DB.prepare('DELETE FROM quest_done WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)').bind(old),
    env.DB.prepare('DELETE FROM unlocks WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)').bind(old),
    env.DB.prepare('DELETE FROM equipped WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)').bind(old),
    env.DB.prepare('DELETE FROM accounts WHERE last_seen < ?1 AND (flags & 3) = 0').bind(old),
    env.DB.prepare('DELETE FROM audit_log WHERE at < ?1').bind(at - 2 * 365 * 24 * 60 * 60 * 1000),
  ]);
  await releaseExpired(env);
  await cleanReports(env, at);
  try {
    await refreshQuests(env);
  } catch (e) {
    // Keep the last good catalogue; try again on the next run.
    console.error('quest catalogue refresh failed', e?.message ?? e);
  }
}
