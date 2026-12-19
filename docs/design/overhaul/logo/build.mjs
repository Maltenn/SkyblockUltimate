// Draws the placeholder "floating island" mark from blocks on a 2:1 grid.
// node build.mjs   writes mark.svg, mark-mono.svg, mark-16.svg and the option-*.svg variations
import { writeFileSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const INDIGO = {
  grass: ['#d6d2ff', '#a9a3ff', '#7069e6'],
  stone: ['#7c74ff', '#6a62ee', '#3b3499'],
  trunk: ['#3b3499', '#4d45bd', '#2b2673'],
  leaf: ['#d6d2ff', '#a9a3ff', '#7069e6'],
  water: ['#edeeff', '#edeeff', '#c9d6ff'],
};
const TEAL = { ...INDIGO, grass: ['#7ff0cf', '#3fc6a6', '#23907f'], leaf: ['#7ff0cf', '#3fc6a6', '#23907f'] };

/** How many blocks each column hangs down; 0 is open air. Rows run towards the left front. */
const ROCK = [
  [0, 0, 1, 1, 1, 0, 0],
  [0, 1, 2, 2, 1, 1, 0],
  [1, 2, 3, 4, 3, 1, 1],
  [1, 3, 5, 7, 5, 2, 1],
  [1, 2, 4, 5, 4, 3, 1],
  [0, 1, 3, 2, 2, 1, 0],
  [0, 0, 1, 1, 1, 0, 0],
];

function island(rock) {
  const blocks = new Map();
  const put = (x, y, z, kind) => blocks.set(`${x},${y},${z}`, { x, y, z, kind });
  rock.forEach((row, y) => row.forEach((depth, x) => {
    if (!depth) return;
    put(x, y, 0, 'grass');
    for (let z = 1; z <= depth; z++) put(x, y, -z, 'stone');
  }));
  return { blocks, put };
}

function tree(i, x, y, trunk) {
  for (let z = 1; z <= trunk; z++) i.put(x, y, z, 'trunk');
  for (let dx = -1; dx <= 1; dx++) for (let dy = -1; dy <= 1; dy++) i.put(x + dx, y + dy, trunk + 1, 'leaf');
  for (const [dx, dy] of [[0, 0], [1, 0], [-1, 0], [0, 1], [0, -1]]) i.put(x + dx, y + dy, trunk + 2, 'leaf');
}

function svg({ blocks }, palette, mono) {
  const u = (x, y, z) => [2 * (x - y), x + y - 2 * z];
  const faces = [];
  const has = (x, y, z) => blocks.has(`${x},${y},${z}`);
  for (const b of [...blocks.values()].sort((a, c) => a.x + a.y + a.z - c.x - c.y - c.z)) {
    const { x, y, z, kind } = b;
    const t = z + 1;
    const add = (side, pts) => faces.push({ fill: palette[kind][side], kind, side, pts: pts.map(p => u(...p)) });
    if (!has(x, y, t)) add(0, [[x, y, t], [x + 1, y, t], [x + 1, y + 1, t], [x, y + 1, t]]);
    if (!has(x, y + 1, z)) add(1, [[x, y + 1, t], [x + 1, y + 1, t], [x + 1, y + 1, z], [x, y + 1, z]]);
    if (!has(x + 1, y, z)) add(2, [[x + 1, y, t], [x + 1, y + 1, t], [x + 1, y + 1, z], [x + 1, y, z]]);
  }
  const all = faces.flatMap(f => f.pts);
  const xs = all.map(p => p[0]), ys = all.map(p => p[1]);
  const box = [Math.min(...xs), Math.min(...ys)], size = [Math.max(...xs) - box[0], Math.max(...ys) - box[1]];
  const path = (f, fill, width) => `<path fill="${fill}" stroke="${fill}" stroke-width="${width}" stroke-linejoin="round" d="M${f.pts.map(p => p.join(' ')).join('L')}Z"/>`;
  let body;
  if (mono) {
    // One ink: an open grass edge lifts the ground off the rock, an open rim lifts the tree off the ground.
    const leaf = faces.filter(f => f.kind === 'leaf'), rest = faces.filter(f => f.kind !== 'leaf');
    body = rest.map(f => path(f, f.kind === 'grass' && f.side ? '#fff' : '#000', 0.06)).join('')
      + leaf.map(f => path(f, '#fff', 1.2)).join('') + leaf.map(f => path(f, '#000', 0.06)).join('');
  } else body = faces.map(f => path(f, f.fill, 0.06)).join('');
  return `<svg xmlns="http://www.w3.org/2000/svg" viewBox="${box.join(' ')} ${size.join(' ')}" role="img" aria-label="Floating island mark">${body}</svg>\n`;
}

const bare = () => island(ROCK);
const withTree = (x = 2, y = 3) => { const i = bare(); tree(i, x, y, 2); return i; };
const withFall = () => {
  const i = withTree();
  for (const x of [4, 5, 6]) i.put(x, 3, 0, 'water');
  for (let z = 0; z <= 4; z++) i.put(7, 3, -z, 'water');
  return i;
};
const withShards = () => { const i = withTree(); i.put(1, 7, -4, 'stone'); i.put(7, 2, -5, 'stone'); return i; };
export const VARIANTS = {
  'a-island': [bare(), INDIGO],
  'b-tree': [withTree(), INDIGO],
  'c-tree-teal': [withTree(), TEAL],
  'd-waterfall': [withFall(), TEAL],
  'e-shards': [withShards(), TEAL],
};

/** The 16 px icon, placed by hand: a shrunk mark turns to mush at this size. */
const PIXELS = [
  '....GGGG........',
  '..GGGGGGGG......',
  '..ggGGGGdd......',
  '....ggdd........',
  '...GGTtGGGGG....',
  '.GGGGTtGGGGGGG..',
  'GGGGGGGGGGGGGGGG',
  'ggGGGGGGGGGGGGdd',
  'PgggGGGGGGGGdddp',
  'PPPgggGGGGdddppp',
  '.PPPPPggddppppp.',
  '...PPPPPpppp....',
  '....PPPPppp.....',
  '......PPpp......',
  '......PPp.......',
  '.......Pp.......',
];
const INK = { G: TEAL.grass[0], g: TEAL.grass[1], d: TEAL.grass[2], T: TEAL.trunk[1], t: TEAL.trunk[2], P: TEAL.stone[1], p: TEAL.stone[2] };
const pixels = () => `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 16 16" shape-rendering="crispEdges" role="img" aria-label="Floating island icon">`
  + PIXELS.flatMap((row, y) => [...row].map((c, x) => INK[c] ? `<path fill="${INK[c]}" d="M${x} ${y}h1v1h-1z"/>` : '')).join('') + '</svg>\n';

const save = (name, text) => writeFileSync(join(here, name), text);
save('mark.svg', svg(...VARIANTS['c-tree-teal']));
save('mark-mono.svg', svg(withTree(), INDIGO, true));
save('mark-16.svg', pixels());
for (const [name, [i, p]] of Object.entries(VARIANTS)) save(`option-${name}.svg`, svg(i, p));
