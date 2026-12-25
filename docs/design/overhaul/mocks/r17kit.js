/* Round 17 kit: our own 16 x 16 items, game-font text per look, and the HUD every option is shown in.
   1rem = 1 gp. Looks: 0 Overhaul, 1 Lite, 2 Classic. */
const K17 = (() => {
  const { el, canvas, sprite } = R8;
  const $ = (h, c = '', t = 'div') => { const n = document.createElement(t); n.className = c; n.innerHTML = h; return n; };
  const hex = h => [1, 3, 5].map(i => parseInt(h.slice(i, i + 2), 16)), str = a => '#' + a.map(v => Math.max(0, Math.min(255, Math.round(v))).toString(16).padStart(2, '0')).join('');
  const mix = (a, b, t) => { const p = hex(a), q = hex(b); return str(p.map((v, i) => v + (q[i] - v) * t)); }, dark = (c, t) => mix(c, '#07071a', t), pale = (c, t) => mix(c, '#ffffff', t);

  // ---- items ---------------------------------------------------------------------------------------------
  function item(f) {
    const g = Array.from({ length: 16 }, () => Array(16).fill(null)), p = (x, y, c) => { x |= 0; y |= 0; if (x >= 0 && y >= 0 && x < 16 && y < 16) g[y][x] = c; };
    const line = (x0, y0, x1, y1, c) => { const n = Math.max(Math.abs(x1 - x0), Math.abs(y1 - y0)); for (let i = 0; i <= n; i++) p(Math.round(x0 + (x1 - x0) * i / n), Math.round(y0 + (y1 - y0) * i / n), typeof c === 'function' ? c(i, n) : c); };
    const disc = (cx, cy, r, c, ry = r) => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const a = (x - cx) / r, b = (y - cy) / ry; if (a * a + b * b <= 1) { const l = (-a - b) * .7; p(x, y, l > .55 ? pale(c, .45) : l > .15 ? pale(c, .16) : l < -.6 ? dark(c, .42) : l < -.2 ? dark(c, .2) : c); } } };
    const rect = (x0, y0, x1, y1, c) => { for (let y = y0; y <= y1; y++) for (let x = x0; x <= x1; x++) p(x, y, x === x0 || y === y0 ? pale(c, .25) : x === x1 || y === y1 ? dark(c, .32) : c); };
    const stick = (a, b, c, d) => { line(a, b, c, d, '#8a5f35'); line(a + 1, b, c + 1, d, '#5f3f22'); };
    f({ p, line, disc, rect, stick, g });
    const c = canvas(16, 16), x = c.getContext('2d'); for (let j = 0; j < 16; j++) for (let i = 0; i < 16; i++) { let q = g[j][i]; if (!q) { const near = [[0, 1], [0, -1], [1, 0], [-1, 0]].map(([a, b]) => g[j + b]?.[i + a]).find(Boolean); if (near) q = dark(near, .74); } if (q) { x.fillStyle = q; x.fillRect(i, j, 1, 1); } }
    return c; }
  const tool = head => item(o => { o.stick(2, 13, 10, 5); head(o); }), M = ['#fff6c8', '#ffd84f', '#e0a62b'], I = ['#ffffff', '#d5dcee', '#98a2c4'];
  const ITEMS = {
    hoe: tool(({ line, p }) => { line(6, 2, 12, 2, M[0]); line(6, 3, 13, 3, M[1]); line(11, 4, 13, 4, M[2]); line(12, 5, 13, 6, M[2]); p(5, 3, M[2]); }),
    pick: tool(({ line }) => { line(5, 2, 9, 2, '#b9fff6'); line(4, 3, 11, 3, '#4fe0d2'); line(12, 4, 12, 11, '#4fe0d2'); line(13, 6, 13, 10, '#2ba79d'); line(11, 4, 12, 5, '#2ba79d'); }),
    sword: item(({ line, p, stick }) => { for (let i = 0; i < 9; i++) { p(5 + i, 10 - i, I[1]); p(5 + i, 9 - i, I[0]); p(6 + i, 10 - i, I[2]); } line(3, 8, 7, 12, '#7c74ff'); line(4, 8, 8, 12, '#4f48c4'); stick(1, 14, 3, 12); }),
    scythe: item(({ p }) => { ['...........ww...', '.........wwii...', '.......wwiibb...', '.....wwiiibb....', '....wiiibbb.....', '...wiiibb.......', '..wiiibb........', '..wiibb.........', '.wiibb..........', '.wiibb..........', '.wiib...........', '.gggg...........', '..Gg............'].forEach((l, y) => [...l].forEach((c, x) => c !== '.' && p(x + 1, y + 1, { w: '#f2fbff', i: '#8fd8ff', b: '#4a93cc', g: '#ffd84f', G: '#e0a62b' }[c]))); }),
    bone: item(({ line, disc, p }) => { line(4, 11, 11, 4, '#f4f1e2'); line(5, 11, 11, 5, '#d6d1ba'); line(4, 10, 10, 4, '#ffffff'); disc(3, 10, 1.4, '#f4f1e2'); disc(5, 12.4, 1.4, '#e6e1cc'); disc(10.4, 3, 1.4, '#f4f1e2'); disc(12.4, 5, 1.4, '#e6e1cc'); }),
    bow: item(({ line, p }) => { line(4, 2, 9, 2, '#9b6b3a'); line(9, 3, 12, 6, '#9b6b3a'); line(13, 7, 13, 11, '#7b5029'); line(10, 3, 13, 6, '#6a4422'); line(3, 3, 12, 12, '#e6e6ee'); }),
    wheat: item(({ line, p }) => { for (const [x, t] of [[4, 5], [7, 2], [10, 3], [12, 6]]) { line(x, t, 7.5, 14, '#c79a36'); for (let k = 0; k < 4; k++) { p(x - 1, t + k * 2 - 1, '#ffe07a'); p(x + 1, t + k * 2, '#e4b53f'); p(x, t + k, '#ffd357'); } } line(5, 11, 10, 11, '#a8483c'); }),
    clock: item(({ disc, line, p }) => { disc(7.5, 7.5, 6.6, '#f2b93b'); disc(7.5, 7.5, 4.4, '#2a3f8e'); line(7, 4, 7, 7, '#ffffff'); line(7, 7, 10, 7, '#ffffff'); p(4, 5, '#5f7be0'); }),
    cookie: item(({ disc, p }) => { disc(7.5, 7.5, 6.4, '#f08fa0'); for (const [x, y] of [[4, 5], [8, 4], [11, 7], [6, 8], [9, 10], [5, 11], [10, 5]]) { p(x, y, '#6a2a78'); p(x + 1, y, '#8d3f9c'); } }),
    eye: item(({ disc, p, line }) => { disc(7.5, 7.5, 6.3, '#7d55e8'); disc(7.5, 7.5, 3.1, '#e6ccff'); line(7, 5, 7, 10, '#1b0b3d'); line(8, 5, 8, 10, '#1b0b3d'); p(5, 5, '#ffffff'); }),
    gem: item(({ line, p, g }) => { for (let y = 2; y < 14; y++) { const w = y < 5 ? y : Math.max(0, 5 - (y - 5) * .62); for (let x = Math.ceil(7.5 - w); x <= 7.5 + w; x++) p(x, y, y === 5 ? '#d9fbff' : x < 6 ? '#9af1ff' : x > 9 ? '#2f94c9' : '#56cdf0'); } p(6, 3, '#ffffff'); }),
    coin: item(({ disc, line }) => { disc(7.5, 7.5, 6, '#f4be3f'); disc(7.5, 7.5, 3.8, '#dd9a2a'); line(7, 5, 7, 10, '#fff0b5'); line(8, 5, 8, 10, '#ffd76a'); }),
    emerald: item(({ p }) => { for (let y = 2; y < 14; y++) for (let x = 4; x < 12; x++) if (Math.abs(x - 7.5) + Math.max(0, 5 - y, y - 10) * 1.2 < 4.2) p(x, y, x < 6 ? '#8ff5b2' : x > 9 ? '#168a44' : y < 5 ? '#c8ffdb' : '#35cc70'); }),
    chest: item(({ rect, line, p }) => { rect(2, 4, 13, 13, '#a9742f'); line(2, 7, 13, 7, '#4a3014'); p(7, 7, '#f2f4ff'); p(8, 7, '#c3c9dc'); p(7, 8, '#dfe3f0'); p(8, 8, '#9aa1ba'); }),
    book: item(({ rect, line }) => { rect(3, 2, 12, 12, '#8a56e8'); line(4, 13, 12, 13, '#f1ecd8'); line(5, 5, 10, 5, '#ffd84f'); line(5, 7, 8, 7, '#ffd84f'); }),
    compass: item(({ disc, line }) => { disc(7.5, 7.5, 6.4, '#a7b0cf'); disc(7.5, 7.5, 4.6, '#262b4a'); line(7, 4, 8, 7, '#ff5f6c'); line(8, 8, 9, 11, '#eef1ff'); }),
    star: item(({ line, p }) => { for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) { const a = Math.abs(x - 7.5), b = Math.abs(y - 7.5); if (a * b < 3.4 && a + b < 7.6) p(x, y, a + b < 3 ? '#ffffff' : y < 8 ? '#ffe9a0' : '#ffc545'); } }),
    door: item(({ rect, line, p }) => { rect(3, 1, 12, 14, '#3a3a48'); rect(5, 3, 10, 6, '#22222d'); rect(5, 8, 10, 12, '#22222d'); p(11, 8, '#b7b4ff'); p(11, 7, '#7c74ff'); }),
    key: item(({ disc, line, p }) => { disc(5, 5, 3.6, '#4b4b5e'); p(5, 5, '#16161f'); p(4, 5, '#16161f'); p(5, 4, '#16161f'); p(4, 4, '#16161f'); line(8, 8, 13, 13, '#6d6d86'); line(8, 7, 13, 12, '#4b4b5e'); line(11, 13, 12, 14, '#6d6d86'); line(9, 11, 10, 12, '#6d6d86'); }),
    skull: item(({ rect, p, line }) => { rect(3, 2, 12, 10, '#e4e6f0'); rect(5, 11, 10, 13, '#c4c8da'); for (const x of [5, 9]) { line(x, 6, x + 1, 6, '#2a2b42'); line(x, 7, x + 1, 7, '#2a2b42'); } p(6, 12, '#5b5e7c'); p(8, 12, '#5b5e7c'); p(7, 9, '#8b8fae'); p(8, 9, '#8b8fae'); }),
    egg: item(({ disc, line, g, p }) => { disc(7.5, 8.4, 4.8, '#ff9ec4', 6); for (let y = 0; y < 16; y++) for (let x = 0; x < 16; x++) if (g[y][x]) { if (y === 7 || y === 8) p(x, y, x < 7 ? '#fff6b0' : '#ffd75e'); if (y === 11) p(x, y, x % 2 ? '#8fe6ff' : '#5fbbe8'); } }),
    pumpkin: item(({ rect, line, p }) => { rect(2, 4, 13, 13, '#ec8a2a'); line(5, 5, 5, 12, '#c96c1a'); line(10, 5, 10, 12, '#c96c1a'); rect(7, 1, 8, 3, '#5e8c3a'); line(4, 7, 5, 8, '#3a1a08'); line(10, 8, 11, 7, '#3a1a08'); line(5, 11, 10, 11, '#ffe27a'); line(4, 10, 11, 10, '#3a1a08'); }),
    snow: item(({ disc, p }) => { disc(7.5, 7.5, 5.6, '#dbe8fb'); p(5, 5, '#ffffff'); }),
    crop: item(({ rect, line, p }) => { rect(2, 8, 13, 13, '#6b4a2b'); line(2, 8, 13, 8, '#7ab14a'); line(2, 9, 13, 9, '#5e8c3a'); for (const x of [4, 7, 10]) { line(x, 3, x, 7, '#e4b53f'); p(x + 1, 4, '#ffe07a'); p(x - 1, 5, '#ffe07a'); } }),
    boot: item(({ rect, line }) => { rect(5, 2, 9, 9, '#4fd6c4'); rect(5, 9, 13, 12, '#4fd6c4'); line(5, 13, 13, 13, '#23786d'); }),
    helm: item(({ rect, line }) => { rect(3, 3, 12, 11, '#4fd6c4'); rect(6, 8, 9, 11, '#12263a'); line(4, 5, 11, 5, '#b9fff6'); }),
    bug: item(({ disc, line, p }) => { disc(7.5, 8.5, 4, '#6f7d9c', 4.6); disc(7.5, 4, 2.4, '#4d5877'); for (const y of [7, 9, 11]) { line(2, y + 1, 4, y, '#4d5877'); line(11, y, 13, y + 1, '#4d5877'); } p(6, 4, '#ff6b7a'); p(9, 4, '#ff6b7a'); }),
    gift: item(({ rect, line }) => { rect(3, 6, 12, 13, '#d8434f'); rect(2, 4, 13, 6, '#ec5a66'); line(7, 4, 7, 13, '#fff0b5'); line(8, 4, 8, 13, '#ffd76a'); line(5, 2, 6, 3, '#ffd76a'); line(10, 2, 9, 3, '#ffd76a'); }),
    house: item(({ rect, line, p }) => { rect(3, 8, 12, 13, '#b48f5b'); for (let k = 0; k < 6; k++) line(7 - k, 2 + k, 8 + k, 2 + k, k % 2 ? '#a8453f' : '#c1564f'); rect(7, 10, 8, 13, '#553a27'); p(4, 10, '#ffe39a'); p(11, 10, '#ffe39a'); }) };
  const H = ['.kk...kk.', 'krrk.krrk', 'krwrkrrrk', 'krrrrrrrk', 'krrrrrrRk', '.krrrrRk.', '..krrRk..', '...kRk...', '....k....'], FD = ['.....kkk.', '....kbbbk', '...kbtbbk', '...kbbbbk', '...kbbbk.', '..kkkkk..', '.kwk.....', 'kwwk.....', '.kk......'], DR = ['....k....', '...kak...', '..kaaak..', '.kwaaaAk.', 'kwaaaaaAk', '.kaaaaAk.', '..kaaAk..', '...kAk...', '....k....'];
  const small = (rows, pal) => R8.art(rows, pal), ICO = { heart: small(H, { k: '#2a0610', r: '#ff2f3f', R: '#b5142a', w: '#ffd0d0' }), food: small(FD, { k: '#24120a', b: '#a8642c', t: '#e0a468', w: '#f2ecdc' }), drop: small(DR, { k: '#08233a', a: '#46d3ff', A: '#1c86c4', w: '#dffaff' }) };
  let it = (n, u = 1) => sprite(ITEMS[n], u + 'rem', 'it').outerHTML;
  const memo = {}, it0 = it; it = (n, u = 1) => memo[n + u] ||= it0(n, u);
  const ic = (n, u = 1) => sprite(ICO[n], u + 'rem').outerHTML;

  // ---- game-font text ---------------------------------------------------------------------------------------
  const css = c => c.startsWith('color(srgb') ? str(c.match(/[\d.]+/g).slice(0, 3).map(v => v * 255)) : R8.toHex(c); // color-mix() answers in 0..1
  const inked = {};
  function gameText(t, colour, look, bold, z) {
    const key = [t, colour, look, bold, z].join('|'); let s = inked[key];
    if (!s) { let b = R8.textCanvas(t, colour, false); if (bold) { const q = canvas(b.width + 1, 9), g = q.getContext('2d'); g.drawImage(b, 0, 0); g.drawImage(b, 1, 0); b = q; }
      const c = canvas(b.width + 1, 10), g = c.getContext('2d'), sh = canvas(b.width, 9), q = sh.getContext('2d'); q.drawImage(b, 0, 0); q.globalCompositeOperation = 'source-in'; q.fillStyle = look === 1 ? '#080919' : mix('#000000', colour, .25); q.fillRect(0, 0, 999, 9);
      for (const [x, y] of look === 1 ? [[0, 0], [1, 0], [2, 0], [0, 1], [2, 1], [0, 2], [1, 2], [2, 2]] : look ? [[2, 2]] : []) g.drawImage(sh, x, y); g.drawImage(b, 1, 1); s = inked[key] = [c.toDataURL(), c.width]; }
    const i = document.createElement('i'); i.className = 'gt'; i.setAttribute('aria-hidden', 'true'); i.style.cssText = `width:${s[1] * z}rem;height:${10 * z}rem;margin:${-z}rem ${-z}rem ${-z}rem ${-z}rem;background-image:url(${s[0]})`; return i; }
  function pix(root, look) { // replaces every text node by game-font pixels; .wr text may break between words
    const w = document.createTreeWalker(root, NodeFilter.SHOW_TEXT), list = [], rem = parseFloat(getComputedStyle(document.documentElement).fontSize); while (w.nextNode()) if (w.currentNode.data.trim() && !w.currentNode.parentElement.closest('.sr,.smooth')) list.push(w.currentNode);
    for (const n of list) { const p = n.parentElement, cs = getComputedStyle(p), z = Math.max(1, Math.round(parseFloat(cs.fontSize) / rem / 9.4)), col = css(cs.color), t = n.data.replace(/\s+/g, ' ').replace(/[’]/g, "'").replace(/−/g, '-').replace(/± ?/g, '+/-'), up = cs.textTransform === 'uppercase' ? t.toUpperCase() : t, words = p.closest('.wr') ? up.trim().split(' ') : [up.trim()], f = document.createDocumentFragment();
      const lead = /^\s/.test(t) && n.previousSibling, end = /\s$/.test(t) && n.nextSibling; words.forEach((q, i) => { const s = gameText(q, col, p.closest('.sk-stone .p') && !p.closest('.s') ? 0 : look, look === 2 && z === 1 && +cs.fontWeight >= 600, z); if (i || lead) s.style.marginLeft = 3 * z + 'rem'; if (i === words.length - 1 && end) s.style.marginRight = 3 * z + 'rem'; f.append(s); }); f.append($(up, 'sr', 'span')); n.replaceWith(f); }
    return root; }

  // ---- HUD pieces ----------------------------------------------------------------------------------------------
  const row = (l, v, c = '') => `<p><span>${l}</span><b class="${c}">${v}</b></p>`;
  const badge = (i, col, body, cls = '') => $(`<i class="bdg" style="--b:${col}">${it(i)}</i><div class="pn">${body}</div>`, 'cd ' + cls);
  const meter = (p, c = '') => `<div class="mt ${c}"><i style="width:${p}%"></i></div>`;
  const cards = (k = 3) => el('div', 'stk', ...[badge('clock', '#54391f', row('Jacob’s Contest', 'Now', 'ok')), badge('hoe', '#3f5a34', row('Farming XP/h', '1.3M')), badge('bone', '#5a3f2a', row('Rabbit 75', 'LEGENDARY', 'gold') + row('To level 76', '65.2%') + meter(65))].slice(0, k));
  const PLACES = { Field: ['The Garden', '#7be88f', [['coin', 'Purse', '23,056,953', '#ffb547'], ['', 'Copper', '4,432', '#ff7a7a'], ['', 'Sowdust', '287,461', '#5fd58a']], 'Plot 4 has 3 pests'], Snow: ['Jerry’s Workshop', '#8fe6ff', [['coin', 'Purse', '23,056,953', '#ffb547'], ['', 'North Stars', '1,204', '#ff9ad5']], 'Next gift in 2m 10s'], Cave: ['Crystal Hollows', '#c79bff', [['coin', 'Purse', '23,056,953', '#ffb547'], ['', 'Powder', '812,400', '#7fe8ff']], 'Goblin Slayer 62%'], Crimson: ['Crimson Isle', '#ff9f6b', [['coin', 'Purse', '23,056,953', '#ffb547'], ['', 'Reputation', '4,310', '#ff7a7a']], 'Town Board'], Dungeon: ['Catacombs F7', '#ff8a94', [['', 'Time', '4:12', '#8fe6ff'], ['', 'Keys', '0', '#c3c7ee'], ['', 'Cleared', '62%', '#ffe07a']], 'Clear the rooms'] };
  const board = w => { const [p, c, rows, task] = PLACES[w]; return $(`<b class="pl" style="color:${c}">${p}</b><u></u>${rows.map(r => `<p>${r[0] ? it(r[0], .5) : ''}<span>${r[1]}</span><s></s><b style="color:${r[3]}">${r[2]}</b></p>`).join('')}<u></u><p><span>Objective</span></p><p><span style="color:#ffe07a">${task}</span></p>`, 'sb pn'); };
  const chat = () => $(['<s class="aq">[264]</s> <s class="aq">[MVP+] Lumen</s>: anyone up for dungeons?', '<s class="gr">Guild ></s> <s class="aq">[MVP+] Corvid</s>: guild meeting at 8', '<s class="or">RARE DROP!</s> <s class="bl">Summoning Eye</s>', 'You sold <s class="wh">Enchanted Bread</s> for <s class="or">5 coins</s>'].map(t => `<p>${t}</p>`).join(''), 'ct');
  const boss = (v = 0) => $([['2x Powder', '6:34', 100, '#6d68d8'], ['The Watcher', '60%', 60, '#ff6f86']].map(([n, t, p, c]) => `<div class="bb" style="--c:${c};--p:${p}%"><p><b>${n}</b><b>${t}</b></p><div class="tr"><i></i></div></div>`).join(''), 'bs bs' + v);
  const HB = ['hoe', 'sword', 'bow', 'scythe', '', 'wheat', 'book', 'chest', 'star'];
  function stats(look) { return look ? $(`<div>${ic('heart').repeat(10)}</div><div>${ic('food').repeat(10)}</div>`, 'hrt') : $(`<div class="st hp"><b>1,450</b>${ic('heart')}<div class="cap"><i style="width:88%"></i></div></div><div class="st mp"><b>1,290</b>${ic('drop')}<div class="cap"><i style="width:100%"></i></div></div>`, 'bars'); }
  function hotbar(v = 0, sel = 0) { return $(HB.map((x, i) => `<button type="button" data-s="${i}" aria-label="slot ${i + 1}" class="hs ${i === sel ? 'on' : ''}" style="--d:${Math.abs(i - sel)}">${x ? it(x) : ''}${x === 'wheat' ? '<em>64</em>' : ''}</button>`).join(''), 'hb hb' + v); }
  function xpbar(v, p, lv, col = 0) { const f = Math.max(0, Math.min(100, p)), n = `<b class="lv">${lv}</b>`; const h = [() => `${n}<div class="xv"><i style="width:${f}%"></i></div>`, () => `${n}<div class="cap"><i style="width:${f}%"></i></div>`, () => `${n}<div class="hl"><i style="width:${f}%"></i></div>`, () => `${n}<div class="tn">${Array.from({ length: 10 }, (_, i) => `<s><i style="width:${Math.max(0, Math.min(100, f * 10 - i * 100))}%"></i></s>`).join('')}</div>`, () => `<div class="tk"><i style="height:${f}%"></i>${n}</div>`][v](); return $(h, `xp xp${v} xc${col}`); }
  const cluster = (o) => el('div', `clu look${o.look} v${o.xp}`, stats(o.look), xpbar(o.xp, o.p ?? 34, o.lv ?? 42, o.col), hotbar(o.hb, o.sel));
  function held(n = 'hoe') { const s = sprite(ITEMS[n], '9rem').style.backgroundImage, d = document.createElement('div'); d.className = 'held'; for (let i = 0; i < 14; i++) { const l = document.createElement('i'); l.style.cssText = `background-image:${s};transform:translateZ(${i * .62}rem);${i < 13 ? 'filter:brightness(.62)' : ''}`; d.append(l); } return el('div', 'hand', d); }

  const LOOK = ['ov', 'lt', 'cl'];
  function game(o, ...extra) { // a whole screen of play; o says which parts are there
    const g = el('div', 'gm ' + LOOK[o.look]); const add = n => n && g.append(n);
    if (o.held !== 0) add(held(o.held)); add(o.cards === undefined ? cards() : o.cards); add(o.board === undefined ? board(o.world) : o.board); if (o.chat !== 0) add(o.chat || chat()); if (o.boss !== 0) add(o.boss || boss()); add($('', 'cross')); add(o.clu === 0 ? null : cluster({ look: o.look, xp: o.xp ?? 0, hb: o.hb ?? 0, sel: o.sel ?? 0, p: o.p, lv: o.lv, col: o.col }));
    extra.filter(Boolean).forEach(add); return g; }
  return { $, el, it, ic, ITEMS, pix, gameText, badge, row, meter, cards, board, chat, boss, stats, hotbar, xpbar, cluster, game, PLACES, mix, dark, pale, hex, str, LOOK };
})();
