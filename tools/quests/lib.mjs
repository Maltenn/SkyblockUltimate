// Quest sheet -> quest data, and the checks for quest data. Plain Node, no dependencies.
// The sheet is the one Lucas fills (docs/progression/quest-sheet.md); the data is the "quests"
// data set for SkyblockUltimate-Data (schema: tools/quests/quests.v1.schema.json).
import { GOALS, MUSEUM_CATEGORIES, SKILLS, SLAYERS, VALUES } from './goals.mjs';

/** Sheet columns in order. required: the converter refuses a sheet without that column. */
export const COLUMNS = [
  { name: 'id', required: false },
  { name: 'kind', required: false },
  { name: 'chain', required: true },
  { name: 'step', required: true },
  { name: 'title', required: true },
  { name: 'text', required: true },
  { name: 'goal', required: true },
  { name: 'target', required: true },
  { name: 'amount', required: true },
  { name: 'requires', required: false },
  { name: 'where', required: false },
  { name: 'hint', required: false },
  { name: 'guide', required: false },
  { name: 'skin_type', required: false },
  { name: 'skin', required: false },
  { name: 'skip_on', required: false },
  { name: 'notes', required: false },
];

export const KINDS = ['quest', 'achievement'];
export const SKIN_TYPES = ['npc', 'mob', 'boss', 'item', 'player', 'none'];
export const PROFILE_MODES = ['ironman', 'stranded', 'bingo'];
/** Hosts a guide link may point to: the community wiki and YouTube (Lucas's guide videos). */
export const GUIDE_HOSTS = ['hypixel-skyblock.fandom.com', 'www.youtube.com', 'youtube.com', 'youtu.be'];

const ID = /^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)*$/;
const PATTERN_KEY = /^[a-z][a-z0-9_]*(\.[a-z][a-z0-9_]*)+$/;
const ITEM_ID = /^[A-Z0-9_]+(:[0-9]+)?$/;
const FLOOR = /^(E|F[1-7]|M[1-7])$/;
const MOB = /^minecraft:[a-z_]+$/;
const TEXTURE = /^[0-9a-f]{40,64}$/;
const PLAIN = /^[^\u0000-\u001f§]*$/;
const LIMITS = { title: 80, text: 300, hint: 200, area: 60, name: 60 };

// ---------------------------------------------------------------- CSV

/** Parses CSV (or tab-separated text pasted from a sheet): quotes, doubled quotes, CRLF, BOM. */
export function parseTable(text) {
  text = text.replace(/^﻿/, '');
  const firstLine = text.split(/\r?\n/, 1)[0];
  const sep = firstLine.includes('\t') && !firstLine.includes(',') ? '\t' : ',';
  const rows = [];
  let row = [];
  let field = '';
  let quoted = false;
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    if (quoted) {
      if (c === '"' && text[i + 1] === '"') { field += '"'; i++; }
      else if (c === '"') quoted = false;
      else field += c;
    } else if (c === '"' && field === '') quoted = true;
    else if (c === sep) { row.push(field); field = ''; }
    else if (c === '\n' || c === '\r') {
      if (c === '\r' && text[i + 1] === '\n') i++;
      row.push(field); rows.push(row); row = []; field = '';
    } else field += c;
  }
  if (field !== '' || row.length) { row.push(field); rows.push(row); }
  return rows.filter((r) => r.some((f) => f.trim() !== ''));
}

// ---------------------------------------------------------------- normalising sheet text

