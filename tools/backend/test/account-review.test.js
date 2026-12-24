// What happens when two requests meet, when a step fails halfway, and what a call costs in D1 rows.
import { beforeEach, describe, expect, it } from 'vitest';
import { handle, housekeeping } from '../src/app.js';
import { COSMETICS } from '../src/catalogue.js';
import { forgetMemory } from '../src/datarepo.js';
import { admin, call, env, player, signIn } from './helpers.js';

const PROFILE = '1234abcd1234abcd1234abcd1234abcd';

/** A D1 database that runs `before(sql)` ahead of every single statement and reports its rows to `after(meta, sql)`. */
function watched(before, after = () => {}) {
  const wrap = (stmt, sql) => ({
    real: stmt,
    bind: (...args) => wrap(stmt.bind(...args), sql),
    async all() {
      await before(sql);
      const r = await stmt.all();
      after(r.meta, sql);
      return r;
    },
    async run() {
      return this.all();
    },
    async first(column) {
      const row = (await this.all()).results[0] ?? null;
      return row && column ? row[column] : row;
    },
  });
  return {
    prepare: (sql) => wrap(env.DB.prepare(sql), sql),
    async batch(stmts) {
      const all = await env.DB.batch(stmts.map((s) => s.real));
      all.forEach((r) => after(r.meta, 'batch'));
      return all;
    },
  };
}

/** Runs `action` once, right before the first statement whose SQL has `part`. */
function meanwhile(part, action) {
  let fired = false;
  return {
    ...env,
    LOBBIES: env.LOBBIES,
    DB: watched(async (sql) => {
      if (fired || !sql.includes(part)) return;
      fired = true;
      await action();
    }),
  };
}

async function callOn(on, method, path, { body, token } = {}) {
  const headers = { authorization: `Bearer ${token}`, 'content-type': 'application/json' };
  const res = await handle(new Request(`https://api.test${path}`, { method, headers, body: body && JSON.stringify(body) }), on);
  const text = await res.text();
  return { status: res.status, body: text ? JSON.parse(text) : null };
}

const count = (table, uuid) => env.DB.prepare(`SELECT COUNT(*) AS n FROM ${table} WHERE uuid = ?1`).bind(uuid).first('n');

async function quests(list) {
  await env.DB.prepare(
    `INSERT INTO data_cache (name, sequence, body, fetched) VALUES ('quests', 1, ?1, 0)
     ON CONFLICT (name) DO UPDATE SET body = excluded.body`,
  )
    .bind(JSON.stringify(list.map((q) => ({ kind: 'quest', chain: q.id, step: 1, proof: 'live', requires: [], ...q }))))
    .run();
  forgetMemory();
}

describe('profiles: two requests at once', () => {
  it('never goes over the limit of 12', async () => {
    const p = player();
    const token = await signIn(p);
    for (let i = 0; i < 11; i++) await call('PUT', `/v1/profiles/${i.toString(16).padStart(32, '0')}`, { token, body: {} });
    const on = meanwhile('INSERT INTO profiles', () => call('PUT', `/v1/profiles/${'e'.repeat(32)}`, { token, body: {} }));
    const r = await callOn(on, 'PUT', `/v1/profiles/${'f'.repeat(32)}`, { token, body: {} });
    expect(r.status).toBe(409);
    expect(await count('profiles', p.uuid)).toBe(12);
    // A known profile can still be updated at the limit.
    expect((await call('PUT', `/v1/profiles/${'e'.repeat(32)}`, { token, body: { cuteName: 'Kiwi' } })).status).toBe(200);
  });

  it('keeps players who share a co-op profile id apart', async () => {
    await quests([{ id: 'a.one' }]);
    const a = player();
    const b = player();
    const ta = await signIn(a);
    const tb = await signIn(b);
    for (const token of [ta, tb]) await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
    await call('PUT', `/v1/profiles/${PROFILE}/quests/a.one`, { token: ta, body: { via: 'live' } });
    await call('DELETE', `/v1/profiles/${PROFILE}`, { token: tb });
    expect(await count('quest_done', a.uuid)).toBe(1);
    expect(await count('profiles', a.uuid)).toBe(1);
  });
});

