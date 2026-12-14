#!/usr/bin/env node
// Converts Lucas's quest sheet (exported as CSV, or tab-separated text pasted from the sheet)
// into the "quests" data set, and checks it.
//
//   node tools/quests/convert.mjs <sheet.csv> [out.json]
//
// Without out.json it only checks and prints the summary. Exit code 1 when anything is wrong;
// warnings (guessed ids, generated quest ids) do not fail. See docs/progression/quest-sheet.md.
import { readFileSync, writeFileSync } from 'node:fs';
import { convert, parseTable, summary } from './lib.mjs';
import { loadIslands } from './cli-common.mjs';

const [input, output] = process.argv.slice(2);
if (!input) {
  console.error('usage: node tools/quests/convert.mjs <sheet.csv> [out.json]');
  process.exit(2);
}
const { data, problems, warnings } = convert(parseTable(readFileSync(input, 'utf8')), { islands: loadIslands() });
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
