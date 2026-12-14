import { describe, expect, it } from 'vitest';
import { admin, call, player, signIn } from './helpers.js';

describe('cosmetics', () => {
  it('lists the catalogue without a sign-in', async () => {
    const r = await call('GET', '/v1/cosmetics/catalogue');
    expect(r.status).toBe(200);
    expect(r.body.cosmetics.some((c) => c.id === 'name_color.gold')).toBe(true);
  });

  it('lets anyone wear free items and clear a slot', async () => {
    const token = await signIn(player());
    const put = await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'name_color', cosmeticId: 'name_color.aqua' } });
    expect(put.status).toBe(200);
    let mine = (await call('GET', '/v1/cosmetics/mine', { token })).body;
    expect(mine.equipped).toEqual({ name_color: 'name_color.aqua' });
    expect(mine.owned).toContain('name_color.gold');
    await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'name_color', cosmeticId: null } });
    mine = (await call('GET', '/v1/cosmetics/mine', { token })).body;
    expect(mine.equipped).toEqual({});
  });

  it('refuses granted items until the server grants them', async () => {
    const p = player();
    const token = await signIn(p);
    const body = { slot: 'cape', cosmeticId: 'cape.founder' };
    expect((await call('PUT', '/v1/cosmetics/equipped', { token, body })).status).toBe(403);
    expect((await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'cape.founder', source: 'founder' })).status).toBe(201);
    expect((await call('PUT', '/v1/cosmetics/equipped', { token, body })).status).toBe(200);
    expect((await call('GET', '/v1/cosmetics/mine', { token })).body.unlocks[0]).toMatchObject({ cosmetic_id: 'cape.founder', source: 'founder' });
    // Revoking takes it off too.
    expect((await admin('DELETE', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'cape.founder' })).status).toBe(204);
    expect((await call('GET', '/v1/cosmetics/mine', { token })).body.equipped).toEqual({});
  });

  it('checks slot and id', async () => {
    const token = await signIn(player());
    expect((await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'cape', cosmeticId: 'name_color.gold' } })).status).toBe(400);
    expect((await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'boots', cosmeticId: 'x' } })).status).toBe(400);
    expect((await call('PUT', '/v1/cosmetics/equipped', { token, body: { slot: 'hat', cosmeticId: 'hat.nope' } })).status).toBe(404);
  });

  it('looks up what nearby players wear, mod users only, hiding flagged accounts', async () => {
    const a = player();
    const b = player();
    const c = player();
    const ta = await signIn(a);
    const tb = await signIn(b);
    const tc = await signIn(c);
    await call('PUT', '/v1/cosmetics/equipped', { token: ta, body: { slot: 'name_color', cosmeticId: 'name_color.gold' } });
    await call('PUT', '/v1/cosmetics/equipped', { token: ta, body: { slot: 'hud_theme', cosmeticId: 'hud_theme.night' } });
    await call('PUT', '/v1/cosmetics/equipped', { token: tc, body: { slot: 'name_color', cosmeticId: 'name_color.aqua' } });
    await admin('POST', '/v1/admin/flags', { uuid: c.uuid, shadow: true });
    const dashed = `${a.uuid.slice(0, 8)}-${a.uuid.slice(8, 12)}-${a.uuid.slice(12, 16)}-${a.uuid.slice(16, 20)}-${a.uuid.slice(20)}`;
    const r = await call('POST', '/v1/cosmetics/lookup', { token: tb, body: { uuids: [dashed, b.uuid, c.uuid, 'junk'] } });
    expect(r.status).toBe(200);
    expect(r.body.players).toEqual({ [a.uuid]: { name_color: 'name_color.gold', hud_theme: 'hud_theme.night' } });
  });

  it('caps the lookup at 100 uuids and needs a sign-in', async () => {
    const token = await signIn(player());
    const uuids = Array.from({ length: 101 }, (_, i) => i.toString(16).padStart(32, '0'));
    expect((await call('POST', '/v1/cosmetics/lookup', { token, body: { uuids } })).status).toBe(400);
    expect((await call('POST', '/v1/cosmetics/lookup', { token, body: { uuids: uuids.slice(0, 100) } })).status).toBe(200);
    expect((await call('POST', '/v1/cosmetics/lookup', { body: { uuids: [] } })).status).toBe(401);
  });
});

describe('admin', () => {
  it('needs the admin token', async () => {
    const r = await call('POST', '/v1/admin/unlocks', { token: 'wrong', body: {} });
    expect(r.status).toBe(401);
  });

  it('bans end sessions at once and block sign-in; everything is audited', async () => {
    const p = player();
    const token = await signIn(p);
    expect((await admin('POST', '/v1/admin/flags', { uuid: p.uuid, banned: true })).body).toMatchObject({ banned: true });
    expect((await call('GET', '/v1/me', { token })).status).toBe(401);
    await expect(signIn(p)).rejects.toThrow(/finish 403/);
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, banned: false });
    await signIn(p);
    const audit = (await admin('GET', '/v1/admin/audit?limit=5')).body.entries;
    expect(audit[0]).toMatchObject({ actor: 'test', action: 'flags', target: p.uuid });
  });

  it('grants only to players who signed in, and only known items', async () => {
    const p = player();
    expect((await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'hat.party_hat' })).status).toBe(404);
    await signIn(p);
    expect((await admin('POST', '/v1/admin/unlocks', { uuid: p.uuid, cosmeticId: 'hat.unknown' })).status).toBe(404);
  });
});
