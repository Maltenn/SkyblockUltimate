// Safety, abuse and cost limits of the party finder: who sees an invite, what a ban or a shadow flag
// does to open listings and sockets, and the limits that keep one player from flooding everybody.
import { runDurableObjectAlarm, runInDurableObject } from 'cloudflare:test';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { LOBBY } from '../src/activities.js';
import { housekeeping } from '../src/app.js';
import { forgetEverywhere, moderateEverywhere } from '../src/party.js';
import { admin, call, env, player, setDiscord, signIn } from './helpers.js';

const body = (extra = {}) => ({ tier: 'Voidgloom T4', slotsMax: 4, slotsFilled: 1, ...extra });
const stubOf = (activity) => env.LOBBIES.get(env.LOBBIES.idFromName(LOBBY));
const post = (activity, token, extra) => call('POST', `/v1/party/${activity}/listings`, { token, body: body(extra) });
const list = async (activity, token) => (await call('GET', `/v1/party/${activity}/listings`, { token })).body.listings;
const drop = (activity, token) => call('DELETE', `/v1/party/${activity}/listings/mine`, { token });
const joinPath = (activity, id) => `/v1/party/${activity}/listings/${id}/join`;
const sql = (activity, text, ...args) => runInDurableObject(stubOf(activity), (_o, state) => [...state.storage.sql.exec(text, ...args)]);
const pause = (ms = 40) => new Promise((r) => setTimeout(r, ms));
/** Messages and closes arrive a moment later: tries again until it holds, for slow CI machines. */
const soon = (check) => vi.waitFor(check, { timeout: 3000, interval: 10 });
const flag = (uuid, flags) => env.DB.prepare('UPDATE accounts SET flags = ?2 WHERE uuid = ?1').bind(uuid, flags).run();

/** Signs a new player in: {name, uuid, token}. */
async function someone() {
  const p = player();
  return { ...p, token: await signIn(p) };
}

async function open(activity, token) {
  const r = await call('GET', `/v1/party/${activity}/ws`, { token, headers: { upgrade: 'websocket' } });
  if (r.status !== 101) return { status: r.status };
  const ws = r.res.webSocket;
  const seen = [];
  const closed = [];
  ws.addEventListener('message', (e) => {
    seen.push(JSON.parse(e.data));
  });
  ws.addEventListener('close', (e) => {
    closed.push(e.code);
  });
  ws.accept();
  await soon(() => expect(seen.length).toBeGreaterThan(0));
  return { status: 101, ws, seen, closed };
}

