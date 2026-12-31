import { runDurableObjectAlarm, runInDurableObject } from 'cloudflare:test';
import { describe, expect, it } from 'vitest';
import { LOBBY } from '../src/activities.js';
import { cleanNote } from '../src/filter.js';
import { housekeeping } from '../src/app.js';
import { admin, call, env, player, setDiscord, gateway, setHost, signIn } from './helpers.js';

const listingBody = (extra = {}) => ({ tier: 'Voidgloom T4', slotsMax: 4, slotsFilled: 1, tags: ['chill'], ...extra });

/** Opens a finder WebSocket and collects its messages. */
async function openSocket(activity, token) {
  const r = await call('GET', `/v1/party/${activity}/ws`, { token, headers: { upgrade: 'websocket' } });
  expect(r.status).toBe(101);
  const ws = r.res.webSocket;
  const messages = [];
  ws.addEventListener('message', (e) => {
    messages.push(JSON.parse(e.data));
  });
  ws.accept();
  const next = async (type) => {
    for (let i = 0; i < 50; i++) {
      const idx = messages.findIndex((m) => m.type === type);
      if (idx >= 0) return messages.splice(idx, 1)[0];
      await new Promise((res) => setTimeout(res, 10));
    }
    throw new Error(`no ${type} message; got ${JSON.stringify(messages)}`);
  };
  return { ws, messages, next };
}

