// Shared by the command-line tools: where the island list is.
import { readFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

export const ROOT = join(dirname(fileURLToPath(import.meta.url)), '..', '..');

/** Islands from the bundled copy of the data repository (data/datasets/islands). */
export function loadIslands(root = ROOT) {
  return JSON.parse(readFileSync(join(root, 'data', 'datasets', 'islands', 'v1', 'islands.json'), 'utf8')).islands;
}
