// Rate limits (docs/backend.md section 10, issue #102): Cloudflare's rate limiting bindings, declared with their
// numbers in wrangler.toml. They count per Cloudflare location and only roughly, which is enough to stop a script.
//
// An IP address is only ever the key of a counter: never stored, never logged (docs/backend.md section 8).

import { HttpError } from './http.js';

/** Every limiter counts per minute, so a minute later there is room again. */
const RETRY_AFTER_SECONDS = 60;

/**
 * Counts one call for `key` and throws 429 when there were too many. `limiter` is a binding from env. Without one
 * (local development), or when it fails, the call goes on: a broken counter must not take the service down.
 */
export async function limit(limiter, key) {
  if (!limiter || key == null) return;
  let success = true;
  try {
    ({ success } = await limiter.limit({ key }));
  } catch (e) {
    console.error('rate limiter failed', e?.message ?? e);
  }
  if (!success) {
    throw new HttpError(429, 'rate_limited', 'too many requests; try again in a minute', {
      'retry-after': String(RETRY_AFTER_SECONDS),
    });
  }
}

/** Rare calls of one account. Areas count apart: a busy party leader can still delete their account. */
export const limitRare = (env, area, uuid) => limit(env.ACCOUNT_RARE, `${area} ${uuid}`);

/**
 * Who is calling, for callers without a session: the IP address Cloudflare saw (a client cannot set this header
 * itself). An IPv6 connection owns a whole /64 network, so the network is the caller. Null outside Cloudflare.
 */
export function callerOf(request) {
  const ip = request.headers.get('cf-connecting-ip');
  if (!ip?.includes(':')) return ip || null;
  const [head, tail] = ip.toLowerCase().split('::');
  const groups = head ? head.split(':') : [];
  if (tail !== undefined) {
    const after = tail ? tail.split(':') : [];
    while (groups.length + after.length < 8) groups.push('0');
    groups.push(...after);
  }
  return groups.slice(0, 4).map((g) => g.replace(/^0+(?=.)/, '')).join(':');
}

const LIMITERS = ['SIGN_IN_IP', 'SIGN_IN_NAME', 'ACCOUNT_READS', 'ACCOUNT_WRITES', 'ACCOUNT_RARE'];

/**
 * For /v1/health: whether every limiter is there and we see the caller's address. Without them everything still
 * works, so nobody would notice a deployment that lost its limits.
 */
export const limitsWork = (request, env) => callerOf(request) !== null && LIMITERS.every((name) => Boolean(env[name]));
