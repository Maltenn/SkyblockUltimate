'use strict';
/* How the guide behaves, without any drawing: the road, the spirit, the player.
   One long road with the souls along it. The player's place on that road decides everything. */
const Sim = (() => {
  // Real coordinates (docs/game/guides/fairy-souls.md), in the order the guide visits them.
  const SOULS = [
    { n: 3, at: [38, 67, -36], name: 'Under the deck' }, { n: 2, at: [36, 66, -35], name: 'Under the shop' }, { n: 1, at: [18, 68, -3], name: 'Village well' },
    { n: 4, at: [-39, 56, -11], name: "Shen's fireplace" }, { n: 6, at: [-34, 86, -35], name: 'Bank, top floor' }, { n: 5, at: [-15, 87, -52], name: 'Sponge crane' },
    { n: 7, at: [-15, 101, -76], name: 'Over the balloon' }, { n: 8, at: [12, 87, -66], name: 'Pet Care, upstairs' }];
  // The road between them. J = jump from here to the next point, D = drop. A number marks a soul.
  const ROAD = [
    [56, 70, -29.5], [47.5, 70, -34], [43.5, 66, -34], [39.6, 66, -34.4], 0, [37.4, 66, -33.6], 1, [32, 66, -34], [28.5, 66, -34], [24.5, 70, -34], [21, 70, -20], [18.5, 70, -6], 2,
    [15, 70, -8], [-10, 70, -7], [-25.5, 70, -6.5], [-39.6, 56, -6.5], [-41.4, 56, -8], [-41.2, 56, -10.4], 3, [-41.4, 56, -8], [-39.6, 56, -6.5], [-25.5, 70, -6.5], [-22.5, 70, -9], [-22.5, 70, -21], [-33.5, 70, -23.6], [-33.5, 70, -33],
    [-30, 70, -40], [-26.6, 70, -44], [-35, 78, -44], [-37.2, 78, -43.6], [-37, 78, -42], [-34.6, 78, -42], [-26.4, 86, -42], [-26.4, 86, -39.4], [-31.6, 86, -36.2], 4, [-28, 86, -37], [-24, 86, -37], [-20.6, 86, -37, 'J'], [-16, 86, -37], [-14.5, 86, -40], [-14.3, 86, -49], 5,
    [-12.6, 86, -50], [-12.6, 86, -54], [-15, 86, -57.6], [-18.6, 86, -58.6], [-18.6, 86, -60], [-11.4, 93, -60], [-9.6, 93, -61.4], [-10.8, 93, -63], [-18, 100, -63], [-19.4, 100, -64], [-18.6, 100, -66.4], [-14.5, 100, -66.4], [-14.5, 100, -67.6, 'J'], [-14.5, 100, -72.4], [-13.6, 100, -73.6], 6,
    [-11.6, 100, -75.6], [-10.6, 100, -75.5, 'D'], [-5.6, 95, -75.5], [-3.6, 95, -75.3, 'D'], [.6, 91, -75], [2.4, 91, -74, 'D'], [6.6, 87, -70], [9, 87, -67], [10.4, 87, -65.6], 7];

  const pts = [], stop = [];
  for (const r of ROAD) { if (typeof r === 'number') stop[r] = pts.length - 1; else pts.push({ p: r.slice(0, 3), kind: r[3] || '' }); }
  let total = 0;
  pts.forEach((q, i) => { const n = pts[i + 1]; q.s = total; if (n) { q.len = Math.hypot(n.p[0] - q.p[0], n.p[1] - q.p[1], n.p[2] - q.p[2]); total += q.len; } });
  SOULS.forEach((s, i) => { s.s = pts[stop[i]].s; s.c = [s.at[0] + .5, s.at[1] + .5, s.at[2] + .5]; });
  const seg = s => { let i = 0; while (i < pts.length - 2 && pts[i + 1].s <= s) i++; return i; };
  const where = s => {
    s = Math.max(0, Math.min(total, s)); const i = seg(s), a = pts[i], b = pts[i + 1], t = a.len ? (s - a.s) / a.len : 0, o = [0, 1, 2].map(k => a.p[k] + (b.p[k] - a.p[k]) * t);
    if (a.kind === 'J') o[1] += 5 * t * (1 - t); if (a.kind === 'D') o[1] = a.p[1] + (b.p[1] - a.p[1]) * t * t + 1.6 * t * (1 - t); return o;
  };

  const LEAD = { close: 4.5, normal: 8, corner: 0 };
  const SPEED = 6.6, GRAV = 27, HOP = 8.9;
  const st = {}; // everything a frame needs
  const reset = () => Object.assign(st, {
    pos: [...pts[0].p], vel: [0, 0, 0], yaw: 1.2, pitch: 0, ground: true, eye: pts[0].p[1] + 1.62, road: 0, far: 0, still: 0,
    gs: 3, ghost: where(3), gyaw: 0, fade: 1, mood: 'lead', hop: 0, soul: 0, found: [], got: 0, wait: 0, done: false, lost: 0, stuck: 0, time: 0 });
  reset();
  const opt = { lead: 'normal', watch: true, paused: false };

  // The player's place on the road: near the last place first, the whole road only when lost.
  const dist = (s, y = 1.6) => { const q = where(s); return Math.hypot(q[0] - st.pos[0], (q[1] - st.pos[1]) * y, q[2] - st.pos[2]); };
  // Rejoining only at a part of the road the player can see, never through a wall or a floor.
  const clear = s => { const q = where(s), a = [st.pos[0], st.eye, st.pos[2]], n = Math.ceil(Math.hypot(q[0] - a[0], q[1] + 1 - a[1], q[2] - a[2]) * 2); for (let i = 1; i < n; i++) if (World.solid(a[0] + (q[0] - a[0]) * i / n, a[1] + (q[1] + 1 - a[1]) * i / n, a[2] + (q[2] - a[2]) * i / n)) return false; return true; };
  const place = () => {
    const limit = SOULS[st.soul] ? SOULS[st.soul].s : total;
    const scan = (a, b, step, bias, seen) => { let best = 1e9, at = st.road; for (let s = Math.max(0, a); s <= Math.min(limit, b); s += step) { let d = dist(s) - s * bias; if (seen && d < best && !clear(s)) d += 60; if (d < best) { best = d; at = s; } } return [at, dist(at)]; };
    let [s, d] = scan(st.road - 5, st.road + 7, .25, .002);
    if (d > 9 || st.lost > 1.2) { const [s2, d2] = scan(0, limit, .75, .01, true); if (d2 < d - 2 || d2 < 6) { s = s2; d = d2; } }
    st.road = s; st.far = d;
  };

  const body = .3, tall = 1.8;
  const hits = (x, y, z) => { for (let Y = Math.floor(y + 1e-4); Y <= Math.floor(y + tall - 1e-4); Y++) for (let X = Math.floor(x - body); X <= Math.floor(x + body); X++) for (let Z = Math.floor(z - body); Z <= Math.floor(z + body); Z++) if (World.get(X, Y, Z)) return true; return false; };
  function move(dt, ix, iz, jump) {
    const p = st.pos, v = st.vel, k = Math.min(1, dt * (st.ground ? 14 : 5));
    v[0] += (ix * SPEED - v[0]) * k; v[2] += (iz * SPEED - v[2]) * k;
    if (jump && st.ground) { v[1] = HOP; st.ground = false; v[0] = ix * SPEED * 1.1; v[2] = iz * SPEED * 1.1; }
    v[1] = Math.max(-40, v[1] - GRAV * dt);
    st.blocked = false;
    for (const a of [0, 2]) {
      const d = v[a] * dt; if (!d) continue; const q = [...p]; q[a] += d;
      if (!hits(...q)) p[a] = q[a];
      else if (st.ground && !hits(p[0], p[1] + 1.02, p[2]) && !hits(q[0], q[1] + 1.02, q[2])) { p[a] = q[a]; p[1] = Math.floor(p[1] + 1.02); }
      else { v[a] = 0; st.blocked = true; }
    }
    const ny = p[1] + v[1] * dt;
    if (!hits(p[0], ny, p[2])) { p[1] = ny; if (st.ground && v[1] < 0 && hits(p[0], p[1] - 1.05, p[2])) { p[1] = Math.floor(p[1] - .02) + (hits(p[0], Math.floor(p[1] - .02), p[2]) ? 1 : 0); v[1] = 0; } else st.ground = false; }
    else { if (v[1] < 0) { p[1] = Math.floor(ny) + 1; st.ground = true; } v[1] = 0; }
    if (p[1] < 44) { const s = Math.max(0, st.road - 2); st.pos = where(s); st.vel = [0, 0, 0]; st.eye = st.pos[1] + 1.62; }
    st.eye += (st.pos[1] + 1.62 - st.eye) * Math.min(1, dt * 14);
  }

  const near = () => { const s = SOULS[st.soul]; return s && Math.hypot(s.c[0] - st.pos[0], s.c[1] - st.pos[1] - 1.2, s.c[2] - st.pos[2]) < 4.4; };
  const next = () => { st.soul++; st.wait = .9; if (st.soul >= SOULS.length) { st.done = true; } };
  const collect = () => { if (st.wait > 0 || !near()) return false; st.found.push(SOULS[st.soul].n); st.got = 1.6; st.gotAt = SOULS[st.soul].c; st.road = Math.max(st.road, SOULS[st.soul].s); next(); return true; };
  const skip = () => { if (!st.done && st.wait <= 0) next(); };
  const turn = (a, b, k) => { let d = (b - a) % (Math.PI * 2); if (d > Math.PI) d -= Math.PI * 2; if (d < -Math.PI) d += Math.PI * 2; return a + d * Math.min(1, k); };

  function spirit(dt) {
    const S = SOULS[st.soul], limit = S ? S.s : total;
    st.wait = Math.max(0, st.wait - dt); st.got = Math.max(0, st.got - dt);
    st.lost = st.far > 7 ? st.lost + dt : 0; st.still = Math.hypot(st.vel[0], st.vel[2]) < .5 ? st.still + dt : 0;
    if (st.done) { st.mood = 'done'; st.gyaw += dt * 2; const c = Math.cos(st.time * 1.6) * 2, s = Math.sin(st.time * 1.6) * 2; glide([st.pos[0] - Math.sin(st.yaw) * 3 + c * .6, st.pos[1] + .7 + Math.sin(st.time * 3) * .25, st.pos[2] - Math.cos(st.yaw) * 3 + s * .6], dt, 4); return; }
    if (st.lost > 1.2) { // off the road: come back and lead to the nearest part of it
      st.mood = 'back'; const g = where(st.road), d = Math.hypot(g[0] - st.pos[0], g[2] - st.pos[2]) || 1, r = Math.min(4, d);
      glide([st.pos[0] + (g[0] - st.pos[0]) / d * r, st.pos[1] + .4, st.pos[2] + (g[2] - st.pos[2]) / d * r], dt, 4); face(g, dt); st.gs = st.road; return; }
    // a jump ahead: wait at the edge, then show it again and again until the player is across
    let goal = Math.min(limit, st.road + LEAD[opt.lead]);
    if (opt.lead === 'corner') { const q = pts.find(q => q.s > st.road + 4); goal = Math.min(limit, q ? q.s : total, st.road + 22); }
    const j = pts.find(q => q.kind === 'J' && q.s > st.road - 1.2 && q.s <= goal + .01 && q.s < limit);
    if (j && st.road < j.s + j.len * .6) {
      if (j.s - st.road > 5) { goal = j.s; st.hop = 0; }
      else { st.mood = 'jump'; st.hop += dt; const t = st.hop % 2.1, u = Math.max(0, Math.min(1, (t - .45) / .75)); st.gs = j.s + j.len * u; st.fade = t > 1.75 ? 1 - (t - 1.75) / .35 : Math.min(1, t / .25); st.ghost = where(st.gs); face(pts[pts.indexOf(j) + 1].p, dt * 3); return; }
    }
    st.fade = Math.min(1, st.fade + dt * 3);
    const gap = goal - st.gs;
    if (gap < -9) { st.fade = 0; st.gs = goal; st.ghost = where(goal); }
    st.gs += Math.sign(gap) * Math.min(Math.abs(gap), dt * Math.max(2, Math.min(15, Math.abs(gap) * 3.2)));
    const at = where(st.gs), arrived = S && st.gs > limit - .6;
    if (arrived) { // beside the soul, looking from it to the player
      st.mood = 'point'; const c = S.c, dx = st.pos[0] - c[0], dz = st.pos[2] - c[2], d = Math.hypot(dx, dz) || 1, side = 1.05;
      glide([c[0] - dz / d * side, c[1] - .55 + Math.sin(st.time * 5) * .12, c[2] + dx / d * side], dt, 6); face(Math.sin(st.time * 1.7) > -.2 ? c : st.pos, dt);
    } else { glide(at, dt, 14); if (st.still > 2.5) { st.mood = 'wait'; face(st.pos, dt); } else { st.mood = 'lead'; face(where(st.gs + 2), dt); } }
  }
  const glide = (to, dt, k) => { for (let i = 0; i < 3; i++) st.ghost[i] += (to[i] - st.ghost[i]) * Math.min(1, dt * k); };
  const face = (to, dt) => { const a = Math.atan2(to[0] - st.ghost[0], to[2] - st.ghost[2]); st.gyaw = turn(st.gyaw, a, dt * 7); };

  // "Watch": a stand-in player who simply follows. Not part of the feature.
  function watcher(dt) {
    if (st.done) { st.yaw = turn(st.yaw, st.yaw + .3, dt); st.pitch += (0 - st.pitch) * dt; return [0, 0, false]; }
    const S = SOULS[st.soul], end = st.road > S.s - 1.1;
    let look, go = null, jump = false;
    if (near() && (end || st.road > S.s - 2)) { look = S.c; st.aim = (st.aim || 0) + dt; if (st.aim > 1.1) { st.aim = 0; collect(); } if (!end) go = where(st.road + 1); }
    else { st.aim = 0; go = where(Math.min(S.s, st.road + 1.15)); const g = where(st.road + 5); look = [(g[0] + st.ghost[0]) / 2, (g[1] + st.ghost[1]) / 2 + 1, (g[2] + st.ghost[2]) / 2]; }
    const i = seg(st.road), a = pts[i], b = pts[i + 1], onto = q => q && q.kind === 'J' && Math.hypot(q.p[0] - st.pos[0], q.p[2] - st.pos[2]) < .45;
    const edge = a.kind === 'J' && st.road - a.s < .6 ? a : onto(b) ? b : null;
    if (edge && st.ground) { st.hold = (st.hold || 0) + dt; if (st.hold < 1.9) { go = null; look = pts[pts.indexOf(edge) + 1].p.map((v, k) => v + (k === 1 ? 1 : 0)); } else { jump = true; st.hold = 0; } } else if (!edge) st.hold = 0;
    if (!st.ground && a.kind) go = b.p;
    const dx = look[0] - st.pos[0], dz = look[2] - st.pos[2], h = Math.hypot(dx, dz);
    if (h > .5) st.yaw = turn(st.yaw, Math.atan2(-dx, -dz), dt * 3.2);
    st.pitch += (Math.max(-.75, Math.min(.75, Math.atan2(look[1] - st.eye, Math.max(1, h)))) - st.pitch) * Math.min(1, dt * 3);
    if (jump) go = pts[pts.indexOf(edge) + 1].p;
    if (!go) return [0, 0, false];
    const gx = go[0] - st.pos[0], gz = go[2] - st.pos[2], g = Math.hypot(gx, gz); if (g < .08) return [0, 0, jump];
    const f = (!st.ground || jump) ? 1 : .74; return [gx / g * f, gz / g * f, jump];
  }

  function step(dt, input) {
    if (opt.paused && opt.watch) return; st.time += dt;
    let m; if (opt.watch) m = watcher(dt); else m = input || [0, 0, false];
    move(dt, m[0], m[1], m[2]); place(); if (!opt.paused) spirit(dt);
  }
  return { st, opt, step, reset, collect, skip, near, where, SOULS, pts, total };
})();
if (typeof module !== 'undefined') module.exports = Sim;
