// Second review (2026-12-24): what goes wrong between two parts of the backend, or at the wrong moment.
import { describe, expect, it } from 'vitest';
import { handle, housekeeping } from '../src/app.js';
import { serverIdOf } from '../src/auth.js';
import { admin, call, env, joins, player, signIn } from './helpers.js';

const row = (uuid) => env.DB.prepare('SELECT * FROM accounts WHERE uuid = ?1').bind(uuid).first();
const listing = { tier: 'T5', slotsMax: 3, note: 'need tank' };

/** env with lobbies that run `action` once, right after the first call of `method`. */
function duringLobby(method, action) {
  let fired = false;
  const get = (id) =>
    new Proxy(env.LOBBIES.get(id), {
      get: (stub, name) => async (...args) => {
        const answer = await stub[name](...args);
        if (name === method && !fired) {
          fired = true;
          await action();
        }
        return answer;
      },
    });
  return { ...env, DB: env.DB, LOBBIES: { idFromName: (n) => env.LOBBIES.idFromName(n), get } };
}

/** env whose database runs `action` once, right before the first single statement or batch that has `part`. */
function duringDb(part, action) {
  let fired = false;
  const sqlOf = new Map();
  const maybe = async (sql) => {
    if (fired || !sql.includes(part)) return;
    fired = true;
    await action();
  };
  const wrap = (stmt, sql) => {
    const w = {
      bind: (...a) => wrap(stmt.bind(...a), sql),
      first: async (c) => (await maybe(sql), c === undefined ? stmt.first() : stmt.first(c)),
      all: async () => (await maybe(sql), stmt.all()),
      run: async () => (await maybe(sql), stmt.run()),
    };
    sqlOf.set(w, { stmt, sql });
    return w;
  };
  const DB = {
    prepare: (sql) => wrap(env.DB.prepare(sql), sql),
    batch: async (list) => {
      await maybe(list.map((s) => sqlOf.get(s).sql).join(';'));
      return env.DB.batch(list.map((s) => sqlOf.get(s).stmt));
    },
  };
  return { ...env, LOBBIES: env.LOBBIES, DB };
}

async function callOn(on, method, path, { body, token }) {
  const headers = { authorization: `Bearer ${token}` };
  const res = await handle(new Request(`https://api.test${path}`, { method, headers, body: body && JSON.stringify(body) }), on);
  const text = await res.text();
  return { status: res.status, body: text ? JSON.parse(text) : null };
}

describe('deleting an account at the wrong moment', () => {
  it('does not shake off a ban or shadow flag that arrives while the delete is running', async () => {
    for (const [flag, bit] of [['banned', 1], ['shadow', 2]]) {
      const p = player();
      const token = await signIn(p);
      const on = duringLobby('forget', () => admin('POST', '/v1/admin/flags', { uuid: p.uuid, [flag]: true }));
      expect((await callOn(on, 'DELETE', '/v1/privacy/account', { token })).status).toBe(flag === 'banned' ? 200 : 204);
      expect(await row(p.uuid), flag).toMatchObject({ name: '', flags: bit, created: 0, last_seen: 0 });
    }
  });

  it('leaves no listing and no report with the uuid from a request that was still under way', async () => {
    const leader = await signIn(player());
    const { body } = await call('POST', '/v1/party/slayer/listings', { token: leader, body: listing });
    const p = player();
    const token = await signIn(p);
    // Both arrive after the lobbies and reports were cleared and before the account goes.
    const on = duringDb('DELETE FROM profiles', async () => {
      expect((await call('POST', '/v1/party/diana/listings', { token, body: listing })).status).toBe(201);
      expect((await call('POST', `/v1/party/slayer/listings/${body.listing.id}/report`, { token, body: { reason: 'scam' } })).status).toBe(201);
    });
    expect((await callOn(on, 'DELETE', '/v1/privacy/account', { token })).status).toBe(204);
    const open = await call('GET', '/v1/party/diana/listings', { token: leader });
    expect(open.body.listings.filter((l) => l.leaderUuid === p.uuid)).toEqual([]);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM reports WHERE reporter = ?1').bind(p.uuid).first('n')).toBe(0);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM party_open WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
  });

  it('answers a read that meets the delete with 401, not with an internal error', async () => {
    for (const [path, part] of [['/v1/me', 'SELECT created'], ['/v1/privacy/export', 'FROM unlocks']]) {
      const p = player();
      const token = await signIn(p);
      const on = duringDb(part, () => call('DELETE', '/v1/privacy/account', { token }));
      expect((await callOn(on, 'GET', path, { token })).status, path).toBe(401);
    }
  });

  it('an admin whose flag or grant meets the delete hears that the account is gone', async () => {
    for (const [path, part, body] of [
      ['/v1/admin/flags', 'UPDATE accounts SET flags', { banned: true }],
      ['/v1/admin/unlocks', 'INTO unlocks', { cosmeticId: 'hat.party_hat' }],
    ]) {
      const p = player();
      const token = await signIn(p);
      const on = duringDb(part, () => call('DELETE', '/v1/privacy/account', { token }));
      const r = await callOn(on, 'POST', path, { token: 'test-admin-token', body: { uuid: p.uuid, ...body } });
      expect(r, path).toMatchObject({ status: 404, body: { error: 'no_account' } });
      expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM unlocks WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
    }
  });
});

