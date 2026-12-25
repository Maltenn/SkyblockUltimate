// Routing and housekeeping for the backend Worker (entry point: index.js).

import * as access from './access.js';
import * as accounts from './accounts.js';
import * as admin from './admin.js';
import * as auth from './auth.js';
import * as cosmetics from './cosmetics.js';
import { HttpError, errorResponse, json } from './http.js';
import { callerOf, limit, limitsWork } from './limits.js';
import * as moderation from './moderation.js';
import * as party from './party.js';
import * as progress from './progress.js';
import { refreshQuests } from './datarepo.js';
import { cleanReports, report } from './reports.js';
import { releaseExpired } from './voice.js';

export const API_VERSION = 1;
const DAY_MS = 24 * 60 * 60 * 1000;
/** Accounts unused this long are deleted with their data (docs/backend.md §8). */
const INACTIVE_MS = 548 * DAY_MS;
const AUDIT_MS = 2 * 365 * DAY_MS;

// What a call counts as for its limit per account (numbers in wrangler.toml). Without a mark, GET is a read and
// everything else a write.
const READ = 'read';
const WRITE = 'write';
/** Sent on to every open finder screen, or reads all there is about a player: a person does this now and then. */
const RARE = 'rare';

/** Calls without a session that end in a question to Mojang: counted per address. */
const SIGN_IN = new Set(['/v1/auth/start', '/v1/auth/finish', '/v1/access/check']);

/** [method, pattern, handler(request, env, ...params), what it counts as] */
const ROUTES = [
  ['POST', /^\/v1\/auth\/start$/, auth.start],
  ['POST', /^\/v1\/auth\/finish$/, auth.finish],
  ['POST', /^\/v1\/auth\/logout$/, auth.logout],
  ['GET', /^\/v1\/me$/, accounts.me],
  ['PUT', /^\/v1\/profiles\/([^/]+)$/, accounts.putProfile],
  ['DELETE', /^\/v1\/profiles\/([^/]+)$/, accounts.deleteProfile],
  ['GET', /^\/v1\/profiles\/([^/]+)\/progress$/, progress.get],
  ['PUT', /^\/v1\/profiles\/([^/]+)\/quests\/([^/]+)$/, progress.complete],
  ['GET', /^\/v1\/privacy\/export$/, accounts.exportData, RARE],
  ['DELETE', /^\/v1\/privacy\/account$/, accounts.deleteAccount, RARE],
  ['PUT', /^\/v1\/privacy\/leaderboard$/, accounts.setLeaderboardOptIn, RARE],
  ['GET', /^\/v1\/access$/, access.mine],
  ['POST', /^\/v1\/access\/check$/, access.check],
  ['GET', /^\/v1\/cosmetics\/catalogue$/, cosmetics.catalogue],
  ['GET', /^\/v1\/cosmetics\/mine$/, cosmetics.mine],
  ['PUT', /^\/v1\/cosmetics\/equipped$/, cosmetics.equip],
  ['POST', /^\/v1\/cosmetics\/lookup$/, cosmetics.lookup, READ],
  ['GET', /^\/v1\/party\/activities$/, party.activities],
  ['GET', /^\/v1\/party\/([a-z]+)\/listings$/, party.list],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings$/, party.create, RARE],
  ['PATCH', /^\/v1\/party\/([a-z]+)\/listings\/mine$/, party.update, RARE],
  ['DELETE', /^\/v1\/party\/([a-z]+)\/listings\/mine$/, party.remove, RARE],
  ['GET', /^\/v1\/party\/([a-z]+)\/listings\/mine\/requests$/, party.requests],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings\/mine\/requests\/([^/]+)\/accept$/, party.accept, WRITE],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/join$/, party.join, RARE],
  ['DELETE', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/join$/, party.withdraw, RARE],
  ['GET', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/voice$/, party.voiceChannel],
  ['POST', /^\/v1\/party\/([a-z]+)\/listings\/([0-9a-f]+)\/report$/, report, RARE],
  ['GET', /^\/v1\/party\/([a-z]+)\/ws$/, party.socket, WRITE],
  ['POST', /^\/v1\/admin\/unlocks$/, admin.grant],
  ['DELETE', /^\/v1\/admin\/unlocks$/, admin.revoke],
  ['POST', /^\/v1\/admin\/flags$/, admin.setFlags],
  ['PUT', /^\/v1\/admin\/voice-channels$/, admin.setVoiceChannels],
  ['GET', /^\/v1\/admin\/access$/, access.lookup],
  ['POST', /^\/v1\/admin\/access$/, access.grant],
  ['POST', /^\/v1\/admin\/access\/move$/, access.move],
  ['POST', /^\/v1\/admin\/access\/revoke$/, access.revoke],
  ['POST', /^\/v1\/admin\/access\/restore$/, access.restore],
  ['GET', /^\/v1\/admin\/audit$/, admin.auditLog],
  ['GET', /^\/v1\/admin\/reports$/, moderation.reports],
  ['POST', /^\/v1\/admin\/reports\/(\d{1,15})\/close$/, moderation.closeReport],
  ['DELETE', /^\/v1\/admin\/party\/([a-z]+)\/listings\/([0-9a-f]+)$/, moderation.removeListing],
];

