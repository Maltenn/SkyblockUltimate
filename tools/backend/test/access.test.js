import { afterEach, describe, expect, it, vi } from 'vitest';
import { STATEMENT_TTL_MS } from '../src/access.js';
import { handle, housekeeping } from '../src/app.js';
import { serverIdOf } from '../src/auth.js';
import { admin, call, env, joins, player, setHost, signIn } from './helpers.js';

const MOJANG = 'https://api.minecraftservices.com';
const PATH = '/v1/admin/access';
let orders = 0;
const order = () => `order-${++orders}`;

/** Mojang's name lookup, knowing these players. */
function mojangKnows(...players) {
  setHost(MOJANG, (req) => {
    const name = new URL(req.url).pathname.split('/').pop().toLowerCase();
    const p = players.find((x) => x.name.toLowerCase() === name);
    return p ? Response.json({ id: p.uuid, name: p.name }) : Response.json({ errorMessage: 'none' }, { status: 404 });
  });
}
const grant = (orderRef, uuid) => admin('POST', PATH, { orderRef, uuid });
const move = (orderRef, from, uuid) => admin('POST', `${PATH}/move`, { orderRef, from, uuid });
const revoke = (orderRef) => admin('POST', `${PATH}/revoke`, { orderRef });
const restore = (orderRef) => admin('POST', `${PATH}/restore`, { orderRef });
const recordsOf = async (uuid) => (await admin('GET', `${PATH}?uuid=${uuid}`)).body.access;
const log = async (orderRef) =>
  (await env.DB.prepare('SELECT actor, action, target, detail FROM audit_log ORDER BY id').all()).results
    .map((r) => ({ ...r, detail: JSON.parse(r.detail) }))
    .filter((r) => r.detail?.orderRef === orderRef);
/** Proves the account at Mojang and asks without a session. */
async function check(p) {
  const { nonce } = (await call('POST', '/v1/auth/start', { body: { name: p.name } })).body;
  joins.set(await serverIdOf(nonce), p);
  const body = { name: p.name, nonce };
  return { body, answer: await call('POST', '/v1/access/check', { body }) };
}

afterEach(() => setHost(MOJANG, null));

describe('granting', () => {
  it('works by UUID for somebody who never signed in, and writes the audit log', async () => {
    const p = player();
    const o = order();
    const r = await grant(o, p.uuid);
    expect(r.status).toBe(201);
    expect(r.body).toMatchObject({ orderRef: o, uuid: p.uuid, name: null, active: true, revoked: null });
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM accounts WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
    expect(await log(o)).toEqual([
      { actor: 'test', action: 'access.grant', target: p.uuid, detail: { orderRef: o, changed: true } },
    ]);
  });

  it('works by name and answers the UUID and the exact spelling', async () => {
    const p = player('Buyer');
    mojangKnows(p);
    const r = await admin('POST', PATH, { orderRef: order(), name: p.name.toUpperCase() });
    expect(r.status).toBe(201);
    expect(r.body).toMatchObject({ uuid: p.uuid, name: p.name });
  });

  it('shows the account of a name before anything is granted', async () => {
    const p = player();
    mojangKnows(p);
    const r = await admin('GET', `${PATH}?name=${p.name.toLowerCase()}`);
    expect(r.body).toEqual({ uuid: p.uuid, name: p.name, access: [] });
  });

  it('can be sent again without a second grant', async () => {
    const p = player();
    const o = order();
    await grant(o, p.uuid);
    expect((await grant(o, p.uuid)).status).toBe(200);
    expect(await recordsOf(p.uuid)).toHaveLength(1);
    expect((await log(o)).map((e) => e.detail.changed)).toEqual([true, false]);
  });

  it('refuses a used order, a second order for the same account and a revoked order', async () => {
    const [p, q] = [player(), player()];
    const o = order();
    await grant(o, p.uuid);
    expect(await grant(o, q.uuid)).toMatchObject({ status: 409, body: { error: 'order_used' } });
    expect(await grant(order(), p.uuid)).toMatchObject({ status: 409, body: { error: 'already_has_access' } });
    await revoke(o);
    expect(await grant(o, p.uuid)).toMatchObject({ status: 409, body: { error: 'revoked' } });
    expect((await grant(order(), p.uuid)).status).toBe(201);
  });

  it('gives one order to one account when two grants arrive at once', async () => {
    const [p, q] = [player(), player()];
    const o = order();
    const answers = await Promise.all([grant(o, p.uuid), grant(o, q.uuid)]);
    expect(answers.map((r) => r.status).sort()).toEqual([201, 409]);
    expect((await admin('GET', `${PATH}?orderRef=${o}`)).body.access).toHaveLength(1);
    const same = order();
    const r = player();
    const twice = await Promise.all([grant(same, r.uuid), grant(same, r.uuid)]);
    expect(twice.map((a) => a.status).sort()).toEqual([200, 201]);
  });

  it('gives one account one access when two orders arrive at once', async () => {
    const p = player();
    const answers = await Promise.all([grant(order(), p.uuid), grant(order(), p.uuid)]);
    expect(answers.map((r) => r.status).sort()).toEqual([201, 409]);
    expect(await recordsOf(p.uuid)).toHaveLength(1);
  });

  it('checks the input', async () => {
    const p = player();
    expect((await grant('mail@example.com', p.uuid)).body.error).toBe('bad_order_ref');
    expect((await grant(undefined, p.uuid)).body.error).toBe('bad_order_ref');
    expect((await grant(order(), 'nope')).body.error).toBe('bad_uuid');
    expect((await admin('POST', PATH, { orderRef: order() })).body.error).toBe('bad_request');
    expect((await admin('POST', PATH, { orderRef: order(), uuid: p.uuid, name: p.name })).body.error).toBe('bad_request');
    expect((await admin('POST', PATH, { orderRef: order(), name: '../x' })).body.error).toBe('bad_name');
    expect((await admin('GET', PATH)).status).toBe(400);
    expect((await admin('GET', `${PATH}?uuid=${p.uuid}&orderRef=a`)).status).toBe(400);
  });
});

