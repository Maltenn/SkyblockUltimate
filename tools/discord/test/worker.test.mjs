import { test } from 'node:test';
import assert from 'node:assert/strict';
import { makeHandler, runCommand } from '../src/worker.js';
import { renderBoard } from '../src/board.js';
import { github } from '../src/github.js';
import { COMMANDS } from '../src/commands.js';
import { link } from '../src/actions.js';
import { discordNext } from '../src/next.js';

const hex = (buf) => Buffer.from(buf).toString('hex');

async function keys() {
  const kp = await crypto.subtle.generateKey({ name: 'Ed25519' }, true, ['sign', 'verify']);
  return { kp, pub: hex(await crypto.subtle.exportKey('raw', kp.publicKey)) };
}

async function signed(kp, obj, age = 0) {
  const body = JSON.stringify(obj);
  const ts = String(Math.floor(Date.now() / 1000) - age);
  const sig = hex(await crypto.subtle.sign('Ed25519', kp.privateKey, new TextEncoder().encode(ts + body)));
  return new Request('https://worker.example/', {
    method: 'POST',
    body,
    headers: { 'X-Signature-Ed25519': sig, 'X-Signature-Timestamp': ts },
  });
}

// Fake GitHub + Discord. Records every call.
function fakeFetch(change = {}) {
  const calls = [];
  const issues = { 7: { number: 7, title: 'Pet tracker', html_url: 'https://github.com/x/y/issues/7', labels: [{ name: 'idea' }], assignees: [], ...change } };
  const fn = async (url, init = {}) => {
    const body = init.body ? JSON.parse(init.body) : undefined;
    calls.push({ url, method: init.method ?? 'GET', body });
    const ok = (data) => new Response(JSON.stringify(data), { status: 200 });
    if (url.includes('discord.com')) return new Response(null, { status: 200 });
    if (init.method === 'POST' && url.endsWith('/issues'))
      return ok({ number: 12, title: body.title, html_url: 'https://github.com/x/y/issues/12', labels: body.labels.map((name) => ({ name })) });
    if (/\/issues\/7$/.test(url)) return ok({ ...issues[7], ...(body ?? {}), labels: (body?.labels ?? ['idea']).map((name) => ({ name })) });
    if (url.endsWith('/comments')) return ok({});
    if (url.includes('state=open')) return ok([issues[7], { number: 3, title: 'PR', pull_request: {}, labels: [] }]);
    if (url.includes('state=closed')) return ok([]);
    if (url.includes('/commits')) return ok([]);
    return new Response('not found', { status: 404 });
  };
  return { fn, calls };
}

const env = (pub) => ({ DISCORD_PUBLIC_KEY: pub, GITHUB_TOKEN: 't', GITHUB_REPO: 'x/y', USER_MAP: '{"42":"Maltenn"}' });
const cmd = (name, options = {}) => ({
  type: 2, application_id: 'app', token: 'tok',
  member: { user: { id: '42', username: 'marc', global_name: 'Marc' } },
  data: { name, options: Object.entries(options).map(([n, value]) => ({ name: n, value })) },
});

test('to-do commands and buttons are for Developers only', async () => {
  const { kp, pub } = await keys();
  const run = async (interaction, more = {}) => {
    const f = fakeFetch();
    const waits = [];
    const res = await makeHandler(f.fn)(await signed(kp, interaction), { ...env(pub), ...more }, { waitUntil: (p) => waits.push(p) });
    await Promise.all(waits);
    return { answer: await res.json(), github: f.calls.filter((c) => c.url.includes('api.github.com')), discord: f.calls.filter((c) => c.url.includes('discord.com')) };
  };
  const stranger = (name, roles) => ({ ...cmd(name, { title: 'x', number: 7 }), member: { user: { id: '43', username: 'someone' }, roles } });
  for (const { name } of COMMANDS) {
    const r = await run(stranger(name, []));
    assert.deepEqual(r.github, [], name);
    assert.equal(r.answer.data.flags, 64, name);
    assert.match(r.discord[0].body.content, /Developers only/, name);
  }
  // No role set up, or something that is no role id, lets nobody in.
  const role = '123456789012345678';
  assert.deepEqual((await run(stranger('done', [role, '']))).github, []);
  assert.deepEqual((await run(stranger('done', ['', '1']), { DEVELOPER_ROLES: ',1' })).github, []);
  assert.notDeepEqual((await run(stranger('done', [role]), { DEVELOPER_ROLES: `1, ${role}` })).github, []);

  const press = { type: 3, application_id: 'app', token: 'tok', member: stranger('x', []).member, data: { custom_id: 'rv|nav|all|0|0' } };
  const r = await run(press);
  assert.deepEqual([r.github, r.discord], [[], []]);
});

