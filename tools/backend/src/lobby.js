// The Durable Object behind the party finder (docs/backend.md §7), one for all activities. Holds the open listings in its
// own SQLite storage, expires them with an alarm, and pushes changes to open finder screens over
// WebSockets with hibernation (no charge while idle).
//
// The Worker authenticates every caller before it reaches this object and passes who they are;
// this object is never reachable from outside.
//
// Two rules for everything that leaves this object:
//  - the voice channel and its invite go to the leader and to players the leader accepted, nobody else;
//  - a hidden listing (shadow-flagged leader) is shown to its leader only.

import { DurableObject } from 'cloudflare:workers';
import { ALL } from './activities.js';

const MINUTE = 60 * 1000;
export const LISTING_TTL_MS = 30 * MINUTE;
/** Keeps the answer of a list call at a bounded size. The limit per activity keeps a busy one from filling it all. */
const MAX_LISTINGS = 1000;
const MAX_PER_ACTIVITY = 200;
/** Waiting requests one listing keeps. */
const MAX_REQUESTS = 50;
/** Parties a player can wait for at the same time. */
const MAX_WAITING = 5;
/** How long a listing outlives the leader's last socket: a game that closed or crashed leaves no dead party behind. */
const AWAY_MS = 3 * MINUTE;
/** A request nobody answered is dropped after this. */
const REQUEST_TTL_MS = 10 * MINUTE;
/** A closed listing can still be reported for this long: trouble often starts once the party is full. */
const ENDED_TTL_MS = 2 * 60 * MINUTE;
/** More than the edits a leader has in the few minutes it takes somebody to report. */
const EARLIER_NOTES = 30;
/** Calls a minute per player. */
const PER_MINUTE = { edit: 5, join: 10, socket: 10 };
const SOCKETS_PER_PLAYER = 3;
const MAX_SOCKETS = 5000;
/** Then the mod connects again, which checks the sign-in and the flags again. */
const SOCKET_TTL_MS = 60 * MINUTE;