describe('Mojang name lookup', () => {
  const byName = (name = 'Somebody') => admin('POST', PATH, { orderRef: order(), name });

  it.each([
    ['an unknown name', () => new Response(null, { status: 404 }), 404, 'unknown_name'],
    ['the rate limit', () => new Response(null, { status: 429 }), 503, 'mojang_busy'],
    ['a server error', () => new Response('oops', { status: 500 }), 502, 'mojang_error'],
    ['a 403', () => new Response('oops', { status: 403 }), 502, 'mojang_error'],
    ['an answer that is not JSON', () => new Response('<html>'), 502, 'mojang_unreachable'],
    ['another player', () => Response.json({ id: 'a'.repeat(32), name: 'Else' }), 502, 'mojang_error'],
    ['a broken connection', () => Promise.reject(new TypeError('network')), 502, 'mojang_unreachable'],
  ])('handles %s and grants nothing', async (_, reply, status, error) => {
    setHost(MOJANG, reply);
    const before = await env.DB.prepare('SELECT COUNT(*) AS n FROM client_access').first('n');
    expect(await byName()).toMatchObject({ status, body: { error } });
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM client_access').first('n')).toBe(before);
  });

  it('gives up when Mojang does not answer', async () => {
    setHost(MOJANG, (req) => new Promise((_, no) => req.signal.addEventListener('abort', () => no(req.signal.reason))));
    expect(await byName()).toMatchObject({ status: 502, body: { error: 'mojang_unreachable' } });
  }, 10_000);
});

