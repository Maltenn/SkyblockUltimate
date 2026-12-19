/* Round 9: options to compare for what Marc sent back in round 8. Own drawings, sample data. */
(async () => {
  const { el, art, sprite, canvas, icon } = R8;
  const $ = (h, c = '', t = 'div') => { const n = document.createElement(t); n.className = c; n.innerHTML = h; return n; };
  const view = location.hash.slice(1) || window.R9_VIEW || 'settings', st = {}, stage = document.getElementById('stage'), top = document.getElementById('top');

  // Items of our own for slots and buttons.
  const P = { k:'#16182e', b:'#8a5a2e', t:'#c98d4e', g:'#f0c541', G:'#b9822a', s:'#dfe4ff', d:'#8f97c4', e:'#3fd47c', E:'#1f8a4b', r:'#e0525f', R:'#8e2836', p:'#a78bff', P:'#5e45c0', a:'#6fd8ff', A:'#2c86c2', w:'#ffffff' };
  const A = {
    sword: ['.......kk', '......kak', '.....kaAk', '....kaAk.', 'k..kaAk..', 'kbkaAk...', '.kbAk....', '.kbbk....', 'kbkkbk...'],
    chest: ['kkkkkkkkk', 'ktttttttk', 'kbbbbbbbk', 'kkkkgkkkk', 'kbbbgbbbk', 'kbtttttbk', 'kbbbbbbbk', 'kkkkkkkkk'],
    gem: ['..kkkkk..', '.kaawaak.', 'kaawaaaAk', 'kaaaaaAAk', '.kaaaAAk.', '..kaAAk..', '...kAk...', '....k....'],
    coin: ['..kkkk..', '.kggggk.', 'kgwggGgk', 'kgwgGGgk', 'kgggGGgk', 'kggggGgk', '.kgGGGk.', '..kkkk..'],
    emerald: ['..kkkk..', '.keeeek.', 'kewweEEk', 'kewweEEk', 'keeeeEEk', 'keeeEEEk', '.keEEEk.', '..kkkk..'],
    book: ['.kkkkkkk.', 'kppppppPk', 'kpwwwwpPk', 'kppppppPk', 'kppppppPk', 'kssssssPk', 'kPPPPPPPk', '.kkkkkkk.'],
    bone: ['.....kkk.', '....kssk.', '.....kssk', '....ksdkk', '...ksdk..', 'kkksdk...', 'kssdk....', '.kssk....', '..kk.....'],
    plate: ['kk...kk', 'kdkkkdk', 'kdddddk', '.kdsdk.', '.kdsdk.', '.kdddk.', '.kkkkk.'],
    star: ['....k....', '...kwk...', '...kwk...', 'kkkwswkkk', 'kwwsssswk', '.kkssskk.', '..ksssk..', '.kskkksk.', '.kk...kk.'],
    compass: ['..kkkkk..', '.ksssssk.', 'ksddrddsk', 'ksdrrddsk', 'ksdddkdsk', 'ksddkddsk', '.ksssssk.', '..kkkkk..'],
    wheat: ['...g.g.g.', '..ggggg..', '...gGg.g.', '.g.gGgg..', '..ggGg...', '...gG....', '....G....', '....G....', '....G....'],
    fire: ['....r....', '...rr....', '..rrgr...', '.rrggrr..', '.rgggrr..', '.rgwwgr..', '..rwwr...'] };
  const it = (n, u = '1.35rem') => sprite(art(A[n], P), u).outerHTML;
  const NAV = [['Storage', 'chest'], ['Pets', 'bone'], ['Wardrobe', 'plate'], ['Sacks', 'coin'], ['Auctions', 'gem'], ['Bazaar', 'emerald'], ['Warps', 'compass'], ['Skills', 'book']];
  const pix = n => { document.body.append(n); R8.pixelate(n); n.remove(); return n; }; // pixelate reads computed colours

  function scene(kind) {
    const c = document.getElementById('scene') || document.body.appendChild(Object.assign(canvas(320, 180), { id: 'scene' })), g = c.getContext('2d');
    let s = 9; const r = () => (s = s * 16807 % 2147483647) / 2147483647;
    const R = (x, y, w, h, f) => { g.fillStyle = f; g.fillRect(x, y, w, h); };
    const blocks = (y0, y1, z, cols) => { for (let y = y0; y < y1; y += z) for (let x = 0; x < 320; x += z) {
      R(x, y, z, z, cols[r() * cols.length | 0]);
      for (let i = 0; i < z; i++) R(x + (r() * (z - 1) | 0), y + (r() * z | 0), 2, 1, r() > .5 ? '#ffffff12' : '#00000022'); } };
    if (kind === 'Cave') { blocks(0, 180, 10, ['#23232b', '#292933', '#1d1d26', '#2f2f3b']); for (let i = 0; i < 14; i++) R(r() * 310 | 0, r() * 170 | 0, 4, 3, ['#4fd6d0', '#e0a83c', '#b04fe0'][i % 3]); return; }
    if (kind === 'Snow') { R(0, 0, 320, 180, '#cfdcf2'); blocks(70, 180, 10, ['#f2f6ff', '#e6edfb', '#dbe5f7', '#f8fbff']); blocks(30, 80, 10, ['#ffffff', '#eaf0fc']); return; }
    for (let y = 0; y < 96; y += 4) R(0, y, 320, 4, `rgb(${104 + y * .9},${152 + y * .65},${226 + y * .15})`);
    for (const [x, y, w] of [[20, 18, 50], [120, 34, 60], [230, 14, 64]]) { R(x, y, w, 8, '#ffffffc8'); R(x + 10, y - 5, w - 24, 5, '#ffffffc8'); }
    blocks(96, 180, 8, ['#5b9440', '#66a148', '#528a3a', '#5f9a43']);
    for (const x of [24, 226, 282]) { R(x + 10, 74, 6, 26, '#5d4128'); for (let i = 0; i < 12; i++) R(x - 3 + i % 4 * 8, 46 + (i / 4 | 0) * 10, 8, 10, ['#3c7a35', '#468a3d', '#336b2d'][i % 3]); }
  }

  const FEATURES = [['Crop milestones', 'Ranks crops by XP per hour.', 1], ['Blocks per second', 'How many crops you break per second.', 1], ['Composter', 'Fuel, organic matter and time left.', 0], ['Visitors', 'What each visitor wants and pays.', 1],
    ['Pest timer', 'When the next pest can spawn.', 0], ['Jacob’s contest', 'Next contest’s crops and start time.', 1], ['Spray advice', 'Which spray each plot needs.', 0], ['Farming speed', 'Your speed and angle.', 1]];
  const CHAT = [['a', '[MVP+]', '#6fe3ff', 'Lumen', 'anyone up for dungeons?'], ['p', '[MVP+]', '#6fe3ff', 'BlueWisp', 'ready?'], ['p', '[VIP]', '#7be87b', 'Mallow', 'yep, warp us'],
    ['s', '', '', '', 'You sold <s style="color:#fff">Enchanted Bread</s> for <s style="color:#ffd27a">5 coins</s>'], ['g', '[MVP+]', '#6fe3ff', 'Corvid', 'guild meeting at 8, bring your best gear and some ideas'],
    ['d', '[MVP+]', '#6fe3ff', 'Sunfinch', 'trade me when you can'], ['s', '', '', '', '<s style="color:#ffb547">RARE DROP!</s> Summoning Eye <s style="color:#7fe8ff">+246% Magic Find</s>'], ['a', '[VIP]', '#7be87b', 'Pip', 'selling 3 stacks of wheat']];
  const MORE = [['p', '[MVP+]', '#6fe3ff', 'BlueWisp', 'joining now'], ['g', '[VIP]', '#7be87b', 'Mallow', 'gz on the drop!'], ['a', '', '#c9cdea', 'Okapi', 'where is the Elder?'], ['s', '', '', '', '<s style="color:#7be87b">+12 Farming XP</s>'], ['d', '[VIP]', '#7be87b', 'Pip', 'can you lend me your hoe for the contest later today?']];
  let opened = -1, fresh = 0, purse = 8412906, next = 0;

  const V = {
    settings: { shade: 1, def: { v: 1, c: 2 }, g: [['v', 'Rows', ['1 Blocks', '2 Lit blocks', '3 On and off', '4 Lamp tiles']], ['c', 'Colours', ['Purple and grey', 'Green and red', 'Green and grey', 'Blue and orange']]], draw() {
      const v = st.v, fixed = v === 2 ? '<span class="seg"><s>ON</s><s>OFF</s></span>' : v === 3 ? '<span class="lamp"></span>' : 0;
      const p = $(`<h3>Garden</h3><div class="list ${v === 3 ? 'tiles' : ''}"></div>`, 'sf set ' + ['', 'gr', 'gg', 'ob'][st.c]), list = p.lastChild;
      FEATURES.forEach((f, i) => {
        const on = f[2], s = fixed || `<span class="sw">${on ? 'ON' : 'OFF'}</span>`, label = `<span class="x"><b>${f[0]}</b><small>${f[1]}</small></span>`;
        const row = $(v === 3 ? s + label + '<span class="edit">Edit</span>' : label + icon('right', '#9196c8').outerHTML + s, `bt row ${on ? 'on1' : 'off'} ${v === 1 ? 'fill' : ''}`);
        const flip = () => { f[2] = on ? 0 : 1; keep(); };
        row.tabIndex = 0; row.setAttribute('role', 'switch'); row.setAttribute('aria-checked', !!on);
        row.onclick = e => { if (v === 3 ? !e.target.closest('.edit') : e.target.closest('.sw,.seg')) flip(); else { opened = opened === i ? -1 : i; keep(); } };
        row.onkeydown = e => { if (e.key === ' ' || e.key === 'Enter') { e.preventDefault(); flip(); } };
        list.append(row); if (opened === i) list.append($('<span class="x">Show</span><span class="bt on">When active</span><span class="bt">Always</span>', 'well open'));
      });
      return p; } },

    chest: { shade: 1, def: { v: 2, f: 0 }, g: [['v', 'Buttons', ['1 Tabs on top', '2 Side list', '3 Named row', '4 One button']], ['f', 'Font', ['Oxanium', 'Narrow', 'Minecraft']]], draw() {
      const slot = (x, n) => `<div class="sl well">${x ? it(x, '1.5rem') : ''}${n ? `<em>${n}</em>` : ''}</div>`, narrow = st.f === 1 ? 'ba' : '', w = $('', 'cw ' + narrow);
      const up = { 0: ['chest', 12], 4: ['sword'], 11: ['gem', 64], 13: ['coin', 32], 20: ['star'], 22: ['emerald', 9] }, inv = { 0: ['book', 16], 1: ['gem', 64], 4: ['wheat', 64], 10: ['compass'], 13: ['bone', 3], 21: ['fire', 8], 27: ['sword'], 28: ['plate'], 31: ['emerald', 2], 35: ['star'] };
      const grid = (m, from, n) => `<div class="grid">${Array.from({ length: n }, (_, i) => slot(...(m[from + i] || []))).join('')}</div>`;
      const buttons = label => NAV.map((n, i) => `<button class="bt ${i === st.sel ? 'on' : ''}" data-i="${i}" title="${n[0]}" aria-label="${n[0]}">${it(n[1], '1.2rem')}${label ? `<span>${n[0]}</span>` : ''}</button>`).join('');
      const ch = $(`<h3><span class="x">Ender Chest</span>${st.v === 3 ? '<button class="bt" data-go>Go to</button>' : ''}</h3>${grid(up, 0, 27)}<div class="gap"></div>${grid(inv, 0, 27)}<div class="gap"></div>${grid(inv, 27, 9)}${st.v === 2 ? `<div class="named nav">${buttons(1)}</div>` : ''}`, 'sf ch ' + narrow);
      if (st.v === 0) ch.append($(buttons(0), 'tabs9 nav'));
      if (st.v === 1) w.append($(buttons(1), 'rail nav'));
      if (st.v === 3 && st.open) ch.append($(buttons(1), 'sf menu9 nav'));
      w.append(ch);
      w.onclick = e => { const x = e.target.closest('[data-i]'); if (e.target.closest('[data-go]')) st.open = !st.open; else if (x) { st.sel = +x.dataset.i; st.open = 0; } else return; draw(); };
      return st.f === 2 ? pix(w) : w; } },

    chat: { def: { v: 3, b: 0, s: 0, open: 0, a: 72 }, extra: 'chat', g: [['v', 'Alignment', ['1 Today', '2 Indent', '3 Name column', '4 Colour bar', '5 Name above']], ['b', 'While playing', ['Clear', 'Outline', 'Strips', 'Fade', 'Panel']], ['s', 'World', ['Sky', 'Cave', 'Snow']]], draw() {
      const v = st.v, hud = $('', `hudl ${['', 'hang', 'col', 'bar9', 'grp9'][v]} ${st.open ? 'pan' : ['', 'out9', 'strip', 'fade9', 'pan'][st.b]}`); hud.style.setProperty('--a', st.open ? st.a / 100 : .6);
      const tag = { p: ['#7aa7ff', 'Party'], g: ['#5fd58a', 'Guild'], d: ['#ff8ee0', 'From'], a: ['#8d93bd', ''], s: ['#efc368', ''] };
      for (const m of CHAT.slice(st.open ? -14 : -7)) {
        const [c, rank, colour, name, text] = m, t = tag[c], dot = v === 3 ? '<i></i>' : '', body = `<span class="msg">${text}</span>`;
        const who = `<span class="who">${v !== 3 && v !== 2 && t[1] ? `<s style="color:${t[0]}">${t[1]} &gt; </s>` : ''}<s style="color:${colour}">${v === 2 || v === 3 ? '' : rank + ' '}${name}</s>${v < 2 ? ': ' : ''}</span>`;
        const l = $(dot + (c === 's' ? '' : who) + body, 'cl ' + (c === 's' ? 'sys' : '')); l.style.setProperty('--c', t[0]);
        if (m !== CHAT.at(-1) || !fresh) l.style.animation = 'none'; hud.append(l);
      }
      const box = el('div', '', hud, $('', 'cross'));
      if (st.open) { hud.append($(['All', 'Chat', 'Guild', 'System'].map((x, i) => `<span class="bt ${i ? '' : 'hero'}">${x}</span>`).join(''), 'ctabs')); box.append($('_', 'well inp')); }
      return box; } },

    scoreboard: { def: { v: 0, f: 0, m: 1, s: 0 }, extra: 'earn', g: [['v', 'Style', ['1 Clear glass', '2 Frame only', '3 Side line', '4 Icons', '5 Split rows']], ['f', 'Font', ['Oxanium', 'Narrow', 'Minecraft']], ['m', 'Change', ['Flash', 'Rise', 'None']], ['s', 'World', ['Sky', 'Cave', 'Snow']]], draw() {
      const n = purse.toLocaleString('en-US'), an = fresh ? ['flash', 'rise', ''][st.m] : '';
      const k = (i, l, v, c, a = '') => `<p>${st.v === 3 ? it(i, '1rem') : `<span>${l}</span>`}<span style="color:${c}" class="${a}">${v}</span></p>`;
      const sb = $(`<p><b style="color:#fff">Village</b><span class="t">10:40pm</span></p>${st.v < 2 ? '<div class="hr"></div>' : ''}${k('coin', 'Purse', n, '#ffd27a', an)}${k('gem', 'Bits', '14,250', '#8fe6ff')}${k('compass', 'Next', 'Talk to the Elder', '#fff3a8')}`, `sb g${st.v + 1} ${st.f === 1 ? 'ba' : ''}`);
      const line = (t, c = '#ffffff') => `<p style="color:${c}">${t}</p>`, pair = (a, b, c) => `<p><s>${a}</s><s style="color:${c}">&nbsp;</s><s style="color:${c};font-weight:500">${b}</s></p>`;
      const old = pix($(line('SKYBLOCK', '#ffff55') + line('12/19/26 m24B', '#aaaaaa') + line('') + line('Late Winter 14th') + line('10:40pm', '#aaaaaa') + line('Village', '#55ffff') + line('') + pair('Purse:', n, '#ffaa00') + pair('Bits:', '14,250', '#55ffff') + line('') + line('Objective') + line('Talk to the Elder', '#ffff55') + line('') + line('www.hypixel.net', '#ffff55'), 'sb old9'));
      old.querySelectorAll('p').forEach(p => p.style.gap = '4rem');
      if (st.f === 2) { sb.style.textShadow = 'none'; pix(sb); }
      return el('div', '', el('div', 'side9', el('div', '', $('The normal one', 'cap'), old), el('div', '', $('Ours', 'cap'), sb))); } },

    cards: { def: { v: 2, s: 0, a: 78 }, extra: 'alpha', g: [['v', 'Style', ['1 Today', '2 Title bar', '3 Icon block', '4 Edge', '5 Big number']], ['s', 'World', ['Sky', 'Cave', 'Snow']]], draw() {
      const D = [['Farming 47', 'wheat', '#f0c541', '1.2M', 'XP per hour', 'To level 48', '34m', 62], ['Revenant V', 'sword', '#ff8a94', '+4.1M', 'coins profit', 'Per boss', '410k'], ['Pests', 'fire', '#ff9f6b', '4', 'alive', 'Next spawn', '1m 20s'],
        ['Rabbit 75', 'bone', '#ffb547', '65%', 'to level 76', 'XP per hour', '240k', 65], ['God Potion', 'star', '#b7b4ff', '11h 20m', 'left', 'Cookie', '2d 4h'], ['Forge', 'gem', '#6fd8ff', '2 of 5', 'ready', 'Drill engine', '3h 12m']];
      const w = $('', 'cards'); w.style.setProperty('--a', st.a / 100);
      for (const [t, i, c, big, sub, l, r, m] of D) {
        const rows = `<p><span>${sub[0].toUpperCase() + sub.slice(1)}</span><b>${big}</b></p><p><span>${l}</span><b>${r}</b></p>`, mt = m ? `<div class="mt"><i style="width:${m}%"></i></div>` : '';
        const d = $([`<h4>${t}</h4>${rows}${mt}`, `<h4>${it(i, '1rem')}${t}</h4><div class="in">${rows}${mt}</div>`, `<div class="tile">${it(i, '2rem')}</div><div class="in"><h4>${t}</h4><p><b style="color:${c}">${big}</b><span>${sub}</span></p>${mt}</div>`,
          `<h4>${t}</h4>${rows}${mt}`, `<h4>${t}</h4><div class="big">${big}</div><p>${sub}</p>${mt}`][st.v], `cd k${st.v + 1} ${st.v === 3 ? '' : 'bgc'}`);
        d.style.setProperty('--c', c); w.append(d);
      }
      return w; } },

    tooltips: { shade: 1, def: { v: 1, e: 0, t: 0, shift: 0 }, extra: 'shift', g: [['v', 'Style', ['1 Clean', '2 Colour head', '3 Stat blocks', '4 Light']], ['e', 'Enchants', ['Best only', 'All, calm', 'Count']], ['t', 'Item', ['Hyperion', 'Golden Dragon']]], draw() {
      const pet = st.t === 1, red = '#ff7a7a', blue = '#7fe8ff', stats = pet ? [['Strength', '+75', red], ['Attack Speed', '+50%', '#ffe07a'], ['Magic Find', '+15', blue]] : [['Damage', '+325', red], ['Strength', '+356', red], ['Crit Damage', '+70%', '#8fb2ff'], ['Attack Speed', '+7%', '#ffe07a'], ['Intelligence', '+447', blue], ['Ferocity', '+33', red]];
      const best = ['Ultimate Wise V', 'Critical VII', 'Ender Slayer VII', 'Giant Killer VII', 'Luck VII', 'Sharpness VII'], rest = ['Cleave VI', 'Cubism VI', 'Fire Aspect III', 'Impaling III', 'Lethality VI', 'Looting V', 'Prosecute VI', 'Scavenger V', 'Smite VII', 'Vampirism VI', 'Venomous VI'];
      const en = pet ? '' : st.e === 2 ? '<p><span>Enchants</span><b>17</b></p>' : `<div class="en">${best.map((x, i) => `<span class="${i ? 'mx' : 'ul'}">${x}</span>`).join('')}${st.e ? rest.map(x => `<span>${x}</span>`).join('') : '<span class="muted">11 more</span>'}</div>`;
      const val = pet ? [['Level 100', '570M'], ['Held item', '30M']] : [['Hyperion', '1.05B'], ['Stars', '484M'], ['Enchants', '315M'], ['Scrolls', '180M'], ['Gems', '41M']], sum = pet ? '600M' : '2.07B';
      const S = st.v === 2 ? `<div class="stat3">${stats.map(s => `<div><b style="color:${s[2]}">${s[1]}</b><small>${s[0]}</small></div>`).join('')}</div>` : stats.map(s => `<p><span>${s[0]}</span><b style="color:${s[2]}">${s[1]}</b></p>`).join('');
      const ability = `<p><b style="color:#ffc46b">${pet ? 'Legendary Treasure' : 'Wither Impact'}</b><span class="muted">${pet ? '' : '150 mana'}</span></p><div>${pet ? 'More damage for every million coins in your bank.' : 'Teleport 10 blocks, then hit nearby enemies for <b style="color:#ff7a7a">109,088</b>.'}</div>`;
      const tip = $(`<div class="hd">${st.v === 3 ? '' : `<div class="well slot9">${it(pet ? 'bone' : 'sword', '2rem')}</div>`}<div><h3>${pet ? 'Golden Dragon' : 'Withered Hyperion'}</h3><div class="kind">${pet ? 'Legendary pet, level 100' : 'Mythic sword <s style="color:#ffb547">★★★★★</s>'}</div></div></div>`
        + (st.shift ? '' : `<div class="sec">${S}</div>${en ? `<div class="sec">${en}</div>` : ''}<div class="sec">${ability}</div>`)
        + `<div class="sec">${st.shift ? val.map(x => `<p><span>${x[0]}</span><b>${x[1]}</b></p>`).join('') + '<div class="hr"></div>' : ''}<p><span>Value</span><b class="gold">${sum}</b></p></div>`, `tip sf u${st.v + 1}`);
      tip.style.setProperty('--rar', pet ? '#ffb547' : '#ff7ae0'); return tip; } } };

  const cfg = V[view]; Object.assign(st, cfg.def);
  function draw() { document.body.classList.toggle('shade', !!cfg.shade); scene(['Sky', 'Cave', 'Snow'][st.s || 0]); stage.replaceChildren(cfg.draw()); fresh = 0; }
  function keep() { const y = stage.querySelector('.list').scrollTop; draw(); stage.querySelector('.list').scrollTop = y; }
  function bar() {
    const button = (t, on, f) => { const b = $(t, 'bt ' + (on ? 'hero' : ''), 'button'); b.type = 'button'; b.setAttribute('aria-pressed', !!on); b.onclick = () => { f(); bar(); draw(); }; return b; };
    top.replaceChildren(...cfg.g.map(([k, l, o]) => { const g = $(`<i>${l}</i>`, 'grp'); g.append(...o.map((t, i) => button(t, st[k] === i, () => { st[k] = i; }))); return g; }));
    const g = $('', 'grp'), range = (lo, hi) => { const n = $(`<i>Opacity</i><input type="range" aria-label="Opacity" min="${lo}" max="${hi}" value="${st.a}"><span>${st.a}%</span>`, 'grp'); n.children[1].oninput = e => { st.a = +e.target.value; n.lastChild.textContent = st.a + '%'; draw(); }; return n; };
    if (cfg.extra === 'chat') { g.append(button(st.open ? 'Close chat' : 'Open chat', st.open, () => { st.open = !st.open; }), button('New message', 0, () => { CHAT.push(MORE[next++ % MORE.length]); fresh = 1; })); if (st.open) g.append(range(40, 95)); }
    if (cfg.extra === 'earn') g.append(button('Earn coins', 0, () => { purse += 1250; fresh = 1; }));
    if (cfg.extra === 'alpha') g.append(range(30, 100));
    if (cfg.extra === 'shift') g.append(button('Hold Shift', st.shift, () => { st.shift = !st.shift; }));
    if (g.childNodes.length) top.append(g);
    stage.style.top = top.offsetHeight + 'px';
  }
  await R8.ready; await Promise.all(['500 20px OX', '600 20px OX', '500 20px BA', '600 20px BA'].map(f => document.fonts.load(f)));
  bar(); draw(); R8.onScale(() => { bar(); draw(); });
  window.R9 = { go: o => { Object.assign(st, o); bar(); draw(); } };
})();
