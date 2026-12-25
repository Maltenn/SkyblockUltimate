// The parts of the backend working together: moderation reaching open listings, and the privacy export and delete
// covering what the party finder and the purchase records keep.
import { describe, expect, it } from 'vitest';
import { handle } from '../src/app.js';
import { admin, call, env, player, signIn } from './helpers.js';

const listing = { tier: 'T5', slotsMax: 3, note: 'need tank' };

async function leader() {
  const p = player();
  const token = await signIn(p);
  const { body } = await call('POST', '/v1/party/slayer/listings', { token, body: listing });
  return { ...p, token, id: body.listing.id };
}

const seenBy = async (token, id) =>
  (await call('GET', '/v1/party/slayer/listings', { token })).body.listings.some((l) => l.id === id);

describe('moderation and open listings', () => {
  it('hides the open listing of a shadow-flagged leader from others, and shows it again when lifted', async () => {
    const l = await leader();
    const other = await signIn(player());
    expect(await seenBy(other, l.id)).toBe(true);
    expect((await admin('POST', '/v1/admin/flags', { uuid: l.uuid, shadow: true })).body.lobbiesReached).toBe(true);
    expect(await seenBy(other, l.id)).toBe(false);
    expect(await seenBy(l.token, l.id)).toBe(true);
    await admin('POST', '/v1/admin/flags', { uuid: l.uuid, shadow: false });
    expect(await seenBy(other, l.id)).toBe(true);
  });

  it('takes the open listing of a banned leader down', async () => {
    const l = await leader();
    const other = await signIn(player());
    await admin('POST', '/v1/admin/flags', { uuid: l.uuid, banned: true });
    expect(await seenBy(other, l.id)).toBe(false);
  });
});

describe('a flag set while a listing is being made', () => {
  /** Makes a listing; the flag is stored just before the lobby gets it, after the session was checked. */
  async function createDuring(flag) {
    const p = player();
    const token = await signIn(p);
    const get = (id) => {
      const stub = env.LOBBIES.get(id);
      return new Proxy(stub, {
        get: (t, key) =>
          key === 'create'
            ? async (...args) => {
                await env.DB.prepare('UPDATE accounts SET flags = flags | ?2 WHERE uuid = ?1').bind(p.uuid, flag).run();
                return t.create(...args);
              }
            : (...args) => t[key](...args),
      });
    };
    const slow = { ...env, LOBBIES: { idFromName: (n) => env.LOBBIES.idFromName(n), get } };
    const request = new Request('https://api.test/v1/party/slayer/listings', {
      method: 'POST', headers: { authorization: `Bearer ${token}` }, body: JSON.stringify(listing),
    });
    const res = await handle(request, slow);
    const { body } = await call('GET', '/v1/party/slayer/listings', { token: await signIn(player()) });
    return { status: res.status, visible: body.listings.some((l) => l.leaderUuid === p.uuid) };
  }

  it('leaves nothing of a banned player', async () => {
    expect(await createDuring(1)).toEqual({ status: 403, visible: false });
  });

  it('hides the listing of a shadow-flagged player and tells them nothing', async () => {
    expect(await createDuring(2)).toEqual({ status: 201, visible: false });
  });
});

describe('privacy over all parts', () => {
  it('exports sent reports, the purchase and the listing, and keeps the purchase after a delete', async () => {
    const l = await leader();
    const p = player();
    const token = await signIn(p);
    const orderRef = `T-${p.uuid}`;
    expect((await admin('POST', '/v1/admin/access', { orderRef, uuid: p.uuid })).status).toBe(201);
    expect((await call('POST', `/v1/party/slayer/listings/${l.id}/report`, { token, body: { reason: 'scam' } })).status).toBe(201);
    const mine = await call('POST', '/v1/party/diana/listings', { token, body: listing });
    expect(mine.status).toBe(201);

    const { body } = await call('GET', '/v1/privacy/export', { token });
    expect(body.reports.sent).toHaveLength(1);
    expect(body.clientPurchases.map((c) => c.order_ref)).toEqual([orderRef]);
    expect(body.partyListings.map((x) => x.id)).toEqual([mine.body.listing.id]);

    const gone = await call('DELETE', '/v1/privacy/account', { token });
    expect(gone).toMatchObject({ status: 200, body: { kept: ['clientPurchases'] } });
    expect((await call('GET', '/v1/me', { token })).status).toBe(401);
    expect((await admin('GET', `/v1/admin/access?uuid=${p.uuid}`)).body.access).toHaveLength(1);
    const { body: left } = await admin('GET', '/v1/admin/reports?status=open&limit=100');
    expect(JSON.stringify(left)).not.toContain(p.uuid);
  });
});
