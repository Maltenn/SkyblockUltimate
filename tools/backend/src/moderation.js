// Admin side of party finder reports (docs/backend.md §10): the queue, closing a report, taking a
// listing down. Bans and shadow flags are in admin.js.

import { isActivity } from './activities.js';
import { audit, requireAdmin } from './admin.js';
import { HttpError, json, readJson } from './http.js';
import { takeDown } from './party.js';

const OUTCOMES = ['no_action', 'listing_removed', 'shadowed', 'banned'];

/** GET /v1/admin/reports?status=open|closed&limit=50: open reports oldest first, closed ones latest first. */
export async function reports(request, env) {
  requireAdmin(request, env);
  const query = new URL(request.url).searchParams;
  const status = query.get('status') ?? 'open';
  if (status !== 'open' && status !== 'closed') throw new HttpError(400, 'bad_status', 'open or closed');
  const limit = Math.min(Math.max(Math.trunc(Number(query.get('limit'))) || 50, 1), 500);
  const { results } = await env.DB.prepare(
    `SELECT * FROM reports WHERE status = ?1 ORDER BY id ${status === 'open' ? 'ASC' : 'DESC'} LIMIT ?2`,
  )
    .bind(status, limit)
    .all();
  return json({ reports: results.map((r) => ({ ...r, earlier: JSON.parse(r.earlier) })) });
}

/** POST /v1/admin/reports/:id/close {outcome} */
export async function closeReport(request, env, id) {
  const actor = requireAdmin(request, env);
  const { outcome } = await readJson(request);
  if (!OUTCOMES.includes(outcome)) throw new HttpError(400, 'bad_outcome', `one of: ${OUTCOMES.join(', ')}`);
  const row = await env.DB.prepare(
    "UPDATE reports SET status = 'closed', outcome = ?2, closed_by = ?3, closed_at = ?4 WHERE id = ?1 AND status = 'open' RETURNING target",
  )
    .bind(Number(id), outcome, actor, Date.now())
    .first();
  if (!row) {
    const known = await env.DB.prepare('SELECT 1 AS x FROM reports WHERE id = ?1').bind(Number(id)).first();
    throw known ? new HttpError(409, 'already_closed') : new HttpError(404, 'no_report');
  }
  // Without the note: the audit log is kept longer than reports are.
  await audit(env, actor, 'report.close', row.target, { report: Number(id), outcome }).run();
  return json({ closed: Number(id), outcome });
}

/** DELETE /v1/admin/party/:activity/listings/:id: takes a listing down at once. */
export async function removeListing(request, env, activity, listingId) {
  const actor = requireAdmin(request, env);
  if (!isActivity(activity)) throw new HttpError(404, 'unknown_activity');
  if (!(await takeDown(env, activity, listingId))) throw new HttpError(404, 'no_listing');
  await audit(env, actor, 'listing.remove', listingId, { activity }).run();
  return json({ removed: listingId });
}
