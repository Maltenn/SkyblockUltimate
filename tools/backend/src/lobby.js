// One Durable Object per party finder activity (docs/backend.md §7). Holds the open listings in its
// own SQLite storage, expires them with an alarm, and pushes changes to open finder screens over
// WebSockets with hibernation (no charge while idle).
//
// The Worker authenticates every caller before it reaches this object and passes who they are;
// this object is never reachable from outside.

import { DurableObject } from 'cloudflare:workers';

export const LISTING_TTL_MS = 30 * 60 * 1000;
const MAX_REQUESTS = 50;

export class PartyLobby extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    this.sql = ctx.storage.sql;
    ctx.blockConcurrencyWhile(async () => {
      this.sql.exec(`CREATE TABLE IF NOT EXISTS listings (
        id TEXT PRIMARY KEY, leader_uuid TEXT NOT NULL UNIQUE, leader_name TEXT NOT NULL,
        tier TEXT NOT NULL, slots_max INTEGER NOT NULL, slots_filled INTEGER NOT NULL,
        tags TEXT NOT NULL, requirements TEXT NOT NULL, note TEXT NOT NULL, voice TEXT,
        created INTEGER NOT NULL, expires INTEGER NOT NULL)`);
      this.sql.exec(`CREATE TABLE IF NOT EXISTS requests (
        listing_id TEXT NOT NULL, uuid TEXT NOT NULL, name TEXT NOT NULL, at INTEGER NOT NULL,
        PRIMARY KEY (listing_id, uuid))`);
    });
    // Keep-alive pings are answered without waking the object.
    ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair('{"type":"ping"}', '{"type":"pong"}'));
  }

  // --- RPC used by the Worker. Each returns {status, body}; the Worker turns it into a response.

  /** Open listings, oldest first. */
  async list() {
    this.#expire();
    return { status: 200, body: { listings: this.#rows('SELECT * FROM listings ORDER BY created') } };
  }

  /** Whether the player has an open listing here. */
  async leads(uuid) {
    this.#expire();
    return this.#one('SELECT id FROM listings WHERE leader_uuid = ?', uuid) !== undefined;
  }

  /** @param {{id, leader: {uuid, name}, tier, slotsMax, slotsFilled, tags, requirements, note, voice}} l */
  async create(l) {
    this.#expire();
    if (this.#one('SELECT id FROM listings WHERE leader_uuid = ?', l.leader.uuid)) {
      return { status: 409, body: { error: 'already_listed', message: 'you already have a listing here' } };
    }
    const t = Date.now();
    this.sql.exec(
      `INSERT INTO listings (id, leader_uuid, leader_name, tier, slots_max, slots_filled, tags, requirements, note, voice, created, expires)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)`,
      l.id, l.leader.uuid, l.leader.name, l.tier, l.slotsMax, l.slotsFilled,
      JSON.stringify(l.tags), JSON.stringify(l.requirements), l.note, l.voice ? JSON.stringify(l.voice) : null,
      t, t + LISTING_TTL_MS,
    );
    const listing = this.#listing(l.id);
    this.#broadcast({ type: 'listing.upsert', listing });
    await this.#schedule();
    return { status: 201, body: { listing } };
  }

  /** The leader edits their listing; any edit also renews it for another 30 minutes. */
  async update(leaderUuid, changes) {
    this.#expire();
    const row = this.#one('SELECT id, slots_max FROM listings WHERE leader_uuid = ?', leaderUuid);
    if (!row) return { status: 404, body: { error: 'no_listing' } };
    if (changes.slotsFilled !== undefined) {
      if (changes.slotsFilled >= row.slots_max) {
        // Full: the party is complete, so the listing closes.
        return this.remove(leaderUuid);
      }
      this.sql.exec('UPDATE listings SET slots_filled = ? WHERE id = ?', changes.slotsFilled, row.id);
    }
    if (changes.note !== undefined) this.sql.exec('UPDATE listings SET note = ? WHERE id = ?', changes.note, row.id);
    if (changes.tags !== undefined) this.sql.exec('UPDATE listings SET tags = ? WHERE id = ?', JSON.stringify(changes.tags), row.id);
    this.sql.exec('UPDATE listings SET expires = ? WHERE id = ?', Date.now() + LISTING_TTL_MS, row.id);
    const listing = this.#listing(row.id);
    this.#broadcast({ type: 'listing.upsert', listing });
    await this.#schedule();
    return { status: 200, body: { listing }, inviteUntil: this.#inviteUntil(row.id) };
  }

  /** A fresh voice invite for a renewed listing; `until` is when Discord ends it. */
  async setInvite(id, invite, until) {
    const row = this.#one('SELECT voice FROM listings WHERE id = ?', id);
    if (!row?.voice) return { status: 404, body: { error: 'no_listing' } };
    this.sql.exec('UPDATE listings SET voice = ? WHERE id = ?', JSON.stringify({ ...JSON.parse(row.voice), invite, until }), id);
    const listing = this.#listing(id);
    this.#broadcast({ type: 'listing.upsert', listing });
    return { status: 200, body: { listing } };
  }

  async remove(leaderUuid) {
    const row = this.#one('SELECT id FROM listings WHERE leader_uuid = ?', leaderUuid);
    if (!row) return { status: 404, body: { error: 'no_listing' } };
    this.#delete(row.id);
    return { status: 200, body: { removed: row.id } };
  }

  /** A player asks to join; the leader's open screens get the request and the leader clicks Invite. */
  async requestJoin(listingId, player) {
    this.#expire();
    const row = this.#one('SELECT id, leader_uuid FROM listings WHERE id = ?', listingId);
    if (!row) return { status: 404, body: { error: 'no_listing' } };
    if (row.leader_uuid === player.uuid) return { status: 400, body: { error: 'own_listing' } };
    const n = this.#one('SELECT COUNT(*) AS n FROM requests WHERE listing_id = ?', listingId).n;
    if (n >= MAX_REQUESTS) return { status: 429, body: { error: 'too_many_requests' } };
    const t = Date.now();
    const cursor = this.sql.exec(
      'INSERT INTO requests (listing_id, uuid, name, at) VALUES (?, ?, ?, ?) ON CONFLICT DO NOTHING',
      listingId, player.uuid, player.name, t,
    );
    if (cursor.rowsWritten > 0) {
      this.#send(row.leader_uuid, { type: 'join.request', listingId, uuid: player.uuid, name: player.name, at: t });
    }
    return { status: 202, body: { requested: listingId } };
  }

  /** The leader's pending join requests (fallback when no WebSocket is open). */
  async requests(leaderUuid) {
    const row = this.#one('SELECT id FROM listings WHERE leader_uuid = ?', leaderUuid);
    if (!row) return { status: 404, body: { error: 'no_listing' } };
    return { status: 200, body: { requests: [...this.sql.exec('SELECT uuid, name, at FROM requests WHERE listing_id = ? ORDER BY at', row.id)] } };
  }

  /** Drops everything a player left here and closes their open screens (privacy delete, ban). */
  async forget(uuid) {
    const row = this.#one('SELECT id FROM listings WHERE leader_uuid = ?', uuid);
    if (row) this.#delete(row.id);
    this.sql.exec('DELETE FROM requests WHERE uuid = ?', uuid);
    for (const ws of this.ctx.getWebSockets(uuid)) {
      try {
        ws.close(4001, 'signed out');
      } catch {
        // already closed
      }
    }
    return { status: 200, body: { removed: row?.id ?? null } };
  }

  // --- WebSocket: GET /v1/party/<activity>/ws, forwarded with the caller's uuid.

  async fetch(request) {
    if (request.headers.get('upgrade') !== 'websocket') return new Response('expected websocket', { status: 426 });
    const uuid = request.headers.get('x-sbu-uuid');
    if (!uuid) return new Response('missing caller', { status: 400 });
    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);
    // Tagged with the uuid so join requests reach only the leader's sockets.
    this.ctx.acceptWebSocket(server, [uuid]);
    this.#expire();
    server.send(JSON.stringify({ type: 'snapshot', listings: this.#rows('SELECT * FROM listings ORDER BY created') }));
    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage() {
    // Clients only listen; writes go through the HTTP API so they are checked in one place.
  }

  async webSocketClose(ws, code) {
    try {
      ws.close(code === 1005 ? 1000 : code, 'bye');
    } catch {
      // already closed
    }
  }

  async alarm() {
    this.#expire();
    await this.#schedule();
  }

  // --- internals

  #rows(sql, ...args) {
    return [...this.sql.exec(sql, ...args)].map(toListing);
  }

  #one(sql, ...args) {
    return [...this.sql.exec(sql, ...args)][0];
  }

  #listing(id) {
    return this.#rows('SELECT * FROM listings WHERE id = ?', id)[0];
  }

  #inviteUntil(id) {
    const { voice } = this.#one('SELECT voice FROM listings WHERE id = ?', id);
    return (voice && JSON.parse(voice).until) || 0;
  }

  #delete(id) {
    this.sql.exec('DELETE FROM listings WHERE id = ?', id);
    this.sql.exec('DELETE FROM requests WHERE listing_id = ?', id);
    this.#broadcast({ type: 'listing.remove', id });
  }

  #expire() {
    const expired = [...this.sql.exec('SELECT id FROM listings WHERE expires <= ?', Date.now())];
    for (const { id } of expired) this.#delete(id);
  }

  async #schedule() {
    const next = this.#one('SELECT MIN(expires) AS t FROM listings').t;
    if (next == null) await this.ctx.storage.deleteAlarm();
    else await this.ctx.storage.setAlarm(next);
  }

  #broadcast(message) {
    const text = JSON.stringify(message);
    for (const ws of this.ctx.getWebSockets()) {
      try {
        ws.send(text);
      } catch {
        // closing socket
      }
    }
  }

  #send(uuid, message) {
    const text = JSON.stringify(message);
    for (const ws of this.ctx.getWebSockets(uuid)) {
      try {
        ws.send(text);
      } catch {
        // closing socket
      }
    }
  }
}

function toListing(r) {
  const { until: _, ...voice } = r.voice ? JSON.parse(r.voice) : {};
  return {
    id: r.id,
    leaderUuid: r.leader_uuid,
    leaderName: r.leader_name,
    tier: r.tier,
    slots: { max: r.slots_max, filled: r.slots_filled },
    tags: JSON.parse(r.tags),
    requirements: JSON.parse(r.requirements),
    note: r.note,
    voice: r.voice ? voice : null,
    created: r.created,
    expires: r.expires,
  };
}
