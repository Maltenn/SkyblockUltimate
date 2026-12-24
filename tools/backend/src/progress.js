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

async function context(request, env, profileRaw) {
  const me = await requireSession(request, env);
  const profileId = normalizeUuid(profileRaw);
  if (!profileId) throw new HttpError(400, 'bad_profile_id');
  const known = await env.DB.prepare('SELECT game_mode FROM profiles WHERE uuid = ?1 AND profile_id = ?2').bind(me.uuid, profileId).first();
  if (!known) throw new HttpError(404, 'no_profile', 'register the profile first (PUT /v1/profiles/:id)');
  const catalogue = await questCatalogue(env);
  if (!catalogue || catalogue.quests.size === 0) throw new HttpError(503, 'no_catalogue', 'no quests published yet');
  return { me, profileId, catalogue, mode: known.game_mode };
}

/** The quest's own list plus the step before it in its chain. */
function directly(catalogue, quest) {
  const ids = [...quest.requires];
  if (quest.chain && quest.step > 1) {
    for (const q of catalogue.quests.values()) {
      if (q.chain === quest.chain && q.step === quest.step - 1) ids.push(q.id);
    }
  }
  return ids;
}

/**
 * What must be stored before this quest. A quest that never can be (the player ticks it, or it is hidden in this
 * profile's game mode) would block everything after it, so what it needs itself counts in its place.
 */
function prerequisites(catalogue, quest, mode) {
  const needed = new Set();
  const seen = new Set([quest.id]);
  const visit = (q) => {
    for (const id of directly(catalogue, q)) {
      if (seen.has(id)) continue;
      seen.add(id);
      const before = catalogue.quests.get(id);
      if (before && (before.proof === 'self' || before.skipOn?.includes(mode))) visit(before);
      else needed.add(id);
    }
  };
  visit(quest);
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
  if (quest.proof === 'self') throw new HttpError(422, 'not_provable', 'the player ticks this one in the mod; it is not stored or counted');
  const { via } = await readJson(request);
  if (via !== 'live' && via !== 'sync') throw new HttpError(400, 'bad_via');
  if (via === 'sync' && quest.proof !== 'state') throw new HttpError(422, 'live_only', 'this quest can only be seen as it happens');

  const already = await env.DB.prepare('SELECT via, at FROM quest_done WHERE uuid = ?1 AND profile_id = ?2 AND quest_id = ?3')
    .bind(me.uuid, profileId, quest.id)
    .first();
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

  const t = now();
  if (via === 'live') {
    const recent = await env.DB.prepare(
      "SELECT COUNT(*) AS n FROM quest_done WHERE uuid = ?1 AND profile_id = ?2 AND via = 'live' AND at > ?3",
    )
      .bind(me.uuid, profileId, t - 3600_000)
      .first('n');
    if (recent >= LIVE_PER_HOUR) throw new HttpError(429, 'too_fast');
  }
  // The same completion can arrive twice at once (a retry after a slow answer): the first one stands.
  await env.DB.prepare('INSERT INTO quest_done (uuid, profile_id, quest_id, via, at) VALUES (?1, ?2, ?3, ?4, ?5) ON CONFLICT DO NOTHING')
    .bind(me.uuid, profileId, quest.id, via, t)
    .run();
  return json({ questId: quest.id, via, at: t }, 201);
}
