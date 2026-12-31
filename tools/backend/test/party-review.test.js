// Faults found by reading the party finder as a troll, a flagged player and an honest leader with bad luck:
// a step that fails halfway, what a shadow-flagged player could notice, and what a report gives away.
import { runInDurableObject } from 'cloudflare:test';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { LOBBY } from '../src/activities.js';
import { moderateEverywhere } from '../src/party.js';
import { exportReports } from '../src/reports.js';
import { admin, call, env, player, setDiscord, signIn } from './helpers.js';

const someone = async () => {
  const p = player();
  return { ...p, token: await signIn(p) };
};
const base = (activity) => `/v1/party/${activity}/listings`;
const post = (activity, token, extra) => call('POST', base(activity), { token, body: { tier: 'T4', slotsMax: 4, ...extra } });
const patch = (activity, token, body) => call('PATCH', `${base(activity)}/mine`, { token, body });
const drop = (activity, token) => call('DELETE', `${base(activity)}/mine`, { token });
const join = (activity, id, token, method = 'POST') => call(method, `${base(activity)}/${id}/join`, { token });
const asked = async (activity, token) => (await call('GET', `${base(activity)}/mine/requests`, { token })).body.requests;
const accept = (activity, uuid, token) => call('POST', `${base(activity)}/mine/requests/${uuid}/accept`, { token });

async function listen(activity, token) {
  const { res } = await call('GET', `/v1/party/${activity}/ws`, { token, headers: { upgrade: 'websocket' } });
  const seen = [];
  res.webSocket.addEventListener('message', (e) => {
    seen.push(JSON.parse(e.data));
  });
  res.webSocket.accept();
  await vi.waitFor(() => expect(seen).toHaveLength(1), { timeout: 3000 });
  return { seen, close: () => res.webSocket.close() };
}

const real = { DB: env.DB, LOBBIES: env.LOBBIES };
/** The database fails for statements that match, as in an outage between two steps. */
function breakDatabase(pattern) {
  env.DB = {
    batch: (s) => real.DB.batch(s),
    prepare: (sql) => {
      if (pattern.test(sql)) throw new Error('D1 is down');
      return real.DB.prepare(sql);
    },
  };
}
/** Lobby calls go through `around(activity, method, run)`. */
function wrapLobbies(around) {
  env.LOBBIES = {
    idFromName: (name) => name,
    get: (name) => {
      const stub = real.LOBBIES.get(real.LOBBIES.idFromName(name));
      return new Proxy(stub, { get: (_t, method) => (...args) => around(name, method, () => stub[method](...args)) });
    },
  };
}

const token = env.DISCORD_BOT_TOKEN;
let quiet;
beforeEach(() => {
  quiet = vi.spyOn(console, 'error').mockImplementation(() => {});
});
afterEach(() => {
  Object.assign(env, real, { DISCORD_BOT_TOKEN: token });
  setDiscord(null);
  quiet.mockRestore();
});

describe('a step that fails halfway', () => {
  it.each([[false], [true]])('a lobby that restarts during create does not leave "already listed" behind (stored: %s)', async (stored) => {
    const p = await someone();
    let failures = 1;
    wrapLobbies(async (_activity, method, run) => {
      if (method !== 'create' || failures-- <= 0) return run();
      if (stored) await run();
      throw new Error('the object was reset');
    });
    expect((await post('mining', p.token)).status).toBe(500);
    expect((await post('mining', p.token)).status).toBe(201);
    await drop('mining', p.token);
  });

  it('a voice channel that cannot be leased costs the voice, not the listing', async () => {
    const p = await someone();
    breakDatabase(/voice_channels/);
    const made = await post('mining', p.token, { voice: true });
    expect(made).toMatchObject({ status: 201, body: { listing: { voice: { unavailable: true } } } });
    Object.assign(env, real);
    expect((await drop('mining', p.token)).body).toEqual({ removed: made.body.listing.id });
  });

  it('a lobby that does not answer says so, and the ban goes through on the next try', async () => {
    const [bad, other] = [await someone(), await someone()];
    await post('other', bad.token);
    wrapLobbies(() => {
      throw new Error('no answer');
    });
    await expect(moderateEverywhere(env, bad.uuid, { banned: true })).rejects.toThrow();
    Object.assign(env, real);
    await moderateEverywhere(env, bad.uuid, { banned: true });
    expect((await call('GET', base('other'), { token: other.token })).body.listings).toEqual([]);
  });
});