export function slug(text) {
  const s = String(text).toLowerCase().normalize('NFKD').replace(/[̀-ͯ]/g, '')
    .replace(/'/g, '').replace(/[^a-z0-9]+/g, '_').replace(/^_+|_+$/g, '');
  return /^[a-z]/.test(s) ? s : s ? `n${s}` : '';
}

const ROMAN = { I: 1, V: 5, X: 10, L: 50 };
function roman(s) {
  if (!/^[IVXL]+$/.test(s)) return NaN;
  let total = 0;
  for (let i = 0; i < s.length; i++) {
    const v = ROMAN[s[i]];
    total += v < (ROMAN[s[i + 1]] ?? 0) ? -v : v;
  }
  return total;
}

/** "10", "1,000,000", "100k", "1.5m", "III" -> number; NaN when it is none of those. */
export function parseAmount(text) {
  const s = String(text).trim().replace(/[,_ ]/g, '');
  if (s === '') return NaN;
  const r = roman(s.toUpperCase());
  if (!Number.isNaN(r) && /^[ivxlIVXL]+$/.test(s)) return r;
  const m = /^([0-9]+(?:\.[0-9]+)?)([kmb]?)$/i.exec(s);
  if (!m) return NaN;
  const n = Number(m[1]) * { '': 1, k: 1e3, m: 1e6, b: 1e9 }[m[2].toLowerCase()];
  return Number.isInteger(n) ? n : NaN;
}

function splitList(text) {
  return String(text ?? '').split(/[,;\n]/).map((s) => s.trim()).filter(Boolean);
}

function islandLookup(islands) {
  const map = new Map();
  for (const i of islands) {
    map.set(i.id, i.id);
    map.set(i.name.toLowerCase(), i.id);
    map.set(i.name.toLowerCase().replace(/^the /, ''), i.id);
  }
  return map;
}

/**
 * Turns what Lucas typed into the stored target. Returns { value } or { error }, plus warning
 * when the converter had to guess (an item id from a name).
 */
export function normalizeTarget(kind, raw, islands) {
  const text = String(raw ?? '').trim();
  if (kind === 'skill') {
    const v = text.toLowerCase();
    return SKILLS.includes(v) ? { value: v } : { error: `"${text}" is not a skill (${SKILLS.join(', ')})` };
  }
  if (kind === 'slayer') {
    const v = text.toLowerCase();
    for (const [id, aliases] of Object.entries(SLAYERS)) if (v === id || aliases.includes(v)) return { value: id };
    return { error: `"${text}" is not a slayer (${Object.keys(SLAYERS).join(', ')})` };
  }
  if (kind === 'floor') {
    const v = text.toUpperCase().replace(/^FLOOR\s*/, 'F').replace(/^MASTER\s*(MODE\s*)?(FLOOR\s*)?/, 'M')
      .replace(/^ENTRANCE$/, 'E').replace(/\s+/g, '');
    return FLOOR.test(v) ? { value: v } : { error: `"${text}" is not a floor (E, F1-F7, M1-M7)` };
  }
  if (kind === 'item') {
    if (ITEM_ID.test(text)) return { value: text };
    const guess = text.toUpperCase().replace(/'/g, '').replace(/[^A-Z0-9]+/g, '_').replace(/^_+|_+$/g, '');
    if (!guess) return { error: 'needs a SkyBlock item id, for example ENCHANTED_CARROT' };
    return { value: guess, warning: `item id ${guess} guessed from "${text}": check it against the game (hover the item with advanced tooltips) and write the id in the sheet` };
  }
  if (kind === 'island') {
    const id = islandLookup(islands).get(text.toLowerCase()) ?? islandLookup(islands).get(slug(text));
    return id ? { value: id } : { error: `"${text}" is not an island in data/datasets/islands` };
  }
  if (kind === 'warp') {
    const v = text.toLowerCase().replace(/^\/?warp\s+/, '');
    return /^[a-z0-9_]{1,32}$/.test(v) ? { value: v } : { error: `"${text}" is not a /warp name` };
  }
  if (kind === 'value') {
    const v = slug(text);
    return v in VALUES ? { value: v } : { error: `"${text}" is not a value the mod reads (${Object.keys(VALUES).join(', ')})` };
  }
  if (kind === 'museum') {
    const v = slug(text) || 'any';
    return MUSEUM_CATEGORIES.includes(v) ? { value: v } : { error: `"${text}" is not a museum category (${MUSEUM_CATEGORIES.join(', ')})` };
  }
  if (kind === 'pattern') {
    const v = text.toLowerCase();
    return PATTERN_KEY.test(v) ? { value: v } : { error: `"${text}" is not a pattern key like chat.mining.commission_complete` };
  }
  if (kind === 'id') {
    const v = slug(text);
    return v ? { value: v } : { error: 'needs a name' };
  }
  return { error: `unknown target kind ${kind}` };
}

/** Strict check of a stored target (the data file, not the sheet). */
export function targetProblem(kind, value, islands) {
  if (typeof value !== 'string') return 'target must be a string';
  const n = normalizeTarget(kind, value, islands);
  if (n.error) return n.error;
  if (n.warning || n.value !== value) return `"${value}" is not in its stored form (expected "${n.value}")`;
  return null;
}

function normalizeSkin(type, raw) {
  const text = String(raw ?? '').trim();
  const t = (String(type ?? '').trim().toLowerCase()) || (text ? null : 'none');
  if (t === null) return { error: 'skin given without skin_type (npc, mob, boss, item, player, none)' };
  if (!SKIN_TYPES.includes(t)) return { error: `skin_type "${type}" is not one of ${SKIN_TYPES.join(', ')}` };
  if (t === 'none' || t === 'player') return { value: { type: t } };
  if (!text) return { error: `skin_type ${t} needs a skin (who or what to show)` };
  if (TEXTURE.test(text.toLowerCase())) return { value: { type: t, texture: text.toLowerCase() } };
  if (t === 'item') {
    const n = normalizeTarget('item', text);
    return n.error ? n : { value: { type: t, item: n.value }, warning: n.warning };
  }
  if (t === 'mob') {
    const id = text.includes(':') ? text.toLowerCase() : `minecraft:${slug(text)}`;
    return MOB.test(id) ? { value: { type: t, entity: id } } : { error: `"${text}" is not a vanilla mob id like minecraft:zombie` };
  }
  return { value: { type: t, ref: slug(text), name: text.slice(0, LIMITS.name) } };
}

function guideProblem(guide) {
  if (ID.test(guide)) return null; // a future in-game guide id (issue #54)
  let url;
  try { url = new URL(guide); } catch { return `guide "${guide}" is neither a link nor a guide id`; }
  if (url.protocol !== 'https:') return 'guide links must use https';
  if (!GUIDE_HOSTS.includes(url.hostname)) return `guide links may only go to ${GUIDE_HOSTS.join(', ')}`;
  return null;
}

// ---------------------------------------------------------------- sheet -> data

/**
 * Converts the sheet's rows (first row = headers) to the quests data set.
 * Returns { data, problems, warnings }; data is only meaningful when problems is empty.
 * With skins ({ npcs, captured }: sets of refs) it also warns about who has no skin yet.
 */
export function convert(rows, { islands = [], skins = null } = {}) {
  const problems = [];
  const warnings = [];
  if (!rows.length) return { data: null, problems: ['the sheet is empty'], warnings };
  const header = rows[0].map((h) => slug(h));
  const known = new Set(COLUMNS.map((c) => c.name));
  for (const c of COLUMNS) if (c.required && !header.includes(c.name)) problems.push(`missing column "${c.name}"`);
  header.forEach((h, i) => { if (h && !known.has(h)) warnings.push(`column "${rows[0][i]}" is not used by the converter`); });
  if (problems.length) return { data: null, problems, warnings };

  const chains = new Map();
  const quests = [];
  rows.slice(1).forEach((cells, index) => {
    const line = index + 2;
    const r = Object.fromEntries(header.map((h, i) => [h, String(cells[i] ?? '').trim()]));
    if (!r.title && !r.goal) return; // an empty or notes-only row
    const at = (msg) => problems.push(`row ${line} (${r.title || r.id || 'no title'}): ${msg}`);
    const warn = (msg) => warnings.push(`row ${line} (${r.title || r.id || 'no title'}): ${msg}`);

    const kind = (r.kind || 'quest').toLowerCase();
    if (!KINDS.includes(kind)) at(`kind "${r.kind}" must be quest or achievement`);

    let chain = slug(r.chain);
    if (!chain && kind === 'achievement') chain = 'achievements';
    if (!chain) at('chain is empty');
    else if (!chains.has(chain)) chains.set(chain, { id: chain, title: r.chain || 'Achievements' });

    let step = null;
    if (r.step) {
      step = parseAmount(r.step);
      if (!Number.isInteger(step) || step < 1) { at(`step "${r.step}" must be a whole number from 1`); step = null; }
    } else if (kind === 'quest') at('step is empty (the order inside the chain)');

    const qualify = (text) => {
      const s = String(text).trim().toLowerCase();
      if (ID.test(s) && s.includes('.')) return s;
      const tail = slug(s);
      return tail && chain ? `${chain}.${tail}` : '';
    };
    let id = r.id ? qualify(r.id) : '';
    if (r.id && !id) at(`id "${r.id}" is not usable`);
    if (!r.id && chain && r.title) {
      id = `${chain}.${slug(r.title)}`;
      warn(`no id; using ${id}. Put it in the id column so renaming the title later keeps players' progress`);
    }

    const goalId = slug(r.goal);
    const goal = GOALS[goalId];
    const out = { id, kind, chain };
    if (step !== null) out.step = step;
    out.title = r.title;
    out.text = r.text;
    if (!goal) at(`goal "${r.goal}" is not a goal type (see docs/progression/quest-sheet.md)`);
    else {
      const g = { type: goalId };
      if (goal.target) {
        if (!r.target && goal.target.optional) {
          // left out on purpose
        } else if (!r.target) at(`goal ${goalId} needs a target`);
        else {
          const t = normalizeTarget(goal.target.kind, r.target, islands);
          if (t.error) at(`target: ${t.error}`);
          else { g.target = t.value; if (t.warning) warn(t.warning); }
        }
      } else if (r.target) warn(`goal ${goalId} has no target; "${r.target}" is ignored`);
      if (goal.amount) {
        const raw = r.amount || (goal.amount.default !== undefined ? String(goal.amount.default) : '');
        const n = parseAmount(raw);
        if (!raw) at(`goal ${goalId} needs an amount (${goal.amount.what})`);
        else if (!Number.isInteger(n) || n < 1) at(`amount "${r.amount}" must be a whole number from 1 (100k and III work too)`);
        else g.amount = n;
      } else if (r.amount) warn(`goal ${goalId} has no amount; "${r.amount}" is ignored`);
      out.goal = g;
      out.proof = goal.proof;
    }

    const requires = splitList(r.requires).map(qualify);
    if (requires.some((x) => !x)) at(`requires "${r.requires}" has an unusable id`);
    out.requires = requires.filter(Boolean);

    if (r.where) {
      const [islandText, ...areaParts] = r.where.split('/');
      const isl = normalizeTarget('island', islandText, islands);
      if (isl.error) at(`where: ${isl.error}`);
      else {
        out.where = { island: isl.value };
        const area = areaParts.join('/').trim();
        if (area) out.where.area = area;
      }
    }
    if (r.hint) out.hint = r.hint;
    if (r.guide) {
      const p = guideProblem(r.guide);
      if (p) at(p); else out.guide = r.guide;
    }
    const skin = normalizeSkin(r.skin_type, r.skin);
    if (skin.error) at(skin.error);
    else { out.skin = skin.value; if (skin.warning) warn(`skin: ${skin.warning}`); }
    const skipOn = splitList(r.skip_on).map((s) => s.toLowerCase());
    for (const m of skipOn) if (!PROFILE_MODES.includes(m)) at(`skip_on "${m}" must be one of ${PROFILE_MODES.join(', ')}`);
    if (skipOn.length) out.skipOn = [...new Set(skipOn)];
    quests.push(out);
  });

  // Each step of a chain needs the step before it, so a chain reads in order without typing it.
  const byChain = new Map();
  for (const q of quests) if (q.kind === 'quest' && q.step) byChain.set(q.chain, [...(byChain.get(q.chain) ?? []), q]);
  for (const list of byChain.values()) {
    list.sort((a, b) => a.step - b.step);
    for (let i = 1; i < list.length; i++) {
      const prev = list[i - 1];
      if (prev.step === list[i].step) continue; // reported as a duplicate step by check()
      if (!list[i].requires.includes(prev.id)) list[i].requires.unshift(prev.id);
    }
  }
  for (const q of quests) if (!q.requires.length) delete q.requires;

  const data = {
    $schema: '../../../schemas/quests.v1.schema.json',
    schema: 1,
    chains: [...chains.values()],
    quests,
  };
  if (!problems.length) problems.push(...check(data, { islands }));
  if (skins) warnings.push(...missingSkins(quests, skins));
  return { data, problems, warnings };
}

/** One warning per NPC or boss that no recording has shown yet, with the quests that need it. */
export function missingSkins(quests, { npcs = new Set(), captured = new Set() }) {
  const missing = new Map();
  for (const { id, skin } of quests) {
    if (!['npc', 'boss'].includes(skin?.type) || !skin.ref) continue;
    if (captured.has(skin.ref) || (skin.type === 'npc' && npcs.has(skin.ref))) continue;
    const key = `${skin.type} "${skin.name}" (${skin.ref})`;
    missing.set(key, [...(missing.get(key) ?? []), id]);
  }
  return [...missing].map(([who, ids]) => `no skin yet for ${who}, used by ${ids.join(', ')}: check the name against the name tag, or record it with /sbu record and run tools/quests/skins.mjs`);
}

// ---------------------------------------------------------------- checks on the data

function plain(problems, where, field, value, max, required) {
  if (value === undefined) { if (required) problems.push(`${where}: ${field} is missing`); return; }
  if (typeof value !== 'string' || !value.trim()) problems.push(`${where}: ${field} must be text`);
  else if (value.length > max) problems.push(`${where}: ${field} is ${value.length} characters, at most ${max}`);
  else if (!PLAIN.test(value)) problems.push(`${where}: ${field} may not contain colour codes or line breaks`);
}

/**
 * Every rule for a quests data file: the shape (as the JSON Schema says) and what a schema
 * cannot say (goal targets per type, unknown prerequisites, cycles, duplicate steps).
 */
export function check(data, { islands = [] } = {}) {
  const problems = [];
  if (!data || typeof data !== 'object') return ['not a JSON object'];
  if (data.schema !== 1) problems.push('schema must be 1');
  if (!Array.isArray(data.chains)) problems.push('chains must be a list');
  if (!Array.isArray(data.quests)) problems.push('quests must be a list');
  if (problems.length) return problems;

  const chainIds = new Set();
  for (const c of data.chains) {
    if (!ID.test(c.id ?? '')) problems.push(`chain ${c.id}: id must be lower-case like first_steps`);
    if (chainIds.has(c.id)) problems.push(`chain ${c.id}: listed twice`);
    chainIds.add(c.id);
    plain(problems, `chain ${c.id}`, 'title', c.title, LIMITS.title, true);
  }

  const ids = new Map();
  const steps = new Map();
  for (const q of data.quests) {
    const where = `quest ${q.id ?? '?'}`;
    if (!ID.test(q.id ?? '') || q.id.length > 128) problems.push(`${where}: id must be lower-case dotted, like first_steps.farming_5`);
    if (ids.has(q.id)) problems.push(`${where}: id used twice`);
    ids.set(q.id, q);
    if (!KINDS.includes(q.kind)) problems.push(`${where}: kind must be quest or achievement`);
    if (!chainIds.has(q.chain)) problems.push(`${where}: chain ${q.chain} is not in chains`);
    if (q.step !== undefined) {
      if (!Number.isInteger(q.step) || q.step < 1) problems.push(`${where}: step must be a whole number from 1`);
      const key = `${q.chain}#${q.step}`;
      if (steps.has(key)) problems.push(`${where}: step ${q.step} of ${q.chain} is also ${steps.get(key)}`);
      steps.set(key, q.id);
    } else if (q.kind === 'quest') problems.push(`${where}: a quest needs a step`);
    plain(problems, where, 'title', q.title, LIMITS.title, true);
    plain(problems, where, 'text', q.text, LIMITS.text, true);
    plain(problems, where, 'hint', q.hint, LIMITS.hint, false);

    const goal = GOALS[q.goal?.type];
    if (!goal) problems.push(`${where}: goal type ${q.goal?.type} is unknown`);
    else {
      if (goal.target && q.goal.target === undefined && !goal.target.optional) problems.push(`${where}: goal needs a target`);
      if (goal.target && q.goal.target !== undefined) {
        const p = targetProblem(goal.target.kind, q.goal.target, islands);
        if (p) problems.push(`${where}: target ${p}`);
      }
      if (!goal.target && q.goal.target !== undefined) problems.push(`${where}: goal ${q.goal.type} takes no target`);
      if (goal.amount && !(Number.isInteger(q.goal.amount) && q.goal.amount >= 1)) problems.push(`${where}: goal needs a whole amount from 1`);
      if (!goal.amount && q.goal.amount !== undefined) problems.push(`${where}: goal ${q.goal.type} takes no amount`);
      if (q.proof !== goal.proof) problems.push(`${where}: proof must be ${goal.proof} for ${q.goal.type}`);
    }
    if (q.where) {
      const p = targetProblem('island', q.where.island, islands);
      if (p) problems.push(`${where}: where.island ${p}`);
      if (q.where.area !== undefined) plain(problems, where, 'where.area', q.where.area, LIMITS.area, false);
    }
    if (q.guide !== undefined) { const p = guideProblem(q.guide); if (p) problems.push(`${where}: ${p}`); }
    if (!q.skin || !SKIN_TYPES.includes(q.skin.type)) problems.push(`${where}: skin.type must be one of ${SKIN_TYPES.join(', ')}`);
    for (const m of q.skipOn ?? []) if (!PROFILE_MODES.includes(m)) problems.push(`${where}: skipOn ${m} is not a profile mode`);
  }

  for (const q of data.quests) {
    for (const r of q.requires ?? []) {
      if (!ids.has(r)) problems.push(`quest ${q.id}: requires ${r}, which does not exist`);
      if (r === q.id) problems.push(`quest ${q.id}: requires itself`);
    }
  }
  // Cycles: A needs B needs A would make both impossible.
  const state = new Map();
  const visit = (id, path) => {
    if (state.get(id) === 'done') return;
    if (state.get(id) === 'open') { problems.push(`requirements go in a circle: ${[...path, id].join(' -> ')}`); return; }
    state.set(id, 'open');
    for (const r of ids.get(id)?.requires ?? []) if (ids.has(r)) visit(r, [...path, id]);
    state.set(id, 'done');
  };
  for (const id of ids.keys()) visit(id, []);
  return [...new Set(problems)];
}

/** One-line summary for the converter's output: counts and the flat-XP level estimate. */
export function summary(data, questsPerLevel = 10) {
  const by = (f) => data.quests.reduce((m, q) => ({ ...m, [f(q)]: (m[f(q)] ?? 0) + 1 }), {});
  const kinds = by((q) => q.kind);
  const proofs = by((q) => q.proof);
  const quests = kinds.quest ?? 0;
  return `${quests} quests, ${kinds.achievement ?? 0} achievements in ${data.chains.length} chains; ` +
    `proof: ${proofs.state ?? 0} state, ${proofs.live ?? 0} live, ${proofs.self ?? 0} self; ` +
    `about ${Math.floor(quests / questsPerLevel)} mod levels at ${questsPerLevel} quests a level`;
}
