// A player banned from the online features can still see and delete what we keep, and nothing more.
import { describe, expect, it } from 'vitest';
import { serverIdOf } from '../src/auth.js';
import { admin, call, env, joins, player, signIn } from './helpers.js';

const PROFILE = '1234abcd-1234-abcd-1234-abcd1234abcd';
const EXPORT = '/v1/privacy/export';
const DELETE = '/v1/privacy/delete';

/** The two steps of a sign-in without its end: a nonce and the join at Mojang. */
async function joined(p, headers) {
  const { nonce } = (await call('POST', '/v1/auth/start', { body: { name: p.name }, headers })).body;
  joins.set(await serverIdOf(nonce), p);
  return { name: p.name, nonce };
}
const byJoin = async (path, p) => call('POST', path, { body: await joined(p) });
const flag = (p, flags) => admin('POST', '/v1/admin/flags', { uuid: p.uuid, ...flags });
const row = (p) => env.DB.prepare('SELECT * FROM accounts WHERE uuid = ?1').bind(p.uuid).first();
const rows = (table, p) => env.DB.prepare(`SELECT COUNT(*) AS n FROM ${table} WHERE uuid = ?1`).bind(p.uuid).first('n');

async function banned() {
  const p = player();
  const token = await signIn(p);
  await call('PUT', `/v1/profiles/${PROFILE}`, { token, body: { cuteName: 'Kiwi' } });
  await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'hat.party_hat' });
  await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'hat', cosmeticId: 'hat.party_hat' } });
  await flag(p, { banned: true });
  return { ...p, token };
}

describe('a banned player and their data', () => {
  it('gets everything we keep, and is told about the ban', async () => {
    const p = await banned();
    const before = await row(p);
    const { status, body } = await byJoin(EXPORT, p);
    expect(status).toBe(200);
    expect(body.account).toMatchObject({ uuid: p.uuid, name: p.name, banned: true });
    expect(body.profiles).toHaveLength(1);
    expect(body.unlocks).toHaveLength(1);
    expect(body.equipped).toHaveLength(1);
    expect(body.note).toContain('does not lift');
    expect(body).not.toHaveProperty('token');
    expect(await row(p)).toEqual(before);
  });

  it('can delete it; only the uuid and the ban stay, and the ban holds', async () => {
    const p = await banned();
    const r = await byJoin(DELETE, p);
    expect(r.status).toBe(200);
    expect(r.body.kept).toEqual(['ban']);
    expect(await row(p)).toEqual({ uuid: p.uuid, name: '', created: 0, last_seen: 0, flags: 1, session_gen: expect.any(Number) });
    for (const table of ['profiles', 'unlocks', 'equipped', 'quest_done', 'party_open']) expect(await rows(table, p), table).toBe(0);
    await expect(signIn(p)).rejects.toThrow(/403.*banned/);
    // Doing it again changes nothing, and the export shows what is left.
    expect((await byJoin(DELETE, p)).body.kept).toEqual(['ban']);
    expect((await byJoin(EXPORT, p)).body).toMatchObject({ account: { uuid: p.uuid, banned: true }, profiles: [], unlocks: [], equipped: [] });
  });

  it('keeps the purchase record too, and says so', async () => {
    const p = await banned();
    await admin('POST', '/v1/admin/access', { orderRef: `B-${p.uuid}`, uuid: p.uuid });
    expect((await byJoin(DELETE, p)).body.kept).toEqual(['clientPurchases', 'ban']);
    expect((await byJoin(EXPORT, p)).body.clientPurchases).toHaveLength(1);
  });

  it('opens nothing else: neither the old session nor the join works anywhere', async () => {
    const p = await banned();
    for (const [method, path] of [
      ['GET', '/v1/me'], ['GET', EXPORT], ['DELETE', '/v1/privacy/account'], ['GET', '/v1/party/slayer/listings'],
      ['GET', '/v1/cosmetics/mine'], ['PUT', '/v1/privacy/leaderboard'],
    ]) {
      const body = method === 'PUT' ? await joined(p) : undefined;
      expect((await call(method, path, { token: p.token, body })).status, path).toBe(401);
    }
    await byJoin(EXPORT, p);
    expect((await call('POST', '/v1/auth/finish', { body: await joined(p) })).status).toBe(403);
  });

  it('can start fresh once the ban is lifted after a delete', async () => {
    const p = await banned();
    await byJoin(DELETE, p);
    await flag(p, { banned: false });
    const me = await call('GET', '/v1/me', { token: await signIn(p) });
    expect(me.body).toMatchObject({ name: p.name, profiles: [] });
    expect(me.body.created).toBeGreaterThan(0);
  });
});

describe('proof of who is asking', () => {
  it('needs a fresh join at Mojang by that player', async () => {
    const p = await banned();
    for (const path of [EXPORT, DELETE]) {
      const { nonce } = (await call('POST', '/v1/auth/start', { body: { name: p.name } })).body;
      expect((await call('POST', path, { body: { name: p.name, nonce } })).body.error).toBe('not_joined');
      expect((await call('POST', path, { body: { name: p.name } })).status).toBe(400);
      expect((await call('POST', path, { body: { name: p.name, nonce: 'ab'.repeat(20) } })).status).toBe(401);
      const used = await joined(player());
      expect((await call('POST', path, { body: used })).status).toBeLessThan(300);
      expect((await call('POST', path, { body: used })).body.error).toBe('bad_nonce');
    }
    expect((await row(p)).name).toBe(p.name);
  });

  it('answers the player Mojang names, never one from the request', async () => {
    const victim = await banned();
    const other = player();
    const r = await call('POST', DELETE, { body: { ...(await joined(other)), uuid: victim.uuid } });
    expect(r.status).toBe(204);
    expect((await row(victim)).name).toBe(victim.name);
  });
});

describe('players who are not banned', () => {
  it('a shadow flag shows neither in the export nor after a delete', async () => {
    const [shadow, plain] = [player(), player()];
    for (const p of [shadow, plain]) await signIn(p);
    await flag(shadow, { shadow: true });
    const shape = ({ status, body }) => ({ status, body: body && { ...body, exported: 0, account: body.account && Object.keys(body.account) } });
    expect(shape(await byJoin(EXPORT, shadow))).toEqual(shape(await byJoin(EXPORT, plain)));
    expect(shape(await byJoin(DELETE, shadow))).toEqual(shape(await byJoin(DELETE, plain)));
    expect(shape(await byJoin(EXPORT, shadow))).toEqual(shape(await byJoin(EXPORT, plain)));
    expect((await row(shadow)).flags).toBe(2);
  });

  it('leaves no account behind for somebody we do not know', async () => {
    const p = player();
    expect((await byJoin(EXPORT, p)).body.account).toBe(null);
    expect((await byJoin(DELETE, p)).status).toBe(204);
    expect(await row(p)).toBe(null);
  });
});

describe('limits', () => {
  it('counts these calls per address, and per account', async () => {
    const body = { name: 'x', nonce: '0'.repeat(40) };
    let last;
    for (let i = 0; i < 70 && last?.status !== 429; i++) {
      last = await call('POST', EXPORT, { body, headers: { 'cf-connecting-ip': '203.0.113.77' } });
    }
    expect(last.status).toBe(429);
    // From a new address each time, so only the account's own limit is left.
    const p = await banned();
    last = null;
    for (let i = 0; i < 30 && last?.status !== 429; i++) {
      const headers = { 'cf-connecting-ip': `198.51.100.${i}` };
      last = await call('POST', EXPORT, { body: await joined(p, headers), headers });
    }
    expect(last.body.error).toBe('rate_limited');
  });
});
