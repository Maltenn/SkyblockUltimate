// The admin commands against the backend's own code (tools/backend/src), so a path, a method or a
// field name that changes on one side fails here. The database is SQLite in memory with the real
// migrations; only the party lobbies are stand-ins.
import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync, readdirSync } from 'node:fs';
import { registerHooks } from 'node:module';
import { DatabaseSync } from 'node:sqlite';
import { runCommand, runComponent } from '../src/worker.js';
import { ACTIVITIES, ADMIN_COMMANDS, REASONS } from '../src/backend-admin.js';
import * as backendLists from '../../backend/src/activities.js';

const BACKEND = new URL('../../backend/', import.meta.url);

// Two things the backend's build does and plain Node does not: the Durable Object base class, and
// importing a JSON file without saying so.
registerHooks({
  resolve: (name, context, next) => (name === 'cloudflare:workers'
    ? { url: 'data:text/javascript,export class DurableObject {}', shortCircuit: true } : next(name, context)),
  load: (url, context, next) => (url.endsWith('.json')
    ? { format: 'module', source: `export default ${readFileSync(new URL(url), 'utf8')}`, shortCircuit: true } : next(url, context)),
});
const { handle } = await import('../../backend/src/app.js');

const ME = '798692143308210217', CHANNEL = '111111111111111111';
const A = 'a'.repeat(32), B = 'b'.repeat(32), C = 'c'.repeat(32);
const NAMES = { Alice: A, Bob_: B, Carol: C };
const ENV = { BACKEND_URL: 'https://backend.example', ADMIN_TOKEN: 'token', BACKEND_ADMIN_USERS: ME, BACKEND_ADMIN_CHANNEL: CHANNEL };

/** As much of Cloudflare's D1 as the backend uses. */
function d1() {
  const db = new DatabaseSync(':memory:');
  for (const file of readdirSync(new URL('migrations/', BACKEND)).sort()) db.exec(readFileSync(new URL(`migrations/${file}`, BACKEND), 'utf8'));
  const prepare = (sql, values = []) => {
    const rows = () => db.prepare(sql).all(Object.fromEntries(values.map((v, i) => [`?${i + 1}`, v]).filter(([k]) => new RegExp(`\\${k}\\b`).test(sql))));
    return {
      bind: (...v) => prepare(sql, v),
      all: async () => ({ results: rows() }),
      first: async (column) => { const [row] = rows(); return row ? (column ? row[column] : { ...row }) : null; },
      run: async () => ({ results: rows(), meta: { changes: db.prepare('SELECT changes() AS n').get().n } }),
      rows,
    };
  };
  return {
    db, prepare,
    batch: async (statements) => {
      db.exec('BEGIN');
      try {
        const out = statements.map((s) => ({ results: s.rows() }));
        db.exec('COMMIT');
        return out;
      } catch (e) {
        db.exec('ROLLBACK');
        throw e;
      }
    },
  };
}

function world({ lobbyDown = false } = {}) {
  const DB = d1();
  const listings = new Set([`${backendLists.LOBBY} 0123456789abcdef`]);
  const stub = (lobby) => ({
    removeById: async (id) => ({ body: { removed: listings.delete(`${lobby} ${id}`) ? id : null } }),
    shadow: async () => { if (lobbyDown) throw new Error('down'); },
    ban: async () => { if (lobbyDown) throw new Error('down'); return { body: {} }; },
  });
  const env = { DB, ADMIN_TOKEN: 'token', BACKEND_ENABLED: 'true', LOBBIES: { idFromName: (n) => n, get: stub } };
  const calls = [];
  const lookup = 'https://api.minecraftservices.com/minecraft/profile/lookup/name/';
  let mojang = null;
  globalThis.fetch = async (url) => { // what the backend asks
    assert.ok(String(url).startsWith(lookup), String(url));
    if (mojang) return mojang();
    const name = Object.keys(NAMES).find((n) => n.toLowerCase() === String(url).slice(lookup.length).toLowerCase());
    return name ? Response.json({ id: NAMES[name], name }) : Response.json({}, { status: 404 });
  };
  const net = async (url, init = {}) => { // what the commands ask
    if (url.startsWith('https://sessionserver.mojang.com/')) {
      const name = Object.keys(NAMES).find((n) => url.endsWith(NAMES[n]));
      return Response.json({ name });
    }
    const request = new Request(url, init);
    calls.push({ method: request.method, path: new URL(url).pathname });
    const answer = await handle(request, env);
    calls.at(-1).status = answer.status;
    return answer;
  };
  const from = { channel_id: CHANNEL, member: { user: { id: ME, username: 'marc' } } };
  const list = (o) => Object.entries(o).map(([name, value]) => ({ name, value }));
  const run = (full, options = {}, resolved) => {
    const [name, sub] = full.split(' ');
    const data = sub ? { name, options: [{ type: 1, name: sub, options: list(options) }] } : { name, options: list(options), resolved };
    return runCommand({ ...from, data }, ENV, net);
  };
  const press = (message, button = 0) => {
    for (const b of message.components[0].components) assert.ok(b.custom_id.length <= 100, b.custom_id);
    return runComponent({ ...from, data: { custom_id: message.components[0].components[button].custom_id } }, ENV, net);
  };
  return { DB, calls, run, press, mojangSays: (fn) => { mojang = fn; }, sql: (text) => DB.db.prepare(text).all() };
}
const signedIn = (w, ...uuids) => { for (const u of uuids) w.DB.db.prepare('INSERT INTO accounts (uuid, name, created, last_seen) VALUES (?, ?, 1, 1)').run(u, 'x'); };
const owners = (w) => w.sql('SELECT order_ref, uuid, revoked IS NULL AS active FROM client_access ORDER BY order_ref').map((r) => ({ ...r }));