describe('party finder', () => {
  it('lists the activities', async () => {
    const r = await call('GET', '/v1/party/activities');
    expect(Object.keys(r.body.activities)).toContain('slayer');
    expect(r.body.tags).toContain('chill');
  });

  it('creates, lists, updates and removes a listing', async () => {
    const leader = player();
    const token = await signIn(leader);
    const created = await call('POST', '/v1/party/slayer/listings', { token, body: listingBody({ requirements: { 'slayer.enderman': 4 }, note: 'need 1 more, chill' }) });
    expect(created.status).toBe(201);
    const l = created.body.listing;
    expect(l).toMatchObject({ leaderUuid: leader.uuid, leaderName: leader.name, slots: { max: 4, filled: 1 }, note: 'need 1 more, chill', voice: null });
    expect(l.expires - l.created).toBe(30 * 60 * 1000);

    expect((await call('POST', '/v1/party/slayer/listings', { token, body: listingBody() })).status).toBe(409);

    const other = await signIn(player());
    const list = (await call('GET', '/v1/party/slayer/listings', { token: other })).body.listings;
    expect(list.map((x) => x.id)).toContain(l.id);

    const upd = await call('PATCH', '/v1/party/slayer/listings/mine', { token, body: { slotsFilled: 2, note: 'last spot' } });
    expect(upd.body.listing).toMatchObject({ slots: { max: 4, filled: 2 }, note: 'last spot' });

    expect((await call('DELETE', '/v1/party/slayer/listings/mine', { token })).body).toEqual({ removed: l.id });
    expect((await call('DELETE', '/v1/party/slayer/listings/mine', { token })).status).toBe(404);
  });

  it('closes a listing once the party is full', async () => {
    const token = await signIn(player());
    await call('POST', '/v1/party/mining/listings', { token, body: listingBody({ slotsMax: 2 }) });
    const r = await call('PATCH', '/v1/party/mining/listings/mine', { token, body: { slotsFilled: 2 } });
    expect(r.body.removed).toBeDefined();
  });

  it('validates listings', async () => {
    const token = await signIn(player());
    const bad = async (body) => (await call('POST', '/v1/party/slayer/listings', { token, body })).status;
    expect(await bad(listingBody({ slotsMax: 1 }))).toBe(400);
    expect(await bad(listingBody({ slotsMax: 25 }))).toBe(400);
    expect(await bad(listingBody({ slotsFilled: 4 }))).toBe(400);
    expect(await bad(listingBody({ tier: '' }))).toBe(400);
    expect(await bad(listingBody({ tags: ['made_up'] }))).toBe(400);
    expect(await bad(listingBody({ requirements: { 'Bad Key': 1 } }))).toBe(400);
    expect(await bad(listingBody({ note: 'add me on discord.gg/abc' }))).toBe(400);
    expect((await call('POST', '/v1/party/dungeons/listings', { token, body: listingBody() })).status).toBe(404);
    expect((await call('GET', '/v1/party/slayer/listings')).status).toBe(401);
  });

  it('sends join requests to the leader over the WebSocket', async () => {
    const leader = player();
    const joiner = player();
    const tl = await signIn(leader);
    const tj = await signIn(joiner);
    const sock = await openSocket('diana', tl);
    await sock.next('snapshot');
    const { listing } = (await call('POST', '/v1/party/diana/listings', { token: tl, body: listingBody({ tier: 'Inquis hunt' }) })).body;
    expect((await sock.next('listing.upsert')).listing.id).toBe(listing.id);

    expect((await call('POST', `/v1/party/diana/listings/${listing.id}/join`, { token: tj })).status).toBe(202);
    const req = await sock.next('join.request');
    expect(req).toMatchObject({ listingId: listing.id, uuid: joiner.uuid, name: joiner.name });
    // Asking twice does not notify twice; asking to join your own listing is refused.
    await call('POST', `/v1/party/diana/listings/${listing.id}/join`, { token: tj });
    expect((await call('POST', `/v1/party/diana/listings/${listing.id}/join`, { token: tl })).status).toBe(400);
    const pending = (await call('GET', '/v1/party/diana/listings/mine/requests', { token: tl })).body.requests;
    expect(pending).toHaveLength(1);

    await call('DELETE', '/v1/party/diana/listings/mine', { token: tl });
    expect((await sock.next('listing.remove')).id).toBe(listing.id);
    sock.ws.close();
  });

  it('only the leader sees join requests', async () => {
    const tl = await signIn(player());
    const tj = await signIn(player());
    const bystander = await openSocket('rift', tj);
    await bystander.next('snapshot');
    const { listing } = (await call('POST', '/v1/party/rift/listings', { token: tl, body: listingBody() })).body;
    await bystander.next('listing.upsert');
    await call('POST', `/v1/party/rift/listings/${listing.id}/join`, { token: tj });
    await new Promise((res) => setTimeout(res, 50));
    expect(bystander.messages.some((m) => m.type === 'join.request')).toBe(false);
    await call('DELETE', '/v1/party/rift/listings/mine', { token: tl });
    bystander.ws.close();
  });

  it('takes down a banned player\'s listing and requests, and closes their screen', async () => {
    const leader = player();
    const tl = await signIn(leader);
    const tw = await signIn(player());
    const open = await openSocket('rift', tl);
    await open.next('snapshot');
    const closed = new Promise((res) => open.ws.addEventListener('close', (e) => res(e.code)));
    const { listing } = (await call('POST', '/v1/party/rift/listings', { token: tl, body: listingBody() })).body;
    await admin('POST', '/v1/admin/flags', { uuid: leader.uuid, banned: true });
    const left = (await call('GET', '/v1/party/rift/listings', { token: tw })).body.listings;
    expect(left.some((x) => x.id === listing.id)).toBe(false);
    expect(await Promise.race([closed, new Promise((res) => setTimeout(() => res('still open'), 500))])).toBe(4001);
  });

  it('refuses contact details in the tier and in requirement names', async () => {
    const token = await signIn(player());
    const post = async (extra) => (await call('POST', '/v1/party/slayer/listings', { token, body: listingBody(extra) })).body.error;
    expect(await post({ tier: 'add snap bobby123' })).toBe('bad_tier');
    expect(await post({ tier: 'discord.gg abc' })).toBe('bad_tier');
    expect(await post({ requirements: { 'snap.bobby_123': 1 } })).toBe('bad_requirements');
  });

  it('expires listings with the alarm', async () => {
    const token = await signIn(player());
    const { listing } = (await call('POST', '/v1/party/garden/listings', { token, body: listingBody() })).body;
    const stub = env.LOBBIES.get(env.LOBBIES.idFromName(LOBBY));
    await runInDurableObject(stub, (_obj, state) => {
      state.storage.sql.exec('UPDATE listings SET expires = 1 WHERE id = ?', listing.id);
    });
    await runDurableObjectAlarm(stub);
    const list = (await call('GET', '/v1/party/garden/listings', { token })).body.listings;
    expect(list.some((x) => x.id === listing.id)).toBe(false);
  });
});

