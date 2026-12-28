// When a party's voice channel closes (docs/backend.md §7): never while people talk in it, and never with somebody
// left inside for the next party to find.
import { afterEach, beforeEach, expect, it, vi } from 'vitest';
import { releaseExpired } from '../src/voice.js';
import { admin, env, gateway, setDiscord, setHost } from './helpers.js';

const ROOM = '100000000000000031';
const GUILD = '200000000000000001';
const AFK = '300000000000000001';
let calls;
let status;
let inside;
let looks;
let options;

const inRoom = (id, more = {}) => ({ user_id: id, channel_id: ROOM, self_deaf: false, deaf: false, self_mute: true, ...more });
const server = (more = {}) => ({ id: GUILD, afk_channel_id: AFK, channels: [{ id: ROOM }, { id: AFK }], voice_states: inside, ...more });
const row = () => env.DB.prepare('SELECT * FROM voice_channels WHERE channel_id = ?1').bind(ROOM).first();
const due = () => env.DB.prepare("UPDATE voice_channels SET listing_id = 'party', leased_until = 5, quiet = 0, invite = 'code', invite_expires = 6").run();
const standIn = (make) => setHost('https://gateway.discord.gg', () => { looks++; return make(); });

beforeEach(async () => {
  env.DISCORD_BOT_TOKEN = 'test-bot';
  [calls, status, inside, looks, options] = [[], 200, [], 0, {}];
  setDiscord(async (req) => {
    calls.push(`${req.method} ${new URL(req.url).pathname.replace('/api/v10', '')} ${await req.text()}`.trim());
    return status === 204 ? new Response(null, { status }) : Response.json({}, { status });
  });
  standIn(() => gateway([server()], options));
  await admin('PUT', '/v1/admin/voice-channels', { channels: [{ id: ROOM, name: 'Party 1' }] });
  await due();
});
afterEach(async () => {
  delete env.DISCORD_BOT_TOKEN;
  setDiscord(null);
  setHost('https://gateway.discord.gg', null);
  await admin('PUT', '/v1/admin/voice-channels', { channels: [] });
});

it('an empty channel goes back to the pool, and the bot signs in unseen with two ordinary intents', async () => {
  options.heard = [];
  await releaseExpired(env);
  expect(await row()).toMatchObject({ listing_id: null, leased_until: null, invite: null });
  expect(options.heard).toMatchObject([{ op: 2, d: { token: 'test-bot', intents: 129, presence: { status: 'invisible' } } }]);
  // Nothing due: no call to Discord at all.
  await releaseExpired(env);
  expect(looks).toBe(1);
});

it('a channel whose time is not over is left alone', async () => {
  await env.DB.prepare('UPDATE voice_channels SET leased_until = ?1').bind(Date.now() + 60_000).run();
  await releaseExpired(env);
  expect(looks).toBe(0);
  expect(await row()).toMatchObject({ listing_id: 'party' });
});

it('two people who can hear each other keep the channel, for as long as they stay', async () => {
  inside = [inRoom('1'), inRoom('2'), inRoom('3', { self_deaf: true })];
  for (let i = 0; i < 3; i++) await releaseExpired(env);
  expect(await row()).toMatchObject({ listing_id: 'party', quiet: 0 });
  expect(calls).toEqual([]);
});

it('whoever is left alone is moved to the AFK channel on the second look, then the channel closes', async () => {
  inside = [inRoom('1'), inRoom('2', { self_deaf: true }), { ...inRoom('9'), channel_id: AFK }];
  await releaseExpired(env);
  expect(await row()).toMatchObject({ listing_id: 'party', quiet: 1 });
  expect(calls).toEqual([]);
  await releaseExpired(env);
  expect(calls).toEqual(['1', '2'].map((id) => `PATCH /guilds/${GUILD}/members/${id} {"channel_id":"${AFK}"}`));
  expect(await row()).toMatchObject({ listing_id: null, quiet: 0 });
});

it('a friend who comes back between the two looks starts the count again', async () => {
  inside = [inRoom('1')];
  await releaseExpired(env);
  inside = [inRoom('1'), inRoom('2')];
  await releaseExpired(env);
  inside = [inRoom('1')];
  await releaseExpired(env);
  expect(await row()).toMatchObject({ listing_id: 'party', quiet: 1 });
  expect(calls).toEqual([]);
});

it('without an AFK channel they leave voice; who left by themselves is no error', async () => {
  inside = [inRoom('1')];
  standIn(() => gateway([server({ afk_channel_id: null })]));
  status = 400;
  await releaseExpired(env);
  await releaseExpired(env);
  expect(calls).toEqual([`PATCH /guilds/${GUILD}/members/1 {"channel_id":null}`]);
  expect(await row()).toMatchObject({ listing_id: null });
});

it('a channel that cannot be emptied is not lent to strangers', async () => {
  const silent = vi.spyOn(console, 'error').mockImplementation(() => {});
  inside = [inRoom('1')];
  status = 403;
  await releaseExpired(env);
  await releaseExpired(env);
  expect(await row()).toMatchObject({ listing_id: 'party' });
  expect(silent).toHaveBeenCalled();
  silent.mockRestore();
});

it('a channel stays taken when Discord does not say who is in it', async () => {
  standIn(() => new Response(null, { status: 503 }));
  await expect(releaseExpired(env)).rejects.toThrow('503');
  expect(await row()).toMatchObject({ listing_id: 'party' });

  standIn(() => {
    const [client, end] = Object.values(new WebSocketPair());
    end.accept();
    end.close(4004, 'Authentication failed');
    return new Response(null, { status: 101, webSocket: client });
  });
  await expect(releaseExpired(env)).rejects.toThrow('4004');
  expect(await row()).toMatchObject({ listing_id: 'party' });
});

it('a channel of a server that is down stays taken, a deleted one is freed', async () => {
  vi.useFakeTimers({ toFake: ['setTimeout', 'clearTimeout'] });
  try {
    standIn(() => gateway([{ id: '1', channels: [], voice_states: [] }], { silent: [{ id: GUILD }] }));
    const run = releaseExpired(env);
    await vi.waitFor(() => expect(vi.getTimerCount()).toBeGreaterThan(0), { interval: 0 }).catch(() => {});
    await new Promise((r) => setImmediate(r));
    await vi.advanceTimersByTimeAsync(11_000);
    await run;
  } finally {
    vi.useRealTimers();
  }
  expect(await row()).toMatchObject({ listing_id: 'party' });
  standIn(() => gateway([server({ channels: [] })]));
  await releaseExpired(env);
  expect(await row()).toMatchObject({ listing_id: null });
});