describe('privacy delete', () => {
  it('leaves nothing behind when another request is still under way', async () => {
    await quests([{ id: 'a.one' }]);
    for (const [part, path, body] of [
      ['INSERT INTO profiles', `/v1/profiles/${'b'.repeat(32)}`, {}],
      ['INSERT INTO equipped', '/v1/cosmetics/equipped', { slot: 'name_color', cosmeticId: 'name_color.gold' }],
      ['INSERT INTO quest_done', `/v1/profiles/${PROFILE}/quests/a.one`, { via: 'live' }],
    ]) {
      const p = player();
      const token = await signIn(p);
      await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
      const on = meanwhile(part, () => call('DELETE', '/v1/privacy/account', { token }));
      const r = await callOn(on, 'PUT', path, { token, body });
      expect(r.status, part).toBe(401);
      for (const table of ['accounts', 'profiles', 'equipped', 'quest_done']) expect(await count(table, p.uuid), `${part}: ${table}`).toBe(0);
    }
  });

  it('can be tried again with the same session when a lobby does not answer', async () => {
    const p = player();
    const token = await signIn(p);
    await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
    const LOBBIES = {
      idFromName: (n) => env.LOBBIES.idFromName(n),
      get: () => ({ forget: async () => Promise.reject(new Error('lobby is down')) }),
    };
    expect((await callOn({ ...env, DB: env.DB, LOBBIES }, 'DELETE', '/v1/privacy/account', { token })).status).toBe(500);
    expect((await call('DELETE', '/v1/privacy/account', { token })).status).toBe(204);
    expect(await count('accounts', p.uuid)).toBe(0);
  });

  it('keeps a marker with the uuid and the moderation flags, nothing else', async () => {
    const p = player();
    const token = await signIn(p);
    await call('PUT', '/v1/privacy/leaderboard', { token, body: { optIn: true } });
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, shadow: true });
    await call('DELETE', '/v1/privacy/account', { token });
    const row = await env.DB.prepare('SELECT name, created, last_seen, flags FROM accounts WHERE uuid = ?1').bind(p.uuid).first();
    expect(row).toEqual({ name: '', created: 0, last_seen: 0, flags: 2 });
    await housekeeping(env);
    expect(await count('accounts', p.uuid)).toBe(1);
    // The player is gone: nothing can be granted to a marker.
    expect((await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'hat.party_hat' })).status).toBe(404);
    // Lifting the flag lets the next cleanup remove it.
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, shadow: false });
    await housekeeping(env);
    expect(await count('accounts', p.uuid)).toBe(0);
  });
});

describe('privacy export', () => {
  it('has the open party listings and what was granted or taken back', async () => {
    const p = player();
    const token = await signIn(p);
    await call('POST', '/v1/party/fishing/listings', { token, body: { tier: 'any', slotsMax: 4, note: 'hello' } });
    await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'hat.party_hat', source: 'event' });
    await admin('DELETE', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'hat.party_hat' });
    const { body } = await call('GET', '/v1/privacy/export', { token });
    expect(body.partyListings).toHaveLength(1);
    expect(body.partyListings[0]).toMatchObject({ activity: 'fishing', leaderUuid: p.uuid, note: 'hello' });
    expect(body.unlockHistory.map((h) => h.action)).toEqual(['unlock.grant', 'unlock.revoke']);
  });

  it('does not say whether there is a shadow flag, only that such records are left out', async () => {
    const p = player();
    const token = await signIn(p);
    const before = (await call('GET', '/v1/privacy/export', { token })).body;
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, shadow: true });
    const after = (await call('GET', '/v1/privacy/export', { token })).body;
    expect({ ...after, exported: 0 }).toEqual({ ...before, exported: 0 });
    expect(after.note).toMatch(/moderation/i);
  });
});

describe('cosmetics', () => {
  const hat = { slot: 'hat', cosmeticId: 'hat.party_hat' };

  it('does not put on an item that is taken back at the same moment', async () => {
    const p = player();
    const token = await signIn(p);
    await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: hat.cosmeticId });
    const on = meanwhile('INSERT INTO equipped', () => admin('DELETE', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: hat.cosmeticId }));
    expect((await callOn(on, 'PUT', '/v1/cosmetics/equipped', { token, body: hat })).status).toBe(403);
    expect(await count('equipped', p.uuid)).toBe(0);
  });

  it('shows only items that are in the catalogue and still owned', async () => {
    const p = player();
    const token = await signIn(p);
    const put = (slot, id) => env.DB.prepare('INSERT INTO equipped VALUES (?1, ?2, ?3)').bind(p.uuid, slot, id).run();
    await put('hat', 'hat.party_hat'); // never granted, as after a free item became a granted one
    await put('back', 'back.retired');
    await put('name_color', 'name_color.gold');
    await env.DB.prepare("INSERT INTO unlocks VALUES (?1, 'back.retired', 'event', 1)").bind(p.uuid).run();
    const worn = { name_color: 'name_color.gold' };
    expect((await call('POST', '/v1/cosmetics/lookup', { token, body: { uuids: [p.uuid] } })).body.players).toEqual({ [p.uuid]: worn });
    const mine = (await call('GET', '/v1/cosmetics/mine', { token })).body;
    expect(mine.equipped).toEqual(worn);
    expect(mine.owned).not.toContain('back.retired');
  });

  it('costs few D1 rows for a full lookup', async () => {
    const uuids = [];
    let token;
    const free = COSMETICS.filter((c) => c.id !== 'name_color.aqua' && c.unlock === 'free');
    for (let i = 0; i < 20; i++) {
      const p = player();
      token = await signIn(p);
      uuids.push(p.uuid);
      for (const c of free) await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: c.slot, cosmeticId: c.id } });
    }
    while (uuids.length < 100) uuids.push(player().uuid);
    let read = 0;
    let written = 0;
    const on = { ...env, LOBBIES: env.LOBBIES, DB: watched(async () => {}, (m) => { read += m.rows_read; written += m.rows_written; }) };
    const r = await callOn(on, 'POST', '/v1/cosmetics/lookup', { token, body: { uuids } });
    expect(Object.keys(r.body.players)).toHaveLength(20);
    expect(written).toBe(0);
    // Index lookups only: it must never scan a table.
    expect(read).toBeLessThan(400);
  });
});

