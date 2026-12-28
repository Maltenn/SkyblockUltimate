// Party finder routes (docs/backend.md §7). The Worker checks the caller and the input, leases a
// voice channel when asked, then hands the listing to the activity's Durable Object.
//
// Joining is always one click per command in the mod: "Ask to join" here, then the leader presses
// "Invite", which sends /party invite <name>. Nothing here sends game commands.
//
// The Discord invite of a listing goes to its leader and to players the leader accepted, never into
// the list everybody sees (many players are children).

import { ACTIVITIES, REPORT_REASONS, TAGS, isActivity, lobby } from './activities.js';
import { FLAG_BANNED, FLAG_SHADOW, requireSession } from './auth.js';
import { cleanNote } from './filter.js';
import { HttpError, json, normalizeUuid, randomHex, readJson } from './http.js';
import { LISTING_TTL_MS } from './lobby.js';
import { forgetReports } from './reports.js';
import * as voice from './voice.js';

/** Listings a player can open a minute, over all activities. Each one with voice asks Discord for an invite. */
const OPENED_PER_MINUTE = 5;
/** A claim this old without a listing behind it is a leftover, not one being opened right now. */
const CLAIM_GRACE_MS = 30 * 1000;

const answer = ({ status, body }) => json(body, status);

export function activities() {
  return json({ activities: ACTIVITIES, tags: TAGS, reportReasons: REPORT_REASONS }, 200, { 'cache-control': 'public, max-age=300' });
}

function checkActivity(activity) {
  if (!isActivity(activity)) throw new HttpError(404, 'unknown_activity');
}

function checkTags(tags) {
  if (tags === undefined) return [];
  if (!Array.isArray(tags) || tags.length > 4 || !tags.every((t) => TAGS.includes(t))) {
    throw new HttpError(400, 'bad_tags', `up to 4 of: ${TAGS.join(', ')}`);
  }
  return [...new Set(tags)];
}

function checkRequirements(req) {
  if (req === undefined) return {};
  if (req === null || typeof req !== 'object' || Array.isArray(req)) throw new HttpError(400, 'bad_requirements');
  const entries = Object.entries(req);
  if (entries.length > 8) throw new HttpError(400, 'bad_requirements', 'at most 8 requirements');
  for (const [k, v] of entries) {
    if (!/^[a-z0-9_.]{1,32}$/.test(k) || !Number.isFinite(v) || v < 0 || v > 1e12) {
      throw new HttpError(400, 'bad_requirements', 'keys like "skill.combat", values non-negative numbers');
    }
    // A name is text a player can choose, and a long number can be a phone number.
    if (cleanNote(k.replace(/[._]/g, ' ')).error || cleanNote(k).error || (v >= 1e8 && Number(v.toPrecision(4)) !== v)) {
      throw new HttpError(400, 'bad_requirements', 'only game requirements; round numbers above 100 million');
    }
  }
  return Object.fromEntries(entries);
}

function checkTier(tier) {
  const text = typeof tier === 'string' ? tier.trim() : '';
  if (!/^[A-Za-z0-9_ .-]{1,24}$/.test(text)) throw new HttpError(400, 'bad_tier');
  const { error } = cleanNote(text);
  if (error) throw new HttpError(400, 'bad_tier', error);
  return text;
}

function checkNote(note) {
  const r = cleanNote(note);
  if (r.error) throw new HttpError(400, 'bad_note', r.error);
  return r.note;
}

export async function list(request, env, activity) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  return answer(await lobby(env, activity).list(me.uuid));
}

/**
 * Reserves the player's one open listing (docs/backend.md §10) before anything else happens. The row
 * is in D1 because every activity has a lobby of its own; one statement, so two calls cannot both win.
 */
async function claim(env, uuid, activity, listingId) {
  const t = Date.now();
  const row = await env.DB.prepare(
    `INSERT INTO party_open (uuid, activity, listing_id, claimed, expires, window_start, opened) VALUES (?1, ?2, ?3, ?4, ?5, ?4, 1)
     ON CONFLICT (uuid) DO UPDATE SET activity = excluded.activity, listing_id = excluded.listing_id,
       claimed = excluded.claimed, expires = excluded.expires,
       window_start = CASE WHEN window_start > ?6 THEN window_start ELSE ?4 END,
       opened = CASE WHEN window_start > ?6 THEN opened + 1 ELSE 1 END
     WHERE expires <= ?4 AND NOT (window_start > ?6 AND opened >= ?7)
     RETURNING uuid`,
  )
    .bind(uuid, activity, listingId, t, t + LISTING_TTL_MS, t - 60_000, OPENED_PER_MINUTE)
    .first();
  if (row) return null;
  return env.DB.prepare('SELECT activity, listing_id, claimed, expires FROM party_open WHERE uuid = ?1').bind(uuid).first();
}

const unclaim = (env, listingId) => env.DB.prepare('UPDATE party_open SET expires = 0 WHERE listing_id = ?1').bind(listingId).run();

/** A listing is gone for a reason that is not the party's own: its voice channel ends with it. */
async function closed(env, listingId) {
  await unclaim(env, listingId);
  await voice.end(env, listingId);
}

