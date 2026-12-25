import { test } from 'node:test';
import assert from 'node:assert/strict';
import { makeHandler, runCommand, runComponent } from '../src/worker.js';
import { ADMIN_COMMANDS, CONFIRM_SECONDS, fit } from '../src/backend-admin.js';
import { COMMANDS, commandsToRegister } from '../src/commands.js';

const UUID = '069a79f444e94726a5befca90e38aaf5';
const ME = '798692143308210217', OTHER = '219178688845971457', CHANNEL = '111111111111111111';
const TOKEN = 'very-secret-token';
const ENV = {
  GITHUB_TOKEN: 't', GITHUB_REPO: 'x/y',
  BACKEND_URL: 'https://backend.example', ADMIN_TOKEN: TOKEN, BACKEND_ADMIN_USERS: `${ME}, ${OTHER}`, BACKEND_ADMIN_CHANNEL: CHANNEL,
};

const base = (user = ME, channel = CHANNEL) => ({
  application_id: 'app', token: 'tok', channel_id: channel, member: { user: { id: user, username: 'marc', global_name: 'Märc 🎮' } },
});
const cmd = (name, options = {}, extra = {}) => ({
  ...base(), type: 2, ...extra,
  data: { name, options: Object.entries(options).map(([n, value]) => ({ name: n, value })), resolved: extra.resolved },
});
const press = (custom_id, extra = {}) => ({ ...base(), type: 3, data: { custom_id }, ...extra });

/** Fake backend and Mojang. `answer` decides what the backend says. */
function net(answer = () => Response.json({ uuid: UUID, banned: true, shadow: false }), mojang = () => Response.json({ id: UUID, name: 'Notch_' })) {
  const calls = [];
  const fn = async (url, init = {}) => {
    new Request(url, init.headers ? { headers: init.headers } : {}); // throws on headers a real fetch refuses
    if (url.startsWith('https://sessionserver.mojang.com/')) return mojang();
    calls.push({ url, method: init.method, headers: init.headers, redirect: init.redirect, signal: init.signal, body: init.body && JSON.parse(init.body) });
    return answer(url, init);
  };
  return { fn, calls };
}
const buttons = (m) => m.components[0].components;

test('every command refuses while a setting is missing or unsafe', async () => {
  for (const change of [
    { BACKEND_URL: undefined }, { ADMIN_TOKEN: undefined }, { BACKEND_ADMIN_USERS: undefined }, { BACKEND_ADMIN_CHANNEL: undefined },
    { BACKEND_URL: 'http://backend.example' }, { BACKEND_URL: 'https://a:b@backend.example' }, { BACKEND_ADMIN_USERS: ' , ' }, { ADMIN_TOKEN: 'a\nb' },
  ]) {
    for (const { name } of ADMIN_COMMANDS) {
      const n = net();
      const out = await runCommand(cmd(name, { player: UUID }), { ...ENV, ...change }, n.fn);
      assert.match(out.content, /not set up/);
      assert.ok(!out.content.includes('backend.example') && !out.content.includes('a\nb'));
      assert.equal(n.calls.length, 0);
    }
  }
});

test('only the listed people, only in the one channel, never in a private message', async () => {
  const dm = { ...cmd('sbu-unban', { player: UUID }), member: undefined, user: { id: ME, username: 'marc' } };
  for (const i of [
    cmd('sbu-unban', { player: UUID }, base('333333333333333333')),
    cmd('sbu-unban', { player: UUID }, base(ME, '222222222222222222')),
    dm,
  ]) {
    const n = net();
    assert.match((await runCommand(i, ENV, n.fn)).content, /cannot use this here/);
    assert.equal(n.calls.length, 0);
  }
});