describe('voice channel pool', () => {
  it('leases a channel with a Discord invite, and frees it when its time runs out', async () => {
    const before = env.DISCORD_BOT_TOKEN;
    env.DISCORD_BOT_TOKEN = 'test-bot';
    setDiscord(async (req) => {
      expect(req.headers.get('authorization')).toBe('Bot test-bot');
      const body = await req.json();
      expect(body).toMatchObject({ max_uses: 4, unique: true });
      return Response.json({ code: 'abc123' });
    });
    try {
      await admin('PUT', '/v1/admin/voice-channels', { channels: [{ id: '100000000000000001', name: 'Party 1' }] });
      const t1 = await signIn(player());
      const t2 = await signIn(player());
      const first = (await call('POST', '/v1/party/carries/listings', { token: t1, body: listingBody({ voice: true }) })).body.listing;
      expect(first.voice).toEqual({ channelId: '100000000000000001', name: 'Party 1', invite: 'https://discord.gg/abc123' });
      // The pool has one channel, so the next listing gets none.
      const second = (await call('POST', '/v1/party/fishing/listings', { token: t2, body: listingBody({ voice: true }) })).body.listing;
      expect(second.voice).toEqual({ unavailable: true });
      await call('DELETE', '/v1/party/fishing/listings/mine', { token: t2 });
      await call('DELETE', '/v1/party/carries/listings/mine', { token: t1 });
      // Leases that ran out are freed by the cron. The gateway says that nobody is inside.
      await env.DB.prepare('UPDATE voice_channels SET leased_until = 1').run();
      setHost('https://gateway.discord.gg', () => gateway([{ id: '9', channels: [{ id: '100000000000000001' }], voice_states: [] }]));
      await housekeeping(env);
      expect(await env.DB.prepare('SELECT listing_id FROM voice_channels').first('listing_id')).toBeNull();
      const again = (await call('POST', '/v1/party/fishing/listings', { token: t2, body: listingBody({ voice: true }) })).body.listing;
      expect(again.voice.channelId).toBe('100000000000000001');
      await call('DELETE', '/v1/party/fishing/listings/mine', { token: t2 });
    } finally {
      env.DISCORD_BOT_TOKEN = before;
      setDiscord(null);
      setHost('https://gateway.discord.gg', null);
      await admin('PUT', '/v1/admin/voice-channels', { channels: [] });
    }
  });

  it('works without a bot token (channel name only)', async () => {
    await admin('PUT', '/v1/admin/voice-channels', { channels: [{ id: '100000000000000002', name: 'Party 2' }] });
    const token = await signIn(player());
    const l = (await call('POST', '/v1/party/other/listings', { token, body: listingBody({ voice: true }) })).body.listing;
    expect(l.voice).toEqual({ channelId: '100000000000000002', name: 'Party 2', invite: null });
    await call('DELETE', '/v1/party/other/listings/mine', { token });
    await admin('PUT', '/v1/admin/voice-channels', { channels: [] });
  });
});

describe('note filter', () => {
  it.each([
    ['https://example.com', false],
    ['join my discord.gg/xyz', false],
    ['mail me at kid@example.com', false],
    ['call +44 7700 900123', false],
    ['555-123-4567', false],
    ['add me @someone', false],
    ['my insta is x', false],
    ['discord: bobby123', false],
    ['my in\u200bsta is x', false],
    ['T4 voidgloom, 1000000 coins each', true],
    ['need 2 more for 3/5, chill', true],
    ['', true],
  ])('%s -> allowed %s', (text, allowed) => {
    expect(!cleanNote(text).error).toBe(allowed);
  });

  it('cleans control characters, colour codes and extra spaces', () => {
    expect(cleanNote('  §chi\u0007   there ')).toEqual({ note: 'chi there' });
    expect(cleanNote('x'.repeat(81)).error).toMatch(/80/);
  });
});
