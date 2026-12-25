// Quest progress per SkyBlock profile, with only what is decided (docs/decisions.md 2026-12-14):
//   2.2  flat XP: every quest gives the same XP; a level is about 10 quests (QUEST_XP, QUESTS_PER_LEVEL)
//   2.4  everything per profile
//   6.2  only confirmed progress counts: quests the mod cannot prove (proof "self") are never stored
//   Meeting topics 2, 1.2 (2026-12-19): achievements give no XP, only titles and badges.
// Progress made before install (1.1, 2026-12-19): menu sync plus credit by implication, to be
// revisited before launch, so the server still records how each completion was seen ("live" or
// "sync") and the balance can change later.
//
// The server cannot see the game. It checks that the quest exists in the signed catalogue, can be
// proven, fits how it was seen, that its prerequisites are done, and rate-caps live completions.

import { requireAccount } from './accounts.js';
import { requireSession } from './auth.js';
import { questCatalogue } from './datarepo.js';
import { HttpError, json, normalizeUuid, now, readJson } from './http.js';

/** Live completions per profile per hour: far above real play, low enough to stop a script. */
const LIVE_PER_HOUR = 60;
const QUEST_ID = /^[a-z0-9_.-]{1,128}$/;

function numbers(env) {
  const questXp = Number(env.QUEST_XP) || 100;
  const perLevel = Number(env.QUESTS_PER_LEVEL) || 10;
  return { questXp, xpPerLevel: questXp * perLevel };
}

async function requireProfile(env, uuid, profileId) {
  const known = await env.DB.prepare('SELECT game_mode FROM profiles WHERE uuid = ?1 AND profile_id = ?2').bind(uuid, profileId).first();
  if (!known) throw new HttpError(404, 'no_profile', 'register the profile first (PUT /v1/profiles/:id)');
  return known.game_mode;
}

async function context(request, env, profileRaw) {
  const me = await requireSession(request, env);
  const profileId = normalizeUuid(profileRaw);
  if (!profileId) throw new HttpError(400, 'bad_profile_id');
  const mode = await requireProfile(env, me.uuid, profileId);
  const catalogue = await questCatalogue(env);
  if (!catalogue || catalogue.quests.size === 0) throw new HttpError(503, 'no_catalogue', 'no quests published yet');
  return { me, profileId, catalogue, mode };
}

/** Only these can be stored; anything else, also a word from newer data, is the player's own tick. */
const provable = (quest) => quest.proof === 'state' || quest.proof === 'live';

/** The quest's own list plus the step before it in its chain. */
function before(catalogue, quest) {
  const ids = new Set(quest.requires);
  if (quest.chain && quest.step > 1) {
    for (const q of catalogue.quests.values()) {
      if (q.chain === quest.chain && q.step === quest.step - 1) ids.add(q.id);
    }
  }
  return ids;
}

/**
 * What must be done first. A quest only the player can tick, or one hidden in this profile's game mode, is never
 * stored, so waiting for it would block everything behind it for good: what comes before that quest counts instead.
 */
function prerequisites(catalogue, quest, mode) {
  const needed = new Set();
  const seen = new Set([quest.id]);
  const open = [...before(catalogue, quest)];
  for (const id of open) {
    if (seen.has(id)) continue;
    seen.add(id);
    const q = catalogue.quests.get(id);
    if (q && (!provable(q) || q.skipOn?.includes(mode))) open.push(...before(catalogue, q));
    else needed.add(id);
  }
  return [...needed];
}

function summary(env, catalogue, rows) {
  const { questXp, xpPerLevel } = numbers(env);
  let quests = 0;
  let achievements = 0;
  for (const r of rows) {
    const kind = catalogue.quests.get(r.quest_id)?.kind;
    if (kind === 'quest') quests++;
    else if (kind === 'achievement') achievements++;
  }
  const xp = quests * questXp;
  return {
    catalogue: catalogue.sequence,
    quests,
    achievements,
    xp,
    level: Math.floor(xp / xpPerLevel),
    xpIntoLevel: xp % xpPerLevel,
    xpPerLevel,
    achievementXp: 0,
  };
}

