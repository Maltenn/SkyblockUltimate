#!/usr/bin/env node
// Converts Lucas's quest sheet (exported as CSV, or tab-separated text pasted from the sheet)
// into the "quests" data set, and checks it.
//
//   node tools/quests/convert.mjs [--skins skins.json] <sheet.csv> [out.json]
//
// Without out.json it only checks and prints the summary. Exit code 1 when anything is wrong;
// warnings (guessed ids, generated quest ids, an NPC or boss without a captured skin) do not fail. See docs/progression/quest-sheet.md.
import { readFileSync, writeFileSync } from 'node:fs';
import { parseArgs } from 'node:util';
import { convert, parseTable, summary } from './lib.mjs';
import { loadIslands, loadNpcRefs, loadSkins } from './cli-common.mjs';
import { checkSkins } from './skins.mjs';

const { values, positionals: [input, output] } = parseArgs({ allowPositionals: true, options: { skins: { type: 'string' } } });
if (!input) {
  console.error('usage: node tools/quests/convert.mjs [--skins skins.json] <sheet.csv> [out.json]');
  process.exit(2);
}
const skins = loadSkins(values.skins);
const broken = checkSkins(skins);
for (const p of broken) console.error(`problem in the skins data set: ${p}`);
if (broken.length) process.exit(1);
const { data, problems, warnings } = convert(parseTable(readFileSync(input, 'utf8')), {
  islands: loadIslands(),
  skins: { npcs: loadNpcRefs(), captured: new Set(Object.keys(skins.skins)) },
});
for (const w of warnings) console.warn(`warning: ${w}`);
for (const p of problems) console.error(`problem: ${p}`);
if (problems.length) {
  console.error(`${problems.length} problem(s); nothing written.`);
  process.exit(1);
}
console.log(summary(data));
if (output) {
  writeFileSync(output, `${JSON.stringify(data, null, 2)}\n`);
  console.log(`wrote ${output}`);
}