describe('a shadow-flagged player cannot tell', () => {
  it('asking, waiting for five parties and withdrawing answer as for everybody', async () => {
    const [quiet, normal] = [await someone(), await someone()];
    await admin('POST', '/v1/admin/flags', { uuid: quiet.uuid, shadow: true });
    const leaders = [];
    for (let i = 0; i < 6; i++) {
      const l = await someone();
      leaders.push({ ...l, id: (await post('rift', l.token)).body.listing.id });
    }
    const answers = async (p) => {
      const out = [];
      for (const { id } of leaders) out.push((await join('rift', id, p.token)).status);
      out.push((await join('rift', leaders[0].id, p.token, 'DELETE')).status);
      out.push((await join('rift', leaders[0].id, p.token, 'DELETE')).status);
      return out;
    };
    const usual = await answers(normal);
    expect(usual).toEqual([202, 202, 202, 202, 202, 429, 200, 404]);
    expect(await answers(quiet)).toEqual(usual);
    expect((await asked('rift', leaders[1].token)).map((r) => r.uuid)).toEqual([normal.uuid]);
    expect((await accept('rift', quiet.uuid, leaders[1].token)).status).toBe(404);
    for (const l of leaders) await drop('rift', l.token);
  });

  it('a request sent before the flag can still be withdrawn, and the leader no longer has it', async () => {
    const [quiet, leader] = [await someone(), await someone()];
    const { id } = (await post('rift', leader.token)).body.listing;
    await join('rift', id, quiet.token);
    await accept('rift', quiet.uuid, leader.token);
    await admin('POST', '/v1/admin/flags', { uuid: quiet.uuid, shadow: true });
    expect(await asked('rift', leader.token)).toEqual([]);
    expect((await call('GET', `${base('rift')}/${id}/voice`, { token: quiet.token })).status).toBe(403);
    expect((await join('rift', id, quiet.token, 'DELETE')).status).toBe(200);
    await drop('rift', leader.token);
  });

  it('a handled report does not say "shadowed", nor the minute it was sent', async () => {
    const [bad, kid] = [await someone(), await someone()];
    const { id } = (await post('carries', bad.token, { note: 'hello' })).body.listing;
    await call('POST', `${base('carries')}/${id}/report`, { token: kid.token, body: { reason: 'unsafe_adult' } });
    const row = await env.DB.prepare('SELECT id, at FROM reports WHERE listing_id = ?1').bind(id).first();
    await admin('POST', `/v1/admin/reports/${row.id}/close`, { outcome: 'shadowed' });
    const { about } = await exportReports(env, bad.uuid);
    expect(about).toHaveLength(1);
    expect(about[0].note).toBe('hello');
    expect(JSON.stringify(about)).not.toMatch(/shadow|outcome/);
    // Whoever was in the party at that minute is who reported it.
    expect(about[0].at % 86_400_000).toBe(0);
    await drop('carries', bad.token);
  });
});

describe('voice', () => {
  const A = '100000000000000021';
  let calls;
  const pool = (channels) => admin('PUT', '/v1/admin/voice-channels', { channels });
  beforeEach(async () => {
    env.DISCORD_BOT_TOKEN = 'test-bot';
    calls = [];
    setDiscord(async (req) => {
      calls.push(`${req.method} ${new URL(req.url).pathname}`);
      return Response.json({ code: `code${calls.length}` });
    });
    await pool([{ id: A, name: 'Party 1' }]);
  });
  afterEach(() => pool([]));

  it('a leader who gets hidden can no longer hand the voice channel to a player who asked before', async () => {
    const [bad, kid] = [await someone(), await someone()];
    const { id } = (await post('slayer', bad.token, { voice: true })).body.listing;
    await join('slayer', id, kid.token);
    const screen = await listen('slayer', kid.token);
    await admin('POST', '/v1/admin/flags', { uuid: bad.uuid, shadow: true });
    expect((await accept('slayer', kid.uuid, bad.token)).status).toBe(200);
    await new Promise((r) => setTimeout(r, 50));
    expect(JSON.stringify(screen.seen)).not.toMatch(/discord|Party 1|join\.accepted/);
    screen.close();
    await drop('slayer', bad.token);
  });

  it('players who look at the same moment do not make an invite each', async () => {
    const leader = await someone();
    const { id } = (await post('slayer', leader.token, { voice: true })).body.listing;
    await env.DB.prepare('UPDATE voice_channels SET invite_expires = ?1').bind(Date.now() + 1000).run();
    calls.length = 0;
    const path = `${base('slayer')}/${id}/voice`;
    const all = await Promise.all([1, 2, 3, 4].map(() => call('GET', path, { token: leader.token })));
    expect(all.map((r) => r.status)).toEqual([200, 200, 200, 200]);
    // Only the invite noted in the database is deleted when the party ends.
    expect(calls.filter((c) => c.startsWith('POST'))).toHaveLength(1);
    await drop('slayer', leader.token);
  });

  it('nothing is deleted at Discord when Discord gave no invite', async () => {
    setDiscord(async (req) => {
      calls.push(`${req.method} ${new URL(req.url).pathname}`);
      return new Response(null, { status: 429 });
    });
    const leader = await someone();
    await post('slayer', leader.token, { voice: true });
    await drop('slayer', leader.token);
    expect(calls).toEqual([`POST /api/v10/channels/${A}/invites`]);
  });
});

describe('what a report keeps', () => {
  it('a bad note cannot be pushed out with quick edits', async () => {
    const [bad, kid] = [await someone(), await someone()];
    const { id } = (await post('carries', bad.token, { note: 'the bad one' })).body.listing;
    const stub = env.LOBBIES.get(env.LOBBIES.idFromName(LOBBY));
    for (let i = 0; i < 9; i++) {
      // Two minutes of edits, back and forth: the limit is five a minute.
      await patch('carries', bad.token, { note: i % 2 ? 'chill' : `run ${i}` });
      if (i === 4) {
        await runInDurableObject(stub, (_o, state) => {
          state.storage.sql.exec('DELETE FROM budget');
        });
      }
    }
    await call('POST', `${base('carries')}/${id}/report`, { token: kid.token, body: { reason: 'bad_language' } });
    const kept = JSON.parse(await env.DB.prepare('SELECT earlier FROM reports WHERE listing_id = ?1').bind(id).first('earlier'));
    expect(kept).toContain('the bad one');
    expect(new Set(kept).size).toBe(kept.length);
    await drop('carries', bad.token);
  });
});
