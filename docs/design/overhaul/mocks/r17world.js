/* Round 17: a small block world to put the designs in front of. A voxel ray caster with block light, smooth
   corners and fog, drawn from textures made here with seeded noise. No game art, no other mod's art.
   W17.render(name, w, h) gives { canvas, depth, project, ground, path, mark }. */
const W17 = (() => {
  const NX = 96, NY = 48, NZ = 112, idx = (x, y, z) => x + NX * (y + NY * z);
  const rng = s => () => (s = s * 16807 % 2147483647) / 2147483647;
  const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16));

  // ---- textures: 16 x 16, RGBA ------------------------------------------------------------------------
  let seed = 11;
  function tex(cols, f) { // cols: a palette, light to dark; f may repaint a texel (x, y, r) => colour, '' for a hole
    const r = rng(seed += 97), d = new Uint8Array(1024), g = Array.from({ length: 64 }, () => r());
    for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) {
      const n = g[(x >> 1) + 8 * (y >> 1)] * .45 + r() * .55; let c = cols[Math.min(cols.length - 1, n * cols.length | 0)];
      if (f) { const k = f(x, y, r, n); if (k !== undefined) c = k; }
      const o = (y * 16 + x) * 4; if (c === '') { d[o + 3] = 0; continue; } const p = hex(c); d[o] = p[0]; d[o + 1] = p[1]; d[o + 2] = p[2]; d[o + 3] = 255; }
    return d; }
  const brick = (cols, mortar, w = 8, h = 4) => tex(cols, (x, y, r, n) => { const row = y / h | 0, sx = (x + (row % 2) * (w >> 1)) % w; return y % h === h - 1 || sx === w - 1 ? mortar[n * mortar.length | 0] : y % h === 0 ? cols[0] : undefined; });
  const plank = (cols, dark) => tex(cols, (x, y, r, n) => y % 4 === 3 ? dark : (x + (y >> 2) * 7) % 16 === 5 ? dark : n > .8 ? cols[cols.length - 1] : undefined);
  const G = ['#78a94c', '#6f9f45', '#66963f', '#5e8c3a'], D = ['#8d6848', '#80603f', '#735538', '#664a30'], S = ['#8f9096', '#85868c', '#7a7b81', '#707177'];
  const T = {
    grass: tex(G), dirt: tex(D), grassSide: tex(D, (x, y, r, n) => y < 3 + (x * 7 % 5 > 2) ? G[n * 4 | 0] : undefined), stone: tex(S), cobble: tex(S, (x, y, r, n) => ((x * 5 + y * 3) % 11 < 2 || (x * 3 - y * 5 + 80) % 13 < 2) ? '#55565d' : undefined),
    path: tex(['#a58d55', '#9b834c', '#8f7845', '#846e3f']), sand: tex(['#e3d8a7', '#dbcf9c', '#d3c692', '#cbbd88']), water: tex(['#3f73d8', '#3b6ccc', '#3766c2', '#4a80e4']),
    plank: plank(['#b48f5b', '#aa8654', '#a07d4d', '#967346'], '#6d5230'), dplank: plank(['#6d4c33', '#65462f', '#5d402b', '#553a27'], '#38261a'), log: tex(['#6f5533', '#66502f', '#5a4529', '#4d3b23'], (x, y, r, n) => x % 4 === 3 ? '#43331e' : undefined), logTop: tex(['#b7955e', '#ab8a55', '#9f7f4d'], (x, y) => { const q = Math.max(Math.abs(x - 7.5), Math.abs(y - 7.5)) | 0; return q === 7 ? '#5a4529' : q % 2 ? '#94763f' : undefined; }),
    leaf: tex(['#5a9438', '#4c8330', '#407228', '#356221'], (x, y, r, n) => n < .2 ? '' : undefined), spruce: tex(['#3f6b45', '#365f3c', '#2d5233', '#25462b'], (x, y, r, n) => n < .16 ? '' : undefined), sleaf: tex(['#f4f8ff', '#ebf2fd', '#e0e9f8'], (x, y, r, n) => y > 9 + (x * 5 % 4) ? ['#3f6b45', '#365f3c', '#2d5233'][n * 3 | 0] : undefined),
    wheat: tex(['#e4c455', '#d3b145', '#bf9b38', '#a5832d'], (x, y, r, n) => (x % 4 === 3 || (y < 4 && n < .5)) ? '' : y > 10 ? '#8f8f36' : undefined), soil: tex(['#5c4027', '#523822', '#48301d'], (x, y) => y % 4 === 3 ? '#38250f' : undefined),
    snow: tex(['#fbfdff', '#f3f8ff', '#ebf2fd', '#f7fbff']), snowSide: tex(D, (x, y, r, n) => y < 4 + (x * 5 % 7 > 3) ? ['#f7fbff', '#e8f0fc'][n * 2 | 0] : undefined), ice: tex(['#a9c9f7', '#9dbff2', '#92b5ec', '#b9d5fb']), roof: brick(['#a8453f', '#9b3d39', '#8e3633'], ['#662423'], 8, 4), wool: tex(['#e8e8ee', '#dedee6', '#d4d4de']),
    window: tex(['#ffe39a', '#ffd97f', '#ffcf66'], (x, y) => x % 8 === 0 || y % 8 === 0 || x === 15 || y === 15 ? '#5d402b' : undefined), lamp: tex(['#fff0b8', '#ffe294', '#ffd471'], (x, y) => x < 1 || y < 1 || x > 14 || y > 14 ? '#6e5630' : undefined),
    sbrick: brick(['#8a8b90', '#7e7f85', '#74757b', '#6b6c72'], ['#4d4e54', '#45464c'], 16, 8), cbrick: tex(['#7f8086', '#75767c', '#6a6b71', '#606167'], (x, y, r, n) => y % 8 === 7 || (x + (y >> 3) * 8) % 16 === 15 || (x * 3 + y * 2) % 17 === 0 && n > .3 ? '#43444a' : undefined), mbrick: brick(['#7a8a68', '#74826a', '#6f7a68', '#5f6f4c'], ['#46503c', '#4d4e54'], 16, 8), tile: brick(['#5a5b66', '#53545f', '#4c4d58'], ['#383944'], 8, 8),
    wither: tex(['#1d1d24', '#17171d', '#121217', '#25252e'], (x, y) => x === 0 || y === 0 ? '#34343f' : x === 15 || y === 15 ? '#08080b' : undefined), blood: tex(['#a3252b', '#931f26', '#821a20'], (x, y) => x === 0 || y === 0 ? '#c2474b' : x === 15 || y === 15 ? '#5b1014' : undefined),
    deep: tex(['#4f4f58', '#474750', '#3f3f48', '#37373f']), amethyst: tex(['#cfa4ff', '#b583f5', '#9c68e4', '#e0c2ff']), jade: tex(['#8bf0b4', '#66dd98', '#4bc781', '#b2f8cf']), amber: tex(['#ffc266', '#f7ab44', '#e5932c', '#ffd896']),
    nether: tex(['#843a38', '#772f2f', '#692727', '#5b2021']), basalt: tex(['#5b5a66', '#51505c', '#474652', '#3d3c47']), lava: tex(['#ffc04a', '#ff9a2c', '#f57a1c', '#e8611a']), nylium: tex(['#a0302f', '#8f2628', '#7e2023', '#b13d38']), wart: tex(['#9c1f1f', '#8c1a1b', '#7b1517'], (x, y, r, n) => n < .1 ? '' : undefined), shroom: tex(['#ffd59a', '#ffc478', '#f7ae5a']),
    chest: tex(['#a9753a', '#9c6b34', '#8f612f'], (x, y) => y === 6 || y === 7 ? '#3f2a14' : x === 0 || x === 15 || y === 0 || y === 15 ? '#5b3d1c' : undefined), chestF: tex(['#a9753a', '#9c6b34', '#8f612f'], (x, y) => y > 4 && y < 10 && x > 6 && x < 9 ? '#d9dce6' : y === 6 || y === 7 ? '#3f2a14' : x === 0 || x === 15 || y === 0 || y === 15 ? '#5b3d1c' : undefined) };
  const holes = new Set(['leaf', 'spruce', 'sleaf', 'wheat', 'wart']);
  // id, [top, side, bottom], light given off
  const B = [null], ID = {}; const def = (n, t, s = t, b = s, e = 0) => { ID[n] = B.length; B.push({ t: T[t], s: T[s], b: T[b], e, hole: holes.has(s) || holes.has(t) }); };
  for (const n of ['stone', 'dirt', 'cobble', 'path', 'sand', 'plank', 'dplank', 'leaf', 'spruce', 'sleaf', 'soil', 'ice', 'roof', 'wool', 'sbrick', 'cbrick', 'mbrick', 'tile', 'wither', 'blood', 'deep', 'nether', 'basalt', 'nylium', 'wart', 'wheat', 'water']) def(n, n);
  def('grass', 'grass', 'grassSide', 'dirt'); def('snow', 'snow', 'snowSide', 'dirt'); def('snowb', 'snow'); def('log', 'logTop', 'log', 'logTop'); def('nyl', 'nylium', 'nether', 'nether'); def('window', 'plank', 'window', 'plank', 12);
  def('lamp', 'lamp', 'lamp', 'lamp', 15); def('lava', 'lava', 'lava', 'lava', 15); def('shroom', 'shroom', 'shroom', 'shroom', 13); def('amethyst', 'amethyst', 'amethyst', 'amethyst', 12); def('jade', 'jade', 'jade', 'jade', 12); def('amber', 'amber', 'amber', 'amber', 13); def('chest', 'chest', 'chestF', 'chest');

  // ---- the worlds ------------------------------------------------------------------------------------------
  const lattice = s => { const v = new Float32Array(65536), r = rng(s); for (let i = 0; i < 65536; i++) v[i] = r(); return (x, z) => { const xi = Math.floor(x), zi = Math.floor(z), fx = x - xi, fz = z - zi, sm = t => t * t * (3 - 2 * t), at = (a, b) => v[(a & 255) + 256 * (b & 255)], u = sm(fx), w = sm(fz); return (at(xi, zi) * (1 - u) + at(xi + 1, zi) * u) * (1 - w) + (at(xi, zi + 1) * (1 - u) + at(xi + 1, zi + 1) * u) * w; }; };
  function build(name) {
    const v = new Uint8Array(NX * NY * NZ), r = rng(4242), n1 = lattice(77), n2 = lattice(991), set = (x, y, z, b) => { if (x >= 0 && y >= 0 && z >= 0 && x < NX && y < NY && z < NZ) v[idx(x, y, z)] = b && ID[b] || 0; }, get = (x, y, z) => x < 0 || y < 0 || z < 0 || x >= NX || y >= NY || z >= NZ ? 0 : v[idx(x, y, z)];
    const box = (x0, y0, z0, x1, y1, z1, b) => { for (let z = z0; z <= z1; z++) for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) set(x, y, z, typeof b === 'function' ? b(x, y, z) : b); };
    const w = { v, get, top: (x, z) => { for (let y = NY - 1; y >= 0; y--) { const b = v[idx(x, y, z)]; if (b && !B[b].hole) return y + 1; } return 0; },
      floor: (x, z) => { let y = 0; while (y < NY - 2 && v[idx(x, y, z)]) y++; return y; } };
    const way = z => 47.5 + Math.sin((z - 4) / 10) * 6.5 * Math.min(1, z / 24);
    if (name === 'Field' || name === 'Snow') {
      const snow = name === 'Snow', H = (x, z) => { const far = Math.max(0, (z - 58) / 50), side = Math.max(0, Math.abs(x - 47) - 20) / 26; return Math.round(10 + n1(x / 13, z / 13) * 3 * (.35 + far) + far * far * 15 * n2(x / 17 + 9, 3) + side * side * 13 * n1(x / 9, z / 11) + (z > 30 && z < 58 ? 1 : 0)); };
      for (let z = 0; z < NZ; z++) for (let x = 0; x < NX; x++) { let h = H(x, z); const near = Math.abs(x + .5 - way(z)); if (near < 4 && z < 62) h = z > 30 ? 12 : 11;
        const pond = !snow && Math.hypot((x - 66) / 9, (z - 27) / 7) < 1; if (pond) h = 10;
        for (let y = 0; y < h; y++) set(x, y, z, y < h - 3 ? 'stone' : y < h - 1 ? 'dirt' : snow ? 'snow' : 'grass'); if (pond) set(x, 9, z, 'water'); else if (!snow && Math.hypot((x - 66) / 10.4, (z - 27) / 8.4) < 1) set(x, h - 1, z, 'sand');
        if (near < 1.3 && z < 56) set(x, h - 1, z, snow ? (r() > .5 ? 'cobble' : 'stone') : 'path'); }
      if (!snow) for (let z = 13; z < 29; z++) for (let x = 24; x < 38; x++) { const h = 11; for (let y = h; y < h + 5; y++) set(x, y, z, ''); set(x, h - 1, z, x % 7 === 3 ? 'water' : 'soil'); if (x % 7 !== 3) set(x, h, z, 'wheat'); }
      const tree = (x, z, big) => { const y = w.top(x, z); if (snow) { const t = 8 + (r() * 4 | 0); for (let k = 2; k < t; k++) { const q = k === t - 1 ? 0 : (t - k) % 2 ? Math.min(3, (t - k + 1) >> 1) : Math.max(1, ((t - k) >> 1) - 1); for (let a = -q; a <= q; a++) for (let b = -q; b <= q; b++) if (Math.abs(a) + Math.abs(b) <= q + 1) { set(x + a, y + k, z + b, 'spruce'); if (!get(x + a, y + k + 1, z + b) && Math.abs(a) + Math.abs(b) >= q - 1) set(x + a, y + k, z + b, 'sleaf'); } } for (let k = 0; k < t - 1; k++) set(x, y + k, z, 'log'); return; }
        const t = 4 + big; for (let k = t - 2; k < t + 2; k++) { const q = k < t ? 2 : 1; for (let a = -q; a <= q; a++) for (let b = -q; b <= q; b++) if (Math.abs(a) + Math.abs(b) < q * 2 || r() > .6) set(x + a, y + k, z + b, 'leaf'); } for (let k = 0; k < t; k++) set(x, y + k, z, 'log'); };
      for (const [x, z, b] of [[40, 34, 1], [57, 40, 2], [33, 42, 2], [27, 36, 1], [64, 46, 2], [72, 40, 1], [20, 30, 2], [78, 33, 1], [36, 60, 2], [61, 63, 2], [70, 60, 1], [25, 58, 2], [15, 44, 2], [82, 52, 2], [45, 70, 2], [54, 76, 1], [30, 74, 2], [74, 74, 2]]) tree(x, z, b);
      const house = (x, z, a, d, hh, wall) => { const y = 12; box(x, y - 3, z, x + a, y, z + d, 'cobble'); box(x, y + 1, z, x + a, y + hh, z + d, (i, j, k) => (i === x || i === x + a) && (k === z || k === z + d) ? 'log' : i === x || i === x + a || k === z || k === z + d ? wall : ''); for (let k = 0; k <= (a >> 1) + 1; k++) { box(x - 1 + k, y + hh + 1 + k, z - 1, x - 1 + k, y + hh + 1 + k, z + d + 1, snow ? 'snowb' : 'roof'); box(x + a + 1 - k, y + hh + 1 + k, z - 1, x + a + 1 - k, y + hh + 1 + k, z + d + 1, snow ? 'snowb' : 'roof'); if (k) box(x - 1 + k + 1, y + hh + k, z, x + a - k, y + hh + k, z, wall); }
        set(x + 2, y + 2, z, 'window'); set(x + a - 2, y + 2, z, 'window'); set(x + 2, y + 3, z, 'window'); set(x + a - 2, y + 3, z, 'window'); const m = x + (a >> 1); set(m, y + 1, z, 'dplank'); set(m, y + 2, z, 'dplank'); set(m - 1, y + 1, z - 1, 'lamp'); };
      house(43, 57, 8, 7, 4, snow ? 'dplank' : 'plank'); house(27, 50, 6, 6, 3, 'plank'); house(60, 53, 7, 6, 4, 'wool');
      if (!snow) { for (const [x, z, y, q] of [[22, 100, 33, 5], [70, 96, 36, 6], [50, 106, 39, 4]]) for (let a = -q; a <= q; a++) for (let b = -q; b <= q; b++) { const d = Math.hypot(a, b); if (d < q) { const t = (q - d) * 1.2 | 0; for (let k = 0; k <= t; k++) set(x + a, y - k, z + b, k ? 'stone' : 'grass'); } } }
      for (const z of [20, 38]) { const x = Math.round(way(z)) + 3, y = w.top(x, z); box(x, y, z, x, y + 1, z, 'log'); set(x, y + 2, z, 'lamp'); }
      Object.assign(w, { sky: 1, cam: [47.5, 12.62, 3.5], yaw: 0, pitch: -.1, fog: snow ? ['#d9e4f6', '#c2d2ec', 60] : ['#bcd3ff', '#76a3f6', 78], clouds: !snow, way, len: 55, end: [47.5, 14, 56.4] });
    } else if (name === 'Dungeon') {
      const br = () => { const q = r(); return q < .62 ? 'sbrick' : q < .84 ? 'cbrick' : 'mbrick'; };
      box(24, 0, 0, 71, 26, 46, br); box(28, 9, 2, 67, 21, 42, ''); box(28, 8, 2, 67, 8, 42, (x, y, z) => (x - 28) % 8 < 1 || (z - 2) % 8 < 1 ? 'sbrick' : 'tile'); box(43, 8, 2, 51, 8, 42, (x) => x === 43 || x === 51 ? 'sbrick' : br());
      for (const x of [34, 60]) for (const z of [10, 22, 34]) { box(x, 9, z, x + 1, 21, z + 1, 'sbrick'); box(x - 1, 9, z - 1, x + 2, 9, z + 2, 'cbrick'); box(x - 1, 20, z - 1, x + 2, 21, z + 2, 'cbrick'); set(x, 14, z - 1, 'lamp'); set(x + (x < 47 ? 2 : -1), 14, z, 'lamp'); }
      box(42, 9, 42, 52, 18, 46, br); box(45, 9, 42, 49, 14, 46, 'wither'); box(43, 9, 42, 44, 15, 42, 'cbrick'); box(50, 9, 42, 51, 15, 42, 'cbrick'); set(43, 13, 41, 'lamp'); set(51, 13, 41, 'lamp'); box(28, 9, 20, 28, 13, 24, 'blood'); box(67, 9, 14, 67, 13, 18, 'dplank');
      for (let i = 0; i < 46; i++) { const x = 29 + r() * 38 | 0, z = 5 + r() * 36 | 0; if (Math.abs(x - 47) > 6 && !get(x, 9, z)) { set(x, 9, z, r() > .5 ? 'cobble' : 'cbrick'); } } set(62, 9, 28, 'chest'); set(63, 9, 28, 'chest'); box(30, 9, 38, 33, 10, 41, 'cobble'); box(28, 21, 2, 67, 21, 42, (x, y, z) => x % 8 === 0 || z % 10 === 0 ? 'dplank' : '');
      Object.assign(w, { sky: 0, base: 10.5, cam: [47.5, 10.62, 3.5], yaw: 0, pitch: -.06, fog: ['#0c0d14', '#0c0d14', 95], way: z => 47.5 + Math.sin((z - 4) / 8) * 3.4 * Math.min(1, z / 14), len: 41, end: [47.5, 11.5, 41.6] });
    } else if (name === 'Cave') {
      for (let z = 0; z < NZ; z++) for (let y = 0; y < NY; y++) for (let x = 0; x < NX; x++) { const f = 8 + n1(x / 8, z / 8) * 5 * Math.min(1, Math.abs(x - way(z)) / 7), c = 23 + n2(x / 9, z / 9) * 10 - Math.abs(x - 47) * .12, wall = Math.abs(x - 47 + Math.sin(z / 14) * 5) > 21 + n1(z / 7, y / 6) * 9; if (y < f || y > c || wall || z > 88) set(x, y, z, n2(x / 5 + 40, (y + z) / 5) > .62 ? 'stone' : 'deep'); }
      for (let i = 0; i < 40; i++) { const x = 22 + r() * 52 | 0, z = 12 + r() * 72 | 0; if (Math.abs(x - way(z)) < 5) continue; const c = ['amethyst', 'jade', 'amber'][z / 24 % 3 | 0], up = r() > .35, y = w.top(x, z); let g = 0; for (let k = 0; k < NY; k++) if (!get(x, k, z)) { g = k; break; } let q = g; while (q < NY && !get(x, q, z)) q++; const hh = 2 + r() * 4 | 0; for (let k = 0; k < hh; k++) { const yy = up ? g + k : q - 1 - k; set(x, yy, z, c); if (k < hh - 2) { set(x + 1, yy, z, c); set(x, yy, z + 1, c); } } }
      for (let z = 9; z < 80; z += 11) for (const q of [-1, 1]) { const x = Math.round(way(z) + q * (4 + z % 3)), y = w.floor(x, z); if (z % 2) { set(x, y, z, 'log'); set(x, y + 1, z, 'lamp'); } }
      Object.assign(w, { sky: 0, base: 13, cam: [47.5, 10.6, 3.5], yaw: 0, pitch: -.02, fog: ['#0a0b16', '#0a0b16', 80], way, len: 60, end: null });
    } else { // Crimson
      for (let z = 0; z < NZ; z++) for (let x = 0; x < NX; x++) { const near = Math.abs(x + .5 - way(z)), h = Math.round(7 + n1(x / 10, z / 10) * 7 + Math.max(0, z - 60) / 50 * 18 * n2(x / 11, 5) + Math.max(0, Math.abs(x - 47) - 24) * .4), k = near < 3.2 && z < 60 ? 11 : h; for (let y = 0; y < Math.max(k, 9); y++) set(x, y, z, y >= k ? 'lava' : y === k - 1 && n2(x / 6, z / 6) > .45 ? 'nyl' : n1(x / 5, y / 5) > .6 ? 'basalt' : 'nether'); }
      for (const [x, z, t] of [[36, 26, 9], [60, 34, 11], [26, 44, 12], [68, 52, 10], [40, 56, 8], [75, 30, 9]]) { const y = w.top(x, z); box(x, y, z, x, y + t, z, 'dplank'); for (let k = 0; k < 4; k++) { const q = 3 - (k >> 1); for (let a = -q; a <= q; a++) for (let b = -q; b <= q; b++) if (Math.abs(a) + Math.abs(b) < q * 2) set(x + a, y + t - 1 + k, z + b, r() > .9 ? 'shroom' : 'wart'); } }
      Object.assign(w, { sky: .42, cam: [47.5, 12.62, 3.5], yaw: 0, pitch: -.08, fog: ['#5a1c1c', '#36100f', 62], way, len: 56, end: null });
    }
    // block light, spread like the game's: 15 at the lamp, one less each block
    const L = new Uint8Array(v.length), Q = []; for (let i = 0; i < v.length; i++) if (v[i] && B[v[i]].e) { L[i] = B[v[i]].e; Q.push(i); }
    for (let q = 0; q < Q.length; q++) { const i = Q[q], l = L[i] - 1; if (l < 1) continue; const x = i % NX, y = (i / NX | 0) % NY, z = i / (NX * NY) | 0; for (const [a, b, c] of [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]]) { const X = x + a, Y = y + b, Z = z + c; if (X < 0 || Y < 0 || Z < 0 || X >= NX || Y >= NY || Z >= NZ) continue; const j = idx(X, Y, Z); if ((!v[j] || B[v[j]].hole) && L[j] < l) { L[j] = l; Q.push(j); } } }
    const K = new Uint8Array(v.length); if (w.sky) for (let z = 0; z < NZ; z++) for (let x = 0; x < NX; x++) { let s = 15; for (let y = NY - 1; y >= 0; y--) { const b = v[idx(x, y, z)]; if (b) s = B[b].hole ? Math.max(0, s - 2) : 0; K[idx(x, y, z)] = s; } }
    if (w.sky) for (let p = 0; p < 6; p++) for (let i = NX * NY + NX + 1; i < v.length - NX * NY - NX - 1; i++) if (!v[i]) { const m = Math.max(K[i - 1], K[i + 1], K[i - NX * NY], K[i + NX * NY]) - 1; if (m > K[i]) K[i] = m; }
    w.L = L; w.K = K; w.clear = n1; return w;
  }

  const worlds = {}, shots = {}, FACES = [[[0, 0, 1], [0, 1, 0]], [[1, 0, 0], [0, 0, 1]], [[1, 0, 0], [0, 1, 0]]]; // u, v axes for x, y, z faces
  function* trace(name, W, H, coarse) { // yields between rows, so a sharp picture can be made without a stutter
    const key = [name, W, H, coarse].join(); if (shots[key]) return shots[key];
    const w = worlds[name] ||= build(name), { v, L, K, cam } = w, tan = Math.tan(35 * Math.PI / 180), asp = W / H, cw = Math.ceil(W / coarse), ch = Math.ceil(H / coarse), cy = Math.cos(w.yaw), sy = Math.sin(w.yaw), cp = Math.cos(w.pitch), sp = Math.sin(w.pitch);
    const F = [sy * cp, sp, cy * cp], R = [-cy, 0, sy], U = [-sy * sp, cp, -cy * sp].map(Number); // right-handed: +x is left of +z, so mirror
    const cv = Object.assign(document.createElement('canvas'), { width: cw, height: ch }), g = cv.getContext('2d'), im = g.createImageData(cw, ch), px = im.data, depth = new Float32Array(cw * ch), cache = new Map(), [f0, f1, far] = w.fog, fa = hex(f0), fb = hex(f1), warm = name === 'Cave' ? [1, 1, 1.04] : [1.04, .93, .74];
    const open = i => !v[i] || B[v[i]].hole;
    function corners(x, y, z, ax, sg) { // light at the four corners of a face, as the game smooths it
      const k = idx(x, y, z) * 6 + ax * 2 + (sg > 0 ? 1 : 0); let c = cache.get(k); if (c) return c; const p = [x, y, z]; p[ax] += sg; const [uu, vv] = FACES[ax]; c = new Float32Array(8);
      const at = (a, b) => { const X = p[0] + uu[0] * a + vv[0] * b, Y = p[1] + uu[1] * a + vv[1] * b, Z = p[2] + uu[2] * a + vv[2] * b; return X < 0 || Y < 0 || Z < 0 || X >= NX || Y >= NY || Z >= NZ ? -1 : idx(X, Y, Z); }, me = at(0, 0);
      for (let q = 0; q < 4; q++) { const a = q & 1 ? 1 : -1, b = q & 2 ? 1 : -1; let l = 0, s = 0, n = 0, o = 0; for (const j of [me, at(a, 0), at(0, b), at(a, b)]) { if (j < 0) { s += 15; n++; continue; } if (open(j)) { l += L[j]; s += K[j]; n++; } else o++; } const ao = [1, .8, .64, .5][Math.min(3, o)]; n = n || 1; c[q] = l / n / 15 * ao; c[q + 4] = s / n / 15 * ao; }
      cache.set(k, c); return c; }
    for (let j = 0; j < ch; j++) { if (j % 12 === 11) yield; for (let i = 0; i < cw; i++) {
      const a = (2 * (i + .5) / cw - 1) * tan * asp, b = (1 - 2 * (j + .5) / ch) * tan, dx = F[0] + R[0] * a + U[0] * b, dy = F[1] + R[1] * a + U[1] * b, dz = F[2] + R[2] * a + U[2] * b, o = (j * cw + i) * 4;
      let x = Math.floor(cam[0]), y = Math.floor(cam[1]), z = Math.floor(cam[2]); const sx = dx > 0 ? 1 : -1, syy = dy > 0 ? 1 : -1, sz = dz > 0 ? 1 : -1, tx = Math.abs(1 / dx), ty = Math.abs(1 / dy), tz = Math.abs(1 / dz); let mx = (dx > 0 ? x + 1 - cam[0] : cam[0] - x) * tx, my = (dy > 0 ? y + 1 - cam[1] : cam[1] - y) * ty, mz = (dz > 0 ? z + 1 - cam[2] : cam[2] - z) * tz, t = 0, ax = 2, hit = 0, cr = 0, cg = 0, cb = 0;
      while (t < 130) { if (mx < my && mx < mz) { t = mx; mx += tx; x += sx; ax = 0; } else if (my < mz) { t = my; my += ty; y += syy; ax = 1; } else { t = mz; mz += tz; z += sz; ax = 2; } if (x < 0 || y < 0 || z < 0 || x >= NX || z >= NZ) break; if (y >= NY) { if (dy > 0) break; continue; } const id = v[x + NX * (y + NY * z)]; if (!id) continue;
        const bl = B[id], X = cam[0] + dx * t - x, Y = cam[1] + dy * t - y, Z = cam[2] + dz * t - z, u = ax === 0 ? Z : X, w2 = ax === 1 ? Z : Y, q = ax === 1 ? (syy < 0 ? bl.t : bl.b) : bl.s, tu = Math.min(15, Math.max(0, u * 16 | 0)), tv = Math.min(15, Math.max(0, ax === 1 ? w2 * 16 | 0 : 15 - (w2 * 16 | 0))), k = (tv * 16 + tu) * 4; if (!q[k + 3]) continue;
        const c = corners(x, y, z, ax, ax === 0 ? -sx : ax === 1 ? -syy : -sz), e = (m) => (c[m] * (1 - u) + c[m + 1] * u) * (1 - w2) + (c[m + 2] * (1 - u) + c[m + 3] * u) * w2, face = ax === 1 ? (syy < 0 ? 1 : .55) : ax === 2 ? .8 : .64, bk = Math.pow(e(0), 1.05), sk = w.sky * Math.pow(e(4), 1.1), base = w.base ? w.base * .022 : .05;
        if (bl.e) { cr = q[k]; cg = q[k + 1]; cb = q[k + 2]; } else { cr = q[k] * Math.min(1, base + sk + bk * warm[0]) * face; cg = q[k + 1] * Math.min(1, base + sk + bk * warm[1]) * face; cb = q[k + 2] * Math.min(1, base * 1.15 + sk + bk * warm[2]) * face; } hit = 1; break; }
      const sk = Math.max(0, Math.min(1, (dy / Math.hypot(dx, dy, dz) + .02) * 2.2)); let r0 = fa[0] + (fb[0] - fa[0]) * sk, r1 = fa[1] + (fb[1] - fa[1]) * sk, r2 = fa[2] + (fb[2] - fa[2]) * sk;
      if (w.clouds && dy > 0) { const tc = (58 - cam[1]) / dy, qx = Math.floor((cam[0] + dx * tc) / 7), qz = Math.floor((cam[2] + dz * tc) / 7); if (tc < 420 && w.clear(qx / 2.2 + 30, qz / 2.2) > .6) { const m = .8 * (1 - tc / 420); r0 += (255 - r0) * m; r1 += (255 - r1) * m; r2 += (255 - r2) * m; } }
      if (hit) { const m = Math.min(1, Math.max(0, (t - far * .45) / (far * .75))) ** 1.3; cr += (r0 - cr) * m; cg += (r1 - cg) * m; cb += (r2 - cb) * m; } else { cr = r0; cg = r1; cb = r2; }
      px[o] = cr; px[o + 1] = cg; px[o + 2] = cb; px[o + 3] = 255; depth[j * cw + i] = hit ? t : 1e9; } }
    g.putImageData(im, 0, 0);
    const project = p => { const a = p[0] - cam[0], b = p[1] - cam[1], c = p[2] - cam[2], z = a * F[0] + b * F[1] + c * F[2]; return { x: ((a * R[0] + b * R[1] + c * R[2]) / (z * tan * asp) + 1) / 2 * W, y: (1 - (a * U[0] + b * U[1] + c * U[2]) / (z * tan)) / 2 * H, z }; };
    const seen = p => p.z > 0 && p.x >= 0 && p.y >= 0 && p.x < W && p.y < H && depth[(p.y / coarse | 0) * cw + (p.x / coarse | 0)] > p.z - .35;
    const path = []; for (let z = 5; z <= w.len; z += .25) { const x = w.way(z), y = (w.sky ? w.top : w.floor)(Math.floor(x), Math.floor(z)); path.push([x, y + .06, z]); }
    return shots[key] = { canvas: cv, depth, project, seen, path, end: w.end || [w.way(w.len), path.at(-1)[1] + 1.4, w.len], cam, k: H / 2 / tan };
  }
  const render = (n, W, H, c = 1) => { const g = trace(n, W, H, c); let r; do r = g.next(); while (!r.done); return r.value; };
  const soft = async (n, W, H, live) => { const g = trace(n, W, H, 1); for (;;) { const t = performance.now(); let r; do r = g.next(); while (!r.done && performance.now() - t < 12); if (r.done) return r.value; await new Promise(f => setTimeout(f)); if (!live()) return null; } };
  return { render, soft, ready: (n, W, H) => shots[[n, W, H, 1].join()], names: ['Field', 'Snow', 'Cave', 'Crimson', 'Dungeon'] };
})();