/**
 * Counts the call and throws 429 when there were too many: sign-in per address, everything else per account, so
 * players behind one address do not share a limit. Calls without a valid session are not counted; they end in 401
 * before the database is asked.
 */
async function checkLimits(request, env, pathname, kind) {
  if (SIGN_IN.has(pathname)) {
    return limit(env.SIGN_IN_IP, callerOf(request));
  }
  const session = await auth.verifyToken(env, auth.bearerToken(request));
  if (!session) return;
  if (kind === READ) return limit(env.ACCOUNT_READS, session.u);
  if (kind === WRITE) return limit(env.ACCOUNT_WRITES, session.u);
  // Party and privacy count apart: a busy party leader can still delete their account.
  return limit(env.ACCOUNT_RARE, `${pathname.split('/')[2]} ${session.u}`);
}

function decode(params) {
  try {
    return params.map(decodeURIComponent);
  } catch {
    throw new HttpError(400, 'bad_path');
  }
}

async function route(request, env) {
  const { pathname } = new URL(request.url);
  if (pathname === '/v1/health') {
    return json({ ok: true, version: API_VERSION, enabled: env.BACKEND_ENABLED === 'true', limits: limitsWork(request, env) });
  }
  if (env.BACKEND_ENABLED !== 'true') {
    return json({ error: 'disabled', message: 'the online features are switched off for now' }, 503, { 'retry-after': '600' });
  }
  const allowed = [];
  for (const [method, pattern, handler, kind = method === 'GET' ? READ : WRITE] of ROUTES) {
    const m = pattern.exec(pathname);
    if (!m) continue;
    allowed.push(method);
    if (method !== request.method) continue;
    try {
      const params = decode(m.slice(1));
      await checkLimits(request, env, pathname, kind);
      return await handler(request, env, ...params);
    } catch (e) {
      if (e instanceof HttpError) return errorResponse(e);
      console.error('unhandled', pathname, e?.stack ?? e);
      return json({ error: 'internal' }, 500);
    }
  }
  return allowed.length
    ? json({ error: 'method_not_allowed' }, 405, { allow: allowed.join(', ') })
    : json({ error: 'not_found' }, 404);
}

export async function handle(request, env) {
  const answer = await route(request, env);
  // A WebSocket answer is passed on as it is.
  if (answer.status === 101) return answer;
  // A copy, because the headers of an answer from a Durable Object cannot be changed.
  const response = new Response(answer.body, answer);
  response.headers.set('x-content-type-options', 'nosniff');
  // Sessions and personal data must not stay in a cache on the way. Public answers set their own rule.
  if (!response.headers.has('cache-control')) response.headers.set('cache-control', 'no-store');
  return response;
}

/** Whether this 10-minute run is the first of its day (UTC). */
export const isDailyRun = (at) => at % DAY_MS < 10 * 60 * 1000;

/** Runs one part of the housekeeping. A failure is logged and tried again next time; the other parts still run. */
async function step(name, work) {
  try {
    await work();
  } catch (e) {
    console.error('housekeeping failed:', name, e?.message ?? e);
  }
}

/**
 * Every 10 minutes: used nonces, voice leases, the quest catalogue. With `daily` also accounts unused for 18 months
 * and old audit entries and reports: those read every row, and D1 counts rows read, while a day more or less changes nothing.
 */
export async function housekeeping(env, at = Date.now(), daily = true) {
  // Not at once: a second call with the same nonce may still be waiting for Mojang and store it a little late.
  await step('nonces', () => env.DB.prepare('DELETE FROM auth_nonces WHERE expires <= ?1').bind(at - auth.NONCE_TTL_MS).run());
  await step('voice leases', () => releaseExpired(env));
  // On failure the last good catalogue stays.
  await step('quest catalogue', () => refreshQuests(env));
  if (daily) {
    await step('unused accounts', () => forgetUnused(env, at - INACTIVE_MS));
    await step('audit log', () => env.DB.prepare('DELETE FROM audit_log WHERE at < ?1').bind(at - AUDIT_MS).run());
    await step('reports', () => cleanReports(env, at));
  }
}

/** client_access is not touched: a paid purchase must not end because somebody took a long break. */
function forgetUnused(env, old) {
  const run = (sql) => env.DB.prepare(sql).bind(old);
  return env.DB.batch([
    run('DELETE FROM profiles WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)'),
    run('DELETE FROM quest_done WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)'),
    run('DELETE FROM unlocks WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)'),
    run('DELETE FROM equipped WHERE uuid IN (SELECT uuid FROM accounts WHERE last_seen < ?1)'),
    run('DELETE FROM accounts WHERE last_seen < ?1 AND (flags & 3) = 0'),
    // Moderation markers (banned, shadow) stay, without the name and the player's choices.
    run("UPDATE accounts SET name = '', flags = flags & 3 WHERE last_seen < ?1 AND (name <> '' OR flags > 3)"),
  ]);
}
