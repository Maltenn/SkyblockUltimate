#!/usr/bin/env node
// Turns /sbu recordings into the "skins" data set: what the NPCs and bosses of the quests look like
// (issue #95, docs/progression/skins.md). Texture ids, entity types and item ids only, never pictures.
//
//   node tools/quests/skins.mjs [--quests quests.json] [--allow "Name"]... [--out skins.json] <recording.jsonl | folder> ...
//
// --quests keeps only who the quests name, and lists who is still missing. An existing --out file is
// updated: a new look replaces the old one. Without --out it only reports.
import { createReadStream, existsSync, readFileSync, readdirSync, statSync, writeFileSync } from 'node:fs';
import { createInterface } from 'node:readline';
import { join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { parseArgs } from 'node:util';
import { slug } from './lib.mjs';
import { loadNpcRefs } from './cli-common.mjs';

const HASH = /^[0-9a-f]{40,64}$/;
const ENTITY = /^minecraft:[a-z_]+$/;
const ITEM = /^(?:minecraft:[a-z0-9_/.-]+|[A-Za-z0-9_:;.-]+)$/;
const SLOTS = ['head', 'chest', 'legs', 'feet', 'mainhand', 'offhand'];
/** Bodies that wear a player skin: without one there is nothing to draw. */
const SKINNED = ['minecraft:player', 'minecraft:mannequin'];

/** One recorded look as it is stored. Anything that is not an id is left out. */
function entry(fact) {
  const out = { name: fact.name, entity: fact.type };
  if (fact.boss) out.boss = true;
  if (HASH.test(fact.skin ?? '')) { out.texture = fact.skin; if (fact.slim) out.slim = true; }
  if (HASH.test(fact.head ?? '')) out.head = fact.head;
  const equipment = {};
  for (const w of fact.worn ?? []) {
    if (!SLOTS.includes(w.slot) || !ITEM.test(w.item ?? '')) continue;
    equipment[w.slot] = { item: w.item, ...(/^[0-9a-f]{6}$/.test(w.color ?? '') ? { color: w.color } : {}) };
  }
  if (Object.keys(equipment).length) out.equipment = equipment;
  return out;
}

/** Collects looks fact by fact; `result()` gives the best look per ref. */
export class Looks {
  /**
   * @param known refs of NPCs and quest skins we know by name
   * @param allow names a person has checked
   */
  constructor({ known = new Set(), allow = [] } = {}) {
    this.known = known;
    this.allow = new Set(allow.map(slug));
    this.best = new Map();
    this.held = new Set();
    this.rift = false;
  }

  /** One line of a recording: {type, fact}. */
  add({ type, fact }) {
    if (type === 'location') this.rift = fact.mode === 'rift';
    if (type !== 'entity_look' || !ENTITY.test(fact.type ?? '')) return;
    const ref = slug(fact.name ?? '');
    if (!ref) return;
    const skinned = SKINNED.includes(fact.type);
    if (skinned && !HASH.test(fact.skin ?? '')) return;
    // One word on a player model that nobody knows may be the name of an account: a person decides.
    if (skinned && !fact.boss && /^\w{1,16}$/.test(fact.name) && !this.known.has(ref) && !this.allow.has(ref)) {
      this.held.add(fact.name);
      return;
    }
    const look = entry(fact);
    // Somebody who also has a Rift version keeps the usual one. Then the fullest look; the newest of equals.
    const score = (this.rift ? 0 : 100) + (look.head ? 1 : 0) + Object.keys(look.equipment ?? {}).length;
    if (score >= (this.best.get(ref)?.score ?? -1)) this.best.set(ref, { score, look });
  }

  result() {
    return Object.fromEntries([...this.best].map(([ref, b]) => [ref, b.look]));
  }

  /** Whether this look comes from the Rift alone: it never replaces one an earlier recording gave. */
  riftOnly(ref) {
    return (this.best.get(ref)?.score ?? 100) < 100;
  }
}

/** The npc and boss skins the quests name by ref: Map of ref to { type, name }. */
export function questRefs(quests) {
  const refs = new Map();
  for (const q of quests.quests ?? []) {
    if (['npc', 'boss'].includes(q.skin?.type) && q.skin.ref) refs.set(q.skin.ref, { type: q.skin.type, name: q.skin.name });
  }
  return refs;
}

/** The data set file: refs in order, so a new capture is a small diff. */
export function dataset(skins) {
  return { schema: 1, skins: Object.fromEntries(Object.entries(skins).sort(([a], [b]) => (a < b ? -1 : 1))) };
}

/** What is wrong with a skins data set. */
export function checkSkins(data) {
  if (data?.schema !== 1) return ['schema must be 1'];
  if (!data.skins || typeof data.skins !== 'object' || Array.isArray(data.skins)) return ['skins must be an object keyed by ref'];
  const problems = [];
  const allowed = ['name', 'entity', 'boss', 'texture', 'slim', 'head', 'equipment'];
  for (const [ref, s] of Object.entries(data.skins)) {
    const bad = (what) => problems.push(`skin ${ref}: ${what}`);
    if (!s || typeof s !== 'object') { bad('must be an object'); continue; }
    if (slug(s.name ?? '') !== ref) bad(`the ref of "${s.name}" is "${slug(s.name ?? '')}"`);
    if (!ENTITY.test(s.entity ?? '')) bad('entity must be a vanilla id like minecraft:zombie');
    if (SKINNED.includes(s.entity) && !s.texture) bad('a player-shaped body needs a texture');
    for (const f of ['texture', 'head']) if (s[f] !== undefined && !HASH.test(s[f])) bad(`${f} must be a texture id`);
    for (const f of Object.keys(s)) if (!allowed.includes(f)) bad(`unknown field ${f}`);
    for (const [slot, w] of Object.entries(s.equipment ?? {})) {
      if (!SLOTS.includes(slot) || !ITEM.test(w?.item ?? '')) bad(`equipment ${slot} is not an item id`);
    }
  }
  return problems;
}

function recordings(paths) {
  return paths.flatMap((p) => (statSync(p).isDirectory()
    ? readdirSync(p).filter((f) => f.endsWith('.jsonl')).sort().map((f) => join(p, f)) : [p]));
}

async function main() {
  const { values: o, positionals } = parseArgs({
    allowPositionals: true,
    options: { quests: { type: 'string' }, out: { type: 'string' }, allow: { type: 'string', multiple: true, default: [] } },
  });
  if (!positionals.length) {
    console.error('usage: node tools/quests/skins.mjs [--quests quests.json] [--allow "Name"]... [--out skins.json] <recording.jsonl | folder> ...');
    process.exit(2);
  }
  const wanted = o.quests ? questRefs(JSON.parse(readFileSync(o.quests, 'utf8'))) : null;
  const npcs = loadNpcRefs();
  const looks = new Looks({ known: new Set([...npcs, ...(wanted?.keys() ?? [])]), allow: o.allow });
  let unreadable = 0;
  for (const file of recordings(positionals)) {
    looks.rift = false;
    for await (const line of createInterface({ input: createReadStream(file, 'utf8'), crlfDelay: Infinity })) {
      if (!line.includes('"entity_look"') && !line.includes('"location"')) continue;
      try { looks.add(JSON.parse(line)); } catch { unreadable++; } // a game that crashed cuts the last line
    }
  }
  const old = o.out && existsSync(o.out) ? JSON.parse(readFileSync(o.out, 'utf8')) : dataset({});
  const found = Object.entries(looks.result()).filter(([ref]) => !wanted || wanted.has(ref));
  const data = dataset({ ...old.skins, ...Object.fromEntries(found.filter(([ref]) => !old.skins[ref] || !looks.riftOnly(ref))) });
  if (unreadable) console.warn(`${unreadable} unreadable line(s) skipped`);
  if (looks.held.size) console.warn(`left out, may be players' names (--allow "Name" after a look in the game): ${[...looks.held].sort().join(', ')}`);
  for (const [ref, q] of wanted ?? []) {
    if (!data.skins[ref] && !(q.type === 'npc' && npcs.has(ref))) console.warn(`still missing: ${q.type} ${q.name} (${ref})`);
  }
  const problems = checkSkins(data);
  for (const p of problems) console.error(`problem: ${p}`);
  if (problems.length) process.exit(1);
  console.log(`${found.length} look(s) in the recordings, ${Object.keys(data.skins).length} in the data set`);
  if (o.out) {
    writeFileSync(o.out, `${JSON.stringify(data, null, 2)}\n`);
    console.log(`wrote ${o.out}`);
  }
}

if (process.argv[1] === fileURLToPath(import.meta.url)) await main();