describe('voice invites', () => {
  const A = '100000000000000011';
  const B = '100000000000000012';
  let calls;
  let before;
  let refuse;
  beforeEach(async () => {
    before = env.DISCORD_BOT_TOKEN;
    env.DISCORD_BOT_TOKEN = 'test-bot';
    calls = [];
    refuse = false;
    setDiscord(async (req) => {
      calls.push(`${req.method} ${new URL(req.url).pathname}`);
      if (refuse) return new Response(null, { status: 500 });
      return Response.json({ code: `code${calls.length}` });
    });
    await admin('PUT', '/v1/admin/voice-channels', { channels: [{ id: A, name: 'Party 1' }, { id: B, name: 'Party 2' }] });
  });
  afterEach(async () => {
    env.DISCORD_BOT_TOKEN = before;
    setDiscord(null);
    await admin('PUT', '/v1/admin/voice-channels', { channels: [] });
  });
  const creates = () => calls.filter((c) => c.startsWith('POST')).length;

  it('go to the leader and accepted players only, never to the public list or its sockets', async () => {
    const [leader, joiner, viewer] = [await someone(), await someone(), await someone()];
    const watching = await open('slayer', viewer.token);
    const waiting = await open('slayer', joiner.token);
    const { listing } = (await post('slayer', leader.token, { voice: true })).body;
    expect(listing.voice.invite).toMatch(/^https:\/\/discord\.gg\//);
    expect((await list('slayer', viewer.token))[0].voice).toEqual({ enabled: true });
    expect((await list('slayer', leader.token))[0].voice).toEqual(listing.voice);
    await pause();
    expect(JSON.stringify(watching.seen)).not.toMatch(/discord|Party 1|1000000000/);

    const voicePath = `/v1/party/slayer/listings/${listing.id}/voice`;
    await call('POST', joinPath('slayer', listing.id), { token: joiner.token });
    expect((await call('GET', voicePath, { token: joiner.token })).status).toBe(403);
    const accept = `/v1/party/slayer/listings/mine/requests/${joiner.uuid}/accept`;
    expect((await call('POST', accept, { token: viewer.token })).status).toBe(404);
    expect((await call('POST', accept, { token: leader.token })).status).toBe(200);
    expect((await call('GET', voicePath, { token: joiner.token })).body.voice).toEqual(listing.voice);
    expect((await call('GET', voicePath, { token: viewer.token })).status).toBe(403);
    await soon(() => expect(waiting.seen.find((m) => m.type === 'join.accepted')).toMatchObject({ listingId: listing.id, voice: listing.voice }));
    expect(JSON.stringify(watching.seen)).not.toMatch(/join\.|discord/);
    await drop('slayer', leader.token);
    watching.ws.close();
    waiting.ws.close();
  });

  it('are not made for a refused listing, last while the party has its channel, and are withdrawn by a ban', async () => {
    const leader = await someone();
    await post('slayer', leader.token, { voice: true });
    expect(creates()).toBe(1);
    expect((await post('slayer', leader.token, { voice: true })).status).toBe(409);
    expect((await post('diana', leader.token, { voice: true })).status).toBe(409);
    expect(creates()).toBe(1);
    // Full: players who were accepted may still be on their way into the channel.
    await call('PATCH', '/v1/party/slayer/listings/mine', { token: leader.token, body: { slotsFilled: 4 } });
    expect(await list('slayer', leader.token)).toEqual([]);
    expect(calls).not.toContain('DELETE /api/v10/invites/code1');
    await post('diana', leader.token, { voice: true });
    expect(calls).toContain('DELETE /api/v10/invites/code1');
    await admin('POST', '/v1/admin/flags', { uuid: leader.uuid, banned: true });
    expect(calls.at(-1)).toMatch(/^DELETE \/api\/v10\/invites\//);
    expect(await env.DB.prepare('SELECT leased_until FROM voice_channels WHERE listing_id IS NOT NULL').first('leased_until')).toBeLessThanOrEqual(Date.now());
  });

  it('are lent from a free channel, or from the one the last party of the leader still has', async () => {
    const [a, b] = [await someone(), await someone()];
    const first = (await post('slayer', a.token, { voice: true })).body.listing;
    expect(first.voice.channelId).toBe(A);
    await drop('slayer', a.token);
    // The old party may still sit in Party 1, so the next one gets Party 2.
    expect((await post('slayer', b.token, { voice: true })).body.listing.voice.channelId).toBe(B);
    await drop('slayer', b.token);
    // Both are held until their time runs out. A new listing of the same leader gets the same channel again.
    const c = await someone();
    expect((await post('slayer', c.token, { voice: true })).body.listing.voice).toEqual({ unavailable: true });
    expect((await post('mining', b.token, { voice: true })).body.listing.voice.channelId).toBe(B);
    // A listing without voice gives the channel up, so nobody collects channels.
    await post('mining', a.token);
    expect(await env.DB.prepare('SELECT leased_until FROM voice_channels WHERE channel_id = ?1').bind(A).first('leased_until')).toBeLessThanOrEqual(Date.now());
    for (const [activity, p] of [['slayer', c], ['mining', a], ['mining', b]]) await drop(activity, p.token);
  });

  it('are renewed for a listing that lives longer than its invite', async () => {
    const leader = await someone();
    const first = (await post('slayer', leader.token, { voice: true })).body.listing;
    await env.DB.prepare('UPDATE voice_channels SET invite_expires = ?1 WHERE listing_id = ?2').bind(Date.now() + 1000, first.id).run();
    const upd = (await call('PATCH', '/v1/party/slayer/listings/mine', { token: leader.token, body: { slotsFilled: 2 } })).body.listing;
    expect(upd.voice.channelId).toBe(first.voice.channelId);
    expect(upd.voice.invite).not.toBe(first.voice.invite);
    await drop('slayer', leader.token);
  });

  it('do not point at a channel another party has by now', async () => {
    const leader = await someone();
    const { listing } = (await post('slayer', leader.token, { voice: true })).body;
    await env.DB.prepare("UPDATE voice_channels SET listing_id = 'other' WHERE listing_id = ?1").bind(listing.id).run();
    const upd = (await call('PATCH', '/v1/party/slayer/listings/mine', { token: leader.token, body: { slotsFilled: 2 } })).body.listing;
    expect(upd.voice).toEqual({ unavailable: true });
    await drop('slayer', leader.token);
    expect(await env.DB.prepare("SELECT COUNT(*) AS n FROM voice_channels WHERE listing_id = 'other'").first('n')).toBe(1);
  });

  it('a Discord outage leaves the listing up, without hammering Discord', async () => {
    refuse = true;
    const leader = await someone();
    const { listing } = (await post('slayer', leader.token, { voice: true })).body;
    expect(listing.voice).toEqual({ channelId: A, name: 'Party 1', invite: null });
    for (let i = 0; i < 4; i++) await call('GET', `/v1/party/slayer/listings/${listing.id}/voice`, { token: leader.token });
    expect(creates()).toBe(1);
    await drop('slayer', leader.token);
  });
});

describe('one open listing per player', () => {
  it('counts over all activities, and moves on once the first is closed', async () => {
    const leader = await someone();
    expect((await post('mining', leader.token)).status).toBe(201);
    const second = await post('garden', leader.token);
    expect(second.status).toBe(409);
    expect(second.body).toMatchObject({ error: 'already_listed', activity: 'mining' });
    await drop('mining', leader.token);
    expect((await post('garden', leader.token)).status).toBe(201);
    await drop('garden', leader.token);
  });

  it('holds when many arrive at once', async () => {
    const leader = await someone();
    const all = await Promise.all(['mining', 'garden', 'rift', 'other'].map((a) => post(a, leader.token)));
    expect(all.map((r) => r.status).sort()).toEqual([201, 409, 409, 409]);
    await forgetEverywhere(env, leader.uuid);
  });

  it('does not lock a player out when the lobby lost the listing', async () => {
    const leader = await someone();
    await post('mining', leader.token);
    await sql('mining', 'DELETE FROM listings WHERE leader_uuid = ?', leader.uuid);
    await env.DB.prepare('UPDATE party_open SET claimed = claimed - 60000 WHERE uuid = ?1').bind(leader.uuid).run();
    expect((await post('garden', leader.token)).status).toBe(201);
    await drop('garden', leader.token);
  });

  it('limits opening and closing in a loop', async () => {
    const leader = await someone();
    const seen = [];
    for (let i = 0; i < 7; i++) {
      seen.push((await post(i % 2 ? 'mining' : 'rift', leader.token)).status);
      await drop(i % 2 ? 'mining' : 'rift', leader.token);
    }
    expect(seen).toEqual([201, 201, 201, 201, 201, 429, 429]);
  });
});

describe('limits', () => {
  it('allows five edits a minute', async () => {
    const leader = await someone();
    await post('mining', leader.token);
    const seen = [];
    for (let i = 0; i < 7; i++) {
      seen.push((await call('PATCH', '/v1/party/mining/listings/mine', { token: leader.token, body: { note: `run ${i}` } })).status);
    }
    expect(seen).toEqual([200, 200, 200, 200, 200, 429, 429]);
    await drop('mining', leader.token);
  });

  it('stops at 200 open listings per activity', async () => {
    const leader = await someone();
    await sql('fishing', `WITH RECURSIVE n(i) AS (SELECT 1 UNION ALL SELECT i + 1 FROM n WHERE i < 200)
      INSERT INTO listings (id, leader_uuid, leader_name, tier, slots_max, slots_filled, tags, requirements, note, voice, created, expires, activity)
      SELECT 'full' || i, 'full' || i, 'x', 'x', 4, 1, '[]', '{}', '', NULL, 1, ?, 'fishing' FROM n`, Date.now() + 60000);
    expect((await post('fishing', leader.token)).body.error).toBe('lobby_full');
    // A busy activity takes no room from the others.
    expect((await post('diana', leader.token)).status).toBe(201);
    await drop('diana', leader.token);
    await sql('fishing', "DELETE FROM listings WHERE id LIKE 'full%'");
    expect((await post('fishing', leader.token)).status).toBe(201);
    await drop('fishing', leader.token);
  });

  it('lets a player wait in at most five parties, and withdraw', async () => {
    const joiner = await someone();
    const leaders = [];
    for (let i = 0; i < 6; i++) leaders.push(await someone());
    const ids = [];
    for (const l of leaders) ids.push((await post('rift', l.token)).body.listing.id);
    const ask = (id) => call('POST', joinPath('rift', id), { token: joiner.token });
    for (const id of ids.slice(0, 5)) expect((await ask(id)).status).toBe(202);
    expect((await ask(ids[5])).status).toBe(429);
    expect((await call('DELETE', joinPath('rift', ids[0]), { token: joiner.token })).status).toBe(200);
    expect((await ask(ids[5])).status).toBe(202);
    const waiting = async (l) => (await call('GET', '/v1/party/rift/listings/mine/requests', { token: l.token })).body.requests;
    expect(await waiting(leaders[0])).toHaveLength(0);
    expect(await waiting(leaders[5])).toHaveLength(1);
    for (const l of leaders) await drop('rift', l.token);
  });

  it('the leader sees who asks, withdraws and asks again', async () => {
    const [leader, joiner] = [await someone(), await someone()];
    const { listing } = (await post('rift', leader.token)).body;
    const sock = await open('rift', leader.token);
    const said = () => sock.seen.filter((m) => m.type.startsWith('join.')).map((m) => m.type);
    await call('POST', joinPath('rift', listing.id), { token: joiner.token });
    await call('DELETE', joinPath('rift', listing.id), { token: joiner.token });
    await call('DELETE', joinPath('rift', listing.id), { token: joiner.token }); // nothing left to say
    await call('POST', joinPath('rift', listing.id), { token: joiner.token });
    await soon(() => expect(said()).toEqual(['join.request', 'join.withdrawn', 'join.request']));
    expect(sock.seen.find((m) => m.type === 'join.withdrawn')).toMatchObject({ listingId: listing.id, uuid: joiner.uuid });
    // A player whose account is deleted is no longer there to invite either.
    await stubOf('rift').forget(joiner.uuid);
    await soon(() => expect(said()).toHaveLength(4));
    expect(said()[3]).toBe('join.withdrawn');
    sock.ws.close();
    await drop('rift', leader.token);
  });

  it('a request sent again waits its full ten minutes', async () => {
    const [leader, joiner] = [await someone(), await someone()];
    const { listing } = (await post('rift', leader.token)).body;
    const ask = () => call('POST', joinPath('rift', listing.id), { token: joiner.token });
    await ask();
    await call('DELETE', joinPath('rift', listing.id), { token: joiner.token });
    await sql('rift', 'UPDATE requests SET at = at - 9 * 60 * 1000');
    expect((await ask()).status).toBe(202);
    await sql('rift', 'UPDATE requests SET at = at - 2 * 60 * 1000');
    expect((await call('GET', '/v1/party/rift/listings/mine/requests', { token: leader.token })).body.requests).toHaveLength(1);
    await drop('rift', leader.token);
  });

  it('forgets a request after ten minutes, so old ones cannot fill a listing', async () => {
    const [leader, joiner] = [await someone(), await someone()];
    const { listing } = (await post('rift', leader.token)).body;
    await call('POST', joinPath('rift', listing.id), { token: joiner.token });
    await sql('rift', 'UPDATE requests SET at = at - 11 * 60 * 1000');
    expect((await call('GET', '/v1/party/rift/listings/mine/requests', { token: leader.token })).body.requests).toHaveLength(0);
    await drop('rift', leader.token);
  });
});

describe('a leader who goes away', () => {
  const away = (id) => sql('rift', 'SELECT away FROM listings WHERE id = ?', id).then((rows) => rows[0]?.away);

  it('takes the listing along a few minutes after the last socket closed', async () => {
    const [leader, viewer] = [await someone(), await someone()];
    const [one, two] = [await open('all', leader.token), await open('all', leader.token)];
    const { id } = (await post('rift', leader.token)).body.listing;
    one.ws.close();
    await pause();
    expect(await away(id)).toBe(0);
    two.ws.close();
    await soon(async () => expect(await away(id)).toBeGreaterThan(Date.now() + 60_000));
    await sql('rift', 'UPDATE listings SET away = 1 WHERE id = ?', id);
    expect((await list('all', viewer.token)).some((l) => l.id === id)).toBe(false);
    // The next listing does not wait for the old one's time, only for the short grace of a claim.
    await env.DB.prepare('UPDATE party_open SET claimed = 1 WHERE uuid = ?1').bind(leader.uuid).run();
    expect((await post('rift', leader.token)).status).toBe(201);
    await drop('rift', leader.token);
  });

  it('keeps it when they connect again, and when they never had a socket', async () => {
    const [leader, plain] = [await someone(), await someone()];
    const s = await open('all', leader.token);
    const { id } = (await post('rift', leader.token)).body.listing;
    const other = (await post('rift', plain.token)).body.listing.id;
    s.ws.close();
    await soon(async () => expect(await away(id)).toBeGreaterThan(0));
    const again = await open('all', leader.token);
    expect([await away(id), await away(other)]).toEqual([0, 0]);
    await drop('rift', leader.token);
    await drop('rift', plain.token);
    again.ws.close();
  });

  it('keeps the listing while the leader still fetches the list, and not longer', async () => {
    const [leader, viewer] = [await someone(), await someone()];
    const { id } = (await post('rift', leader.token)).body.listing;
    const over = Date.now() + 5000;
    await sql('rift', 'UPDATE listings SET away = ? WHERE id = ?', over, id);
    await list('all', viewer.token);
    expect(await away(id)).toBe(over);
    await list('all', leader.token);
    expect(await away(id)).toBeGreaterThan(over + 60_000);
    await drop('rift', leader.token);
  });
});

describe('one lobby for every activity', () => {
  it('shows all of them, or the one that was asked for', async () => {
    const [a, b, viewer] = [await someone(), await someone(), await someone()];
    const all = await open('all', viewer.token);
    const rift = await open('rift', viewer.token);
    const fishing = (await post('fishing', a.token)).body.listing;
    const inRift = (await post('rift', b.token)).body.listing;
    expect([fishing.activity, inRift.activity]).toEqual(['fishing', 'rift']);
    const got = (s) => s.seen.filter((m) => m.type === 'listing.upsert').map((m) => m.listing.id);
    await soon(() => expect(got(all)).toEqual([fishing.id, inRift.id]));
    await soon(() => expect(got(rift)).toEqual([inRift.id]));
    expect((await list('all', viewer.token)).map((l) => l.activity).sort()).toEqual(['fishing', 'rift']);
    expect((await list('rift', viewer.token)).map((l) => l.id)).toEqual([inRift.id]);
    const again = await open('fishing', viewer.token);
    expect(again.seen[0].listings.map((l) => l.id)).toEqual([fishing.id]);
    await drop('fishing', a.token);
    await soon(() => expect(all.seen.some((m) => m.type === 'listing.remove' && m.id === fishing.id)).toBe(true));
    expect(rift.seen.some((m) => m.id === fishing.id)).toBe(false);
    await drop('rift', b.token);
    for (const s of [all, rift, again]) s.ws.close();
  });

  it('"all" is only for looking, and a listing answers under its own activity alone', async () => {
    const [leader, joiner] = [await someone(), await someone()];
    expect((await post('all', leader.token)).body.error).toBe('unknown_activity');
    const { id } = (await post('garden', leader.token)).body.listing;
    const status = async (method, path, who, body) => (await call(method, path, { token: who.token, body })).status;
    for (const wrong of ['rift', 'all']) {
      expect(await status('POST', joinPath(wrong, id), joiner)).toBe(404);
      expect(await status('PATCH', `/v1/party/${wrong}/listings/mine`, leader, { note: 'x' })).toBe(404);
      expect(await status('DELETE', `/v1/party/${wrong}/listings/mine`, leader)).toBe(404);
      expect(await status('GET', `/v1/party/${wrong}/listings/${id}/voice`, leader)).toBe(404);
      expect(await status('POST', `/v1/party/${wrong}/listings/${id}/report`, joiner, { reason: 'other' })).toBe(404);
    }
    expect(await status('POST', joinPath('garden', id), joiner)).toBe(202);
    await drop('garden', leader.token);
  });
});

describe('sockets', () => {
  it('three per player: a new one closes the oldest', async () => {
    const p = await someone();
    const socks = [];
    for (let i = 0; i < 4; i++) socks.push(await open('garden', p.token));
    await soon(() => expect(socks.map((s) => s.closed.length)).toEqual([1, 0, 0, 0]));
    for (const s of socks) s.ws.close();
  });

  it('refuses a player who connects over and over', async () => {
    const p = await someone();
    const seen = [];
    for (let i = 0; i < 12; i++) seen.push((await open('garden', p.token)).status);
    expect(seen.slice(0, 10).every((s) => s === 101)).toBe(true);
    expect(seen.slice(10)).toEqual([429, 429]);
    await forgetEverywhere(env, p.uuid);
  });

  it('ends after an hour, so the sign-in is checked again', async () => {
    const p = await someone();
    const s = await open('garden', p.token);
    await runInDurableObject(stubOf('garden'), (_o, state) => {
      expect(state.getWebSockets(p.uuid)).toHaveLength(1);
      for (const ws of state.getWebSockets(p.uuid)) ws.serializeAttachment({ until: 1 });
    });
    expect(await runDurableObjectAlarm(stubOf('garden'))).toBe(true);
    await soon(() => expect(s.closed).toHaveLength(1));
  });

  it('closes a client that talks instead of listening, but answers the ping', async () => {
    const p = await someone();
    const s = await open('garden', p.token);
    s.ws.send('{"type":"ping"}');
    await soon(() => expect(s.seen.at(-1)).toEqual({ type: 'pong' }));
    s.ws.send('hello');
    await soon(() => expect(s.closed).toEqual([1008]));
  });

  it('leaves no alarm running once nothing is open', async () => {
    const p = await someone();
    await post('other', p.token);
    await drop('other', p.token);
    // Left behind by the tests before this one.
    await sql('other', 'DELETE FROM listings');
    await runInDurableObject(stubOf('other'), (_o, state) => state.getWebSockets().forEach((ws) => ws.serializeAttachment({ until: 1 })));
    // The kept copy for reports and the counters run out, then the lobby sleeps for good.
    await sql('other', 'UPDATE ended SET until = 1');
    await sql('other', 'UPDATE budget SET until = 1');
    await runDurableObjectAlarm(stubOf('other'));
    expect(await runInDurableObject(stubOf('other'), (_o, state) => state.storage.getAlarm())).toBeNull();
    expect(await sql('other', 'SELECT uuid FROM budget')).toEqual([]);
    expect(await sql('other', 'SELECT id FROM ended')).toEqual([]);
  });
});

describe('moderation reaches the lobbies', () => {
  it('a ban takes the listing, the requests and the open sockets', async () => {
    const [bad, other] = [await someone(), await someone()];
    const theirs = (await post('diana', bad.token)).body.listing;
    const mine = (await post('diana', other.token)).body.listing;
    await call('POST', joinPath('diana', mine.id), { token: bad.token });
    const sock = await open('diana', bad.token);
    await moderateEverywhere(env, bad.uuid, { banned: true });
    await pause();
    expect((await list('diana', other.token)).map((l) => l.id)).toEqual([mine.id]);
    expect((await call('GET', '/v1/party/diana/listings/mine/requests', { token: other.token })).body.requests).toEqual([]);
    expect(sock.closed).toHaveLength(1);
    expect(theirs.id).not.toBe(mine.id);
    await drop('diana', other.token);
  });

  it('a shadow-flagged player sees their own listing, nobody else does', async () => {
    const [quiet, other] = [await someone(), await someone()];
    await flag(quiet.uuid, 2);
    const watching = await open('diana', other.token);
    const own = await open('diana', quiet.token);
    const made = await post('diana', quiet.token);
    expect(made.status).toBe(201);
    expect(JSON.stringify(made.body)).not.toMatch(/hidden|shadow/);
    await call('PATCH', '/v1/party/diana/listings/mine', { token: quiet.token, body: { slotsFilled: 2 } });
    expect(await list('diana', quiet.token)).toHaveLength(1);
    expect(await list('diana', other.token)).toHaveLength(0);
    expect((await call('POST', joinPath('diana', made.body.listing.id), { token: other.token })).status).toBe(404);
    await drop('diana', quiet.token);
    await soon(() => expect(own.seen.map((m) => m.type)).toEqual(['snapshot', 'listing.upsert', 'listing.upsert', 'listing.remove']));
    await soon(() => expect(watching.seen.map((m) => m.type)).toEqual(['snapshot']));
    watching.ws.close();
    own.ws.close();
  });

  it('a shadow-flagged join request looks sent but reaches nobody', async () => {
    const [quiet, leader] = [await someone(), await someone()];
    await flag(quiet.uuid, 2);
    const { listing } = (await post('diana', leader.token)).body;
    const sock = await open('diana', leader.token);
    const r = await call('POST', joinPath('diana', listing.id), { token: quiet.token });
    expect(r).toMatchObject({ status: 202, body: { requested: listing.id } });
    await pause();
    expect(sock.seen.some((m) => m.type === 'join.request')).toBe(false);
    expect((await call('GET', '/v1/party/diana/listings/mine/requests', { token: leader.token })).body.requests).toEqual([]);
    sock.ws.close();
    await drop('diana', leader.token);
  });

  it('a shadow flag hides an open listing at once, and lifting it shows it again', async () => {
    const [quiet, other] = [await someone(), await someone()];
    await post('diana', quiet.token);
    const watching = await open('diana', other.token);
    await moderateEverywhere(env, quiet.uuid, { shadow: true });
    expect(await list('diana', other.token)).toHaveLength(0);
    expect(await list('diana', quiet.token)).toHaveLength(1);
    await moderateEverywhere(env, quiet.uuid, { shadow: false });
    expect(await list('diana', other.token)).toHaveLength(1);
    await soon(() => expect(watching.seen.map((m) => m.type)).toEqual(['snapshot', 'listing.remove', 'listing.upsert']));
    watching.ws.close();
    await drop('diana', quiet.token);
  });
});

describe('free text besides the note', () => {
  it('filters the tier and the requirement names too', async () => {
    const p = await someone();
    const status = async (extra) => (await post('other', p.token, extra)).body.error;
    expect(await status({ tier: 'dc bob_123' })).toBe('bad_tier');
    expect(await status({ tier: 'add me on snapchat' })).toBe('bad_tier');
    expect(await status({ tier: 'fuck off' })).toBe('bad_tier');
    expect(await status({ requirements: { 'snapchat.bob_99': 1 } })).toBe('bad_requirements');
    expect(await status({ requirements: { 'call.me': 447700900123 } })).toBe('bad_requirements');
    expect(await status({ requirements: { 'skill.combat': 40, 'networth.total': 1250000000, 'slayer.enderman': 7 } })).toBeUndefined();
    await drop('other', p.token);
  });
});

describe('reports', () => {
  const report = (activity, id, token, reason = 'bad_language') =>
    call('POST', `/v1/party/${activity}/listings/${id}/report`, { token, body: { reason } });
  const rows = (id) => env.DB.prepare('SELECT * FROM reports WHERE listing_id = ?1 ORDER BY id').bind(id).all().then((r) => r.results);

  it('keep what was written, also an earlier note and a listing that just closed', async () => {
    const [leader, a, b] = [await someone(), await someone(), await someone()];
    expect((await call('GET', '/v1/party/activities')).body.reportReasons).toHaveProperty('bad_language');
    const { listing } = (await post('carries', leader.token, { note: 'first note' })).body;
    await call('PATCH', '/v1/party/carries/listings/mine', { token: leader.token, body: { note: 'all clean' } });
    expect((await report('carries', listing.id, a.token)).status).toBe(201);
    expect((await report('carries', listing.id, a.token)).status).toBe(200);
    await drop('carries', leader.token);
    expect((await report('carries', listing.id, b.token, 'scam')).status).toBe(201);
    const kept = await rows(listing.id);
    expect(kept).toHaveLength(2);
    expect(kept[0]).toMatchObject({ target: leader.uuid, target_name: leader.name, reporter: a.uuid, reason: 'bad_language', note: 'all clean', activity: 'carries', status: 'open' });
    expect(JSON.parse(kept[0].earlier)).toEqual(['first note']);
  });

  it('check the reason, the listing and who asks', async () => {
    const [leader, a] = [await someone(), await someone()];
    const { listing } = (await post('carries', leader.token)).body;
    expect((await report('carries', listing.id, a.token, 'my own words')).status).toBe(400);
    expect((await report('carries', '0123456789abcdef', a.token)).status).toBe(404);
    expect((await report('carries', listing.id, leader.token)).body.error).toBe('own_listing');
    expect((await report('carries', listing.id)).status).toBe(401);
    await drop('carries', leader.token);
  });

  it('are limited to ten a day per player', async () => {
    const [leader, a] = [await someone(), await someone()];
    const { listing } = (await post('carries', leader.token)).body;
    await env.DB.batch(Array.from({ length: 10 }, (_, i) =>
      env.DB.prepare("INSERT INTO reports (activity, listing_id, target, target_name, tier, note, reason, reporter, at) VALUES ('carries', ?1, 'x', 'x', 'x', '', 'scam', ?2, ?3)").bind(`old${i}`, a.uuid, Date.now())));
    expect((await report('carries', listing.id, a.token)).status).toBe(429);
    await drop('carries', leader.token);
  });

  it('are listed and closed by an admin, who can also take the listing down', async () => {
    const [leader, a] = [await someone(), await someone()];
    const sock = await open('carries', a.token);
    const { listing } = (await post('carries', leader.token, { note: 'something' })).body;
    await report('carries', listing.id, a.token);
    expect((await call('GET', '/v1/admin/reports', { token: a.token })).status).toBe(401);
    const mine = (await admin('GET', '/v1/admin/reports?limit=500')).body.reports.find((r) => r.listing_id === listing.id);
    expect(mine).toMatchObject({ note: 'something', target_name: leader.name });

    expect((await call('DELETE', `/v1/admin/party/carries/listings/${listing.id}`, { token: a.token })).status).toBe(401);
    expect((await admin('DELETE', `/v1/admin/party/carries/listings/${listing.id}`)).body).toEqual({ removed: listing.id });
    expect((await admin('DELETE', `/v1/admin/party/carries/listings/${listing.id}`)).status).toBe(404);
    await soon(() => expect(sock.seen.at(-1)).toEqual({ type: 'listing.remove', id: listing.id }));
    // Their next listing is not blocked by the one taken down.
    expect((await post('mining', leader.token)).status).toBe(201);
    await drop('mining', leader.token);

    expect((await admin('POST', `/v1/admin/reports/${mine.id}/close`, { outcome: 'whatever' })).status).toBe(400);
    expect((await admin('POST', `/v1/admin/reports/${mine.id}/close`, { outcome: 'listing_removed' })).status).toBe(200);
    expect((await admin('POST', `/v1/admin/reports/${mine.id}/close`, { outcome: 'no_action' })).status).toBe(409);
    expect((await admin('GET', '/v1/admin/reports?limit=500')).body.reports.some((r) => r.id === mine.id)).toBe(false);
    const audit = (await admin('GET', '/v1/admin/audit?limit=10')).body.entries;
    expect(audit.map((e) => e.action)).toEqual(expect.arrayContaining(['report.close', 'listing.remove']));
    // The audit log is kept longer than reports, so it must not repeat the note.
    expect(JSON.stringify(audit)).not.toContain('something');
    sock.ws.close();
  });

  it('are deleted after a year, and lose who sent them when that player deletes their data', async () => {
    const [leader, a, b] = [await someone(), await someone(), await someone()];
    const { listing } = (await post('carries', leader.token)).body;
    await report('carries', listing.id, a.token);
    await report('carries', listing.id, b.token);
    await call('DELETE', '/v1/privacy/account', { token: a.token });
    await call('DELETE', '/v1/privacy/account', { token: b.token });
    let kept = await rows(listing.id);
    expect(kept).toHaveLength(2);
    expect(JSON.stringify(kept)).not.toMatch(new RegExp(`${a.uuid}|${b.uuid}`));

    // The reported player deletes too: open reports stay until handled, handled ones go.
    await admin('POST', `/v1/admin/reports/${kept[0].id}/close`, { outcome: 'no_action' });
    await call('DELETE', '/v1/privacy/account', { token: leader.token });
    kept = await rows(listing.id);
    expect(kept).toHaveLength(1);
    await admin('POST', `/v1/admin/reports/${kept[0].id}/close`, { outcome: 'no_action' });
    await housekeeping(env);
    expect(await rows(listing.id)).toHaveLength(0);

    const again = await someone();
    const second = (await post('carries', again.token)).body.listing;
    await report('carries', second.id, (await someone()).token);
    await env.DB.prepare('UPDATE reports SET at = at - 366 * 86400000 WHERE listing_id = ?1').bind(second.id).run();
    await housekeeping(env);
    expect(await rows(second.id)).toHaveLength(0);
    await drop('carries', again.token);
  });
});

describe('what stays in the database', () => {
  it('nothing of a player who deletes their data', async () => {
    const [p, other] = [await someone(), await someone()];
    await post('mining', p.token);
    const { listing } = (await post('mining', other.token)).body;
    await call('POST', joinPath('mining', listing.id), { token: p.token });
    const sock = await open('mining', p.token);
    await call('DELETE', '/v1/privacy/account', { token: p.token });
    for (const [table, column] of [['listings', 'leader_uuid'], ['ended', 'leader_uuid'], ['requests', 'uuid'], ['budget', 'uuid']]) {
      expect(await sql('mining', `SELECT * FROM ${table} WHERE ${column} = ?`, p.uuid), table).toEqual([]);
    }
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM party_open WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
    await soon(() => expect(sock.closed).toHaveLength(1));
    await drop('mining', other.token);
  });

  it('claims of finished listings go with the next cleanup', async () => {
    const p = await someone();
    await post('mining', p.token);
    await drop('mining', p.token);
    await housekeeping(env);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM party_open WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
  });

  it('a lobby from before this change keeps its listings and gets the new columns', async () => {
    const p = await someone();
    await runInDurableObject(stubOf('other'), async (obj, state) => {
      const run = (text, ...args) => state.storage.sql.exec(text, ...args);
      run('DROP TABLE listings');
      run('DROP TABLE requests');
      run(`CREATE TABLE listings (id TEXT PRIMARY KEY, leader_uuid TEXT NOT NULL UNIQUE, leader_name TEXT NOT NULL,
        tier TEXT NOT NULL, slots_max INTEGER NOT NULL, slots_filled INTEGER NOT NULL, tags TEXT NOT NULL, requirements TEXT NOT NULL,
        note TEXT NOT NULL, voice TEXT, created INTEGER NOT NULL, expires INTEGER NOT NULL)`);
      run('CREATE TABLE requests (listing_id TEXT NOT NULL, uuid TEXT NOT NULL, name TEXT NOT NULL, at INTEGER NOT NULL, PRIMARY KEY (listing_id, uuid))');
      run("INSERT INTO listings VALUES ('aaaaaaaaaaaaaaaa', 'someone', 'Someone', 'T4', 4, 1, '[]', '{}', '', NULL, 1, ?)", Date.now() + 60000);
      run("INSERT INTO requests VALUES ('aaaaaaaaaaaaaaaa', 'asker', 'Asker', ?)", Date.now());
      const again = new obj.constructor(state, env);
      // Real calls wait for the constructor's setup; this direct one has to wait itself.
      await pause(10);
      expect((await again.requests('someone', 'other')).body.requests).toHaveLength(1);
    });
    expect((await list('other', p.token)).map((l) => l.id)).toEqual(['aaaaaaaaaaaaaaaa']);
    await sql('other', 'DELETE FROM listings');
  });
});

describe('ordinary goals', () => {
  it('pass the filter', async () => {
    const { cleanNote } = await import('../src/filter.js');
    const goals = ['Revenant V', 'Tarantula V', 'Sven V', 'Voidgloom IV', 'Inferno IV', 'Bloodfiend V', 'Burrows', 'Inquisitors', 'Rare mobs',
      'Sea creatures', 'Lava fishing', 'Thunder and Jawbus', 'Trophy fish', 'Hotspots', 'Fishing Festival', 'Commissions', 'Mineshafts', 'Powder',
      'Crystal Nucleus', 'Gemstones', 'Pests', 'Jacob contest', 'Visitors', 'Trees', 'Shard hunting', 'Starlyn contest', 'Ender Dragons',
      'End Stone Protector', 'Zealots', 'Magma Boss', 'Crimson minibosses', 'Ghosts', 'Bestiary', 'Rift quests', 'Motes', 'Bacte', 'Spooky Festival',
      'Jerry Workshop', 'Hoppity eggs', 'Great Spook', 'Carnival', 'Bingo', 'Slayer carry', 'Dungeon carry', 'Kuudra carry', 'Hanging out',
      'Help for new players', 'Making coins'];
    for (const goal of goals) {
      expect(goal).toMatch(/^[A-Za-z0-9_ .-]{1,24}$/);
      expect([goal, cleanNote(goal).error]).toEqual([goal, undefined]);
    }
  });
});