const refuse = (status, error, message) => ({ status, body: message ? { error, message } : { error } });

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
      // Lobbies made before these columns existed get them here.
      this.#column('listings', 'hidden', 'INTEGER NOT NULL DEFAULT 0');
      this.#column('listings', 'earlier', "TEXT NOT NULL DEFAULT '[]'");
      this.#column('requests', 'state', "TEXT NOT NULL DEFAULT 'waiting'"); // waiting, accepted, withdrawn
      // Sent by a shadow-flagged player: it counts for them as usual, but the leader never sees it.
      this.#column('requests', 'hidden', 'INTEGER NOT NULL DEFAULT 0');
      this.sql.exec(`CREATE TABLE IF NOT EXISTS ended (
        id TEXT PRIMARY KEY, leader_uuid TEXT NOT NULL, leader_name TEXT NOT NULL, tier TEXT NOT NULL,
        note TEXT NOT NULL, earlier TEXT NOT NULL, until INTEGER NOT NULL)`);
      this.#column('listings', 'activity', "TEXT NOT NULL DEFAULT 'other'");
      // When a leader whose screen was connected went away: the listing goes at that time. 0 while connected or never connected.
      this.#column('listings', 'away', 'INTEGER NOT NULL DEFAULT 0');
      this.#column('ended', 'activity', "TEXT NOT NULL DEFAULT 'other'");
      this.sql.exec(`CREATE TABLE IF NOT EXISTS budget (
        uuid TEXT NOT NULL, kind TEXT NOT NULL, used INTEGER NOT NULL, until INTEGER NOT NULL,
        PRIMARY KEY (uuid, kind))`);
    });
    // Keep-alive pings are answered without waking the object.
    ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair('{"type":"ping"}', '{"type":"pong"}'));
  }

  // --- RPC used by the Worker. Each returns {status, body}; the Worker turns it into a response.

  // A call that names a listing also names its activity, as the path does: with another one there is no such listing.

  /** Open listings of an activity, or of all, as `viewer` may see them, oldest first. */
  async list(viewer, activity = ALL) {
    this.#expire();
    this.#stillHere(viewer);
    return { status: 200, body: { listings: this.#visible(viewer, activity) } };
  }

  /**
   * @param {{id, activity, leader: {uuid, name}, tier, slotsMax, slotsFilled, tags, requirements, note}} l
   * @param {boolean} hidden the leader is shadow-flagged
   */
  async create(l, hidden = false) {
    this.#expire();
    if (this.#one('SELECT id FROM listings WHERE leader_uuid = ?', l.leader.uuid)) {
      return refuse(409, 'already_listed', 'you already have a listing here');
    }
    const { n, same } = this.#one('SELECT COUNT(*) AS n, COUNT(CASE WHEN activity = ? THEN 1 END) AS same FROM listings WHERE hidden = 0', l.activity);
    if (n >= MAX_LISTINGS || same >= MAX_PER_ACTIVITY) {
      return refuse(409, 'lobby_full', 'too many open listings here; try again in a few minutes');
    }
    const t = Date.now();
    this.sql.exec(
      `INSERT INTO listings (id, leader_uuid, leader_name, tier, slots_max, slots_filled, tags, requirements, note, voice, created, expires, hidden, activity)
       VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, NULL, ?, ?, ?, ?)`,
      l.id, l.leader.uuid, l.leader.name, l.tier, l.slotsMax, l.slotsFilled,
      JSON.stringify(l.tags), JSON.stringify(l.requirements), l.note, t, t + LISTING_TTL_MS, hidden ? 1 : 0, l.activity,
    );
    const listing = this.#announce(l.id);
    await this.#schedule();
    return { status: 201, body: { listing } };
  }

  /** Whether a listing is open here. */
  async has(id) {
    this.#expire();
    return this.#one('SELECT id FROM listings WHERE id = ?', id) !== undefined;
  }

  /** Sets the voice channel the Worker leased. 404 when the listing closed in the meantime. */
  async attachVoice(id, voice) {
    this.#expire();
    if (!this.#one('SELECT id FROM listings WHERE id = ?', id)) return refuse(404, 'no_listing');
    this.sql.exec('UPDATE listings SET voice = ? WHERE id = ?', JSON.stringify(voice), id);
    return { status: 200, body: { listing: this.#announce(id) } };
  }

  /** The leader edits their listing; any edit also renews it for another 30 minutes. */
  async update(leaderUuid, activity, changes) {
    this.#expire();
    this.#stillHere(leaderUuid);
    const row = this.#one('SELECT id, slots_max, note, earlier FROM listings WHERE leader_uuid = ? AND activity = ?', leaderUuid, activity);
    if (!row) return refuse(404, 'no_listing');
    if (changes.slotsFilled !== undefined && changes.slotsFilled >= row.slots_max) {
      // Full: the party is complete, so the listing closes.
      return this.remove(leaderUuid, activity);
    }
    if (!(await this.#spend(leaderUuid, 'edit'))) return refuse(429, 'too_many_edits', 'wait a minute before the next change');
    if (changes.slotsFilled !== undefined) {
      this.sql.exec('UPDATE listings SET slots_filled = ? WHERE id = ?', changes.slotsFilled, row.id);
    }
    if (changes.note !== undefined && changes.note !== row.note) {
      // The replaced note stays for a report: a bad one could otherwise be swapped out in time.
      const earlier = [...new Set([row.note, ...JSON.parse(row.earlier)])].filter(Boolean).slice(0, EARLIER_NOTES);
      this.sql.exec('UPDATE listings SET note = ?, earlier = ? WHERE id = ?', changes.note, JSON.stringify(earlier), row.id);
    }
    if (changes.tags !== undefined) this.sql.exec('UPDATE listings SET tags = ? WHERE id = ?', JSON.stringify(changes.tags), row.id);
    this.sql.exec('UPDATE listings SET expires = ? WHERE id = ?', Date.now() + LISTING_TTL_MS, row.id);
    const listing = this.#announce(row.id);
    await this.#schedule();
    return { status: 200, body: { listing } };
  }

  async remove(leaderUuid, activity) {
    const row = this.#one('SELECT id FROM listings WHERE leader_uuid = ? AND activity = ?', leaderUuid, activity);
    if (!row) return refuse(404, 'no_listing');
    this.#delete(row.id);
    await this.#schedule();
    return { status: 200, body: { removed: row.id } };
  }

  /** Takes a listing down for an admin. */
  async removeById(id, activity) {
    const row = this.#one('SELECT leader_uuid FROM listings WHERE id = ? AND activity = ?', id, activity);
    if (!row) return refuse(404, 'no_listing');
    return this.remove(row.leader_uuid, activity);
  }

  /**
   * A player asks to join; the leader's open screens get the request and the leader clicks Invite.
   * A shadow-flagged player gets the same answer, but the request reaches nobody.
   */
  async requestJoin(listingId, activity, player, shadow = false) {
    this.#expire();
    const row = this.#one('SELECT id, leader_uuid FROM listings WHERE id = ? AND activity = ? AND (hidden = 0 OR leader_uuid = ?)', listingId, activity, player.uuid);
    if (!row) return refuse(404, 'no_listing');
    if (row.leader_uuid === player.uuid) return refuse(400, 'own_listing');
    if (!(await this.#spend(player.uuid, 'join'))) return refuse(429, 'too_many_requests', 'wait a minute before asking again');
    const done = { status: 202, body: { requested: listingId } };
    const known = this.#one('SELECT state FROM requests WHERE listing_id = ? AND uuid = ?', listingId, player.uuid);
    if (known?.state === 'waiting' || known?.state === 'accepted') return done;
    if (this.#one("SELECT COUNT(*) AS n FROM requests WHERE uuid = ? AND state = 'waiting'", player.uuid).n >= MAX_WAITING) {
      return refuse(429, 'too_many_requests', `you are waiting for ${MAX_WAITING} parties already`);
    }
    if (this.#one("SELECT COUNT(*) AS n FROM requests WHERE listing_id = ? AND state != 'withdrawn' AND hidden = 0", listingId).n >= MAX_REQUESTS) {
      return refuse(429, 'too_many_requests');
    }
    // Withdrawn a moment ago: back on the leader's list with its full time again. The mod rings once per player.
    const t = Date.now();
    this.sql.exec(
      `INSERT INTO requests (listing_id, uuid, name, at, hidden) VALUES (?, ?, ?, ?, ?)
       ON CONFLICT DO UPDATE SET state = 'waiting', name = excluded.name, at = excluded.at, hidden = excluded.hidden`,
      listingId, player.uuid, player.name, t, shadow ? 1 : 0,
    );
    if (!shadow) this.#send(row.leader_uuid, { type: 'join.request', listingId, uuid: player.uuid, name: player.name, at: t });
    return done;
  }

  /** The player no longer wants to join, or left the party. */
  async withdraw(listingId, activity, uuid) {
    this.#expire();
    if (!this.#one('SELECT id FROM listings WHERE id = ? AND activity = ?', listingId, activity)) return refuse(404, 'no_request');
    this.#offTheList(uuid, listingId);
    const { rowsWritten } = this.sql.exec(
      "UPDATE requests SET state = 'withdrawn' WHERE listing_id = ? AND uuid = ? AND state != 'withdrawn'", listingId, uuid,
    );
    return rowsWritten > 0 ? { status: 200, body: { withdrawn: listingId } } : refuse(404, 'no_request');
  }

  /** The leader pressed Invite: from now on this player may see the voice channel. */
  async accept(leaderUuid, activity, uuid) {
    this.#expire();
    const row = this.#one('SELECT id, voice, hidden FROM listings WHERE leader_uuid = ? AND activity = ?', leaderUuid, activity);
    if (!row) return refuse(404, 'no_listing');
    const request = this.#one("SELECT state FROM requests WHERE listing_id = ? AND uuid = ? AND state != 'withdrawn' AND hidden = 0", row.id, uuid);
    if (!request) return refuse(404, 'no_request');
    if (request.state === 'waiting') {
      this.sql.exec("UPDATE requests SET state = 'accepted' WHERE listing_id = ? AND uuid = ?", row.id, uuid);
      // A hidden leader hands out no voice channel; voiceAccess refuses it too.
      if (!row.hidden) this.#send(uuid, { type: 'join.accepted', listingId: row.id, voice: row.voice ? JSON.parse(row.voice) : null });
    }
    return { status: 200, body: { accepted: uuid } };
  }

  /** The full listing for the leader or an accepted player; 403 for everybody else. */
  async voiceAccess(listingId, activity, uuid) {
    this.#expire();
    const row = this.#one('SELECT * FROM listings WHERE id = ? AND activity = ?', listingId, activity);
    if (!row || (row.hidden && row.leader_uuid !== uuid)) return refuse(404, 'no_listing');
    const accepted = this.#one("SELECT uuid FROM requests WHERE listing_id = ? AND uuid = ? AND state = 'accepted' AND hidden = 0", listingId, uuid);
    if (row.leader_uuid !== uuid && !accepted) return refuse(403, 'not_accepted', 'the leader has not accepted you yet');
    return { status: 200, body: { listing: toListing(row, true) } };
  }

  /** The leader's pending join requests (fallback when no WebSocket is open). */
  async requests(leaderUuid, activity) {
    this.#expire();
    const row = this.#one('SELECT id FROM listings WHERE leader_uuid = ? AND activity = ?', leaderUuid, activity);
    if (!row) return refuse(404, 'no_listing');
    const rows = [...this.sql.exec("SELECT uuid, name, at, state FROM requests WHERE listing_id = ? AND state != 'withdrawn' AND hidden = 0 ORDER BY at", row.id)];
    return { status: 200, body: { requests: rows.map(({ state, ...r }) => ({ ...r, accepted: state === 'accepted' })) } };
  }

  /** What a report keeps of a listing that is open or closed not long ago. */
  async snapshot(id, activity) {
    this.#expire();
    const row = this.#one('SELECT * FROM listings WHERE id = ? AND activity = ?', id, activity)
      ?? this.#one('SELECT * FROM ended WHERE id = ? AND activity = ?', id, activity);
    if (!row) return refuse(404, 'no_listing');
    const { leader_uuid: leaderUuid, leader_name: leaderName, tier, note, earlier } = row;
    return { status: 200, body: { leaderUuid, leaderName, tier, note, earlier: JSON.parse(earlier) } };
  }

  /** Drops everything a player left here (privacy delete). */
  async forget(uuid) {
    const row = this.#one('SELECT id FROM listings WHERE leader_uuid = ?', uuid);
    if (row) this.#delete(row.id);
    this.#offTheList(uuid);
    this.sql.exec('DELETE FROM requests WHERE uuid = ?', uuid);
    this.sql.exec('DELETE FROM ended WHERE leader_uuid = ?', uuid);
    this.sql.exec('DELETE FROM budget WHERE uuid = ?', uuid);
    this.#disconnect(uuid);
    await this.#schedule();
    return { status: 200, body: { removed: row?.id ?? null } };
  }

  /** A ban takes away the listing, the requests and the sockets. The closed listing can still be reported. */
  async ban(uuid) {
    const row = this.#one('SELECT id FROM listings WHERE leader_uuid = ?', uuid);
    if (row) this.#delete(row.id);
    this.#offTheList(uuid);
    this.sql.exec('DELETE FROM requests WHERE uuid = ?', uuid);
    this.#disconnect(uuid);
    await this.#schedule();
    return { status: 200, body: { removed: row?.id ?? null } };
  }

  /** Hides (or shows again) the listing of a player who was shadow-flagged, and their requests. */
  async shadow(uuid, hidden) {
    this.#expire();
    if (hidden) this.#offTheList(uuid);
    this.sql.exec('UPDATE requests SET hidden = ? WHERE uuid = ?', hidden ? 1 : 0, uuid);
    const row = this.#one('SELECT id, hidden, activity FROM listings WHERE leader_uuid = ?', uuid);
    if (!row || Boolean(row.hidden) === hidden) return;
    this.sql.exec('UPDATE listings SET hidden = ? WHERE id = ?', hidden ? 1 : 0, row.id);
    // The leader notices nothing; for everybody else it closes, or opens.
    if (hidden) this.#broadcast({ type: 'listing.remove', id: row.id }, row.activity, uuid);
    else this.#broadcast({ type: 'listing.upsert', listing: this.#listing(row.id, false) }, row.activity, uuid);
  }

  // --- WebSocket: GET /v1/party/<activity or all>/ws, forwarded with the caller's uuid.

  async fetch(request) {
    if (request.headers.get('upgrade') !== 'websocket') return new Response('expected websocket', { status: 426 });
    const uuid = request.headers.get('x-sbu-uuid');
    if (!uuid) return new Response('missing caller', { status: 400 });
    const activity = request.headers.get('x-sbu-activity') ?? ALL;
    this.#expire();
    if (!(await this.#spend(uuid, 'socket')) || this.ctx.getWebSockets().length >= MAX_SOCKETS) {
      return Response.json({ error: 'too_many_connections' }, { status: 429 });
    }
    // The oldest goes, not the new one: after a lost connection the old socket can look open for a while.
    const own = this.ctx.getWebSockets(uuid).sort((a, b) => untilOf(a) - untilOf(b));
    for (const ws of own.slice(0, Math.max(0, own.length - SOCKETS_PER_PLAYER + 1))) close(ws, 4000, 'replaced');
    const pair = new WebSocketPair();
    const [client, server] = Object.values(pair);
    // Tagged with the uuid so join requests reach only the leader's sockets.
    this.ctx.acceptWebSocket(server, [uuid]);
    const until = Date.now() + SOCKET_TTL_MS;
    server.serializeAttachment({ until, activity });
    this.sql.exec('UPDATE listings SET away = 0 WHERE leader_uuid = ?', uuid);
    server.send(JSON.stringify({ type: 'snapshot', listings: this.#visible(uuid, activity) }));
    await this.#wakeBy(until);
    return new Response(null, { status: 101, webSocket: client });
  }

  async webSocketMessage(ws) {
    // Clients only listen; writes go through the HTTP API so they are checked in one place. Every
    // message wakes this object and costs money, so a client that talks is cut off.
    close(ws, 1008, 'listen only');
  }

  async webSocketClose(ws, code) {
    close(ws, code === 1005 ? 1000 : code, 'bye');
    await this.#left(ws);
  }

  async webSocketError(ws) {
    await this.#left(ws);
  }

  /** The leader's last socket is gone. Their mod connects again within seconds when the game still runs. */
  async #left(gone) {
    const [uuid] = this.ctx.getTags(gone);
    if (this.ctx.getWebSockets(uuid).some((ws) => ws !== gone && ws.readyState === WebSocket.OPEN)) return;
    const until = Date.now() + AWAY_MS;
    if (this.sql.exec('UPDATE listings SET away = ? WHERE leader_uuid = ? AND away = 0', until, uuid).rowsWritten > 0) await this.#wakeBy(until);
  }

  /**
   * A leader without a socket who still asks. Where sockets are blocked the mod fetches the list every 30 seconds. The time
   * moves on and is not cleared: a game that ends later must still take its listing along.
   */
  #stillHere(uuid) {
    this.sql.exec('UPDATE listings SET away = ? WHERE leader_uuid = ? AND away > 0', Date.now() + AWAY_MS, uuid);
  }

  async alarm() {
    this.#expire();
    const t = Date.now();
    let next = Infinity;
    for (const ws of this.ctx.getWebSockets()) {
      const until = untilOf(ws);
      if (until <= t) close(ws, 4001, 'connect again');
      else next = Math.min(next, until);
    }
    await this.#schedule(next);
  }

  // --- internals

  #column(table, name, type) {
    if (!this.#one('SELECT 1 AS x FROM pragma_table_info(?) WHERE name = ?', table, name)) {
      this.sql.exec(`ALTER TABLE ${table} ADD COLUMN ${name} ${type}`);
    }
  }

  #one(sql, ...args) {
    return [...this.sql.exec(sql, ...args)][0];
  }

  #listing(id, full) {
    return toListing(this.#one('SELECT * FROM listings WHERE id = ?', id), full);
  }

  #visible(viewer, activity) {
    return [...this.sql.exec('SELECT * FROM listings WHERE (hidden = 0 OR leader_uuid = ?1) AND (?2 = ?3 OR activity = ?2) ORDER BY created', viewer, activity, ALL)]
      .map((row) => toListing(row, row.leader_uuid === viewer));
  }

  /** Counts a call against the player's limit for this minute. False when it is used up. */
  async #spend(uuid, kind) {
    const t = Date.now();
    const row = this.#one('SELECT used, until FROM budget WHERE uuid = ? AND kind = ?', uuid, kind);
    const open = row && row.until > t;
    if (open && row.used >= PER_MINUTE[kind]) return false;
    const until = open ? row.until : t + MINUTE;
    this.sql.exec(
      'INSERT INTO budget (uuid, kind, used, until) VALUES (?1, ?2, ?3, ?4) ON CONFLICT DO UPDATE SET used = ?3, until = ?4',
      uuid, kind, open ? row.used + 1 : 1, until,
    );
    // Counters hold a uuid, so they are cleaned up too; there is no hurry.
    if (!open) await this.#wakeBy(until + 10 * MINUTE);
    return true;
  }

  #delete(id) {
    const row = this.#one('SELECT * FROM listings WHERE id = ?', id);
    if (!row) return;
    this.sql.exec(
      'INSERT OR REPLACE INTO ended (id, leader_uuid, leader_name, tier, note, earlier, until, activity) VALUES (?, ?, ?, ?, ?, ?, ?, ?)',
      row.id, row.leader_uuid, row.leader_name, row.tier, row.note, row.earlier, Date.now() + ENDED_TTL_MS, row.activity,
    );
    this.sql.exec('DELETE FROM listings WHERE id = ?', id);
    this.sql.exec('DELETE FROM requests WHERE listing_id = ?', id);
    const message = { type: 'listing.remove', id };
    if (row.hidden) this.#send(row.leader_uuid, message);
    else this.#broadcast(message, row.activity);
  }

  #expire() {
    const t = Date.now();
    const expired = [...this.sql.exec('SELECT id FROM listings WHERE expires <= ?1 OR (away > 0 AND away <= ?1)', t)];
    for (const { id } of expired) this.#delete(id);
    this.sql.exec("DELETE FROM requests WHERE state != 'accepted' AND at <= ?", t - REQUEST_TTL_MS);
    this.sql.exec('DELETE FROM ended WHERE until <= ?', t);
    this.sql.exec('DELETE FROM budget WHERE until <= ?', t);
  }

  /** Wakes the object when the next thing runs out. Without anything left there is no alarm at all. */
  async #schedule(sockets = Infinity) {
    const { t } = this.#one(`SELECT MIN(t) AS t FROM (
      SELECT MIN(expires) AS t FROM listings
      UNION ALL SELECT MIN(away) FROM listings WHERE away > 0
      UNION ALL SELECT MIN(until) FROM ended
      UNION ALL SELECT MIN(until) + ${10 * MINUTE} FROM budget)`);
    const next = Math.min(t ?? Infinity, sockets);
    if (next !== Infinity) await this.#wakeBy(next);
  }

  /** Only ever moves the alarm forward: it reschedules itself for whatever is left when it fires. */
  async #wakeBy(t) {
    const set = await this.ctx.storage.getAlarm();
    if (set === null || set > t) await this.ctx.storage.setAlarm(t);
  }

  /** Sends a listing to everybody who may see it. Returns it as the leader sees it. */
  #announce(id) {
    const row = this.#one('SELECT * FROM listings WHERE id = ?', id);
    const listing = toListing(row, true);
    this.#send(row.leader_uuid, { type: 'listing.upsert', listing });
    if (!row.hidden) this.#broadcast({ type: 'listing.upsert', listing: toListing(row, false) }, row.activity, row.leader_uuid);
    return listing;
  }

  /** To every open screen that shows this activity, except those of the player `but`. */
  #broadcast(message, activity, but) {
    const text = JSON.stringify(message);
    for (const ws of this.ctx.getWebSockets()) {
      const shows = ws.deserializeAttachment()?.activity ?? ALL;
      if ((shows === ALL || shows === activity) && (but === undefined || !this.ctx.getTags(ws).includes(but))) send(ws, text);
    }
  }

  /** Tells the leaders who see this player's requests, or the one for `listingId`, that it is gone. Before it changes. */
  #offTheList(uuid, listingId = null) {
    const rows = [...this.sql.exec(
      `SELECT l.leader_uuid AS leader, r.listing_id AS listingId, r.name AS name FROM requests r JOIN listings l ON l.id = r.listing_id
       WHERE r.uuid = ?1 AND (?2 IS NULL OR r.listing_id = ?2) AND r.state != 'withdrawn' AND r.hidden = 0`, uuid, listingId,
    )];
    for (const { leader, ...request } of rows) this.#send(leader, { type: 'join.withdrawn', uuid, ...request });
  }

  #send(uuid, message) {
    const text = JSON.stringify(message);
    for (const ws of this.ctx.getWebSockets(uuid)) send(ws, text);
  }

  #disconnect(uuid) {
    for (const ws of this.ctx.getWebSockets(uuid)) close(ws, 4001, 'signed out');
  }
}

const untilOf = (ws) => ws.deserializeAttachment()?.until ?? 0;

function send(ws, text) {
  try {
    ws.send(text);
  } catch {
    // closing socket
  }
}

function close(ws, code, reason) {
  try {
    ws.close(code, reason);
  } catch {
    // already closed
  }
}

/** `full` adds the voice channel and its invite: for the leader and accepted players only. */
function toListing(r, full) {
  const voice = r.voice ? JSON.parse(r.voice) : null;
  return {
    id: r.id,
    activity: r.activity,
    leaderUuid: r.leader_uuid,
    leaderName: r.leader_name,
    tier: r.tier,
    slots: { max: r.slots_max, filled: r.slots_filled },
    tags: JSON.parse(r.tags),
    requirements: JSON.parse(r.requirements),
    note: r.note,
    voice: full ? voice : voice?.channelId ? { enabled: true } : null,
    created: r.created,
    expires: r.expires,
  };
}
