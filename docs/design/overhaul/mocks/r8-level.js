/* Eight blocky ways to show the SkyBlock level, each for the pause card (head) and the HUD (hud).
   All shapes are drawn on the gp grid. Colours are Hypixel's own: one per 40 levels, from the
   level in chat and the tab list (the thresholds SBO reads live: 40 white ... 480 dark red). */
const Level = (() => {
  const { el, canvas, sprite, face } = R8;
  // [from level, name, the game's colour (Lite), our tuned server colour (Overhaul, design-language 2.7)]
  const TIERS = [[0, 'Gray', '#aaaaaa', '#b9bddb'], [40, 'White', '#ffffff', '#edeeff'], [80, 'Yellow', '#ffff55', '#ffe07a'], [120, 'Green', '#55ff55', '#5ee08a'],
    [160, 'Dark green', '#00aa00', '#3fbf6f'], [200, 'Aqua', '#55ffff', '#5ee3ff'], [240, 'Dark aqua', '#00aaaa', '#3fc6c6'], [280, 'Blue', '#5555ff', '#7a9bff'],
    [320, 'Pink', '#ff55ff', '#ff73d9'], [360, 'Purple', '#aa00aa', '#bc85ff'], [400, 'Gold', '#ffaa00', '#ffb547'], [440, 'Red', '#ff5555', '#ff7a8a'], [480, 'Dark red', '#aa0000', '#f45f74']];
  const tier = lvl => TIERS.findLast(t => lvl >= t[0]);
  const rgb = h => h.match(/\w\w/g).map(v => parseInt(v, 16));
  const mix = (a, b, t) => { const A = rgb(a), B = rgb(b); return '#' + A.map((v, i) => Math.round(v + (B[i] - v) * t).toString(16).padStart(2, '0')).join(''); };
  // Five steps of one tier colour, lit from the top left; shadows lean to indigo, not black.
  const ramp = c => [mix(c, '#ffffff', .5), mix(c, '#1a1a5a', .12), mix(c, '#14144a', .38), mix(c, '#0c0c34', .62), mix(c, '#070720', .82)];
  const draw = (w, h, fn, unit) => { const c = canvas(w, h), g = c.getContext('2d'); fn((x, y, a, b, f) => { g.fillStyle = f; g.fillRect(x, y, a, b); }, g); return sprite(c, unit); };
  const who = (name = 'Maltenn') => el('div', 'nm', Object.assign(el('b', 'k', name)), el('span', '', 'Strawberry'));
  const row = (...k) => el('div', 'row1', face(), who(), ...k);
  const xpText = s => `${s.xp} / 100 XP`;
  const over = (node, text, cls, style) => { const o = el('span', 'over num ' + cls, el('span', '', String(text))); if (style) o.style.cssText += style; const b = el('span', 'on', node, o); return b; };
  const at = (n, css) => { n.style.cssText += css; return n; };
  // Seeded weave: short two-texel runs a step lighter or darker, so flat fills read as a material.
  const grit = (x, y) => { const v = Math.sin((x >> 1) * 12.9898 + y * 78.233) * 43758.5453, f = v - Math.floor(v); return f < .07 ? 1 : f > .93 ? -1 : 0; };

  const cells = s => el('div', 'cells', ...Array.from({ length: 10 }, (_, i) => { const f = Math.max(0, Math.min(1, s.xp / 10 - i)), n = el('i', f === 1 ? 'full' : f ? '' : 'none'); n.style.setProperty('--f', f * 100); return n; }));
  const plate = (s, w) => { const p = el('div', 'plate', el('span', 'lv', el('span', '', String(s.lvl))), el('span', 'tr', el('span', 'fl'), el('span', 'tx', el('span', '', w ? s.xp + ' XP' : xpText(s))))); if (w) p.style.cssText = `width:${w}rem;margin:0`; return p; };

  /* Cloth hung from a brass rod, swallow tail. The lower part is dyed up to the XP. */
  const banner = (s, w, h) => draw(w, h, R => { const [a, b, c, d, e] = s.ramp, top = 4, tail = Math.round(w / 4), body = h - top - tail;
    for (let x = 2; x < w - 2; x++) { const m = Math.min(x - 2, w - 3 - x), end = h - 1 - Math.max(0, Math.round(tail * (m / (w / 2 - 2.5)))), line = h - Math.round((h - top) * s.xp / 100);
      for (let y = top; y <= end; y++) { const edge = x === 2 || x === w - 3 || y === end, trim = x === 3 || x === w - 4 || y === end - 1, fold = x % 7 === 4 ? -1 : x % 7 === 5 ? 1 : 0, lit = y >= line, k = grit(x, y) + fold;
        R(x, y, 1, 1, edge ? '#05061a' : trim ? (lit ? a : d) : lit ? (y === line ? a : k > 0 ? mix(b, a, .25) : k < 0 ? c : b) : (k > 0 ? mix(d, c, .35) : k < 0 ? e : mix(d, e, .4))); }
      R(x, top, 1, 1, '#00000070'); }
    R(0, 0, w, 4, '#05061a'); R(1, 1, w - 2, 1, '#ffe2a0'); R(1, 2, w - 2, 1, '#b87a2c'); R(0, 0, 3, 4, '#05061a'); R(1, 1, 1, 2, '#fff1c8'); R(w - 2, 1, 1, 2, '#8a5518'); });

  /* Ten blocks, one per 10 XP, piled 4 + 3 + 2 + 1. Built from the bottom left; z = block in gp. */
  const pile = (s, z) => draw(z * 4 + 1, z * 4 + 1 + Math.ceil(z / 3), R => { const [a, b, c, d, e] = s.ramp, lid = Math.ceil(z / 3); let n = 0;
    for (let row = 0; row < 4; row++) for (let i = 0; i < 4 - row; i++, n++) { const f = Math.max(0, Math.min(1, s.xp / 10 - n)), x = Math.floor(row * z / 2) + i * z, y = (3 - row) * z + lid;
      R(x, y - lid, z + 1, z + lid + 1, '#05061a');
      if (!f) { R(x + 1, y - lid + 1, z - 1, lid - 1, '#2a2f5c'); R(x + 1, y, z - 1, z, '#171a38'); R(x + 1, y, 1, z, '#23274c'); R(x + 1, y + z - 1, z - 1, 1, '#0d0f26'); continue; }
      R(x + 1, y - lid + 1, z - 1, lid - 1, mix(a, b, .25)); R(x + 1, y - lid + 1, z - 1, 1, a);
      for (let v = 0; v < z; v++) for (let u = 0; u < z - 1; u++) { const on = (z - v) / z <= f + .001, k = grit(x + u + 3, y + v); R(x + 1 + u, y + v, 1, 1, !on ? '#171a38' : u === 0 || v === 0 ? mix(b, a, .35) : u === z - 2 || v === z - 1 ? d : k > 0 ? mix(b, a, .2) : k < 0 ? mix(b, c, .6) : mix(b, c, v / z * .5)); }
    } });

  /* A heater shield: steel rim, the field fills from the point up. */
  const shield = (s, w, h) => draw(w, h, R => { const [a, b, c, d, e] = s.ramp, half = y => y < h * .5 ? w / 2 : Math.max(1, Math.round(w / 2 * Math.sqrt(Math.max(0, 1 - ((y - h * .5) / (h * .52)) ** 2)))), line = h - 2 - Math.round((h - 5) * s.xp / 100);
    for (let y = 0; y < h; y++) { const r = half(y), n = y + 1 < h ? half(y + 1) : 0; for (let x = Math.ceil(w / 2 - r); x < w / 2 + r; x++) { const ix = x - (w / 2 - r), jx = w / 2 + r - 1 - x, m = Math.min(ix, jx, y, (h - 1 - y)), under = Math.abs(x + .5 - w / 2) > n - .5, corner = y === 0 && m === 0 && (ix < 1 || jx < 1);
      if (corner) continue; let f; if (m === 0 || under) f = '#05061a'; else if (m <= 2 || Math.abs(x + .5 - w / 2) > half(Math.min(h - 1, y + 3)) - .5) f = m === 1 ? (ix < jx || y === 1 ? '#f2f4ff' : '#7a81aa') : (ix < jx || y === 2 ? '#a9afd2' : '#5b618c');
      else { const lit = y >= line, left = x < w / 2, k = grit(x, y); f = lit ? (y === line ? a : k > 0 ? mix(b, a, .3) : k < 0 ? c : left ? b : mix(b, c, .55)) : (k > 0 ? mix(d, c, .3) : left ? mix(d, e, .45) : mix(d, e, .7)); }
      R(x, y, 1, 1, f); } } });

  /* A cloth ribbon laid over the card, its ends folded behind the edge; XP is the lit hem. */
  const ribbon = (s, w, h, ear) => draw(w, h + 4, R => { const [a, b, c, d, e] = s.ramp, in0 = ear, in1 = w - ear;
    for (let x = 0; x < ear + 6; x++) for (let y = 4; y < h + 4; y++) { const v = Math.abs(y - (h / 2 + 4)); if (v < 4 - x) continue; const f = y === 4 || y === h + 3 || v < 5 - x ? '#05061a' : grit(x, y) > 0 ? c : d; R(x, y, 1, 1, f); R(w - 1 - x, y, 1, 1, f); }
    for (let i = 0; i < 4; i++) { R(in0 + i + 2, h + i, 4 - i, 1, '#03040f'); R(in1 - 6, h + i, 4 - i, 1, '#03040f'); }
    R(in0, 0, in1 - in0, h, '#05061a');
    for (let x = in0 + 1; x < in1 - 1; x++) for (let y = 1; y < h - 1; y++) { const t = y / h, k = grit(x, y); R(x, y, 1, 1, y === 1 ? a : y === h - 2 ? d : k > 0 ? mix(b, a, .22) : k < 0 ? c : mix(b, c, t)); }
    const L = in1 - in0 - 4, f = Math.round(L * s.xp / 100); R(in0 + 2, h - 5, L, 3, '#05061a'); R(in0 + 2, h - 4, f, 1, '#fff'); R(in0 + 2 + f, h - 4, L - f, 1, d); });

  /* Digits as a container: the colour stands in them as high as the XP. */
  const digits = s => { if (!s.lite) return el('span', 'big smooth', el('span', '', String(s.lvl)));
    const t = R8.textCanvas(String(s.lvl), '#ffffff', false), d = t.getContext('2d').getImageData(0, 0, t.width, 9).data, on = (x, y) => x >= 0 && y >= 0 && x < t.width * 2 && y < 18 && d[((y >> 1) * t.width + (x >> 1)) * 4 + 3] > 0, line = 14 - s.xp / 100 * 14;
    return draw(t.width * 2, 17, R => { const each = f => { for (let y = 0; y < 14; y++) for (let x = 0; x < t.width * 2; x++) if (on(x, y)) f(x, y); };
      each((x, y) => R(x, y, 3, 3, '#05061a')); each((x, y) => { const lit = y >= line, hi = !on(x, y - 1) || !on(x - 1, y), lo = !on(x, y + 1); R(x + 1, y + 1, 1, 1, lit ? (y - line < 1 ? s.ramp[0] : lo ? s.ramp[2] : s.ramp[1]) : hi && !on(x, y - 1) ? '#767cb4' : '#555b92'); }); }); };
  const digitsFine = (s, size) => { const b = digits(s); if (size) { b.style.fontSize = size + 'rem'; b.style.lineHeight = size + 'rem'; } return b; };

  const IDEAS = [
    { id: 'plate', name: 'Level bar', head: s => el('div', 'hd', row(), plate(s)), hud: s => plate(s, 92) },
    { id: 'cells', name: 'Ten blocks', head: s => el('div', 'hd', row(), at(el('div', 'cap', el('span', '', 'Level'), el('b', 'tc', String(s.lvl)), el('span', 'grow'), el('span', 'muted', xpText(s))), 'margin:10rem 0 3rem'), cells(s)),
      hud: s => at(el('div', '', at(el('div', 'cap', el('span', '', 'Level'), el('b', 'tc', String(s.lvl)), el('span', 'grow'), el('span', 'muted', s.xp + ' XP')), 'margin-bottom:2rem'), cells(s)), 'width:92rem') },
    { id: 'banner', name: 'Banner', head: s => el('div', 'hd', row(), at(over(banner(s, 30, 48), s.lvl, '', 'inset:8rem 0 auto;font-size:11rem;text-shadow:0 1rem 0 ' + s.ramp[4]), 'position:absolute;right:0;top:-12rem'), at(el('div', '', el('div', 'cap', el('span', '', 'To level ' + (s.lvl + 1))), el('div', 'cap muted', el('span', '', xpText(s)))), 'margin-top:7rem')),
      hud: s => el('div', 'hud', over(banner(s, 24, 30), s.lvl, '', 'inset:6rem 0 auto;font-size:9rem'), el('div', '', el('div', 'cap', el('span', '', 'Level')), el('div', 'cap muted', el('span', '', s.xp + ' XP')))) },
    { id: 'nameplate', name: 'Nameplate', head: s => el('div', 'hd', at(el('div', 'row1', face(), at(el('div', '', el('div', 'npl', el('span', 'br', el('span', '', '['), el('em', '', String(s.lvl)), el('span', '', ']')), el('b', '', 'Maltenn'))), 'flex:1')), ''), at(el('div', 'cap', el('span', 'muted', 'Strawberry'), el('span', 'grow'), el('span', 'muted', xpText(s))), 'margin-top:5rem')),
      hud: s => el('div', 'hud', at(el('div', 'npl', el('span', 'br', el('span', '', '['), el('em', '', String(s.lvl)), el('span', '', ']')), el('b', '', 'Maltenn')), 'height:17rem')) },
    { id: 'tower', name: 'Block pile', head: s => el('div', 'hd', row(), at(el('div', 'cap', el('span', '', 'Level'), el('b', 'tc', String(s.lvl)), el('span', 'muted', s.xp + ' XP')), 'margin-top:8rem'), at(pile(s, 9), 'position:absolute;right:0;top:-6rem')),
      hud: s => el('div', 'hud', pile(s, 6), el('div', '', el('div', 'cap', el('span', '', 'Level'), el('b', 'tc', String(s.lvl))), el('div', 'cap muted', xpText(s)))) },
    { id: 'shield', name: 'Shield', head: s => el('div', 'hd', row(), at(over(shield(s, 32, 37), s.lvl, '', 'inset:0 0 5rem;font-size:11rem;text-shadow:0 1rem 0 ' + s.ramp[4]), 'position:absolute;right:0;top:-4rem'), at(el('div', '', el('div', 'cap', el('span', '', 'To level ' + (s.lvl + 1))), el('div', 'cap muted', el('span', '', xpText(s)))), 'margin-top:8rem')),
      hud: s => el('div', 'hud', over(shield(s, 24, 27), s.lvl, '', 'inset:0 0 4rem;font-size:8.5rem;text-shadow:0 .67rem 0 ' + s.ramp[4]), el('div', '', el('div', 'cap', el('span', '', 'Level')), el('div', 'cap muted', el('span', '', s.xp + ' XP')))) },
    { id: 'digits', name: 'Filling number', head: s => el('div', 'hd', row(), at(el('div', '', at(el('div', 'cap muted', el('span', '', 'Level')), 'justify-content:flex-end'), s.lite ? digits(s) : digitsFine(s, 26)), 'position:absolute;right:0;top:-5rem'), at(el('div', 'cap muted', el('span', '', xpText(s))), 'margin-top:8rem')),
      hud: s => el('div', 'hud', s.lite ? digits(s) : digitsFine(s, 20), el('div', '', el('div', 'cap', el('span', '', 'Level')), el('div', 'cap muted', el('span', '', s.xp + ' XP')))) },
    { id: 'ribbon', name: 'Rank ribbon', head: s => el('div', 'hd', row(), at(el('span', 'on', ribbon(s, 163, 22, 6), el('span', 'rtx', el('b', '', 'Level ' + s.lvl), el('span', '', xpText(s)))), 'display:block;width:163rem;margin:8rem 0 0 -17rem')),
      hud: s => el('div', 'hud', over(ribbon(s, 84, 19, 5), 'Level ' + s.lvl, '', 'inset:0 0 8rem;font-size:9rem')) }];
  function state(lvl, xp, lite) { const t = tier(lvl), c = lite ? t[2] : t[3]; return { lvl, xp, lite, tier: t, colour: c, ramp: ramp(c) }; }
  function build(kind, i, s) { const n = IDEAS[i][kind](s); n.style.setProperty('--tc', s.colour); n.style.setProperty('--xp', s.xp); s.ramp.forEach((c, k) => n.style.setProperty('--t' + k, c)); return n; }
  return { TIERS, IDEAS, tier, state, build };
})();
