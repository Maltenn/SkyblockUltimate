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

/** A renewed listing gets a new voice invite when the old one would end this long before it. */
const INVITE_SLACK_MS = 5 * 60 * 1000;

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
    const unfit = cleanNote(k).error ?? cleanNote(k.replace(/[._]/g, ' ')).error;
    if (unfit) throw new HttpError(400, 'bad_requirements', unfit.replace('notes', 'requirements'));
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
  // Others read this text too, so it must not carry what a note may not.
  const unfit = cleanNote(tier).error;
  if (unfit) throw new HttpError(400, 'bad_tier', unfit.replace('notes', 'tiers'));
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
    // Before the lease: a refused listing must not hold a channel or cost a Discord invite.
    if (await lobby(env, activity).leads(me.uuid)) {
      throw new HttpError(409, 'already_listed', 'you already have a listing here');
    }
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
  let result = await lobby(env, activity).update(me.uuid, changes);
  const listing = result.body.listing;
  if (listing) await voice.renew(env, listing.id, listing.expires);
  if (listing?.voice?.channelId && result.inviteUntil < listing.expires - INVITE_SLACK_MS) {
    const seconds = Math.ceil((listing.expires - Date.now()) / 1000);
    const invite = await voice.createInvite(env, listing.voice.channelId, listing.slots.max, seconds);
    if (invite) result = await lobby(env, activity).setInvite(listing.id, invite, listing.expires);
  }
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

/** Removes a player's listing and join requests from every lobby and closes their sockets (privacy delete, ban). */
export async function forgetEverywhere(env, uuid) {
  for (const activity of Object.keys(ACTIVITIES)) {
    const { body } = await lobby(env, activity).forget(uuid);
    if (body.removed) await voice.release(env, body.removed);
  }
}
