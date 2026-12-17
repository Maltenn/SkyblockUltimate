import { test } from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { GOAL_IDS, GOALS } from '../goals.mjs';
import { check, convert, normalizeTarget, parseAmount, parseTable } from '../lib.mjs';
import { ROOT, loadIslands } from '../cli-common.mjs';
import { SCHEMA_FILE, schemaText } from '../schema.mjs';

const islands = loadIslands();
const read = (p) => readFileSync(join(ROOT, p), 'utf8');
const HEADER = 'id,kind,chain,step,title,text,goal,target,amount,requires,where,hint,guide,skin_type,skin,skip_on,notes';
const sheet = (...lines) => parseTable([HEADER, ...lines].join('\n'));

test('the template sheet converts without problems and matches the committed example data', () => {
  const { data, problems } = convert(parseTable(read('docs/progression/quest-template.csv')), { islands });
  assert.deepEqual(problems, []);
  assert.deepEqual(data, JSON.parse(read('docs/progression/quests.example.json')),
    'run: node tools/quests/convert.mjs docs/progression/quest-template.csv docs/progression/quests.example.json');
});

test('the template uses every goal type and has an achievement', () => {
  const { data } = convert(parseTable(read('docs/progression/quest-template.csv')), { islands });
  const used = new Set(data.quests.map((q) => q.goal.type));
  assert.deepEqual(GOAL_IDS.filter((g) => !used.has(g)), []);
  assert.ok(data.quests.some((q) => q.kind === 'achievement'));
});

test('the docs describe every goal type', () => {
  for (const doc of ['docs/progression/quest-sheet.md', 'docs/progression/provable-quests.md']) {
    const text = read(doc);
    for (const g of GOAL_IDS) assert.ok(text.includes(`\`${g}\``), `${doc} does not mention \`${g}\``);
  }
});

test('the committed JSON Schema is up to date', () => {
  // Line endings ignored: a Windows checkout (core.autocrlf) has CRLF.
  assert.equal(readFileSync(SCHEMA_FILE, 'utf8').replace(/\r\n/g, '\n'), schemaText(), 'run: node tools/quests/schema.mjs');
});

test('every goal has a proof class and a source', () => {
  for (const [id, g] of Object.entries(GOALS)) {
    assert.ok(['state', 'live', 'self'].includes(g.proof), id);
    assert.ok(g.source.length > 10, id);
  }
});

test('parses quoted CSV and tab-separated text pasted from a sheet', () => {
  assert.deepEqual(parseTable('a,b\r\n"x, y","say ""hi"""\n'), [['a', 'b'], ['x, y', 'say "hi"']]);
  assert.deepEqual(parseTable('﻿a\tb\nx, y\tz'), [['a', 'b'], ['x, y', 'z']]);
});

test('amounts accept separators, k/m suffixes and roman numerals', () => {
  assert.equal(parseAmount('1,000,000'), 1000000);
  assert.equal(parseAmount('100k'), 100000);
  assert.equal(parseAmount('1.5m'), 1500000);
  assert.equal(parseAmount('IX'), 9);
  assert.equal(parseAmount('XIV'), 14);
  assert.ok(Number.isNaN(parseAmount('lots')));
});

test('targets are normalised from what a person types', () => {
  assert.equal(normalizeTarget('skill', 'Farming').value, 'farming');
  assert.equal(normalizeTarget('slayer', 'Revenant Horror').value, 'zombie');
  assert.equal(normalizeTarget('floor', 'Floor 7').value, 'F7');
  assert.equal(normalizeTarget('floor', 'Master Mode Floor 3').value, 'M3');
  assert.equal(normalizeTarget('island', "spider's den", islands).value, 'spiders_den');
  assert.equal(normalizeTarget('island', 'Garden', islands).value, 'garden');
  const guessed = normalizeTarget('item', 'Enchanted Carrot');
  assert.equal(guessed.value, 'ENCHANTED_CARROT');
  assert.match(guessed.warning, /guessed/);
  assert.ok(normalizeTarget('skill', 'Cooking').error);
});

test('chain steps require the step before them; ids get the chain prefix', () => {
  const { data, problems, warnings } = convert(sheet(
    'a,,My Chain,1,First,Do it.,skyblock_level,,1,,,,,none,,,',
    ',,My Chain,2,Second one,Do it.,fairy_souls,,5,,,,,none,,,',
  ), { islands });
  assert.deepEqual(problems, []);
  assert.equal(data.quests[0].id, 'my_chain.a');
  assert.equal(data.quests[1].id, 'my_chain.second_one');
  assert.deepEqual(data.quests[1].requires, ['my_chain.a']);
  assert.match(warnings.join('\n'), /no id; using my_chain.second_one/);
});

test('reports mistakes by row, with the reason', () => {
  const { problems } = convert(sheet(
    'a,,C,1,Title,Text.,reach_level,,1,,,,,none,,,',
    'b,,C,2,Title,Text.,skill_level,Cooking,5,,,,,none,,,',
    'c,,C,3,Title,Text.,skill_level,Farming,lots,,,,,none,,,',
    'd,,C,4,Title,Text.,manual,,,c.missing,Atlantis,,http://example.com,npc,,,',
    'e,,C,5,Title,Text.,manual,,,,,,,none,,hardcore,',
  ), { islands });
  const all = problems.join('\n');
  assert.match(all, /row 2 .*goal "reach_level" is not a goal type/);
  assert.match(all, /row 3 .*"Cooking" is not a skill/);
  assert.match(all, /row 4 .*amount "lots"/);
  assert.match(all, /row 5 .*"Atlantis" is not an island/);
  assert.match(all, /row 5 .*https/);
  assert.match(all, /row 5 .*skin_type npc needs a skin/);
  assert.match(all, /row 6 .*skip_on "hardcore"/);
});

test('refuses a sheet without its required columns', () => {
  const { problems } = convert(parseTable('title,goal\nX,manual'), { islands });
  assert.match(problems.join('\n'), /missing column "chain"/);
});

test('finds unknown prerequisites, circles and duplicate steps', () => {
  const base = { kind: 'quest', chain: 'c', title: 'T', text: 'T.', goal: { type: 'manual' }, proof: 'self', skin: { type: 'none' } };
  const problems = check({
    schema: 1,
    chains: [{ id: 'c', title: 'C' }],
    quests: [
      { ...base, id: 'c.a', step: 1, requires: ['c.b'] },
      { ...base, id: 'c.b', step: 2, requires: ['c.a'] },
      { ...base, id: 'c.d', step: 2, requires: ['c.nope'] },
    ],
  }, { islands });
  const all = problems.join('\n');
  assert.match(all, /circle/);
  assert.match(all, /requires c.nope, which does not exist/);
  assert.match(all, /step 2 of c is also c.b/);
});

test('the data check refuses targets that are not in stored form', () => {
  const problems = check({
    schema: 1,
    chains: [{ id: 'c', title: 'C' }],
    quests: [{ id: 'c.a', kind: 'quest', chain: 'c', step: 1, title: 'T', text: 'T.', goal: { type: 'skill_level', target: 'Farming', amount: 5 }, proof: 'live', skin: { type: 'none' } }],
  }, { islands });
  const all = problems.join('\n');
  assert.match(all, /not in its stored form/);
  assert.match(all, /proof must be state/);
});