test('a ban shows name and uuid, and happens only after the button', async () => {
  const n = net();
  const ask = await runCommand(cmd('sbu-ban', { player: '069a79f4-44e9-4726-a5be-fca90e38aaf5' }), ENV, n.fn);
  assert.match(ask.content, /Notch\\_/);
  assert.ok(ask.content.includes(UUID));
  assert.equal(n.calls.length, 0);
  const [yes, no] = buttons(ask);
  assert.ok(yes.custom_id.length <= 100);

  assert.match((await runComponent(press(no.custom_id), ENV, n.fn)).content, /Cancelled/);
  assert.equal(n.calls.length, 0);

  const done = await runComponent(press(yes.custom_id), ENV, n.fn);
  assert.equal(n.calls.length, 1);
  const [call] = n.calls;
  assert.equal(call.url, 'https://backend.example/v1/admin/flags');
  assert.deepEqual(call.body, { uuid: UUID, banned: true });
  assert.equal(call.headers.Authorization, `Bearer ${TOKEN}`);
  assert.equal(call.headers['X-Admin-Actor'], `discord:${ME} marc`);
  assert.equal(call.redirect, 'manual');
  assert.ok(call.signal);
  assert.match(done.content, /banned: \*\*yes\*\*/);
  assert.deepEqual(done.components, []);
});

test('the button works only for the same person, for a short time, and for people still allowed', async (t) => {
  const n = net();
  const [yes] = buttons(await runCommand(cmd('sbu-ban', { player: UUID }), ENV, n.fn));
  assert.match((await runComponent(press(yes.custom_id, base(OTHER)), ENV, n.fn)).content, /Only the person/);
  assert.match((await runComponent(press(yes.custom_id), { ...ENV, BACKEND_ADMIN_USERS: OTHER }, n.fn)).content, /cannot use/);
  assert.match((await runComponent(press(yes.custom_id, base(ME, '222222222222222222')), ENV, n.fn)).content, /cannot use/);
  t.mock.timers.enable({ apis: ['Date'], now: Date.now() + (CONFIRM_SECONDS + 5) * 1000 });
  assert.match((await runComponent(press(yes.custom_id), ENV, n.fn)).content, /too long/);
  assert.equal(n.calls.length, 0);
});

test('a button cannot start a command that does not ask first', async () => {
  const n = net();
  const id = `ba|sbu-unban|${BigInt(ME).toString(36)}|zzzzzz|${UUID}`;
  assert.match((await runComponent(press(id), ENV, n.fn)).content, /no longer supported/);
  assert.equal(n.calls.length, 0);
});

test('taking an item back asks first and sends player and item', async () => {
  const n = net(() => new Response(null, { status: 204 }));
  const ask = await runCommand(cmd('sbu-revoke', { player: UUID, cosmetic: 'back.ghost_lantern' }), ENV, n.fn);
  assert.match(ask.content, /back\.ghost_lantern/);
  const out = await runComponent(press(buttons(ask)[0].custom_id), ENV, n.fn);
  assert.equal(n.calls[0].method, 'DELETE');
  assert.deepEqual(n.calls[0].body, { uuid: UUID, cosmeticId: 'back.ghost_lantern' });
  assert.match(out.content, /no longer has/);
});

test('grant, unban and shadow call the backend directly', async () => {
  const n = net();
  await runCommand(cmd('sbu-grant', { player: UUID, cosmetic: 'hat.party_hat', source: 'event' }), ENV, n.fn);
  await runCommand(cmd('sbu-unban', { player: UUID }), ENV, n.fn);
  await runCommand(cmd('sbu-shadow', { player: UUID, on: true }), ENV, n.fn);
  await runCommand(cmd('sbu-shadow', { player: UUID, on: false }), ENV, n.fn);
  assert.deepEqual(n.calls.map((c) => c.body), [
    { uuid: UUID, cosmeticId: 'hat.party_hat', source: 'event' },
    { uuid: UUID, banned: false }, { uuid: UUID, shadow: true }, { uuid: UUID, shadow: false },
  ]);
});

test('something that is neither a name nor a UUID is refused before any call', async () => {
  for (const player of ['two words', 'a/../b?x', 'seventeen_letters', '@everyone', '']) {
    const n = net();
    assert.match((await runCommand(cmd('sbu-ban', { player }), ENV, n.fn)).content, /not a Minecraft name or UUID/);
    assert.equal(n.calls.length, 0);
  }
});

test('a name becomes a UUID before the button, and the button carries the UUID', async () => {
  const n = net((url) => (url.includes('/access?name=') ? Response.json({ uuid: UUID, name: 'Notch_', access: [] }) : Response.json({ uuid: UUID, banned: true, shadow: false, lobbiesReached: true })),
    () => assert.fail('the name is known already'));
  const ask = await runCommand(cmd('sbu-ban', { player: 'notch_' }), ENV, n.fn);
  assert.equal(n.calls[0].url, 'https://backend.example/v1/admin/access?name=notch_');
  assert.ok(ask.content.includes('Notch\\_') && ask.content.includes(UUID));
  const id = buttons(ask)[0].custom_id;
  assert.ok(!/notch/i.test(id));
  const later = net();
  await runComponent(press(id), ENV, later.fn);
  assert.deepEqual(later.calls.map((c) => [c.method, c.body]), [['POST', { uuid: UUID, banned: true }]]);
});

