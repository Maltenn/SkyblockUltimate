// Rate limits (issue #102). wrangler.toml declares the limiters, so these tests count for real.
import { describe, expect, it } from 'vitest';
import { handle } from '../src/app.js';
import { call, env, joins, player, signIn } from './helpers.js';
import { serverIdOf } from '../src/auth.js';

const from = (ip) => ({ headers: { 'cf-connecting-ip': ip } });
const start = (name, ip) => call('POST', '/v1/auth/start', { body: { name }, ...from(ip) });

/**
 * Sends until a 429 comes, at most `max` times. Returns that answer, or null. `max` is over twice the limit,
 * because the counters start again at the full minute, which can fall into a test.
 */
async function until429(max, send) {
  for (let i = 0; i < max; i++) {
    const r = await send(i);
    if (r.status === 429) return { ...r, after: i };
  }
  return null;
}

describe('sign-in limits', () => {
  it('nobody can lock another player out of signing in', async () => {
    const p = player();
    for (let i = 0; i < 20; i++) await start(p.name, '203.0.113.1');
    expect((await start(p.name, '203.0.113.2')).status).toBe(200);
  });

  it('limits one address trying many names, and says when to come back', async () => {
    const r = await until429(70, (i) => start(`many_${i}`, '203.0.113.3'));
    expect(r?.body.error).toBe('rate_limited');
    expect(r.res.headers.get('retry-after')).toMatch(/^[1-9][0-9]*$/);
    expect((await start('someone_else', '203.0.113.4')).status).toBe(200);
  });

  it('counts a whole IPv6 network as one caller: a home gets 2^64 addresses', async () => {
    const r = await until429(70, (i) => start(`six_${i}`, `2001:db8:1:2::${(i + 1).toString(16)}`));
    expect(r?.status).toBe(429);
    expect((await start('six_other', '2001:db8:1:3::1')).status).toBe(200);
  });

  it('limits the second step too, which makes us ask Mojang', async () => {
    const body = { name: 'x', nonce: '0'.repeat(40) };
    const r = await until429(70, () => call('POST', '/v1/auth/finish', { body, ...from('203.0.113.5') }));
    expect(r?.status).toBe(429);
  });

  it('starting a sign-in costs no database write', async () => {
    const count = () => env.DB.prepare('SELECT COUNT(*) AS n FROM auth_nonces').first('n');
    const before = await count();
    for (let i = 0; i < 10; i++) expect((await start(`row_${i}`, '203.0.113.6')).status).toBe(200);
    expect(await count()).toBe(before);
  });
});

describe('limits per account', () => {
  it('limits reads', async () => {
    const token = await signIn(player());
    const r = await until429(500, () => call('GET', '/v1/cosmetics/mine', { token }));
    expect(r?.body.error).toBe('rate_limited');
    expect(r.res.headers.get('retry-after')).toBeTruthy();
    // Another account is not affected.
    expect((await call('GET', '/v1/me', { token: await signIn(player()) })).status).toBe(200);
  });

  it('limits writes sooner, but lets a first sync of 100 quests through', async () => {
    const token = await signIn(player());
    const r = await until429(250, () => call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'cape', cosmeticId: null } }));
    expect(r?.status).toBe(429);
    expect(r.after).toBeGreaterThanOrEqual(100);
    expect((await call('GET', '/v1/me', { token })).status).toBe(200);
  });

  it('limits party changes, which are sent to every open screen, tighter still', async () => {
    const token = await signIn(player());
    const r = await until429(30, () => call('PATCH', '/v1/party/slayer/listings/mine', { token, body: {} }));
    expect(r?.status).toBe(429);
    expect((await call('GET', '/v1/party/slayer/listings', { token })).status).toBe(200);
  });

  it('is the same count for every token of the account', async () => {
    const p = player();
    const tokens = [await signIn(p), await signIn(p)];
    const r = await until429(30, (i) => call('PATCH', '/v1/party/slayer/listings/mine', { token: tokens[i % 2], body: {} }));
    expect(r?.after).toBeLessThanOrEqual(20);
  });
});

describe('the limiters are optional', () => {
  const send = (e, method, path, headers = {}, body) =>
    handle(new Request(`https://api.test${path}`, { method, headers: { 'cf-connecting-ip': '203.0.113.9', ...headers }, body }), e);

  it('works without them (local development) and when they fail', async () => {
    const broken = { limit: () => Promise.reject(new Error('down')) };
    for (const limiter of [undefined, broken]) {
      const e = { ...env, SIGN_IN_IP: limiter, SIGN_IN_NAME: limiter, ACCOUNT_READS: limiter, ACCOUNT_WRITES: limiter, ACCOUNT_RARE: limiter };
      const p = player();
      const started = await send(e, 'POST', '/v1/auth/start', {}, JSON.stringify({ name: p.name }));
      expect(started.status).toBe(200);
      const { nonce } = await started.json();
      joins.set(await serverIdOf(nonce), p);
      const finished = await send(e, 'POST', '/v1/auth/finish', {}, JSON.stringify({ name: p.name, nonce }));
      const { token } = await finished.json();
      expect((await send(e, 'GET', '/v1/me', { authorization: `Bearer ${token}` })).status).toBe(200);
    }
  });
});
