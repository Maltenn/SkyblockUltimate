import { env } from 'cloudflare:test';
import { vi } from 'vitest';
import { handle } from '../src/app.js';
import { serverIdOf } from '../src/auth.js';

export { env };

let counter = 0;

/** A fresh player: {name, uuid}. */
export function player(prefix = 'P') {
  counter++;
  const uuid = (crypto.randomUUID().replaceAll('-', ''));
  return { name: `${prefix}${counter}_${uuid.slice(0, 4)}`.slice(0, 16), uuid };
}

/**
 * Stands in for Mojang's session server: answers hasJoined for the joins in `joins`
 * (serverId -> {uuid, name}), passes everything else to `other`.
 */
export const joins = new Map();
export const outbound = [];
/** Stand-ins for other hosts by origin, e.g. https://discord.com. */
const hosts = new Map();
export function setHost(origin, fn) {
  if (fn) hosts.set(origin, fn);
  else hosts.delete(origin);
}
export const setDiscord = (fn) => setHost('https://discord.com', fn);

/**
 * A stand-in for Discord's gateway: says hello, takes the sign-in, then sends READY and each server. `silent` servers
 * are only named in READY, as during an outage. `heard` collects what the bot sent.
 */
export function gateway(guilds, { silent = [], heard = [] } = {}) {
  const [client, server] = Object.values(new WebSocketPair());
  server.accept();
  server.addEventListener('message', ({ data }) => {
    heard.push(JSON.parse(data));
    const send = (t, d) => server.send(JSON.stringify({ op: 0, t, d }));
    send('READY', { guilds: [...guilds, ...silent].map(({ id }) => ({ id, unavailable: true })) });
    for (const guild of guilds) send('GUILD_CREATE', guild);
  });
  server.send(JSON.stringify({ op: 10, d: { heartbeat_interval: 41250 } }));
  return new Response(null, { status: 101, webSocket: client });
}

const realFetch = globalThis.fetch;
vi.spyOn(globalThis, 'fetch').mockImplementation(async (input, init) => {
  const req = new Request(input, init);
  const url = new URL(req.url);
  outbound.push(req.url);
  if (url.origin === 'https://mojang.test' && url.pathname === '/session/minecraft/hasJoined') {
    const p = joins.get(url.searchParams.get('serverId'));
    if (!p || p.name.toLowerCase() !== url.searchParams.get('username').toLowerCase()) {
      return new Response(null, { status: 204 });
    }
    return Response.json({ id: p.uuid, name: p.name, properties: [] });
  }
  if (hosts.has(url.origin)) return hosts.get(url.origin)(req);
  if (url.hostname.endsWith('.test')) return new Response('no stand-in for this host', { status: 404 });
  return realFetch(input, init);
});

/** Calls the Worker. `token` adds the Authorization header. */
export async function call(method, path, { body, token, headers = {} } = {}) {
  const h = new Headers(headers);
  if (token) h.set('authorization', `Bearer ${token}`);
  if (body !== undefined) h.set('content-type', 'application/json');
  const res = await handle(
    new Request(`https://api.test${path}`, { method, headers: h, body: body === undefined ? undefined : JSON.stringify(body) }),
    env,
  );
  const text = res.status === 101 ? '' : await res.text();
  return { status: res.status, body: text ? JSON.parse(text) : null, res };
}

/** The full sign-in: start, "join" at Mojang, finish. Returns the token. */
export async function signIn(p) {
  const start = await call('POST', '/v1/auth/start', { body: { name: p.name } });
  if (start.status !== 200) throw new Error(`start ${start.status} ${JSON.stringify(start.body)}`);
  joins.set(await serverIdOf(start.body.nonce), p);
  const finish = await call('POST', '/v1/auth/finish', { body: { name: p.name, nonce: start.body.nonce } });
  if (finish.status !== 200) throw new Error(`finish ${finish.status} ${JSON.stringify(finish.body)}`);
  return finish.body.token;
}

export const admin = (method, path, body) => call(method, path, { body, token: 'test-admin-token', headers: { 'x-admin-actor': 'test' } });