test('without a button the answer says who was meant, also when it fails', async () => {
  const answers = (after) => (url) => (url.includes('?name=') ? Response.json({ uuid: UUID, name: 'Notch_', access: [] }) : after());
  const good = net(answers(() => Response.json({ uuid: UUID, banned: false, shadow: false })));
  assert.ok((await runCommand(cmd('sbu-unban', { player: 'Notch_' }), ENV, good.fn)).content.includes(UUID));
  const bad = net(answers(() => Response.json({ error: 'no_account', message: 'not signed in yet' }, { status: 404 })));
  const out = (await runCommand(cmd('sbu-unban', { player: 'Notch_' }), ENV, bad.fn)).content;
  assert.ok(out.includes('not signed in yet') && out.includes(UUID), out);
});

test('a ban that did not reach every lobby asks to run it again', async () => {
  const half = net(() => Response.json({ uuid: UUID, banned: true, shadow: true, lobbiesReached: false }));
  const ask = await runCommand(cmd('sbu-ban', { player: UUID }), ENV, half.fn);
  assert.match((await runComponent(press(buttons(ask)[0].custom_id), ENV, half.fn)).content, /Run the same command again/);
  assert.match((await runCommand(cmd('sbu-shadow', { player: UUID, on: true }), ENV, half.fn)).content, /Run the same command again/);
  assert.doesNotMatch((await runCommand(cmd('sbu-unban', { player: UUID }), ENV, net().fn)).content, /again/);
});

test('a ban still works when Mojang does not answer, and says the name is unknown', async () => {
  const n = net(undefined, () => { throw new Error('down'); });
  const ask = await runCommand(cmd('sbu-ban', { player: UUID }), ENV, n.fn);
  assert.match(ask.content, /name unknown/);
  assert.equal(buttons(ask).length, 2);
});

test('the audit log is escaped, limited and fits in a message', async () => {
  const entries = Array.from({ length: 25 }, (_, i) => ({
    id: i, actor: 'discord:1 [x](https://evil) @everyone', action: 'flags', target: UUID, detail: JSON.stringify({ note: '**a**'.repeat(60) }), at: 1766534400000,
  }));
  const n = net(() => Response.json({ entries }));
  const out = await runCommand(cmd('sbu-audit', { count: 25 }), ENV, n.fn);
  assert.equal(n.calls[0].url, 'https://backend.example/v1/admin/audit?limit=25');
  assert.ok(out.content.length <= 2000);
  assert.match(out.content, /<t:1766534400:f>.*\n[^]*and \d+ more$/);
  assert.ok(!out.content.includes('](https://evil)') && !out.content.includes('@everyone'));
  assert.match((await runCommand(cmd('sbu-audit'), ENV, net(() => Response.json({ entries: [] })).fn)).content, /No admin actions/);
});

test('the voice pool takes ids and names from the picked channels', async () => {
  const a = '444444444444444444', b = '555555555555555555';
  const channels = { [a]: { id: a, name: 'Party 1', type: 2 }, [b]: { id: b, name: 'chat', type: 0 } };
  const n = net(() => Response.json({ channels: 1 }));
  const out = await runCommand(cmd('sbu-voice', { channel1: a, channel2: a }, { resolved: { channels } }), ENV, n.fn);
  assert.deepEqual(n.calls[0].body, { channels: [{ id: a, name: 'Party 1' }] });
  assert.match(out.content, /1 channel:/);
  assert.match((await runCommand(cmd('sbu-voice', { channel1: b }, { resolved: { channels } }), ENV, n.fn)).content, /Only voice channels/);
  assert.equal(n.calls.length, 1);
});

