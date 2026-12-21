'use strict';
/* A stand-in for the Hub village, one block per unit, at the souls' real coordinates.
   The buildings are ours: only the soul positions come from the wiki. */
const World = (() => {
  const X0 = -72, Y0 = 48, Z0 = -100, W = 160, H = 72, D = 132;
  const B = new Uint8Array(W * H * D);
  const at = (x, y, z) => (y - Y0) * W * D + (z - Z0) * W + (x - X0);
  const inside = (x, y, z) => x >= X0 && x < X0 + W && y >= Y0 && y < Y0 + H && z >= Z0 && z < Z0 + D;
  const get = (x, y, z) => inside(x, y, z) ? B[at(x, y, z)] : 0;
  const set = (x, y, z, b) => { if (inside(x, y, z)) B[at(x, y, z)] = b; };

  // name: [side colour, texture tile, top colour, light it gives]
  const TILE = { noise: 0, plank: 1, brick: 2, log: 3, leaf: 4, wool: 5, tile: 6, glow: 7 };
  const KIND = {
    air: null,
    grass: ['#6f8f45', 'noise', '#7fb24c'], dirt: ['#86603f', 'noise'], stone: ['#83858f', 'noise'], deep: ['#5d5f70', 'noise'],
    path: ['#b39a6b', 'noise', '#c7ae7d'], cobble: ['#8d8f97', 'brick'], brick: ['#a8604d', 'brick'], pale: ['#d9d2bf', 'brick'],
    plank: ['#b98d55', 'plank'], dark: ['#6a4a2e', 'plank'], log: ['#6d5133', 'log'], birch: ['#d8cba4', 'plank'],
    leaf: ['#4f8a3a', 'leaf'], leaf2: ['#7fa03c', 'leaf'], plaster: ['#e7dcc3', 'wool'],
    red: ['#c0483f', 'wool'], white: ['#ecebe6', 'wool'], blue: ['#4c6fc4', 'wool'], gold: ['#e3b23c', 'wool'],
    roofR: ['#a9483a', 'tile'], roofB: ['#4a5f94', 'tile'], roofG: ['#3f7f73', 'tile'],
    marble: ['#e9e6dc', 'noise'], sponge: ['#d5cf50', 'noise'], water: ['#3f77d8', 'wool'], glass: ['#ffdf94', 'glow', '#ffdf94', 11],
    lamp: ['#ffd98a', 'glow', '#ffd98a', 15], fire: ['#ff9a3c', 'glow', '#ff9a3c', 14], iron: ['#5a5d69', 'noise'],
  };
  const NAMES = Object.keys(KIND), ID = Object.fromEntries(NAMES.map((n, i) => [n, i]));
  const box = (x0, y0, z0, x1, y1, z1, n) => { for (let y = y0; y <= y1; y++) for (let z = z0; z <= z1; z++) for (let x = x0; x <= x1; x++) set(x, y, z, ID[n]); };
  const clear = (x0, y0, z0, x1, y1, z1) => box(x0, y0, z0, x1, y1, z1, 'air');
  const walls = (x0, y0, z0, x1, y1, z1, n) => { box(x0, y0, z0, x1, y1, z0, n); box(x0, y0, z1, x1, y1, z1, n); box(x0, y0, z0, x0, y1, z1, n); box(x1, y0, z0, x1, y1, z1, n); };
  let seed = 7; const rnd = () => (seed = seed * 16807 % 2147483647) / 2147483647;
  const wave = (x, z) => Math.sin(x * .11 + 1) * 3 + Math.sin(z * .13) * 3 + Math.sin((x + z) * .23) * 1.6;

  // Steps along x: the first one stands on `feet`, each next one a block higher. Clears the headroom.
  const stairs = (x, feet, dir, n, z0, z1, mat) => {
    for (let i = 0; i < n; i++) { clear(x + dir * i, feet + i, z0, x + dir * i, feet + i + 3, z1); box(x + dir * i, feet + i - 1, z0, x + dir * i, feet + i - 1, z1, mat); }
  };
  const roof = (x0, z0, x1, z1, y, mat) => { // gable along x
    const half = Math.ceil((z1 - z0) / 2);
    for (let i = 0; i <= half; i++) { box(x0, y + i, z0 + i, x1, y + i, z0 + i, mat); box(x0, y + i, z1 - i, x1, y + i, z1 - i, mat); if (z0 + i < z1 - i) { box(x0 + 1, y + i, z0 + i + 1, x0 + 1, y + i, z1 - i - 1, 'plaster'); box(x1 - 1, y + i, z0 + i + 1, x1 - 1, y + i, z1 - i - 1, 'plaster'); } }
  };
  const house = (x0, z0, w, d, h, wall, top, door) => {
    const x1 = x0 + w - 1, z1 = z0 + d - 1;
    box(x0, 70, z0, x1, 70 + h, z1, wall); clear(x0 + 1, 71, z0 + 1, x1 - 1, 70 + h, z1 - 1);
    box(x0, 70, z0, x1, 70, z1, 'cobble');
    for (const [x, z] of [[x0, z0], [x1, z0], [x0, z1], [x1, z1]]) box(x, 70, z, x, 70 + h, z, 'log');
    for (let fl = 72; fl < 70 + h - 1; fl += 4) {
      for (let x = x0 + 2; x < x1 - 1; x += 3) { box(x, fl, z0, x + (w > 8 ? 1 : 0), fl + 1, z0, 'glass'); box(x, fl, z1, x + (w > 8 ? 1 : 0), fl + 1, z1, 'glass'); }
      for (let z = z0 + 2; z < z1 - 1; z += 3) { box(x0, fl, z, x0, fl + 1, z, 'glass'); box(x1, fl, z, x1, fl + 1, z, 'glass'); }
      if (fl > 72) { box(x0, fl - 2, z0, x1, fl - 2, z0, 'dark'); box(x0, fl - 2, z1, x1, fl - 2, z1, 'dark'); }
    }
    roof(x0 - 1, z0 - 1, x1 + 1, z1 + 1, 71 + h, top);
    const m = x0 + (w >> 1), dz = door > 0 ? z1 : z0; box(m, 70, dz, m, 72, dz, 'dark');
  };
  const tree = (x, z, h, l) => {
    box(x, 70, z, x, 70 + h, z, 'log');
    for (let y = -2; y <= 2; y++) for (let a = -3; a <= 3; a++) for (let b = -3; b <= 3; b++) if (a * a + b * b + y * y * 1.8 < 9.5 - rnd() * 2.4 && !get(x + a, 70 + h + y, z + b)) set(x + a, 70 + h + y, z + b, ID[l]);
  };
  const lampPost = (x, z) => { box(x, 70, z, x, 72, z, 'log'); set(x, 73, z, ID.lamp); };

  // --- ground: a floating island with a rocky underside
  const edge = (x, z) => 1 - Math.max(Math.abs((x - 6) / 74), Math.abs((z + 36) / 60)) + wave(x, z) * .012;
  for (let z = Z0; z < Z0 + D; z++) for (let x = X0; x < X0 + W; x++) {
    const e = edge(x, z); if (e < .02) continue;
    const deep = Math.min(21, 3 + e * 60 + wave(z, x));
    for (let y = 69; y > 69 - deep && y >= Y0; y--) set(x, y, z, y === 69 ? ID.grass : y > 66 ? ID.dirt : y > 58 ? ID.stone : ID.deep);
  }
  const road = (x0, z0, x1, z1, r) => {
    const n = Math.ceil(Math.hypot(x1 - x0, z1 - z0));
    for (let i = 0; i <= n; i++) { const x = x0 + (x1 - x0) * i / n, z = z0 + (z1 - z0) * i / n;
      for (let a = -r; a <= r; a++) for (let b = -r; b <= r; b++) if (a * a + b * b <= r * r + 1 - rnd() && get(Math.round(x + a), 69, Math.round(z + b)) === ID.grass) set(Math.round(x + a), 69, Math.round(z + b), ID.path); }
  };
  road(66, -28, 47, -33, 2); road(25, -34, 19, -9, 2); road(19, -8, -25, -6, 2); road(-22, -8, -22, -26, 2); road(-22, -26, -34, -25, 2); road(-22, -26, 24, -30, 2); road(0, -7, 2, -28, 2); road(3, -30, 6, -56, 2);

  // --- souls 3 and 2: a sunken passage under the shop's deck
  box(24, 60, -39, 48, 65, -30, 'cobble'); clear(29, 66, -38, 43, 69, -31);
  walls(28, 66, -39, 44, 69, -30, 'cobble'); clear(28, 66, -37, 28, 69, -32); clear(44, 66, -37, 44, 69, -32);
  box(28, 69, -39, 44, 69, -30, 'plank');
  stairs(44, 67, 1, 3, -37, -32, 'cobble'); stairs(28, 67, -1, 3, -37, -32, 'cobble');
  for (const x of [32, 40]) { box(x, 66, -38, x, 68, -38, 'log'); box(x, 66, -31, x, 68, -31, 'log'); }
  set(34, 68, -38, ID.lamp); set(42, 68, -31, ID.lamp);
  for (let x = 28; x <= 44; x += 4) { box(x, 70, -30, x, 71, -30, 'log'); }
  box(28, 71, -30, 44, 71, -30, 'dark');
  house(29, -52, 15, 12, 9, 'plaster', 'roofR', 1);
  for (let x = 30; x <= 42; x++) for (let i = 0; i < 3; i++) set(x, 74 - i, -40 + i + 1, x % 2 ? ID.red : ID.white);

  // --- soul 1: the well
  walls(16, 66, -5, 20, 70, -1, 'cobble'); clear(17, 68, -4, 19, 70, -2); box(17, 67, -4, 19, 67, -2, 'water'); clear(17, 70, -5, 19, 70, -5); set(17, 68, -4, ID.cobble); set(17, 69, -5, ID.cobble);
  for (const [x, z] of [[16, -5], [20, -5], [16, -1], [20, -1]]) box(x, 71, z, x, 73, z, 'log');
  box(15, 74, -6, 21, 74, 0, 'roofB'); box(16, 75, -5, 20, 75, -1, 'roofB'); box(17, 76, -4, 19, 76, -2, 'roofB');

  // --- soul 4: the auction hall and its cellar
  walls(-49, 70, -17, -26, 77, 0, 'pale'); box(-50, 78, -18, -25, 78, 1, 'dark'); roof(-50, -18, -25, 1, 79, 'roofG');
  box(-49, 69, -17, -26, 69, 0, 'plank'); clear(-26, 70, -8, -26, 73, -6);
  for (let z = -15; z <= -2; z += 4) if (z < -10 || z > -4) box(-26, 72, z, -26, 74, z + 1, 'glass');
  for (let x = -46; x <= -30; x += 5) { box(x, 72, 0, x + 1, 74, 0, 'glass'); box(x, 72, -17, x + 1, 74, -17, 'glass'); }
  box(-50, 53, -17, -37, 62, -2, 'cobble'); clear(-48, 56, -15, -40, 60, -4);
  for (let i = 0; i < 14; i++) { const x = -27 - i, f = 69 - i; clear(x, f, -8, x, f + 3, -6); box(x, f - 1, -8, x, f - 1, -6, 'dark'); if (i % 4 === 2) set(x, f + 2, -9, ID.lamp); }
  clear(-39, 56, -12, -39, 58, -10); box(-38, 55, -13, -38, 59, -9, 'brick'); set(-39, 56, -12, ID.fire); set(-39, 56, -10, ID.fire); set(-48, 59, -13, ID.lamp); set(-44, 59, -4, ID.lamp);
  box(-47, 56, -14, -45, 56, -13, 'plank'); box(-39, 59, -13, -39, 60, -9, 'brick');

  // --- soul 6: the bank, two floors up
  walls(-43, 70, -47, -24, 92, -28, 'marble'); box(-43, 69, -47, -24, 69, -28, 'pale'); box(-42, 77, -46, -25, 77, -29, 'birch'); box(-42, 85, -46, -25, 85, -29, 'birch');
  box(-44, 93, -48, -23, 93, -27, 'pale'); box(-43, 94, -47, -24, 94, -28, 'marble'); box(-41, 95, -45, -26, 95, -30, 'gold');
  for (let x = -43; x <= -23; x += 4) box(x, 70, -26, x, 84, -26, 'marble');
  box(-44, 85, -27, -23, 86, -25, 'pale'); box(-43, 69, -27, -24, 69, -25, 'pale');
  clear(-35, 70, -28, -33, 74, -28);
  for (const y of [72, 80, 88]) for (let x = -41; x <= -27; x += 4) { if (y !== 72 || x < -38 || x > -31) box(x, y, -28, x + 1, y + 2, -28, 'glass'); box(x, y, -47, x + 1, y + 2, -47, 'glass'); }
  for (const y of [80, 88]) for (let z = -44; z <= -31; z += 4) box(-43, y, z, -43, y + 2, z + 1, 'glass');
  stairs(-28, 71, -1, 8, -45, -44, 'dark'); stairs(-34, 79, 1, 8, -43, -42, 'dark');
  for (const [x, y, z] of [[-40, 76, -31], [-28, 76, -31], [-40, 84, -31], [-28, 84, -33], [-40, 91, -40], [-28, 91, -31]]) set(x, y, z, ID.lamp);
  clear(-24, 86, -38, -24, 89, -37);

  // --- soul 5: plank, gap, sponge crane
  box(-23, 85, -39, -21, 85, -36, 'plank');
  box(-17, 85, -57, -13, 85, -35, 'plank'); for (const x of [-17, -13]) box(x, 84, -57, x, 84, -35, 'dark');
  box(-16, 70, -47, -14, 84, -45, 'log'); for (let y = 72; y < 84; y += 4) box(-18, y, -46, -12, y, -46, 'dark');
  set(-15, 86, -52, ID.sponge); box(-15, 78, -37, -15, 84, -37, 'iron'); box(-16, 75, -38, -14, 77, -36, 'sponge');

  // --- soul 7: scaffold stairs, then a jump onto the balloon
  box(-20, 85, -59, -13, 85, -58, 'plank'); box(-20, 85, -61, -19, 85, -58, 'plank');
  stairs(-18, 87, 1, 7, -61, -60, 'plank'); box(-11, 92, -64, -9, 92, -60, 'plank'); stairs(-12, 94, -1, 7, -64, -63, 'plank');
  box(-21, 99, -68, -19, 99, -62, 'plank'); box(-21, 99, -68, -13, 99, -66, 'plank');
  for (const [x, z, y] of [[-21, -68, 98], [-21, -59, 84], [-9, -60, 91], [-9, -64, 91], [-13, -68, 98]]) box(x, 70, z, x, y, z, 'log');
  for (let y = 85; y <= 99; y++) for (let a = -8; a <= 8; a++) for (let b = -8; b <= 8; b++) {
    const r = Math.hypot(a, b, (y - 92) * 1.02); if (r <= 7.6 && (r > 6 || y > 97)) set(-15 + a, y, -76 + b, [ID.red, ID.white][Math.floor((Math.atan2(b, a) / Math.PI + 1) * 6) % 2]);
  }
  for (let a = -4; a <= 4; a++) for (let b = -4; b <= 4; b++) if (a * a + b * b <= 20) set(-15 + a, 99, -76 + b, a * a + b * b < 5 ? ID.gold : ID.red);
  set(-15, 100, -76, ID.gold);
  walls(-17, 78, -78, -13, 80, -74, 'plank'); box(-17, 77, -78, -13, 77, -74, 'dark'); for (const [x, z] of [[-17, -78], [-13, -78], [-17, -74], [-13, -74]]) box(x, 81, z, x, 85, z, 'dark');

  // --- soul 8: down over two awnings to Pet Care
  box(-7, 94, -78, -4, 94, -73, 'blue'); box(-6, 70, -76, -6, 93, -76, 'log'); box(-1, 90, -78, 2, 90, -72, 'red'); box(0, 70, -75, 0, 89, -75, 'log');
  box(4, 70, -78, 22, 86, -58, 'plaster'); clear(5, 71, -77, 21, 85, -59); box(4, 86, -79, 23, 86, -57, 'plank');
  for (let y = 74; y < 86; y += 6) { for (let x = 6; x < 20; x += 4) { box(x, y, -78, x + 1, y + 2, -78, 'glass'); box(x, y, -58, x + 1, y + 2, -58, 'glass'); } for (let z = -75; z < -60; z += 4) { box(4, y, z, 4, y + 2, z + 1, 'glass'); box(22, y, z, 22, y + 2, z + 1, 'glass'); } }
  for (const y of [70, 78]) for (const x of [4, 22]) for (const z of [-78, -58]) box(x, y, z, x, y + 8, z, 'log');
  box(12, 70, -58, 13, 72, -58, 'dark');
  walls(9, 87, -76, 22, 91, -59, 'plaster'); clear(9, 87, -72, 9, 91, -63); for (const z of [-73, -62]) box(9, 87, z, 9, 91, z, 'log');
  box(8, 92, -77, 23, 92, -58, 'dark'); roof(8, -77, 23, -58, 93, 'roofB'); box(13, 88, -76, 15, 89, -76, 'glass'); set(20, 90, -61, ID.lamp); set(20, 90, -74, ID.lamp);
  box(19, 87, -70, 20, 87, -68, 'white'); box(18, 87, -74, 20, 87, -73, 'plank');

  // --- the rest of the village
  house(50, -52, 11, 9, 8, 'brick', 'roofB', 1); house(52, -20, 10, 9, 8, 'plaster', 'roofG', -1); house(32, -20, 11, 9, 6, 'plaster', 'roofB', -1);
  house(-6, -22, 11, 8, 8, 'brick', 'roofR', 1); house(27, 4, 11, 9, 7, 'plaster', 'roofR', -1); house(-14, 4, 11, 9, 7, 'pale', 'roofB', -1); house(4, 6, 9, 8, 6, 'brick', 'roofG', -1);
  house(30, -76, 12, 10, 8, 'plaster', 'roofG', 1); house(48, -74, 11, 10, 7, 'pale', 'roofR', 1); house(-58, -40, 9, 11, 7, 'plaster', 'roofR', 1); house(-46, -66, 12, 9, 8, 'brick', 'roofG', 1);
  // market square: fountain and stalls
  for (let a = -4; a <= 4; a++) for (let b = -4; b <= 4; b++) { const r = Math.hypot(a, b); if (r < 4.4) { set(7 + a, 70, -38 + b, r > 3.3 ? ID.pale : ID.water); set(7 + a, 69, -38 + b, ID.pale); } }
  box(7, 70, -38, 7, 73, -38, 'marble'); set(7, 74, -38, ID.water);
  for (const [x, z, c] of [[-4, -36, 'red'], [-4, -44, 'blue'], [17, -44, 'gold'], [14, -18, 'red'], [8, -2, 'blue']]) {
    for (const [a, b] of [[0, 0], [4, 0], [0, 3], [4, 3]]) box(x + a, 70, z + b, x + a, 72, z + b, 'log');
    box(x + 1, 70, z, x + 3, 70, z, 'plank'); for (let a = -1; a <= 5; a++) box(x + a, 73, z - 1, x + a, 73, z + 4, a % 2 ? c : 'white');
  }
  for (const [x, z] of [[24, -26], [22, -14], [10, -10], [-12, -10], [-19, -14], [-19, -23], [-40, -20], [-29, -17], [1, -27], [48, -28], [14, -31], [9, -52], [0, -52], [57, -31]]) lampPost(x, z);
  for (const [x, z, h, l] of [[62, -40, 6, 'leaf'], [46, -8, 6, 'leaf'], [66, -14, 5, 'leaf2'], [22, 12, 6, 'leaf'], [-26, 8, 7, 'leaf'], [-56, -20, 6, 'leaf2'], [-54, -54, 7, 'leaf'], [-32, -72, 6, 'leaf'], [24, -66, 6, 'leaf2'], [44, -60, 6, 'leaf'], [64, -62, 6, 'leaf'], [-2, -62, 5, 'leaf2'], [-30, -56, 6, 'leaf'], [12, -86, 6, 'leaf'], [40, -88, 5, 'leaf'], [-38, -82, 6, 'leaf2'], [-54, 4, 6, 'leaf'], [-20, -88, 5, 'leaf'], [42, 10, 5, 'leaf2'], [58, -4, 6, 'leaf'], [26, -58, 5, 'leaf']]) if (get(x, 69, z) === ID.grass || get(x, 69, z) === ID.path) tree(x, z, h, l);

  // --- light: sky and lamps spread one step per block
  const sky = new Uint8Array(B.length), lamp = new Uint8Array(B.length);
  const spread = (L, q) => { const n = [1, -1, W, -W, W * D, -W * D]; for (let i = 0; i < q.length; i++) { const c = q[i], l = L[c] - 1; if (l < 1) continue; const x = c % W, y = Math.floor(c / (W * D)), z = Math.floor(c / W) % D;
    for (let k = 0; k < 6; k++) { if (k === 0 && x === W - 1 || k === 1 && !x || k === 2 && z === D - 1 || k === 3 && !z || k === 4 && y === H - 1 || k === 5 && !y) continue; const m = c + n[k]; if (!B[m] && L[m] < l) { L[m] = l; q.push(m); } } } };
  { const q = [], p = [];
    for (let z = 0; z < D; z++) for (let x = 0; x < W; x++) for (let y = H - 1; y >= 0; y--) { const c = y * W * D + z * W + x; if (B[c]) break; sky[c] = 15; q.push(c); }
    for (let c = 0; c < B.length; c++) { const k = B[c] && KIND[NAMES[B[c]]]; if (k && k[3]) { lamp[c] = k[3]; p.push(c); } }
    spread(sky, q); spread(lamp, p); }

  const solid = (x, y, z) => get(Math.floor(x), Math.floor(y), Math.floor(z)) > 0;

  // --- mesh: visible faces only, corner shading baked in
  function geometry(THREE) {
    const pos = [], col = [], uv = [], lit = [], idx = [];
    const F = [[[1, 0, 0], .74], [[-1, 0, 0], .74], [[0, 1, 0], 1], [[0, -1, 0], .5], [[0, 0, 1], .86], [[0, 0, -1], .64]];
    const C = NAMES.map(n => { const k = KIND[n]; if (!k) return null; const a = new THREE.Color(k[0]), b = new THREE.Color(k[2] || k[0]); return { a, b, t: TILE[k[1]], glow: !!k[3] }; });
    const L = (a, x, y, z) => inside(x, y, z) ? a[at(x, y, z)] : a === sky ? 15 : 0;
    for (let y = Y0; y < Y0 + H; y++) for (let z = Z0; z < Z0 + D; z++) for (let x = X0; x < X0 + W; x++) {
      const b = B[at(x, y, z)]; if (!b) continue; const k = C[b];
      const tone = .94 + ((x * 73 + y * 151 + z * 37) & 15) / 15 * .1;
      for (let f = 0; f < 6; f++) {
        const [n, shade] = F[f], nx = x + n[0], ny = y + n[1], nz = z + n[2]; if (get(nx, ny, nz)) continue;
        const u = n[1] ? [1, 0, 0] : n[0] ? [0, 0, 1] : [1, 0, 0], v = n[1] ? [0, 0, 1] : [0, 1, 0], c = f === 2 ? k.b : k.a, i0 = pos.length / 3, ao = [];
        for (const [p, q] of [[0, 0], [1, 0], [1, 1], [0, 1]]) {
          const su = p * 2 - 1, sv = q * 2 - 1, o = (i, j) => get(nx + u[0] * i + v[0] * j, ny + u[1] * i + v[1] * j, nz + u[2] * i + v[2] * j) ? 1 : 0;
          const s1 = o(su, 0), s2 = o(0, sv), s3 = s1 && s2 ? 1 : o(su, sv), a = 1 - (s1 + s2 + s3) * .14; ao.push(a);
          pos.push(x + (n[0] > 0 ? 1 : 0) + u[0] * p + v[0] * q, y + (n[1] > 0 ? 1 : 0) + u[1] * p + v[1] * q, z + (n[2] > 0 ? 1 : 0) + u[2] * p + v[2] * q);
          const g = k.glow ? 1 : shade * a * tone; col.push(c.r * g, c.g * g, c.b * g);
          uv.push((k.t + .03 + p * .94) / 8, .03 + q * .94);
          let S = 0, T = 0, m = 0; for (const [i, j] of [[0, 0], [su, 0], [0, sv], [su, sv]]) { const X = nx + u[0] * i + v[0] * j, Y = ny + u[1] * i + v[1] * j, Z = nz + u[2] * i + v[2] * j; if (get(X, Y, Z)) continue; S += L(sky, X, Y, Z); T += L(lamp, X, Y, Z); m++; }
          lit.push(k.glow ? 0 : S / m / 15, k.glow ? 1.25 : T / m / 15);
        }
        const flip = ao[0] + ao[2] < ao[1] + ao[3], cw = f === 0 || f === 2 || f === 5; // winding
        const t = flip ? [1, 2, 3, 1, 3, 0] : [0, 1, 2, 0, 2, 3]; if (cw) t.reverse(); for (const j of t) idx.push(i0 + j);
      }
    }
    const g = new THREE.BufferGeometry();
    g.setAttribute('position', new THREE.Float32BufferAttribute(pos, 3)); g.setAttribute('tint', new THREE.Float32BufferAttribute(col, 3));
    g.setAttribute('uv', new THREE.Float32BufferAttribute(uv, 2)); g.setAttribute('lit', new THREE.Float32BufferAttribute(lit, 2)); g.setIndex(idx);
    return g;
  }
  // 8 small grey tiles, drawn here so nothing is taken from a resource pack
  function atlas(THREE) {
    const c = document.createElement('canvas'); c.width = 128; c.height = 16; const g = c.getContext('2d'); let s = 3; const r = () => (s = s * 16807 % 2147483647) / 2147483647;
    const px = (t, x, y, v) => { v = Math.round(v * 255); g.fillStyle = `rgb(${v},${v},${v})`; g.fillRect(t * 16 + x, y, 1, 1); };
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const n = r(); px(0, x, y, .82 + n * .18); px(1, x, y, y % 4 === 3 ? .66 : (x === (y >> 2) * 5 % 16 ? .74 : .9 + n * .1));
      px(2, x, y, y % 5 === 4 || (x + (y / 5 | 0) * 5) % 10 === 0 ? .68 : .88 + n * .12); px(3, x, y, .7 + ((x * 7) % 5) / 5 * .22 + n * .08);
      px(4, x, y, n > .75 ? .58 : .78 + n * .28); px(5, x, y, .92 + n * .08); px(6, x, y, y % 4 === 3 ? .66 : (x + (y >> 2) * 3) % 6 === 0 ? .76 : .92 + n * .08);
      px(7, x, y, x % 8 === 0 || y % 8 === 0 ? .8 : .97 + n * .03);
    }
    const t = new THREE.CanvasTexture(c); t.magFilter = THREE.NearestFilter; t.minFilter = THREE.LinearFilter; t.generateMipmaps = false; return t;
  }
  return { get, solid, geometry, atlas };
})();
if (typeof module !== 'undefined') module.exports = World;