describe('moving, revoking and restoring', () => {
  it('moves access to another account, once', async () => {
    const [p, q] = [player(), player()];
    const o = order();
    await grant(o, p.uuid);
    mojangKnows(q);
    const r = await admin('POST', `${PATH}/move`, { orderRef: o, from: p.uuid, name: q.name });
    expect(r).toMatchObject({ status: 200, body: { uuid: q.uuid, name: q.name, active: true } });
    expect(await recordsOf(p.uuid)).toEqual([]);
    expect((await move(o, p.uuid, q.uuid)).status).toBe(200);
    expect((await log(o)).slice(1)).toMatchObject([
      { action: 'access.move', target: q.uuid, detail: { from: p.uuid, changed: true } },
      { action: 'access.move', target: q.uuid, detail: { from: p.uuid, changed: false } },
    ]);
  });

  it('refuses a target with access, a stale source, a revoked order and an unknown one', async () => {
    const [p, q, r] = [player(), player(), player()];
    const [o, o2] = [order(), order()];
    await grant(o, p.uuid);
    await grant(o2, q.uuid);
    expect((await move(o, p.uuid, q.uuid)).body.error).toBe('already_has_access');
    expect((await move(o, r.uuid, r.uuid.replace(/^./, '0'))).body.error).toBe('not_from');
    expect((await move(o, 'x', r.uuid)).body.error).toBe('bad_uuid');
    await revoke(o);
    expect((await move(o, p.uuid, r.uuid)).body.error).toBe('revoked');
    expect((await move('nothing', p.uuid, r.uuid)).status).toBe(404);
    expect(await recordsOf(p.uuid)).toHaveLength(1);
    expect(await recordsOf(q.uuid)).toHaveLength(1);
  });

  it('revokes and restores, and both can be sent again', async () => {
    const p = player();
    const o = order();
    await grant(o, p.uuid);
    const first = await revoke(o);
    expect(first.body).toMatchObject({ active: false });
    expect((await revoke(o)).body.revoked).toBe(first.body.revoked);
    expect((await restore(o)).body).toMatchObject({ active: true, revoked: null });
    expect((await restore(o)).body.active).toBe(true);
    expect((await revoke('nothing')).status).toBe(404);
    expect((await restore('nothing')).status).toBe(404);
    expect((await log(o)).map((e) => [e.action, e.target === p.uuid, e.detail.changed])).toEqual([
      ['access.grant', true, true],
      ['access.revoke', true, true],
      ['access.revoke', true, false],
      ['access.restore', true, true],
      ['access.restore', true, false],
    ]);
  });

  it('does not restore an order beside a newer one', async () => {
    const p = player();
    const [o, o2] = [order(), order()];
    await grant(o, p.uuid);
    await revoke(o);
    await grant(o2, p.uuid);
    expect(await restore(o)).toMatchObject({ status: 409, body: { error: 'already_has_access' } });
    expect((await recordsOf(p.uuid)).map((r) => [r.orderRef, r.active])).toEqual([
      [o2, true],
      [o, false],
    ]);
  });

  it('ends revoked whichever of a move and a revoke comes first', async () => {
    for (const moveFirst of [true, false]) {
      const [p, q] = [player(), player()];
      const o = order();
      await grant(o, p.uuid);
      const run = [() => move(o, p.uuid, q.uuid), () => revoke(o)];
      const [a, b] = await Promise.all((moveFirst ? run : run.reverse()).map((f) => f()));
      const [moved, revoked] = moveFirst ? [a, b] : [b, a];
      expect(revoked.status).toBe(200);
      const [row] = (await admin('GET', `${PATH}?orderRef=${o}`)).body.access;
      expect(row.active).toBe(false);
      expect(row.uuid).toBe(moved.status === 200 ? q.uuid : p.uuid);
      if (moved.status !== 200) expect(moved.body.error).toBe('revoked');
    }
  });

  it('sends one order to one place when two moves arrive at once', async () => {
    const [p, q, r] = [player(), player(), player()];
    const o = order();
    await grant(o, p.uuid);
    const answers = await Promise.all([move(o, p.uuid, q.uuid), move(o, p.uuid, r.uuid)]);
    expect(answers.map((x) => x.status).sort()).toEqual([200, 409]);
  });
});

it('needs the admin token on every admin endpoint', async () => {
  for (const [method, path] of [['GET', ''], ['POST', ''], ['POST', '/move'], ['POST', '/revoke'], ['POST', '/restore']]) {
    const body = method === 'POST' ? {} : undefined;
    expect((await call(method, PATH + path, { token: 'wrong', body })).status, method + path).toBe(401);
  }
});