test('backend problems are explained and never show the token', async () => {
  const cases = [
    [() => { throw new Error(`"Bearer ${TOKEN}" is an invalid header value`); }, /may or may not have happened/],
    [() => { throw new DOMException('timeout', 'TimeoutError'); }, /may or may not have happened/],
    [() => Response.json({ error: 'unauthorized' }, { status: 401 }), /refused the admin token/],
    [() => Response.json({ error: 'no_account', message: 'not signed in [a](https://evil)' }, { status: 404 }), /404\): not signed in \(a\)\(/],
    [() => new Response('<html>', { status: 502 }), /502[^]*may or may not have happened/],
    [() => Response.json({ error: 'disabled', message: 'off' }, { status: 503 }), /503\): off$/],
    [() => Response.json({ error: 'not_found' }, { status: 404 }), /Deploy the newest backend/],
    [() => new Response(null, { status: 302, headers: { location: 'https://evil.example' } }), /302/],
    [() => new Response('hello'), /does not understand/],
  ];
  for (const [answer, expected] of cases) {
    const out = await runCommand(cmd('sbu-unban', { player: UUID }), ENV, net(answer).fn);
    assert.match(out.content, expected);
    assert.ok(!out.content.includes(TOKEN));
  }
});

test('answers are visible to the asker only', async () => {
  const kp = await crypto.subtle.generateKey({ name: 'Ed25519' }, true, ['sign', 'verify']);
  const hex = (x) => Buffer.from(x).toString('hex');
  const body = JSON.stringify(cmd('sbu-audit'));
  const ts = String(Math.floor(Date.now() / 1000));
  const sig = hex(await crypto.subtle.sign('Ed25519', kp.privateKey, new TextEncoder().encode(ts + body)));
  const request = new Request('https://w/', { method: 'POST', body, headers: { 'X-Signature-Ed25519': sig, 'X-Signature-Timestamp': ts } });
  const env = { ...ENV, DISCORD_PUBLIC_KEY: hex(await crypto.subtle.exportKey('raw', kp.publicKey)) };
  const res = await makeHandler(net(() => Response.json({ entries: [] })).fn)(request, env, { waitUntil: () => {} });
  assert.deepEqual(await res.json(), { type: 5, data: { flags: 64 } });
});

test('registration leaves the admin commands out unless asked, and never makes them global', () => {
  assert.equal(commandsToRegister({ guild: '1' }), COMMANDS);
  assert.equal(commandsToRegister({ guild: '1', admin: '' }), COMMANDS);
  assert.throws(() => commandsToRegister({ admin: 'true' }), /DISCORD_GUILD_ID/);
  assert.equal(commandsToRegister({ guild: '1', admin: 'true' }).length, COMMANDS.length + ADMIN_COMMANDS.length);
});

test('admin command definitions are valid for Discord and hidden by default', () => {
  assert.ok(!COMMANDS.some((c) => ADMIN_COMMANDS.some((a) => a.name === c.name)));
  for (const c of ADMIN_COMMANDS) {
    assert.match(c.name, /^[a-z-]{1,32}$/);
    assert.equal(c.default_member_permissions, '0');
    assert.deepEqual(c.contexts, [0]);
    assert.ok(c.description.length <= 100 && c.options.length <= 25);
    const subs = c.options.filter((o) => o.type === 1);
    assert.ok(subs.length === 0 || subs.length === c.options.length, `${c.name}: subcommands and options cannot mix`);
    for (const { options } of subs.length ? subs : [c]) {
      for (const o of options) {
        assert.ok(/^[a-z0-9]{1,32}$/.test(o.name) && o.description.length <= 100, `${c.name} ${o.name}`);
        for (const x of o.choices ?? []) assert.ok(x.name.length <= 100 && x.value.length <= 100);
        assert.ok((o.choices ?? []).length <= 25);
      }
      const optional = options.findIndex((o) => !o.required);
      if (optional >= 0) assert.ok(options.slice(optional).every((o) => !o.required));
    }
    for (const o of subs) assert.ok(/^[a-z]{1,32}$/.test(o.name) && o.description.length <= 100);
  }
});

test('fit cuts at whole lines', () => {
  assert.equal(fit(['aaa', 'bbb', 'ccc'], 8), 'aaa\nbbb\n...and 1 more');
});

const report = (over = {}) => ({
  id: 12, activity: 'slayer', listing_id: '0123456789abcdef', target: UUID, target_name: 'Bad_Name', tier: 'T4', note: 'hello', earlier: [],
  reason: 'scam', reporter: UUID.replaceAll('0', '1'), at: 1766534400000, status: 'open', ...over,
});

