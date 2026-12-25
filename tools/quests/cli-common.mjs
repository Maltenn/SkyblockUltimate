// Shared by the command-line tools: where the island list and the known skins are.
import { existsSync, readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';
import { slug } from './lib.mjs';

export const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');

/** Islands from the bundled copy of the data repository (data/datasets/islands). */
export function loadIslands(root = ROOT) {
  return JSON.parse(readFileSync(join(root, 'data', 'datasets', 'islands', 'v1', 'islands.json'), 'utf8')).islands;
}

/** Refs of the NPCs whose skin the mod knows by name (tools/npc-skins). */
export function loadNpcRefs(root = ROOT) {
  const path = join(root, 'core', 'src', 'main', 'resources', 'skyblockultimate', 'npc-skins.json');
  return new Set(Object.keys(JSON.parse(readFileSync(path, 'utf8')).npcs).map((n) => slug(n.replace(/@rift$/, ''))));
}

/** The captured skins (data/datasets/skins), or the file given; none before the first capture. */
export function loadSkins(path, root = ROOT) {
  const file = path ?? join(root, 'data', 'datasets', 'skins', 'v1', 'skins.json');
  return path || existsSync(file) ? JSON.parse(readFileSync(file, 'utf8')) : { schema: 1, skins: {} };
}
