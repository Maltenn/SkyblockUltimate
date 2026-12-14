#!/usr/bin/env node
// Checks quests data files (the converter's output, or the data repository's
// datasets/quests/v1/*.json): shape, goal targets, prerequisites, cycles, duplicate ids across files.
//
//   node tools/quests/validate.mjs <file.json> [more.json ...]
import { readFileSync } from 'node:fs';
import { check, summary } from './lib.mjs';
import { loadIslands } from './cli-common.mjs';

const files = process.argv.slice(2);
if (!files.length) {
  console.error('usage: node tools/quests/validate.mjs <file.json> [more.json ...]');
  process.exit(2);
}
// Several files form one data set, as in the data repository: check them merged.
const merged = { schema: 1, chains: [], quests: [] };
let bad = false;
for (const f of files) {
  const json = JSON.parse(readFileSync(f, 'utf8'));
  if (json.schema !== 1) { console.error(`${f}: schema must be 1`); bad = true; continue; }
  merged.chains.push(...(json.chains ?? []));
  merged.quests.push(...(json.quests ?? []));
}
const problems = check(merged, { islands: loadIslands() });
for (const p of problems) console.error(`problem: ${p}`);
if (bad || problems.length) process.exit(1);
console.log(`ok: ${summary(merged)}`);