test('reports show everything needed, and player text stays in its box', async () => {
  const note = '`](https://evil.example) @everyone **now** \u202e\n# big';
  const n = net(() => Response.json({ reports: [report({ note, earlier: ['earlier `one`', 'https://evil.example/x'] })] }));
  const { content } = await runCommand(cmd('sbu-reports'), ENV, n.fn);
  assert.equal(n.calls[0].url, 'https://backend.example/v1/admin/reports?status=open&limit=200');
  for (const part of ['Report 12', 'Scam or real money', '<t:1766534400:f>', 'Bad\\_Name', UUID, 'slayer `0123456789abcdef`', 'written by players']) {
    assert.ok(content.includes(part), part);
  }
  // Nothing of a player's text is left once the boxes are taken out, and no box is broken open.
  assert.equal(content.split('`').length % 2, 1);
  const outside = content.replace(/`[^`\n]*`/g, '');
  assert.ok(!/evil|everyone|big|earlier/.test(outside), outside);
  assert.match((await runCommand(cmd('sbu-reports'), ENV, net(() => Response.json({ reports: [] })).fn)).content, /No open reports/);
});

test('many long reports fit in one message, the oldest first and whole', async () => {
  const long = '`*_~|'.repeat(16);
  const reports = Array.from({ length: 60 }, (_, i) => report({ id: i + 1, target_name: '_'.repeat(16), tier: '_'.repeat(24), note: long, earlier: Array(5).fill(long), reason: 'contact_details' }));
  const { content } = await runCommand(cmd('sbu-reports'), ENV, net(() => Response.json({ reports })).fn);
  assert.ok(content.length <= 2000);
  assert.match(content, /Report 1\*\*[^]*and \d+ more$/);
});

test('closing a report sends the outcome and says it is only a note', async () => {
  const n = net(() => Response.json({ closed: 12, outcome: 'banned' }));
  const out = await runCommand(cmd('sbu-report-close', { id: 12, outcome: 'banned' }), ENV, n.fn);
  assert.deepEqual([n.calls[0].method, n.calls[0].url, n.calls[0].body], ['POST', 'https://backend.example/v1/admin/reports/12/close', { outcome: 'banned' }]);
  assert.match(out.content, /only a note[^]*sbu-ban/);
  for (const bad of [{ id: 1.5, outcome: 'banned' }, { id: 1, outcome: 'constructor' }]) {
    assert.match((await runCommand(cmd('sbu-report-close', bad), ENV, n.fn)).content, /^⚠️/);
  }
  assert.equal(n.calls.length, 1);
});

test('a listing is taken down after the button only', async () => {
  const n = net(() => Response.json({ removed: '0123456789abcdef' }));
  const ask = await runCommand(cmd('sbu-listing-remove', { activity: 'slayer', listing: '0123456789ABCDEF' }), ENV, n.fn);
  assert.equal(n.calls.length, 0);
  assert.match((await runComponent(press(buttons(ask)[0].custom_id), ENV, n.fn)).content, /is gone/);
  assert.deepEqual([n.calls[0].method, n.calls[0].url], ['DELETE', 'https://backend.example/v1/admin/party/slayer/listings/0123456789abcdef']);
  for (const bad of [{ activity: 'slayer', listing: '../../../unlocks' }, { activity: '../x', listing: '0123456789abcdef' }]) {
    assert.match((await runCommand(cmd('sbu-listing-remove', bad), ENV, n.fn)).content, /^⚠️/);
  }
  assert.equal(n.calls.length, 1);
});

test('an item id as long as a button can hold still works, a longer one is refused clearly', async () => {
  const user = base('99999999999999999999');
  const env = { ...ENV, BACKEND_ADMIN_USERS: '99999999999999999999' };
  const n = net(() => new Response(null, { status: 204 }));
  const cosmetic = 'c'.repeat(49);
  const ask = await runCommand(cmd('sbu-revoke', { player: UUID, cosmetic }, user), env, n.fn);
  await runComponent(press(buttons(ask)[0].custom_id, user), env, n.fn);
  assert.deepEqual(n.calls[0].body, { uuid: UUID, cosmeticId: cosmetic });
  assert.match((await runCommand(cmd('sbu-revoke', { player: UUID, cosmetic: 'c'.repeat(64) }, user), env, n.fn)).content, /too long to confirm/);
});