test('rejects bad signatures and answers pings', async () => {
  const { kp, pub } = await keys();
  const handler = makeHandler(fakeFetch().fn);
  const bad = new Request('https://w/', { method: 'POST', body: '{}', headers: { 'X-Signature-Ed25519': '00', 'X-Signature-Timestamp': '1' } });
  assert.equal((await handler(bad, env(pub), {})).status, 401);
  const res = await handler(await signed(kp, { type: 1 }), env(pub), {});
  assert.deepEqual(await res.json(), { type: 1 });
});

test('defers a command and edits the reply afterwards', async () => {
  const { kp, pub } = await keys();
  const f = fakeFetch();
  let pending;
  const res = await makeHandler(f.fn)(await signed(kp, cmd('idea', { title: 'Slayer timer' })), env(pub), { waitUntil: (p) => (pending = p) });
  assert.deepEqual(await res.json(), { type: 5 });
  await pending;
  const create = f.calls.find((c) => c.method === 'POST' && c.url.endsWith('/issues'));
  assert.deepEqual(create.body.labels, ['idea']);
  const edit = f.calls.find((c) => c.url.includes('discord.com'));
  assert.equal(edit.method, 'PATCH');
  assert.match(edit.body.content, /Idea saved: \[#12 Slayer timer\]/);
});

test('todo from_idea swaps idea for todo', async () => {
  const f = fakeFetch();
  const out = await runCommand(cmd('todo', { from_idea: 7 }), env(''), f.fn);
  assert.deepEqual(f.calls.at(-1).body.labels, ['todo']);
  assert.match(out.content, /promoted/);
});

test('start labels doing and assigns the mapped GitHub user', async () => {
  const f = fakeFetch();
  await runCommand(cmd('start', { number: 7 }), env(''), f.fn);
  const patch = f.calls.find((c) => c.method === 'PATCH');
  assert.deepEqual(patch.body.labels, ['doing']);
  assert.deepEqual(patch.body.assignees, ['Maltenn']);
});

test('start leaves an issue that someone else has claimed', async () => {
  const f = fakeFetch({ assignees: [{ login: 'v1dd7' }] });
  await assert.rejects(runCommand(cmd('start', { number: 7 }), env(''), f.fn), /already claimed by v1dd7/);
  assert.ok(f.calls.every((c) => c.method === 'GET'));
});

test('lists reach past the first page, which pull requests can fill', async () => {
  const closed_at = '2026-12-20T00:00:00Z';
  const first = Array.from({ length: 100 }, (_, i) => ({ number: i + 1, pull_request: {}, closed_at }));
  const fn = async (url) => {
    const page = Number(new URL(url).searchParams.get('page') ?? 1);
    return new Response(JSON.stringify(page === 1 ? first : [{ number: 500, closed_at }]), { status: 200 });
  };
  const gh = github('t', 'x/y', fn);
  assert.deepEqual((await gh.openIssues()).map((i) => i.number), [500]);
  assert.deepEqual((await gh.closedSince('2026-12-18T00:00:00Z')).map((i) => i.number), [500]);
});

test('done comments and closes', async () => {
  const f = fakeFetch();
  const out = await runCommand(cmd('done', { number: 7, note: 'works' }), env(''), f.fn);
  assert.ok(f.calls.some((c) => c.url.endsWith('/comments') && c.body.body.includes('works')));
  assert.equal(f.calls.find((c) => c.method === 'PATCH').body.state, 'closed');
  assert.match(out.content, /Closed/);
});

test('status builds a board and skips pull requests', async () => {
  const out = await runCommand(cmd('status'), env(''), fakeFetch().fn);
  const d = out.embeds[0].description;
  assert.match(d, /Ideas\*\* \(1\)/);
  assert.doesNotMatch(d, /#3/);
});

test('board sorts sections and stays under Discord limits', () => {
  const mk = (n, label) => ({ number: n, title: 'x'.repeat(120), html_url: `u/${n}`, labels: [{ name: label }], assignees: [] });
  const open = Array.from({ length: 60 }, (_, i) => mk(i + 1, ['idea', 'todo', 'doing'][i % 3]));
  const d = renderBoard({ open, done: [], commits: [], repo: 'x/y' }).embeds[0].description;
  assert.ok(d.length <= 4096);
  assert.ok(d.indexOf('In progress') < d.indexOf('To do'));
  assert.match(d, /and 8 more/);
});

test('command definitions are valid for Discord', () => {
  for (const c of COMMANDS) {
    assert.match(c.name, /^[a-z_]{1,32}$/);
    assert.ok(c.description.length <= 100);
    const opts = c.options ?? [];
    const firstOptional = opts.findIndex((o) => !o.required);
    if (firstOptional >= 0) assert.ok(opts.slice(firstOptional).every((o) => !o.required), `${c.name}: required after optional`);
  }
});

test('review opens privately and buttons update in place', async () => {
  const { kp, pub } = await keys();
  const f = fakeFetch();
  const ctx = { waitUntil: () => {} };
  const r1 = await makeHandler(f.fn)(await signed(kp, cmd('review')), env(pub), ctx);
  assert.deepEqual(await r1.json(), { type: 5, data: { flags: 64 } });
  const r2 = await makeHandler(f.fn)(await signed(kp, { type: 3, application_id: 'app', token: 'tok', member: cmd('x').member, data: { custom_id: 'rv|nav|all|0|0' } }), env(pub), ctx);
  assert.deepEqual(await r2.json(), { type: 6 });
});

test('refuses an old copy of a signed request', async () => {
  const { kp, pub } = await keys();
  const handler = makeHandler(fakeFetch().fn);
  assert.equal((await handler(await signed(kp, { type: 1 }, 3600), env(pub), {})).status, 401);
  assert.equal((await handler(await signed(kp, { type: 1 }, -3600), env(pub), {})).status, 401);
  assert.equal((await handler(await signed(kp, { type: 1 }, 20), env(pub), {})).status, 200);
});

test('an issue title from a stranger cannot make a link or a ping', async () => {
  const title = 'x](https://evil.example) [y @everyone <@1>';
  const issue = { number: 5, title, html_url: 'https://github.com/x/y/issues/5', labels: [], assignees: [] };
  const board = renderBoard({ open: [issue], done: [], commits: [], repo: 'x/y' }).embeds[0].description;
  const person = { person: 'Marc' };
  for (const text of [board, link(issue), discordNext(person, [{ issue, step: null, mine: false, source: 'owner' }])]) {
    assert.ok(!text.includes('](https://evil.example)'), text);
    assert.ok(!text.includes('@everyone') && !text.includes('<@1>'), text);
  }
});

test('a Discord name cannot put pings or pictures into a GitHub issue', async () => {
  const f = fakeFetch();
  const c = cmd('idea', { title: 'Timer' });
  c.member.user.global_name = '@octocat ![](https://evil/x)';
  await runCommand(c, env(''), f.fn);
  const { body } = f.calls.find((x) => x.method === 'POST' && x.url.endsWith('/issues')).body;
  assert.ok(!body.includes('@octocat') && !body.includes(']('), body);
});

test('an error never shows a token', async () => {
  const { kp, pub } = await keys();
  const edits = [];
  const fn = async (url, init) => {
    if (url.includes('discord.com')) { edits.push(init.body); return new Response(null, { status: 200 }); }
    return new Request(url, init); // throws like fetch does, quoting the broken header
  };
  let pending;
  const e = { ...env(pub), GITHUB_TOKEN: 'sec\nret' };
  await makeHandler(fn)(await signed(kp, cmd('status')), e, { waitUntil: (p) => (pending = p) });
  await pending;
  assert.match(edits[0], /did not work/);
  assert.ok(!edits[0].includes('sec\\nret'), edits[0]);
});
