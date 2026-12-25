// Odd requests, answers and outages (backend review, 2026-12-24).
import { afterEach, describe, expect, it, vi } from 'vitest';
import { handle, housekeeping } from '../src/app.js';
import worker from '../src/index.js';
import { hasJoined, serverIdOf, signToken } from '../src/auth.js';
import { call, env, joins, outbound, player, setHost, signIn } from './helpers.js';

const DAY = 24 * 60 * 60 * 1000;
const send = (method, path, init = {}) => handle(new Request(`https://api.test${path}`, { method, ...init }), env);

afterEach(() => {
  setHost('https://slow.test');
});

describe('request bodies', () => {
  it('counts bytes, not characters', async () => {
    // 9,000 characters of 3 bytes each: 27 KB.
    const r = await send('POST', '/v1/auth/start', { body: JSON.stringify({ name: 'x', pad: '€'.repeat(9000) }) });
    expect(r.status).toBe(413);
  });

  it('stops reading a body that is too large', async () => {
    let sent = 0;
    const body = new ReadableStream({
      pull(c) {
        if (sent >= 200) return c.close();
        sent++;
        c.enqueue(new Uint8Array(4096).fill(32));
      },
    });
    const r = await send('POST', '/v1/auth/start', { body, duplex: 'half' });
    expect(r.status).toBe(413);
    expect(sent).toBeLessThan(20);
  });

  it('still reads a body that arrives in pieces, also inside one letter', async () => {
    const bytes = new TextEncoder().encode(JSON.stringify({ name: 'pieces', pad: '€' }));
    const body = new ReadableStream({
      start(c) {
        for (const b of bytes) c.enqueue(Uint8Array.of(b));
        c.close();
      },
    });
    expect((await send('POST', '/v1/auth/start', { body, duplex: 'half' })).status).toBe(200);
  });
});

describe('routing', () => {
  it('answers a broken escape in the path with 400', async () => {
    const token = await signIn(player());
    const r = await call('PUT', '/v1/profiles/%E0%A4%A', { token, body: {} });
    expect(r.status).toBe(400);
    expect(r.body.error).toBe('bad_path');
  });

  it('says which methods a path knows', async () => {
    const r = await call('PUT', '/v1/cosmetics/mine');
    expect(r.status).toBe(405);
    expect(r.res.headers.get('allow')).toBe('GET');
    expect((await call('OPTIONS', '/v1/admin/unlocks')).res.headers.get('allow')).toBe('POST, DELETE');
  });

  it('marks every answer nosniff and private answers no-store, and leaves cacheable ones alone', async () => {
    const token = await signIn(player());
    for (const path of ['/v1/me', '/v1/privacy/export', '/nope', '/v1/health']) {
      const { res } = await call('GET', path, { token });
      expect(res.headers.get('x-content-type-options'), path).toBe('nosniff');
      expect(res.headers.get('cache-control'), path).toBe('no-store');
    }
    const open = await call('GET', '/v1/party/activities');
    expect(open.res.headers.get('x-content-type-options')).toBe('nosniff');
    expect(open.res.headers.get('cache-control')).toBe('public, max-age=300');
  });

  it('never tells the caller about an internal error', async () => {
    const silent = vi.spyOn(console, 'error').mockImplementation(() => {});
    const r = await handle(
      new Request('https://api.test/v1/me', { headers: { authorization: `Bearer ${await signIn(player())}` } }),
      { ...env, DB: { prepare: () => { throw new Error('secret detail'); } } },
    );
    expect(r.status).toBe(500);
    expect(await r.text()).toBe('{"error":"internal"}');
    silent.mockRestore();
  });
});