async function claimOrRefuse(env, uuid, activity, listingId) {
  let held = await claim(env, uuid, activity, listingId);
  if (held && held.expires > Date.now() && held.claimed < Date.now() - CLAIM_GRACE_MS
      && !(await lobby(env, held.activity).has(held.listing_id))) {
    await closed(env, held.listing_id);
    held = await claim(env, uuid, activity, listingId);
  }
  if (!held) return null;
  return held.expires > Date.now()
    ? json({ error: 'already_listed', message: 'you already have an open listing', activity: held.activity }, 409)
    : json({ error: 'too_many_listings', message: 'wait a minute before opening another listing' }, 429);
}

/**
 * The lobby did not answer (it restarts on every deploy), so the listing may or may not be there. Takes it
 * back, or the player's next try would hear "already listed". If this fails too, claimOrRefuse frees them later.
 */
async function undo(env, activity, listingId) {
  try {
    await lobby(env, activity).removeById(listingId);
    await unclaim(env, listingId);
  } catch (e) {
    console.error('could not take back a listing', e?.message ?? e);
  }
}

/**
 * Leases a channel for an open listing. Only a listing that is really open costs a channel and a call to
 * Discord. Nobody can see a shadow-flagged one, so it must not take a channel from the others.
 * The listing stays when this fails: an error would tell the leader it is not open.
 */
async function addVoice(env, activity, listing, shadow, previous) {
  try {
    const leased = shadow ? null : await voice.lease(env, listing.id, listing.slots.max, listing.expires, previous);
    return await lobby(env, activity).attachVoice(listing.id, leased ?? { unavailable: true });
  } catch (e) {
    console.error('no voice for a listing', e?.message ?? e);
    // When this fails as well, the channel is free again once the listing's time is over.
    await voice.end(env, listing.id).catch(() => {});
    return { status: 200, body: { listing: { ...listing, voice: { unavailable: true } } } };
  }
}

/**
 * POST /v1/party/:activity/listings
 * {tier, slotsMax 2-24, slotsFilled 1.., tags?, requirements?, note?, voice?: boolean}
 */
export async function create(request, env, activity) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  const body = await readJson(request);
  const tier = checkTier(body.tier);
  const slotsMax = body.slotsMax;
  const slotsFilled = body.slotsFilled ?? 1;
  if (!Number.isInteger(slotsMax) || slotsMax < 2 || slotsMax > 24) throw new HttpError(400, 'bad_slots');
  if (!Number.isInteger(slotsFilled) || slotsFilled < 1 || slotsFilled >= slotsMax) throw new HttpError(400, 'bad_slots');
  const listing = {
    id: randomHex(8),
    leader: { uuid: me.uuid, name: me.name },
    tier,
    slotsMax,
    slotsFilled,
    tags: checkTags(body.tags),
    requirements: checkRequirements(body.requirements),
    note: checkNote(body.note),
  };
  // The claim replaces it. Its party may still have a voice channel.
  const previous = await env.DB.prepare('SELECT listing_id FROM party_open WHERE uuid = ?1').bind(me.uuid).first('listing_id');
  const refused = await claimOrRefuse(env, me.uuid, activity, listing.id);
  if (refused) return refused;
  let shadow = (me.flags & FLAG_SHADOW) !== 0;
  const stub = lobby(env, activity);
  let result;
  try {
    result = await stub.create(listing, shadow);
  } catch (e) {
    await undo(env, activity, listing.id);
    throw e;
  }
  if (result.status !== 201) {
    await unclaim(env, listing.id);
    return answer(result);
  }
  // A ban or shadow flag set since the session check went through the lobbies before this listing was there.
  const flags = await env.DB.prepare('SELECT flags FROM accounts WHERE uuid = ?1').bind(me.uuid).first('flags');
  if (flags & FLAG_BANNED) {
    await undo(env, activity, listing.id);
    throw new HttpError(403, 'banned');
  }
  if (flags & FLAG_SHADOW && !shadow) {
    shadow = true;
    await stub.shadow(me.uuid, true);
  }
  if (body.voice !== true) {
    // Or a player could hold one channel after another by opening listings with and without voice in turn.
    if (previous) await voice.end(env, previous);
    return answer(result);
  }
  const withVoice = await addVoice(env, activity, result.body.listing, shadow, previous);
  if (withVoice.status !== 200) {
    await closed(env, listing.id);
    return answer(withVoice);
  }
  return json(withVoice.body, 201);
}