describe('what the launcher asks', () => {
  it('follows grant, revoke and move, and has no statement without a key', async () => {
    const [p, q] = [player(), player()];
    const [token, other] = [await signIn(p), await signIn(q)];
    const owns = async (t) => (await call('GET', '/v1/access', { token: t })).body;
    expect(await owns(token)).toEqual({ uuid: p.uuid, ownsClient: false, statement: null });
    const o = order();
    await grant(o, p.uuid);
    expect(await owns(token)).toEqual({ uuid: p.uuid, ownsClient: true, statement: null });
    await revoke(o);
    expect((await owns(token)).ownsClient).toBe(false);
    await restore(o);
    await move(o, p.uuid, q.uuid);
    expect((await owns(token)).ownsClient).toBe(false);
    expect((await owns(other)).ownsClient).toBe(true);
    expect((await call('GET', '/v1/access')).status).toBe(401);
  });

  it('answers without a session after a Mojang join, once per nonce, and makes no account', async () => {
    const p = player();
    await grant(order(), p.uuid);
    const { body, answer } = await check(p);
    expect(answer).toMatchObject({ status: 200, body: { uuid: p.uuid, ownsClient: true } });
    expect((await call('POST', '/v1/access/check', { body })).body.error).toBe('bad_nonce');
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM accounts WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
  });

  it('refuses a check without a join, with an old nonce, another name or no nonce', async () => {
    const p = player();
    const start = async () => (await call('POST', '/v1/auth/start', { body: { name: p.name } })).body.nonce;
    const ask = async (body) => (await call('POST', '/v1/access/check', { body })).body.error;
    expect(await ask({ name: p.name, nonce: await start() })).toBe('not_joined');
    expect(await ask({ name: player().name, nonce: await start() })).toBe('bad_nonce');
    const old = await start();
    joins.set(await serverIdOf(old), p);
    const later = vi.spyOn(Date, 'now').mockReturnValue(Date.now() + 3 * 60_000);
    expect(await ask({ name: p.name, nonce: old })).toBe('bad_nonce');
    later.mockRestore();
    expect(await ask({ name: p.name })).toBe('bad_request');
  });

  it('keeps the bought client of a player banned from the online features', async () => {
    const p = player();
    const token = await signIn(p);
    await grant(order(), p.uuid);
    await admin('POST', '/v1/admin/flags', { uuid: p.uuid, banned: true });
    expect((await call('GET', '/v1/access', { token })).status).toBe(401);
    expect((await check(p)).answer.body.ownsClient).toBe(true);
  });
});

describe('signed statement', () => {
  const withKey = async (key, token) =>
    (await handle(new Request('https://api.test/v1/access', { headers: { authorization: `Bearer ${token}` } }), {
      ...env,
      ACCESS_SIGNING_KEY: key,
    })).json();
  const b64 = (s) => Uint8Array.from(atob(s.replaceAll('-', '+').replaceAll('_', '/')), (c) => c.charCodeAt(0));

  it('can be checked with the public key, names the account and expires', async () => {
    const pair = await crypto.subtle.generateKey({ name: 'Ed25519' }, true, ['sign', 'verify']);
    const pkcs8 = new Uint8Array(await crypto.subtle.exportKey('pkcs8', pair.privateKey));
    const key = `${btoa(String.fromCharCode(...pkcs8))}\r\n`;
    const p = player();
    const token = await signIn(p);
    expect((await withKey(key, token)).statement).toBe(null);
    await grant(order(), p.uuid);
    const { statement } = await withKey(key, token);
    const [body, sig] = statement.split('.');
    const verify = (text) => crypto.subtle.verify('Ed25519', pair.publicKey, b64(sig), new TextEncoder().encode(text));
    expect(await verify(body)).toBe(true);
    expect(await verify(`${body}x`)).toBe(false);
    const said = JSON.parse(new TextDecoder().decode(b64(body)));
    expect(said).toMatchObject({ type: 'client-access', uuid: p.uuid });
    expect(said.expires - said.issued).toBe(STATEMENT_TTL_MS);
  });

  it('still answers when the key is unusable, and does not log it', async () => {
    const p = player();
    const token = await signIn(p);
    await grant(order(), p.uuid);
    const spy = vi.spyOn(console, 'error').mockImplementation(() => {});
    expect(await withKey('not-a-key', token)).toEqual({ uuid: p.uuid, ownsClient: true, statement: null });
    expect(JSON.stringify(spy.mock.calls)).not.toContain('not-a-key');
    spy.mockRestore();
  });
});

describe('privacy', () => {
  it('exports the purchase, keeps it through a delete and says so', async () => {
    const p = player();
    const token = await signIn(p);
    const o = order();
    await grant(o, p.uuid);
    const data = (await call('GET', '/v1/privacy/export', { token })).body;
    expect(data.clientPurchases).toMatchObject([{ order_ref: o, revoked: null }]);
    expect(data.note).toContain('keeps that purchase record');
    const gone = await call('DELETE', '/v1/privacy/account', { token });
    expect(gone).toMatchObject({ status: 200, body: { kept: ['clientPurchases'] } });
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM accounts WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
    expect((await check(p)).answer.body.ownsClient).toBe(true);
  });

  it('keeps the purchase of an account unused for 18 months', async () => {
    const p = player();
    await signIn(p);
    await grant(order(), p.uuid);
    await env.DB.prepare('UPDATE accounts SET last_seen = 0 WHERE uuid = ?1').bind(p.uuid).run();
    await housekeeping(env);
    expect(await env.DB.prepare('SELECT COUNT(*) AS n FROM accounts WHERE uuid = ?1').bind(p.uuid).first('n')).toBe(0);
    expect(await recordsOf(p.uuid)).toHaveLength(1);
  });
});