/** GET /v1/profiles/:profileId/progress */
export async function get(request, env, profileRaw) {
  const { me, profileId, catalogue } = await context(request, env, profileRaw);
  const { results } = await env.DB.prepare('SELECT quest_id, via, at FROM quest_done WHERE uuid = ?1 AND profile_id = ?2 ORDER BY at')
    .bind(me.uuid, profileId)
    .all();
  return json({
    ...summary(env, catalogue, results),
    done: results.map((r) => ({ questId: r.quest_id, via: r.via, at: r.at })),
  });
}

/**
 * PUT /v1/profiles/:profileId/quests/:questId {via: "live" | "sync"}
 * live: the mod saw it happen. sync: the mod read it from current game state (only for proof "state").
 */
export async function complete(request, env, profileRaw, questIdRaw) {
  const { me, profileId, catalogue, mode } = await context(request, env, profileRaw);
  if (!QUEST_ID.test(questIdRaw)) throw new HttpError(404, 'unknown_quest');
  const quest = catalogue.quests.get(questIdRaw);
  if (!quest) throw new HttpError(404, 'unknown_quest');
  if (!provable(quest)) throw new HttpError(422, 'not_provable', 'the player ticks this one in the mod; it is not stored or counted');
  const { via } = await readJson(request);
  if (via !== 'live' && via !== 'sync') throw new HttpError(400, 'bad_via');
  if (via === 'sync' && quest.proof !== 'state') throw new HttpError(422, 'live_only', 'this quest can only be seen as it happens');

  const stored = () =>
    env.DB.prepare('SELECT via, at FROM quest_done WHERE uuid = ?1 AND profile_id = ?2 AND quest_id = ?3')
      .bind(me.uuid, profileId, quest.id)
      .first();
  const already = await stored();
  if (already) return json({ questId: quest.id, via: already.via, at: already.at });

  const needed = prerequisites(catalogue, quest, mode);
  if (needed.length) {
    const { results } = await env.DB.prepare(
      'SELECT quest_id FROM quest_done WHERE uuid = ?1 AND profile_id = ?2 AND quest_id IN (SELECT value FROM json_each(?3))',
    )
      .bind(me.uuid, profileId, JSON.stringify(needed))
      .all();
    const have = new Set(results.map((r) => r.quest_id));
    const missing = needed.filter((id) => !have.has(id));
    if (missing.length) return json({ error: 'requires', message: 'complete these first', missing }, 409);
  }

  // The limit and the profile are part of the insert: requests that arrive together could all pass a check made
  // before it, and the profile may have been deleted since.
  const t = now();
  const added = await env.DB.prepare(
    `INSERT INTO quest_done (uuid, profile_id, quest_id, via, at) SELECT ?1, ?2, ?3, ?4, ?5
     WHERE EXISTS (SELECT 1 FROM profiles WHERE uuid = ?1 AND profile_id = ?2)
       AND (?4 <> 'live' OR (SELECT COUNT(*) FROM quest_done
                             WHERE uuid = ?1 AND profile_id = ?2 AND via = 'live' AND at > ?6) < ${LIVE_PER_HOUR})
     ON CONFLICT DO NOTHING
     RETURNING at`,
  )
    .bind(me.uuid, profileId, quest.id, via, t, t - 3600_000)
    .first();
  if (added) return json({ questId: quest.id, via, at: t }, 201);
  // Nothing stored: the same completion came in twice at once, the profile or account is gone, or the limit is reached.
  const twin = await stored();
  if (twin) return json({ questId: quest.id, via: twin.via, at: twin.at });
  await requireAccount(env, me.uuid);
  await requireProfile(env, me.uuid, profileId);
  throw new HttpError(429, 'too_fast');
}