/** PATCH /v1/party/:activity/listings/mine {slotsFilled?, note?, tags?}: also renews it. */
export async function update(request, env, activity) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  const body = await readJson(request);
  const changes = {};
  if (body.slotsFilled !== undefined) {
    if (!Number.isInteger(body.slotsFilled) || body.slotsFilled < 1) throw new HttpError(400, 'bad_slots');
    changes.slotsFilled = body.slotsFilled;
  }
  if (body.note !== undefined) changes.note = checkNote(body.note);
  if (body.tags !== undefined) changes.tags = checkTags(body.tags);
  const result = await lobby(env, activity).update(me.uuid, changes);
  // Full. The party keeps its voice channel for the rest of its time.
  if (result.body.removed) await unclaim(env, result.body.removed);
  const listing = result.body.listing;
  if (!listing) return answer(result);
  await env.DB.prepare('UPDATE party_open SET expires = ?2 WHERE listing_id = ?1').bind(listing.id, listing.expires).run();
  if (!listing.voice?.channelId) return answer(result);
  await voice.renew(env, listing.id, listing.expires);
  return answer(await freshVoice(env, activity, listing));
}

/** Brings the voice part of a listing up to date: a new invite for an old one, nothing for a lost channel. */
async function freshVoice(env, activity, listing) {
  const now = (await voice.current(env, listing.id, listing.slots.max, listing.expires)) ?? { unavailable: true };
  if (now.channelId === listing.voice.channelId && now.invite === listing.voice.invite) return { status: 200, body: { listing } };
  return lobby(env, activity).attachVoice(listing.id, now);
}

export async function remove(request, env, activity) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  const result = await lobby(env, activity).remove(me.uuid);
  // Most leaders close it because the party is complete, so the voice channel stays here too.
  if (result.body.removed) await unclaim(env, result.body.removed);
  return answer(result);
}

export async function requests(request, env, activity) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  return answer(await lobby(env, activity).requests(me.uuid));
}

export async function join(request, env, activity, listingId) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  if (!/^[0-9a-f]{16}$/.test(listingId)) throw new HttpError(404, 'no_listing');
  return answer(await lobby(env, activity).requestJoin(listingId, { uuid: me.uuid, name: me.name }, (me.flags & FLAG_SHADOW) !== 0));
}

/** DELETE /v1/party/:activity/listings/:id/join: takes the request back, or gives up the place. */
export async function withdraw(request, env, activity, listingId) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  return answer(await lobby(env, activity).withdraw(listingId, me.uuid));
}

/**
 * POST /v1/party/:activity/listings/mine/requests/:uuid/accept: the mod sends this with the leader's
 * click on Invite. Only then can the player see the voice channel.
 */
export async function accept(request, env, activity, uuidRaw) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  const uuid = normalizeUuid(uuidRaw);
  if (!uuid) throw new HttpError(400, 'bad_uuid');
  return answer(await lobby(env, activity).accept(me.uuid, uuid));
}

/** GET /v1/party/:activity/listings/:id/voice: {voice}, for the leader and accepted players. */
export async function voiceChannel(request, env, activity, listingId) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  const access = await lobby(env, activity).voiceAccess(listingId, me.uuid);
  if (access.status !== 200) return answer(access);
  const { listing } = access.body;
  if (!listing.voice?.channelId) return json({ voice: listing.voice });
  const { status, body } = await freshVoice(env, activity, listing);
  return status === 200 ? json({ voice: body.listing.voice }) : json(body, status);
}

/** GET /v1/party/:activity/ws (WebSocket). Token in the Authorization header. */
export async function socket(request, env, activity) {
  checkActivity(activity);
  if (request.headers.get('upgrade') !== 'websocket') throw new HttpError(426, 'expected_websocket');
  const me = await requireSession(request, env);
  const headers = new Headers({ upgrade: 'websocket', 'x-sbu-uuid': me.uuid });
  return lobby(env, activity).fetch(new Request('https://lobby/ws', { headers }));
}

/** Removes everything a player left in the party finder, reports included (privacy delete). */
export async function forgetEverywhere(env, uuid) {
  for (const activity of Object.keys(ACTIVITIES)) {
    const { body } = await lobby(env, activity).forget(uuid);
    if (body.removed) await closed(env, body.removed);
  }
  await env.DB.prepare('DELETE FROM party_open WHERE uuid = ?1').bind(uuid).run();
  await forgetReports(env, uuid);
}

/**
 * Carries a moderation flag into every lobby; admin.js calls it after it has stored the flags.
 * A ban takes the listing, the requests and the open sockets; a shadow flag hides the listing from others.
 * One lobby that does not answer keeps nothing from the others; then this throws at the end.
 *
 * @param {{banned?: boolean, shadow?: boolean}} flags only what changed
 */
export async function moderateEverywhere(env, uuid, { banned, shadow }) {
  if (banned !== true && shadow === undefined) return;
  const results = await Promise.allSettled(Object.keys(ACTIVITIES).map(async (activity) => {
    const stub = lobby(env, activity);
    if (shadow !== undefined) await stub.shadow(uuid, shadow);
    if (banned !== true) return;
    const { body } = await stub.ban(uuid);
    if (body.removed) await closed(env, body.removed);
  }));
  const failed = results.find((r) => r.status === 'rejected');
  if (failed) throw failed.reason;
}

/** Takes one listing down for an admin. False when it is not open. */
export async function takeDown(env, activity, listingId) {
  const { body } = await lobby(env, activity).removeById(listingId);
  if (!body.removed) return false;
  await closed(env, body.removed);
  return true;
}
