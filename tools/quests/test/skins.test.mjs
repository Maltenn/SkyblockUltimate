import { test } from 'node:test';
import assert from 'node:assert/strict';
import { execFileSync, spawnSync } from 'node:child_process';
import { mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { convert, parseTable } from '../lib.mjs';
import { ROOT, loadIslands, loadNpcRefs } from '../cli-common.mjs';
import { Looks, checkSkins, dataset, questRefs } from '../skins.mjs';

const A = 'ab'.repeat(32);
const B = 'cd'.repeat(32);
const look = (name, more = {}) => ({ type: 'entity_look', fact: { name, type: 'minecraft:player', boss: false, skin: A, slim: false, worn: [], ...more } });
const template = () => parseTable(readFileSync(join(ROOT, 'docs/progression/quest-template.csv'), 'utf8'));

test('looks are keyed by the ref the quests use, with ids only', () => {
  const looks = new Looks();
  looks.add(look('Tia the Fairy', { slim: true }));
  looks.add(look('Revenant Horror', {
    type: 'minecraft:zombie', boss: true, skin: undefined, head: B,
    worn: [{ slot: 'chest', item: 'minecraft:diamond_chestplate' }, { slot: 'legs', item: 'minecraft:leather_leggings', color: 'ff00aa' },
      { slot: 'saddle', item: 'minecraft:saddle' }, { slot: 'feet', item: 'https://example.invalid/x.png' }],
  }));
  assert.deepEqual(looks.result(), {
    tia_the_fairy: { name: 'Tia the Fairy', entity: 'minecraft:player', texture: A, slim: true },
    revenant_horror: {
      name: 'Revenant Horror', entity: 'minecraft:zombie', boss: true, head: B,
      equipment: { chest: { item: 'minecraft:diamond_chestplate' }, legs: { item: 'minecraft:leather_leggings', color: 'ff00aa' } },
    },
  });
  assert.deepEqual(checkSkins(dataset(looks.result())), []);
});

test('the fullest look wins, the newest of equals, and the Rift version only without another', () => {
  const looks = new Looks();
  const boss = (n, skin) => look('The Watcher', { skin, worn: ['head', 'chest'].slice(0, n).map((slot) => ({ slot, item: 'minecraft:stone' })) });
  looks.add(boss(2, A)); looks.add(boss(1, B));
  assert.equal(looks.result().the_watcher.texture, A);
  looks.add(boss(2, B));
  assert.equal(looks.result().the_watcher.texture, B);
  looks.add({ type: 'location', fact: { mode: 'rift' } });
  looks.add(boss(2, A));
  looks.add(look('Shy Guy'));
  assert.equal(looks.result().the_watcher.texture, B);
  assert.ok(looks.result().shy_guy);
});

test('one unknown word on a player model is left for a person to check', () => {
  const looks = new Looks({ known: new Set(['mort']), allow: ['Kat'] });
  for (const n of ['Mort', 'Kat', 'Some_Name12']) looks.add(look(n));
  looks.add(look('Livid', { boss: true }));
  looks.add(look('Bonzo', { skin: undefined })); // nothing to draw
  assert.deepEqual(Object.keys(looks.result()).sort(), ['kat', 'livid', 'mort']);
  assert.deepEqual([...looks.held], ['Some_Name12']);
});

test('a broken data set is reported', () => {
  const problems = checkSkins({ schema: 1, skins: { a: { name: 'B', entity: 'zombie', texture: 'x.png', image: '' } } });
  assert.equal(problems.length, 4);
  assert.deepEqual(checkSkins({ schema: 2 }), ['schema must be 1']);
});

test('the converter warns once per NPC or boss without a skin', () => {
  const run = (skins) => convert(template(), { islands: loadIslands(), skins }).warnings.filter((w) => w.startsWith('no skin yet'));
  const all = run({ npcs: new Set(), captured: new Set() });
  const refs = questRefs(convert(template(), { islands: loadIslands() }).data);
  assert.equal(all.length, refs.size);
  assert.match(all.find((w) => w.includes('tia_the_fairy')), /npc "Tia the Fairy".*, .*:/);
  // The mod's own table covers NPCs, never a boss of the same name.
  assert.ok(run({ npcs: new Set(refs.keys()), captured: new Set() }).every((w) => w.includes('for boss')));
  assert.deepEqual(run({ npcs: new Set(), captured: new Set(refs.keys()) }), []);
  assert.ok(loadNpcRefs().has('tia_the_fairy'));
});

test('from recordings to a data set the converter accepts', () => {
  const dir = mkdtempSync(join(tmpdir(), 'sbu-skins-'));
  try {
    const at = (f) => join(dir, f);
    writeFileSync(at('one.jsonl'), [look('Revenant Horror', { type: 'minecraft:zombie', boss: true, skin: undefined }), look('Somebody Else')]
      .map((l) => JSON.stringify({ tick: 1, ...l })).join('\n') + '\n{"tick":2,"type":"entity_look","fa');
    const tool = (...args) => execFileSync('node', [join(ROOT, 'tools/quests', args[0]), ...args.slice(1)], { encoding: 'utf8', stdio: 'pipe' });
    tool('skins.mjs', '--quests', join(ROOT, 'docs/progression/quests.example.json'), '--out', at('skins.json'), dir);
    writeFileSync(at('two.jsonl'), JSON.stringify(look('Bonzo', { boss: true })));
    tool('skins.mjs', '--out', at('skins.json'), at('two.jsonl')); // adds to the file
    assert.deepEqual(Object.keys(JSON.parse(readFileSync(at('skins.json'), 'utf8')).skins), ['bonzo', 'revenant_horror']);
    // A recording made in the Rift alone does not replace the usual look.
    writeFileSync(at('rift.jsonl'), [{ type: 'location', fact: { mode: 'rift' } }, look('Bonzo', { boss: true, skin: B }),
      look('Shy Guy')].map((l) => JSON.stringify(l)).join('\n'));
    tool('skins.mjs', '--out', at('skins.json'), at('rift.jsonl'));
    const { skins } = JSON.parse(readFileSync(at('skins.json'), 'utf8'));
    assert.equal(skins.bonzo.texture, A);
    assert.ok(skins.shy_guy);
    const r = spawnSync('node', [join(ROOT, 'tools/quests/convert.mjs'), '--skins', at('skins.json'), join(ROOT, 'docs/progression/quest-template.csv')], { encoding: 'utf8' });
    assert.equal(r.status, 0, r.stderr);
    assert.ok(!r.stderr.includes('revenant_horror') && r.stderr.includes('(arachne)'), r.stderr);
  } finally {
    rmSync(dir, { recursive: true });
  }
});