describe('a shadow flag does not show to the player who has it', () => {
  async function shadowed() {
    const p = player();
    const token = await signIn(p);
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, shadow: true });
    return { ...p, token };
  }

  it('in the export, which has the own hidden listing', async () => {
    const p = await shadowed();
    await call('POST', '/v1/party/mining/listings', { token: p.token, body: listing });
    const { body } = await call('GET', '/v1/privacy/export', { token: p.token });
    expect(body.partyListings).toHaveLength(1);
  });

  it('in the lookup of the own cosmetics; others still do not see them', async () => {
    const p = await shadowed();
    await call('PUT', '/v1/cosmetics/equipped', { token: p.token, body: { slot: 'name_color', cosmeticId: 'name_color.gold' } });
    const seen = async (token) => (await call('POST', '/v1/cosmetics/lookup', { token, body: { uuids: [p.uuid] } })).body.players;
    expect(await seen(p.token)).toEqual({ [p.uuid]: { name_color: 'name_color.gold' } });
    expect(await seen(await signIn(player()))).toEqual({});
  });

  it('in the creation date after deleting and signing in again', async () => {
    const p = await shadowed();
    const before = Date.now();
    await call('DELETE', '/v1/privacy/account', { token: p.token });
    const token = await signIn(p);
    expect((await call('GET', '/v1/me', { token })).body.created).toBeGreaterThanOrEqual(before);
    expect(await row(p.uuid)).toMatchObject({ flags: 2 });
  });
});

it('the export has the voice channel of the own listing', async () => {
  await admin('PUT', '/v1/admin/voice-channels', { channels: [{ id: '123456789012345678', name: 'Party 1' }] });
  const token = await signIn(player());
  const made = await call('POST', '/v1/party/garden/listings', { token, body: { ...listing, voice: true } });
  expect(made.body.listing.voice.name).toBe('Party 1');
  const { body } = await call('GET', '/v1/privacy/export', { token });
  expect(body.partyListings[0].voice).toEqual(made.body.listing.voice);
});

describe('sign-in nonces', () => {
  async function joined() {
    const p = player();
    const { nonce, expires } = (await call('POST', '/v1/auth/start', { body: { name: p.name } })).body;
    joins.set(await serverIdOf(nonce), p);
    return { p, expires, body: { name: p.name, nonce } };
  }

  it('is used up for both purposes by either one', async () => {
    for (const [first, second] of [['/v1/auth/finish', '/v1/access/check'], ['/v1/access/check', '/v1/auth/finish']]) {
      const { body } = await joined();
      expect((await call('POST', first, { body })).status).toBe(200);
      expect((await call('POST', second, { body })).status).toBe(401);
    }
  });

  it('stays used when the cleanup runs while Mojang is still answering a second call', async () => {
    const { body, expires } = await joined();
    expect((await call('POST', '/v1/auth/finish', { body })).status).toBe(200);
    // Mojang may take 5 seconds: the second call began before the nonce ended and stores it after.
    const late = duringDb('INTO auth_nonces', () => housekeeping(env, expires + 1000, false));
    expect((await callOn(late, 'POST', '/v1/auth/finish', { body })).status).toBe(401);
    await housekeeping(env, expires + 10 * 60 * 1000, false);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM auth_nonces WHERE nonce = ?1').bind(body.nonce).first('n')).toBe(0);
  });
});

describe('sessions of one account', () => {
  it('two sign-ins share a generation; logout and a ban end both, and lifting the ban revives neither', async () => {
    const p = player();
    const [a, b] = [await signIn(p), await signIn(p)];
    const status = async (token) => (await call('GET', '/v1/me', { token })).status;
    expect([await status(a), await status(b)]).toEqual([200, 200]);
    await call('POST', '/v1/auth/logout', { token: a });
    expect([await status(a), await status(b)]).toEqual([401, 401]);
    const c = await signIn(p);
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, banned: true });
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, banned: false });
    expect(await status(c)).toBe(401);
    expect(await status(await signIn(p))).toBe(200);
  });
});

describe('health says whether the rate limits work', () => {
  const health = async (e, headers = { 'cf-connecting-ip': '203.0.113.20' }) =>
    (await handle(new Request('https://api.test/v1/health', { headers }), e)).json();

  it('true with all limiters and an address, false when one is missing or the address is hidden', async () => {
    expect((await health(env)).limits).toBe(true);
    expect((await health({ ...env, ACCOUNT_RARE: undefined })).limits).toBe(false);
    expect((await health(env, {})).limits).toBe(false);
  });
});

it('headers a client can set do not change who is counted', async () => {
  let last;
  for (let i = 0; i < 70 && last !== 429; i++) {
    const headers = { 'cf-connecting-ip': '203.0.113.21', 'x-forwarded-for': `198.51.100.${i}`, 'x-real-ip': `198.51.100.${i}`, 'true-client-ip': `198.51.100.${i}` };
    last = (await call('POST', '/v1/auth/start', { body: { name: `hdr_${i}` }, headers })).status;
  }
  expect(last).toBe(429);
});
