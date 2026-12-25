import { describe, expect, it, vi } from 'vitest';
import { call, joins, player, signIn } from './helpers.js';
import { serverIdOf } from '../src/auth.js';

describe('Mojang sign-in', () => {
  it('signs in with a server-issued nonce and takes the UUID from Mojang', async () => {
    const p = player();
    const start = await call('POST', '/v1/auth/start', { body: { name: p.name } });
    expect(start.status).toBe(200);
    expect(start.body.nonce).toMatch(/^[0-9a-f]{40}$/);
    joins.set(await serverIdOf(start.body.nonce), p);
    const finish = await call('POST', '/v1/auth/finish', { body: { name: p.name, nonce: start.body.nonce } });
    expect(finish.status).toBe(200);
    expect(finish.body.uuid).toBe(p.uuid);
    const me = await call('GET', '/v1/me', { token: finish.body.token });
    expect(me.status).toBe(200);
    expect(me.body).toMatchObject({ uuid: p.uuid, name: p.name, leaderboardOptIn: false, profiles: [] });
  });

  it('refuses a nonce we never issued (a join replayed from another server)', async () => {
    const p = player();
    const foreign = 'ab'.repeat(20);
    joins.set(foreign, p);
    joins.set(await serverIdOf(foreign), p);
    const r = await call('POST', '/v1/auth/finish', { body: { name: p.name, nonce: foreign } });
    expect(r.status).toBe(401);
    expect(r.body.error).toBe('bad_nonce');
  });

  it('refuses a join with the bare nonce, which could be the id of a login on another server', async () => {
    const p = player();
    const start = await call('POST', '/v1/auth/start', { body: { name: p.name } });
    joins.set(start.body.nonce, p);
    const r = await call('POST', '/v1/auth/finish', { body: { name: p.name, nonce: start.body.nonce } });
    expect(r.status).toBe(401);
    expect(r.body.error).toBe('not_joined');
  });

  it('computes the same serverId as the mod (SessionServiceJoinTest)', async () => {
    expect(await serverIdOf('0'.repeat(40))).toBe('2b7a4ea38fe1b4b9fa6a269b702c1beb7887e38c');
  });

  it('uses each nonce once', async () => {
    const p = player();
    const start = await call('POST', '/v1/auth/start', { body: { name: p.name } });
    joins.set(await serverIdOf(start.body.nonce), p);
    const body = { name: p.name, nonce: start.body.nonce };
    expect((await call('POST', '/v1/auth/finish', { body })).status).toBe(200);
    expect((await call('POST', '/v1/auth/finish', { body })).status).toBe(401);
  });

  it('refuses a nonce issued for another name', async () => {
    const p = player();
    const q = player();
    const start = await call('POST', '/v1/auth/start', { body: { name: q.name } });
    joins.set(await serverIdOf(start.body.nonce), p);
    const r = await call('POST', '/v1/auth/finish', { body: { name: p.name, nonce: start.body.nonce } });
    expect(r.status).toBe(401);
  });

  it('fails when Mojang did not see the join', async () => {
    const p = player();
    const start = await call('POST', '/v1/auth/start', { body: { name: p.name } });
    const r = await call('POST', '/v1/auth/finish', { body: { name: p.name, nonce: start.body.nonce } });
    expect(r.status).toBe(401);
    expect(r.body.error).toBe('not_joined');
  });

  it('refuses an expired nonce', async () => {
    const p = player();
    const start = await call('POST', '/v1/auth/start', { body: { name: p.name } });
    joins.set(await serverIdOf(start.body.nonce), p);
    const later = vi.spyOn(Date, 'now').mockReturnValue(start.body.expires + 1);
    const r = await call('POST', '/v1/auth/finish', { body: { name: p.name, nonce: start.body.nonce } });
    later.mockRestore();
    expect(r.status).toBe(401);
    expect(r.body.error).toBe('bad_nonce');
  });

  it('limits sign-in attempts per name', async () => {
    const p = player();
    for (let i = 0; i < 5; i++) expect((await call('POST', '/v1/auth/start', { body: { name: p.name } })).status).toBe(200);
    expect((await call('POST', '/v1/auth/start', { body: { name: p.name } })).status).toBe(429);
  });

  it('rejects bad names', async () => {
    expect((await call('POST', '/v1/auth/start', { body: { name: 'no spaces' } })).status).toBe(400);
    expect((await call('POST', '/v1/auth/start', { body: { name: 'x'.repeat(17) } })).status).toBe(400);
  });

  it('updates the name after a Mojang name change', async () => {
    const p = player();
    await signIn(p);
    const renamed = { uuid: p.uuid, name: `${p.name.slice(0, 13)}new` };
    const token = await signIn(renamed);
    expect((await call('GET', '/v1/me', { token })).body.name).toBe(renamed.name);
  });
});

describe('sessions', () => {
  it('needs a token', async () => {
    expect((await call('GET', '/v1/me')).status).toBe(401);
    expect((await call('GET', '/v1/me', { token: 'garbage' })).status).toBe(401);
  });

  it('rejects a tampered token', async () => {
    const token = await signIn(player());
    const [body, sig] = token.split('.');
    const payload = JSON.parse(atob(body.replaceAll('-', '+').replaceAll('_', '/')));
    payload.u = 'f'.repeat(32);
    const forged = `${btoa(JSON.stringify(payload)).replaceAll('+', '-').replaceAll('/', '_').replace(/=+$/, '')}.${sig}`;
    expect((await call('GET', '/v1/me', { token: forged })).status).toBe(401);
  });

  it('logout ends every session', async () => {
    const p = player();
    const a = await signIn(p);
    const b = await signIn(p);
    expect((await call('POST', '/v1/auth/logout', { token: a })).status).toBe(204);
    expect((await call('GET', '/v1/me', { token: a })).status).toBe(401);
    expect((await call('GET', '/v1/me', { token: b })).status).toBe(401);
  });
});

describe('switches and routing', () => {
  it('health answers even when switched off', async () => {
    expect((await call('GET', '/v1/health')).body).toMatchObject({ ok: true, version: 1, enabled: true });
  });

  it('answers 404 and 405', async () => {
    expect((await call('GET', '/nope')).status).toBe(404);
    expect((await call('DELETE', '/v1/me')).status).toBe(405);
  });
});