describe('quests', () => {
  let p;
  let token;
  beforeEach(async () => {
    p = player();
    token = await signIn(p);
    await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
  });
  const path = (id) => `/v1/profiles/${PROFILE}/quests/${id}`;

  it('answers with the stored completion when the same one arrives twice at once', async () => {
    await quests([{ id: 'a.one' }]);
    let first;
    const on = meanwhile('INSERT INTO quest_done', async () => {
      first = await call('PUT', path('a.one'), { token, body: { via: 'live' } });
    });
    const second = await callOn(on, 'PUT', path('a.one'), { token, body: { via: 'live' } });
    expect(first.status).toBe(201);
    expect(second).toEqual({ status: 200, body: first.body });
  });

  it('holds the hourly limit when requests arrive together', async () => {
    await quests([{ id: 'a.one' }, { id: 'a.two' }]);
    await env.DB.batch(
      Array.from({ length: 59 }, (_, i) =>
        env.DB.prepare("INSERT INTO quest_done VALUES (?1, ?2, ?3, 'live', ?4)").bind(p.uuid, PROFILE, `old.${i}`, Date.now()),
      ),
    );
    const on = meanwhile('INSERT INTO quest_done', () => call('PUT', path('a.one'), { token, body: { via: 'live' } }));
    expect((await callOn(on, 'PUT', path('a.two'), { token, body: { via: 'live' } })).status).toBe(429);
    expect(await count('quest_done', p.uuid)).toBe(60);
  });

  it('does not wait for a step only the player can tick, but for the steps behind it', async () => {
    await quests([
      { id: 'c.one', chain: 'c', step: 1 },
      { id: 'c.tick', chain: 'c', step: 2, proof: 'self' },
      { id: 'c.three', chain: 'c', step: 3 },
    ]);
    const early = await call('PUT', path('c.three'), { token, body: { via: 'live' } });
    expect(early.body).toMatchObject({ error: 'requires', missing: ['c.one'] });
    await call('PUT', path('c.one'), { token, body: { via: 'live' } });
    expect((await call('PUT', path('c.three'), { token, body: { via: 'live' } })).status).toBe(201);
  });

  it('does not store a quest whose proof it does not know', async () => {
    await quests([{ id: 'a.new', proof: 'guess' }]);
    expect((await call('PUT', path('a.new'), { token, body: { via: 'live' } })).status).toBe(422);
  });

  it('counts a completion by what the quest is today, and keeps one whose quest is gone', async () => {
    await quests([{ id: 'a.one' }, { id: 'a.two' }]);
    await call('PUT', path('a.one'), { token, body: { via: 'live' } });
    await call('PUT', path('a.two'), { token, body: { via: 'live' } });
    await quests([{ id: 'a.one', kind: 'achievement' }]);
    const r = (await call('GET', `/v1/profiles/${PROFILE}/progress`, { token })).body;
    expect(r).toMatchObject({ quests: 0, achievements: 1, xp: 0 });
    expect(r.done).toHaveLength(2);
  });
});

describe('admin', () => {
  it('a ban takes the open party listings away at once', async () => {
    const p = player();
    const token = await signIn(p);
    await call('POST', '/v1/party/fishing/listings', { token, body: { tier: 'any', slotsMax: 4 } });
    const r = await admin('POST', '/v1/admin/flags', { uuid: p.uuid, banned: true });
    expect(r.body).toMatchObject({ banned: true, listingsRemoved: true });
    const other = await signIn(player());
    const { listings } = (await call('GET', '/v1/party/fishing/listings', { token: other })).body;
    expect(listings.some((l) => l.leaderUuid === p.uuid)).toBe(false);
  });

  it('a ban counts even when the lobbies do not answer', async () => {
    const p = player();
    const token = await signIn(p);
    const LOBBIES = { idFromName: () => 'x', get: () => ({ forget: async () => Promise.reject(new Error('down')) }) };
    const r = await callOn({ ...env, DB: env.DB, LOBBIES }, 'POST', '/v1/admin/flags', {
      token: 'test-admin-token',
      body: { uuid: p.uuid, banned: true },
    });
    expect(r).toMatchObject({ status: 200, body: { banned: true, listingsRemoved: false } });
    expect((await call('GET', '/v1/me', { token })).status).toBe(401);
  });

  it('refuses unclear input instead of failing or doing nothing', async () => {
    const p = player();
    await signIn(p);
    expect((await admin('POST', '/v1/admin/flags', { uuid: p.uuid, ban: true })).status).toBe(400);
    expect((await admin('DELETE', '/v1/admin/unlocks', { uuid: p.uuid })).status).toBe(400);
    expect((await admin('DELETE', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'x'.repeat(5000) })).status).toBe(400);
    expect((await admin('GET', '/v1/admin/audit?limit=1.5')).status).toBe(200);
  });
});
