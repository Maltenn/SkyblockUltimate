import { describe, expect, it } from 'vitest';
import { handle, housekeeping } from '../src/app.js';
import { admin, call, env, player, signIn } from './helpers.js';

const PROFILE = '1234abcd-1234-abcd-1234-abcd1234abcd';

describe('profiles', () => {
  it('registers, updates and forgets SkyBlock profiles', async () => {
    const token = await signIn(player());
    const put = await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: { cuteName: 'Apple', gameMode: 'ironman' } });
    expect(put.status).toBe(201);
    expect((await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} })).status).toBe(200);
    let me = (await call('GET', '/v1/me', { token })).body;
    expect(me.profiles).toHaveLength(1);
    expect(me.profiles[0]).toMatchObject({ profile_id: PROFILE.replaceAll('-', ''), cute_name: 'Apple', game_mode: 'ironman' });
    expect((await call('DELETE', `/v1/profiles/${PROFILE}`, { token })).status).toBe(204);
    me = (await call('GET', '/v1/me', { token })).body;
    expect(me.profiles).toHaveLength(0);
  });

  it('checks the input', async () => {
    const token = await signIn(player());
    expect((await call('PUT', '/v1/profiles/not-a-uuid', { token, body: {} })).status).toBe(400);
    expect((await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: { cuteName: 'Bad Name!' } })).status).toBe(400);
    expect((await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: { gameMode: 'creative' } })).status).toBe(400);
  });

  it('caps the number of profiles', async () => {
    const token = await signIn(player());
    for (let i = 0; i < 12; i++) {
      const id = i.toString(16).padStart(32, '0');
      expect((await call('PUT', `/v1/profiles/${id}`, { token, body: {} })).status).toBe(201);
    }
    expect((await call('PUT', `/v1/profiles/${'f'.repeat(32)}`, { token, body: {} })).status).toBe(409);
  });
});

describe('privacy', () => {
  it('exports everything kept about the caller', async () => {
    const p = player();
    const token = await signIn(p);
    await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: { cuteName: 'Kiwi' } });
    await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'name_color', cosmeticId: 'name_color.gold' } });
    const r = await call('GET', '/v1/privacy/export', { token });
    expect(r.status).toBe(200);
    expect(r.body.account).toMatchObject({ uuid: p.uuid, name: p.name });
    expect(r.body.profiles).toHaveLength(1);
    expect(r.body.equipped).toEqual([{ slot: 'name_color', cosmetic_id: 'name_color.gold' }]);
  });

  it('turns the leaderboard opt-in on and off (off by default)', async () => {
    const token = await signIn(player());
    expect((await call('GET', '/v1/me', { token })).body.leaderboardOptIn).toBe(false);
    await call('PUT', '/v1/privacy/leaderboard', { token, body: { optIn: true } });
    expect((await call('GET', '/v1/me', { token })).body.leaderboardOptIn).toBe(true);
    await call('PUT', '/v1/privacy/leaderboard', { token, body: { optIn: false } });
    expect((await call('GET', '/v1/me', { token })).body.leaderboardOptIn).toBe(false);
  });

  it('deletes the account and all its data', async () => {
    const p = player();
    const token = await signIn(p);
    await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
    await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'hat.party_hat' });
    await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'hat', cosmeticId: 'hat.party_hat' } });
    await call('POST', '/v1/party/fishing/listings', { token, body: { tier: 'any', slotsMax: 4 } });
    expect((await call('DELETE', '/v1/privacy/account', { token })).status).toBe(204);
    expect((await call('GET', '/v1/me', { token })).status).toBe(401);
    for (const table of ['accounts', 'profiles', 'unlocks', 'equipped']) {
      const n = await env.DB.prepare(`SELECT COUNT(*) AS n FROM ${table} WHERE uuid = ?1`).bind(p.uuid).first('n');
      expect(n, table).toBe(0);
    }
    const other = await signIn(player());
    const listings = (await call('GET', '/v1/party/fishing/listings', { token: other })).body.listings;
    expect(listings.some((l) => l.leaderUuid === p.uuid)).toBe(false);
  });

  it('keeps only a bare marker when a shadow-flagged player deletes', async () => {
    const p = player();
    const token = await signIn(p);
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, shadow: true });
    await call('PUT', '/v1/privacy/leaderboard', { token, body: { optIn: true } });
    expect((await call('DELETE', '/v1/privacy/account', { token })).status).toBe(204);
    const row = await env.DB.prepare('SELECT name, flags FROM accounts WHERE uuid = ?1').bind(p.uuid).first();
    expect(row).toEqual({ name: '', flags: 2 });
  });
});

describe('kill switch and housekeeping', () => {
  it('keeps only a bare marker of a banned account unused for 18 months', async () => {
    const p = player();
    await signIn(p);
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, banned: true });
    await env.DB.prepare('UPDATE accounts SET last_seen = 0 WHERE uuid = ?1').bind(p.uuid).run();
    await housekeeping(env);
    const row = await env.DB.prepare('SELECT name, flags FROM accounts WHERE uuid = ?1').bind(p.uuid).first();
    expect(row).toEqual({ name: '', flags: 1 });
  });

  it('answers 503 everywhere but health when switched off', async () => {
    const off = { ...env, BACKEND_ENABLED: 'false' };
    const r = await handle(new Request('https://api.test/v1/me'), off);
    expect(r.status).toBe(503);
    expect((await handle(new Request('https://api.test/v1/health'), off)).status).toBe(200);
  });

  it('deletes expired nonces and accounts unused for 18 months', async () => {
    const p = player();
    const q = player();
    const token = await signIn(p);
    await signIn(q);
    await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: {} });
    await env.DB.prepare('UPDATE accounts SET last_seen = 0 WHERE uuid = ?1').bind(p.uuid).run();
    await env.DB.prepare("INSERT INTO auth_nonces (nonce, name, expires) VALUES ('old', 'x', 1)").run();
    await housekeeping(env);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM accounts WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM profiles WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM accounts WHERE uuid = ?1').bind(q.uuid).first('n')).toBe(1);
    expect(await env.DB.prepare("SELECT COUNT(*) AS n FROM auth_nonces WHERE nonce = 'old'").first('n')).toBe(0);
  });
});