test('the lists the commands show are the backend\'s', () => {
  assert.deepEqual(REASONS, backendLists.REPORT_REASONS);
  assert.deepEqual(ACTIVITIES, backendLists.ACTIVITIES);
  const outcomes = ADMIN_COMMANDS.find((c) => c.name === 'sbu-report-close').options[1].choices.map((c) => `'${c.value}'`);
  const source = readFileSync(new URL('src/moderation.js', BACKEND), 'utf8');
  assert.ok(source.includes(`const OUTCOMES = [${outcomes.join(', ')}];`));
});

test('every command calls a path the backend routes, and works there', async () => {
  const w = world();
  signedIn(w, A);
  w.DB.db.exec(`INSERT INTO reports (activity, listing_id, target, target_name, tier, note, earlier, reason, reporter, at)
    VALUES ('slayer', '0123456789abcdef', '${A}', 'Alice', 'T4', 'free coins', '["old one"]', 'scam', '${B}', 1766534400000)`);
  const room = '444444444444444444';
  const yes = async (message) => w.press(await message);
  const steps = [
    ['sbu-grant', () => w.run('sbu-grant', { player: 'alice', cosmetic: 'hat.party_hat' }), /now has/],
    ['sbu-revoke', () => yes(w.run('sbu-revoke', { player: 'Alice', cosmetic: 'hat.party_hat' })), /no longer has/],
    ['sbu-ban', () => yes(w.run('sbu-ban', { player: 'Alice' })), /banned: \*\*yes/],
    ['sbu-unban', () => w.run('sbu-unban', { player: 'Alice' }), /banned: \*\*no/],
    ['sbu-shadow', () => w.run('sbu-shadow', { player: 'Alice', on: true }), /shadow: \*\*yes/],
    ['sbu-voice', () => w.run('sbu-voice', { channel1: room }, { channels: { [room]: { id: room, name: 'Party 1', type: 2 } } }), /1 channel/],
    ['sbu-reports', () => w.run('sbu-reports'), /Report 1\*\*[^]*free coins[^]*old one/],
    ['sbu-listing-remove', () => yes(w.run('sbu-listing-remove', { activity: 'slayer', listing: '0123456789abcdef' })), /is gone/],
    ['sbu-report-close', () => w.run('sbu-report-close', { id: 1, outcome: 'listing_removed' }), /is closed/],
    ['sbu-access grant', () => yes(w.run('sbu-access grant', { order: 'o-1', player: 'Alice' })), /now has the client/],
    ['sbu-access move', () => yes(w.run('sbu-access move', { order: 'o-1', player: 'Bob_' })), /moved/],
    ['sbu-access revoke', () => yes(w.run('sbu-access revoke', { order: 'o-1' })), /taken back/],
    ['sbu-access restore', () => w.run('sbu-access restore', { order: 'o-1' }), /has the client/],
    ['sbu-access lookup', () => w.run('sbu-access lookup', { player: 'Bob_' }), /gives access[^]*o-1/],
    ['sbu-audit', () => w.run('sbu-audit', { count: 25 }), /access\.lookup/],
  ];
  const all = ADMIN_COMMANDS.flatMap((c) => (c.options[0]?.type === 1 ? c.options.map((s) => `${c.name} ${s.name}`) : [c.name]));
  assert.deepEqual(steps.map(([name]) => name).sort(), all.sort(), 'a new command needs a step here');
  for (const [name, step, expected] of steps) assert.match((await step()).content, expected, name);

  // The table itself, so the test also means something should the calls above ever be faked.
  const routes = [...readFileSync(new URL('src/app.js', BACKEND), 'utf8').matchAll(/^ {2}\['([A-Z]+)', \/(.+?)\/, /gm)].map(([, method, pattern]) => [method, new RegExp(pattern)]);
  assert.ok(routes.length > 20);
  for (const c of w.calls) {
    assert.ok(routes.some(([method, pattern]) => method === c.method && pattern.test(c.path)), `${c.method} ${c.path}`);
    assert.ok(c.status < 300, `${c.method} ${c.path}: ${c.status}`);
  }
  assert.ok(w.sql('SELECT DISTINCT actor FROM audit_log').every((r) => r.actor === `discord:${ME} marc`));
});

test('nothing happens to a purchase before the button, and Cancel changes nothing', async () => {
  const w = world();
  const ask = await w.run('sbu-access grant', { order: 'o-1', player: 'alice' });
  assert.ok(ask.content.includes('Alice') && ask.content.includes(A) && ask.content.includes('o-1'));
  assert.deepEqual(owners(w), []);
  await w.press(ask, 1);
  assert.deepEqual(owners(w), []);
  // The name goes to somebody else before the button is pressed: the account that was shown counts.
  w.mojangSays(() => Response.json({ id: C, name: 'Alice' }));
  await w.press(ask);
  assert.deepEqual(owners(w), [{ order_ref: 'o-1', uuid: A, active: 1 }]);
});

test('an order reference of 100 characters works everywhere', async () => {
  const w = world();
  const order = 'R'.repeat(100);
  const refused = await w.run('sbu-access grant', { order, player: 'Alice' });
  assert.match(refused.content, /too long for the confirm button[^]*UUID/);
  assert.ok(refused.content.includes(A), 'shows the UUID to use');
  assert.deepEqual(refused.components, []);
  assert.match((await w.run('sbu-access grant', { order, player: A })).content, /now has the client/);
  await w.press(await w.run('sbu-access move', { order, player: 'Bob_' }));
  assert.deepEqual(owners(w), [{ order_ref: order, uuid: B, active: 1 }]);
  await w.press(await w.run('sbu-access revoke', { order }));
  assert.deepEqual(owners(w), [{ order_ref: order, uuid: B, active: 0 }]);
});

test('a button for a purchase that moved in the meantime changes nothing', async () => {
  const w = world();
  await w.run('sbu-access grant', { order: 'o-1', player: A });
  const move = await w.run('sbu-access move', { order: 'o-1', player: 'Carol' });
  const revoke = await w.run('sbu-access revoke', { order: 'o-1' });
  await w.press(await w.run('sbu-access move', { order: 'o-1', player: 'Bob_' }));
  // The old account gets another purchase: that one must not be hit either.
  await w.run('sbu-access grant', { order: 'o-2', player: A });
  for (const old of [move, revoke]) assert.match((await w.press(old)).content, /changed since you looked/);
  assert.deepEqual(owners(w), [{ order_ref: 'o-1', uuid: B, active: 1 }, { order_ref: 'o-2', uuid: A, active: 1 }]);
});

test('every refusal says what to do next', async () => {
  const w = world();
  const says = async (message, expected) => assert.match((await message).content, expected);
  await w.run('sbu-access grant', { order: 'o-1', player: A });
  await w.run('sbu-access grant', { order: 'o-2', player: B });
  await says(w.run('sbu-access grant', { order: 'o-3', player: A }), /already has access from another purchase/);
  await says(w.run('sbu-access grant', { order: 'o-1', player: C }), /belongs to another[^]*access move/);
  await says(w.press(await w.run('sbu-access move', { order: 'o-1', player: B })), /already has access from another purchase/);
  await says(w.run('sbu-access move', { order: 'o-1', player: A }), /nothing to move/);
  await w.press(await w.run('sbu-access revoke', { order: 'o-1' }));
  await says(w.run('sbu-access grant', { order: 'o-1', player: A }), /access restore/);
  await says(w.run('sbu-access move', { order: 'o-1', player: C }), /access restore/);
  await says(w.run('sbu-access lookup', { order: 'o-1' }), /Alice[^]*taken back/);
  await says(w.run('sbu-access restore', { order: 'nope' }), /no purchase with that order/);
  await says(w.run('sbu-access lookup', { order: 'nope' }), /no purchase with that order/);
  await says(w.run('sbu-access lookup', { player: 'Carol' }), /no purchase on record/);
  await says(w.run('sbu-access lookup'), /either the player or the order/);
  await says(w.run('sbu-access grant', { order: 'someone@example.com', player: 'Alice' }), /not an order reference/);
  await says(w.run('sbu-access grant', { order: 'o-9', player: 'nobody' }), /No Minecraft account has that name/);
  await says(w.run('sbu-report-close', { id: 5, outcome: 'banned' }), /no report with that number/);
  await says(w.press(await w.run('sbu-listing-remove', { activity: 'rift', listing: 'f'.repeat(16) })), /not open any more/);
  w.mojangSays(() => new Response(null, { status: 429 }));
  await says(w.run('sbu-ban', { player: 'Alice' }), /few minutes, or use the UUID/);
});

test('a ban with a lobby down is saved and asks to run it again', async () => {
  const w = world({ lobbyDown: true });
  signedIn(w, A);
  const log = console.error;
  console.error = () => {};
  try {
    assert.match((await w.press(await w.run('sbu-ban', { player: A }))).content, /banned: \*\*yes[^]*Run the same command again/);
  } finally {
    console.error = log;
  }
});