describe('sessions', () => {
  it('a token from before a privacy delete stays dead after signing in again', async () => {
    const p = player();
    const old = await signIn(p);
    expect((await call('DELETE', '/v1/privacy/account', { token: old })).status).toBe(204);
    const fresh = await signIn(p);
    expect((await call('GET', '/v1/me', { token: fresh })).status).toBe(200);
    expect((await call('GET', '/v1/me', { token: old })).status).toBe(401);
  });

  it('a new SESSION_SECRET ends every session with 401', async () => {
    const token = await signToken({ SESSION_SECRET: 'another-secret-another-secret-another' }, { u: 'a'.repeat(32), g: 0, e: Date.now() + 1e6 });
    expect((await call('GET', '/v1/me', { token })).status).toBe(401);
  });

  it('answers odd tokens with 401', async () => {
    for (const token of ['a.b', '..', '.', 'a.b.c', '%%%.%%%', 'é.é', `${'a'.repeat(60_000)}.${'b'.repeat(43)}`]) {
      const headers = new Headers();
      try {
        headers.set('authorization', `Bearer ${token}`);
      } catch {
        continue;
      }
      expect((await send('GET', '/v1/me', { headers })).status).toBe(401);
    }
  });

  it('keeps nothing new about a banned player who tries to sign in', async () => {
    const p = player();
    await signIn(p);
    await env.DB.prepare("UPDATE accounts SET flags = 1, name = '', last_seen = 5 WHERE uuid = ?1").bind(p.uuid).run();
    await expect(signIn(p)).rejects.toThrow(/403.*banned/);
    const row = await env.DB.prepare('SELECT name, last_seen FROM accounts WHERE uuid = ?1').bind(p.uuid).first();
    expect(row).toEqual({ name: '', last_seen: 5 });
  });

  it('two finishes at once with one nonce give one session', async () => {
    const p = player();
    const { nonce } = (await call('POST', '/v1/auth/start', { body: { name: p.name } })).body;
    joins.set(await serverIdOf(nonce), p);
    const body = { name: p.name, nonce };
    const both = await Promise.all([call('POST', '/v1/auth/finish', { body }), call('POST', '/v1/auth/finish', { body })]);
    expect(both.map((r) => r.status).sort()).toEqual([200, 401]);
  });

  it('does not ask Mojang about a nonce we never issued', async () => {
    const before = outbound.length;
    await call('POST', '/v1/auth/finish', { body: { name: 'x', nonce: 'ab'.repeat(20) } });
    expect(outbound.length).toBe(before);
  });
});

describe('Mojang trouble', () => {
  it('gives up on a Mojang that never answers', async () => {
    setHost('https://slow.test', (req) => new Promise((_, no) => req.signal.addEventListener('abort', () => no(req.signal.reason))));
    const started = Date.now();
    await expect(hasJoined({ MOJANG_SESSION_URL: 'https://slow.test' }, 'x', 'y')).rejects.toMatchObject({ status: 502 });
    expect(Date.now() - started).toBeLessThan(8000);
  }, 9000);

  it('takes no identity from another host after a redirect', async () => {
    let init;
    const spy = vi.spyOn(globalThis, 'fetch').mockImplementationOnce(async (_, i) => {
      init = i;
      return new Response(null, { status: 302, headers: { location: 'https://evil.test/' } });
    });
    await expect(hasJoined(env, 'x', 'y')).rejects.toMatchObject({ status: 502 });
    expect(init.redirect).toBe('manual');
    spy.mockClear();
  });
});

describe('housekeeping', () => {
  const old = Date.now() - 600 * DAY;
  const insert = (uuid, flags) =>
    env.DB.prepare("INSERT INTO accounts (uuid, name, created, last_seen, flags) VALUES (?1, 'Someone', 1, ?2, ?3)").bind(uuid, old, flags).run();
  const get = (uuid) => env.DB.prepare('SELECT name, flags FROM accounts WHERE uuid = ?1').bind(uuid).first();

  it('keeps only the uuid and the marker of a flagged account unused for 18 months', async () => {
    const uuid = 'b'.repeat(32);
    await insert(uuid, 2 | 4);
    await housekeeping(env);
    expect(await get(uuid)).toEqual({ name: '', flags: 2 });
  });

  it('a failing step does not stop the later ones', async () => {
    const silent = vi.spyOn(console, 'error').mockImplementation(() => {});
    await env.DB.prepare("INSERT INTO voice_channels (channel_id, name, listing_id, leased_until) VALUES ('1', 'Party 1', 'x', 5)").run();
    const DB = {
      prepare: (sql) => env.DB.prepare(sql.includes('auth_nonces') ? 'SELECT * FROM no_such_table' : sql),
      batch: (s) => env.DB.batch(s),
    };
    await housekeeping({ ...env, DB });
    expect(await env.DB.prepare("SELECT listing_id FROM voice_channels WHERE channel_id = '1'").first('listing_id')).toBe(null);
    silent.mockRestore();
  });

  it('looks through all accounts once a day, not on every run', async () => {
    const uuid = 'c'.repeat(32);
    const today = Math.floor(Date.now() / DAY) * DAY;
    let days = 0;
    for (let i = 0; i < 144; i++) {
      if (!(await get(uuid))) await insert(uuid, 0);
      const waits = [];
      // A cron run can start a few seconds late.
      await worker.scheduled({ scheduledTime: today + i * 10 * 60 * 1000 + 3000 }, env, { waitUntil: (w) => waits.push(w) });
      await Promise.all(waits);
      if (!(await get(uuid))) days++;
    }
    expect(days).toBe(1);
  });
});
