import { test } from 'node:test';
import assert from 'node:assert/strict';
import { setupServer } from '../src/server-setup.js';
import { LAYOUT } from '../src/server-layout.js';

// A small in-memory Discord that behaves like a brand-new server.
function fakeDiscord({ community = false } = {}) {
  let next = 100;
  const state = {
    guild: { id: 'g', name: 'Test', features: community ? ['COMMUNITY'] : [], verification_level: 0 },
    roles: [{ id: 'g', name: '@everyone' }],
    channels: [
      { id: 'c1', name: 'Text Channels', type: 4, parent_id: null },
      { id: 'c2', name: 'Voice Channels', type: 4, parent_id: null },
      { id: 't1', name: 'general', type: 0, parent_id: 'c1' },
      { id: 'v1', name: 'General', type: 2, parent_id: 'c2' },
    ],
    hooks: [],
    pins: {},
    memberRoles: [],
    calls: [],
  };
  const ok = (d) => new Response(d === null ? null : JSON.stringify(d), { status: d === null ? 204 : 200 });
  const fn = async (url, init = {}) => {
    const path = url.replace('https://discord.com/api/v10', '');
    const m = init.method ?? 'GET';
    const body = init.body ? JSON.parse(init.body) : undefined;
    state.calls.push(`${m} ${path}`);
    let r;
    if (m === 'GET' && path === '/guilds/g') return ok(state.guild);
    if (m === 'GET' && path === '/users/@me') return ok({ id: 'bot' });
    if (m === 'GET' && path === '/guilds/g/roles') return ok(state.roles);
    if (m === 'POST' && path === '/guilds/g/roles') { state.roles.push((r = { id: `r${next++}`, ...body })); return ok(r); }
    if (m === 'PUT' && (r = path.match(/members\/(\w+)\/roles\/(\w+)/))) { state.memberRoles.push([r[1], r[2]]); return ok(null); }
    if (m === 'GET' && path === '/guilds/g/channels') return ok(state.channels);
    if (m === 'POST' && path === '/guilds/g/channels') {
      if (body.type === 15 && !state.guild.features.includes('COMMUNITY')) return new Response('forum needs community', { status: 400 });
      state.channels.push((r = { id: `ch${next++}`, ...body })); return ok(r);
    }
    if (m === 'PATCH' && path === '/guilds/g') { Object.assign(state.guild, body); return ok(state.guild); }
    if ((r = path.match(/^\/channels\/(\w+)$/))) {
      const i = state.channels.findIndex((c) => c.id === r[1]);
      if (m === 'PATCH') { Object.assign(state.channels[i], body); return ok(state.channels[i]); }
      if (m === 'DELETE') { state.channels.splice(i, 1); return ok(null); }
    }
    if ((r = path.match(/^\/channels\/(\w+)\/webhooks$/))) {
      if (m === 'GET') return ok(state.hooks.filter((h) => h.channel_id === r[1]));
      const h = { id: `w${next++}`, token: 'secret', channel_id: r[1], ...body }; state.hooks.push(h); return ok(h);
    }
    if ((r = path.match(/^\/channels\/(\w+)\/messages\/pins$/))) return ok({ items: state.pins[r[1]] ?? [] });
    if ((r = path.match(/^\/channels\/(\w+)\/messages$/))) return ok({ id: `m${next++}`, channel_id: r[1], content: body.content });
    if ((r = path.match(/^\/channels\/(\w+)\/messages\/pins\/(\w+)$/))) { (state.pins[r[1]] ??= []).push({ message: { id: r[2], author: { id: 'bot' } } }); return ok(null); }
    return new Response(`unhandled ${m} ${path}`, { status: 404 });
  };
  return { fn, state };
}

const run = (f, opts = {}) => setupServer({ token: 't', guildId: 'g', fetchImpl: f.fn, log: () => {}, ...opts });
const wanted = LAYOUT.reduce((n, c) => n + 1 + c.channels.length, 0);

test('dry run changes nothing', async () => {
  const f = fakeDiscord();
  const { actions } = await run(f);
  assert.ok(actions.length > 20);
  assert.ok(f.state.calls.every((c) => c.startsWith('GET')), 'only reads');
});

test('builds the whole server on a fresh guild, adopting the defaults', async () => {
  const f = fakeDiscord();
  const { webhooks } = await run(f, { apply: true, developerIds: ['111', '222'] });
  const ch = f.state.channels;
  assert.equal(ch.length, wanted, 'every category and channel exists, nothing extra');
  assert.ok(!ch.some((c) => /^(Text|Voice) Channels$/.test(c.name)), 'default categories removed');
  assert.equal(ch.find((c) => c.id === 't1').parent_id, ch.find((c) => c.name === '💬 Community').id, '#general moved');
  assert.equal(ch.find((c) => c.id === 'v1').name, 'Hangout');
  assert.equal(ch.find((c) => c.name === 'ideas').type, 0, 'falls back to text without Community');
  assert.ok(webhooks.Board && webhooks.GitHub);
  assert.equal(f.state.memberRoles.length, 2);
  const dev = f.state.roles.find((r) => r.name === 'Developer').id;
  const board = ch.find((c) => c.name === 'board');
  const everyone = board.permission_overwrites.find((o) => o.id === 'g');
  assert.ok(BigInt(everyone.deny) & (1n << 10n), 'dev channels hidden from everyone');
  assert.ok(BigInt(everyone.deny) & (1n << 11n), 'board is read-only');
  assert.ok(BigInt(board.permission_overwrites.find((o) => o.id === dev).allow) & (1n << 10n), 'developers can see it');
  assert.equal(Object.keys(f.state.pins).length, 2, 'two guides pinned');
});

test('running it again changes nothing', async () => {
  const f = fakeDiscord();
  await run(f, { apply: true });
  const before = f.state.channels.length;
  const { actions, webhooks } = await run(f, { apply: true });
  assert.deepEqual(actions, []);
  assert.equal(f.state.channels.length, before);
  assert.ok(webhooks.Board, 'existing webhook URLs are still returned');
});

test('--community makes real forums with tags', async () => {
  const f = fakeDiscord();
  await run(f, { apply: true, community: true });
  assert.ok(f.state.guild.features.includes('COMMUNITY'));
  for (const name of ['ideas', 'research', 'bug-reports']) {
    const c = f.state.channels.find((x) => x.name === name);
    assert.equal(c.type, 15, name);
    assert.ok(c.available_tags.length > 0 && c.available_tags.length <= 20);
  }
});
