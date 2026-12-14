// Party finder routes (docs/backend.md §7). The Worker checks the caller and the input, leases a
// voice channel when asked, then hands the listing to the activity's Durable Object.
//
// Joining is always one click per command in the mod: "Ask to join" here, then the leader presses
// "Invite", which sends /party invite <name>. Nothing here sends game commands.

import { ACTIVITIES, TAGS, isActivity } from './activities.js';
import { requireSession } from './auth.js';
import { cleanNote } from './filter.js';
import { HttpError, json, randomHex, readJson } from './http.js';
import { LISTING_TTL_MS } from './lobby.js';
import * as voice from './voice.js';

const lobby = (env, activity) => env.LOBBIES.get(env.LOBBIES.idFromName(activity));

const answer = ({ status, body }) => json(body, status);

export function activities() {
  return json({ activities: ACTIVITIES, tags: TAGS }, 200, { 'cache-control': 'public, max-age=300' });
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
  }
  return Object.fromEntries(entries);
}

function checkNote(note) {
  const r = cleanNote(note);
  if (r.error) throw new HttpError(400, 'bad_note', r.error);
  return r.note;
}

export async function list(request, env, activity) {
  checkActivity(activity);
  await requireSession(request, env);
  return answer(await lobby(env, activity).list());
}

/**
 * POST /v1/party/:activity/listings
 * {tier, slotsMax 2-24, slotsFilled 1.., tags?, requirements?, note?, voice?: boolean}
 */
export async function create(request, env, activity) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  const body = await readJson(request);
  const tier = typeof body.tier === 'string' ? body.tier.trim() : '';
  if (!/^[A-Za-z0-9_ .-]{1,24}$/.test(tier)) throw new HttpError(400, 'bad_tier');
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
    voice: null,
  };
  if (body.voice === true) {
    listing.voice = await voice.lease(env, listing.id, slotsMax, Date.now() + LISTING_TTL_MS);
    if (!listing.voice) listing.voice = { unavailable: true };
  }
  const result = await lobby(env, activity).create(listing);
  if (result.status !== 201 && listing.voice?.channelId) await voice.release(env, listing.id);
  return answer(result);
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
  if (result.body.listing) await voice.renew(env, result.body.listing.id, result.body.listing.expires);
  if (result.body.removed) await voice.release(env, result.body.removed);
  return answer(result);
}

export async function remove(request, env, activity) {
  checkActivity(activity);
  const me = await requireSession(request, env);
  const result = await lobby(env, activity).remove(me.uuid);
  if (result.body.removed) await voice.release(env, result.body.removed);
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
  return answer(await lobby(env, activity).requestJoin(listingId, { uuid: me.uuid, name: me.name }));
}

/** GET /v1/party/:activity/ws (WebSocket). Token in the Authorization header. */
export async function socket(request, env, activity) {
  checkActivity(activity);
  if (request.headers.get('upgrade') !== 'websocket') throw new HttpError(426, 'expected_websocket');
  const me = await requireSession(request, env);
  const headers = new Headers({ upgrade: 'websocket', 'x-sbu-uuid': me.uuid });
  return lobby(env, activity).fetch(new Request('https://lobby/ws', { headers }));
}

/** Removes a player's listing and join requests from every lobby (privacy delete). */
export async function forgetEverywhere(env, uuid) {
  for (const activity of Object.keys(ACTIVITIES)) {
    const { body } = await lobby(env, activity).forget(uuid);
    if (body.removed) await voice.release(env, body.removed);
  }
}
