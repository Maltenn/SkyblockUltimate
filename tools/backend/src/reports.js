// Reports of party listings (docs/backend.md §8 and §10; decision 2026-12-19: what players do inside
// our client needs a report path). A report copies what was written, because listings are short-lived.
// The admin side is in moderation.js.

import { REPORT_REASONS, isActivity, lobby } from './activities.js';
import { requireSession } from './auth.js';
import { HttpError, json, readJson } from './http.js';

const DAY = 24 * 60 * 60 * 1000;
const REPORTS_PER_DAY = 10;
/** Reports are kept for a year at most (docs/backend.md §8). */
const KEEP_MS = 365 * DAY;

/** POST /v1/party/:activity/listings/:id/report {reason}. One per player and listing. */
export async function report(request, env, activity, listingId) {
  if (!isActivity(activity)) throw new HttpError(404, 'unknown_activity');
  const me = await requireSession(request, env);
  const { reason } = await readJson(request);
  if (typeof reason !== 'string' || !Object.hasOwn(REPORT_REASONS, reason)) {
    throw new HttpError(400, 'bad_reason', `one of: ${Object.keys(REPORT_REASONS).join(', ')}`);
  }
  if (!/^[0-9a-f]{16}$/.test(listingId)) throw new HttpError(404, 'no_listing');
  const { status, body: l } = await lobby(env, activity).snapshot(listingId);
  if (status !== 200) return json(l, status);
  if (l.leaderUuid === me.uuid) throw new HttpError(400, 'own_listing');
  const t = Date.now();
  // The limit is part of the insert, so many calls at once cannot slip past it.
  const { meta } = await env.DB.prepare(
    `INSERT INTO reports (activity, listing_id, target, target_name, tier, note, earlier, reason, reporter, at)
     SELECT ?1, ?2, ?3, ?4, ?5, ?6, ?7, ?8, ?9, ?10
     WHERE (SELECT COUNT(*) FROM reports WHERE reporter = ?9 AND at > ?11) < ?12
     ON CONFLICT DO NOTHING`,
  )
    .bind(activity, listingId, l.leaderUuid, l.leaderName, l.tier, l.note, JSON.stringify(l.earlier), reason, me.uuid, t, t - DAY, REPORTS_PER_DAY)
    .run();
  if (meta.changes > 0) return json({ reported: listingId }, 201);
  const known = await env.DB.prepare('SELECT 1 AS x FROM reports WHERE listing_id = ?1 AND reporter = ?2').bind(listingId, me.uuid).first();
  if (known) return json({ reported: listingId });
  throw new HttpError(429, 'too_many_reports', `at most ${REPORTS_PER_DAY} reports a day`);
}

/**
 * Privacy delete. Reports the player sent stay without saying who sent them. Reports about the player
 * go once they are handled; an open one stays until then, or deleting would be a way out of moderation.
 */
export async function forgetReports(env, uuid) {
  await env.DB.batch([
    env.DB.prepare("UPDATE reports SET reporter = 'deleted:' || id WHERE reporter = ?1").bind(uuid),
    env.DB.prepare("DELETE FROM reports WHERE target = ?1 AND status = 'closed'").bind(uuid),
  ]);
}

/**
 * For the privacy export. Reports about the caller appear once they are handled and never say who
 * sent them: that could put the player who asked for help in danger. For the same reason they show the day
 * and not the minute. The outcome is left out, because a shadow flag must not show.
 */
export async function exportReports(env, uuid) {
  const [sent, about] = await env.DB.batch([
    env.DB.prepare('SELECT activity, listing_id, target_name, reason, at, status FROM reports WHERE reporter = ?1 ORDER BY id').bind(uuid),
    env.DB.prepare(
      `SELECT activity, tier, note, earlier, reason, at - at % ${DAY} AS at, closed_at - closed_at % ${DAY} AS closed_at
       FROM reports WHERE target = ?1 AND status = 'closed' ORDER BY id`,
    ).bind(uuid),
  ]);
  return { sent: sent.results, about: about.results.map((r) => ({ ...r, earlier: JSON.parse(r.earlier) })) };
}

/** For the cron: reports older than a year, handled ones about deleted accounts, and closed listings' claims. */
export async function cleanReports(env, at) {
  await env.DB.batch([
    env.DB.prepare('DELETE FROM reports WHERE at < ?1').bind(at - KEEP_MS),
    env.DB.prepare(
      `DELETE FROM reports WHERE status = 'closed'
       AND NOT EXISTS (SELECT 1 FROM accounts WHERE accounts.uuid = reports.target AND accounts.name != '')`,
    ),
    env.DB.prepare('DELETE FROM party_open WHERE expires <= ?1').bind(at),
  ]);
}
