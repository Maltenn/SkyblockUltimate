/* Round 10: options to compare for what Marc and Lucas sent back in round 9. Own drawings, sample data. */
(async () => {
  const { el, art, sprite, canvas, icon } = R8;
  const $ = (h, c = '', t = 'div') => { const n = document.createElement(t); n.className = c; n.innerHTML = h; return n; };
  const view = location.hash.slice(1) || window.R10_VIEW || 'tooltips', st = {}, stage = document.getElementById('stage'), top = document.getElementById('top');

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

  const CHAT = [['a', '[MVP+]', '#6fe3ff', 'Lumen', 'anyone up for dungeons?'], ['p', '[MVP+]', '#6fe3ff', 'BlueWisp', 'ready?'], ['p', '[VIP]', '#7be87b', 'Mallow', 'yep, warp us'],
    ['s', '', '', '', 'You sold <s style="color:#fff">Enchanted Bread</s> for <s style="color:#ffd27a">5 coins</s>'], ['g', '[MVP+]', '#6fe3ff', 'Corvid', 'guild meeting at 8, bring your best gear and some ideas'],
    ['d', '[MVP+]', '#6fe3ff', 'Sunfinch', 'trade me when you can'], ['s', '', '', '', '<s style="color:#ffb547">RARE DROP!</s> Summoning Eye <s style="color:#7fe8ff">+246% Magic Find</s>'], ['a', '[VIP]', '#7be87b', 'Pip', 'selling 3 stacks of wheat']];

  // ---- tooltips, from the ground up -------------------------------------------------------------
  const ITEMS = [
    { icon: 'sword', name: 'Withered Hyperion', kind: 'Sword', rarity: 'Mythic', rar: '#ff7ae0', mc: '#ff55ff', stars: 5, stats: [['Damage', '+325', '#ff7a7a', '❁'], ['Strength', '+356', '#ff7a7a', '❁'], ['Crit Damage', '+70%', '#8fb2ff', '☠'], ['Attack Speed', '+7%', '#ffe07a', '⚔'], ['Intelligence', '+447', '#7fe8ff', '✎'], ['Ferocity', '+33', '#ff7a7a', '⫽']],
      best: ['Ultimate Wise V', 'Critical VII', 'Ender Slayer VII', 'Giant Killer VII', 'Luck VII', 'Sharpness VII'], rest: ['Cleave VI', 'Cubism VI', 'Fire Aspect III', 'Impaling III', 'Lethality VI', 'Looting V', 'Prosecute VI', 'Scavenger V', 'Smite VII', 'Vampirism VI', 'Venomous VI'],
      ab: ['Wither Impact', 'Teleport 10 blocks, then hit nearby enemies.', '150 mana'], val: '2.07B', parts: [['Hyperion', '1.05B'], ['Stars', '484M'], ['Enchants', '315M'], ['Scrolls', '180M']] },
    { icon: 'bone', name: 'Golden Dragon', kind: 'Pet, level 100', rarity: 'Legendary', rar: '#ffb547', mc: '#ffaa00', stars: 0, stats: [['Strength', '+75', '#ff7a7a', '❁'], ['Attack Speed', '+50%', '#ffe07a', '⚔'], ['Magic Find', '+15', '#7fe8ff', '✯']], best: [], rest: [],
      ab: ['Legendary Treasure', 'More damage for every million coins in your bank.', ''], val: '600M', parts: [['Level 100', '570M'], ['Held item', '30M']] },
    { icon: 'plate', name: 'Necron’s Chestplate', kind: 'Chestplate', rarity: 'Legendary', rar: '#ffb547', mc: '#ffaa00', stars: 5, stats: [['Health', '+480', '#ff7a7a', '❤'], ['Defense', '+260', '#7be87b', '❈'], ['Strength', '+80', '#ff7a7a', '❁'], ['Crit Damage', '+60%', '#8fb2ff', '☠']],
      best: ['Legion V', 'Growth VII', 'Protection VII'], rest: ['Rejuvenate V', 'Thorns III', 'True Protection I'], ab: ['Witherborn', 'A wither orb hits the closest enemy every second.', ''], val: '214M', parts: [['Chestplate', '92M'], ['Stars', '61M'], ['Enchants', '61M']] },
    { icon: 'wheat', name: 'Enchanted Hay Bale', kind: 'Crafting item', rarity: 'Rare', rar: '#7aa7ff', mc: '#5555ff', stars: 0, stats: [], best: [], rest: [], ab: null, val: '62.4k', parts: [['Each', '975'], ['Stack of 64', '62.4k']] } ];
  const LOOKS = [ // what each preset starts from
    { d: 0, fr: 4, f: 2, en: 1, st: 0, ab: 0, pr: 0, w: 190, z: 100, a: 94, o: 0 },
    { d: 1, fr: 2, f: 2, en: 0, st: 0, ab: 0, pr: 0, w: 176, z: 100, a: 92, o: 0 },
    { d: 5, fr: 1, f: 0, en: 0, st: 1, ab: 0, pr: 1, w: 184, z: 100, a: 90, o: 0 } ];
  const B = (s, c) => `<b style="color:${c}">${s}</b>`;
  const words = t => t.split(' ').map(w => `<span>${w}</span>`).join('');
  function tooltip() {
    const t = ITEMS[st.t], d = st.d, mc = st.f === 2;
    const stars = t.stars ? `<span class="stars">${'<i class="star"></i>'.repeat(t.stars)}</span>` : '', col = mc && !st.look ? t.mc : t.rar;
    const kind = `<small>${t.rarity} ${t.kind.toLowerCase()}</small>`, name = `<h3>${t.name}${d === 0 ? ' ' + stars : ''}</h3>`;
    const row = s => `<p><span>${s[0]}</span>${B(s[1], s[2])}</p>`, sym = s => `<span style="color:${s[2]}">${mc ? '<i class="sy"></i>' : s[3] + ' '}${s[1].slice(1)}</span>`;
    const stat = !t.stats.length ? '' : `<div class="st s${st.st}">${t.stats.map(st.st === 2 ? sym : row).join('')}</div>`;
    const all = st.en === 1, ens = !t.best.length || st.en === 3 ? '' : st.en === 2 ? `<p><span>Enchants</span><b>${t.best.length + t.rest.length}</b></p>`
      : `<div class="ens">${t.best.map((x, i) => `<span class="${i ? 'mx' : 'ul'}">${x}</span>`).join('')}${all ? t.rest.map(x => `<span>${x}</span>`).join('') : `<span class="muted">+${t.rest.length} more</span>`}</div>`;
    const ab = !t.ab || st.ab === 2 ? '' : `<div class="ab"><p>${B(t.ab[0], '#ffc46b')}<small>${t.ab[2]}</small></p>${st.ab ? '' : `<div class="say">${words(t.ab[1])}</div>`}</div>`;
    const open = st.shift ? `<div class="prt">${t.parts.map(p => `<p><span>${p[0]}</span><b>${p[1]}</b></p>`).join('')}</div>` : '';
    const price = `${open}<p><span>Value</span><b class="gold">${t.val}</b></p>`;
    const foot = st.pr === 0 ? `<div class="sec pr">${price}</div>` : '', tp = st.pr === 2 ? `<b class="gold tp">${t.val}</b>` : '';
    const img = n => `<div class="pic">${it(t.icon, n)}</div>`, sec = x => x ? `<div class="sec">${x}</div>` : '';
    const hd = (pic = '', c = '') => `<div class="hd ${c}">${pic}<div class="x">${name}${kind} ${stars}</div>${tp}</div>`, rest = sec(ens) + sec(ab) + foot;
    const huge = t.stats.length ? `<div class="huge">${t.stats.slice(0, 3).map(s => `<div>${B(s[1], s[2])}<small>${s[0]}</small></div>`).join('')}</div>` : '';
    const body = [
      () => `<div class="hd"><div class="x">${name}</div>${tp}</div>${stat}${sec(ens)}${sec(ab)}<div class="sec">${B((t.rarity + ' ' + t.kind).toUpperCase(), col)}</div>${foot}`,
      () => hd() + sec(stat) + rest,
      () => `${hd()}<div class="two"><div>${stat || '<p><span>No stats</span></p>'}</div>${ens ? `<div>${ens}</div>` : ''}</div>${sec(ab)}${foot}`,
      () => hd() + huge + sec(t.stats.length > 3 ? `<div class="st s1">${t.stats.slice(3).map(row).join('')}</div>` : '') + rest,
      () => hd(img('1.5rem'), 'band') + sec(stat) + rest,
      () => hd(img('2rem')) + sec(stat) + rest,
      () => `<div class="hd"><div class="x">${name}</div>${tp}</div>${t.stats.length ? `<div class="st s2">${t.stats.map(sym).join('')}</div>` : kind}${ens}${ab}${foot}`,
      () => `<div class="spine">${img('1.8rem')}${stars}</div><div class="x"><div class="hd"><div class="x">${name}${kind}</div>${tp}</div>${stat}${rest}</div>` ][d]();
    const w = el('div', 'tpw', $(body, `tp10 d${d + 1} fr${st.fr} ${st.f === 1 ? 'ba' : ''}`));
    if (st.pr === 1) w.append($(price, `tag10 fr${st.fr} ${st.f === 1 ? 'ba' : ''}`));
    if (st.o) w.classList.add('edge');
    w.style.cssText = `--rar:${col};--a:${st.a / 100};width:${st.w}rem;zoom:${st.z / 100}`;
    return mc ? pix(w) : w;
  }

  // ---- the scoreboard ---------------------------------------------------------------------------
  const MONEY = [0, 950, 84200, 8412906, 324500000, 10482906114], BANK = [0, 25000, 1500000, 52000000, 1200000000, 10000000000], BITS = [0, 120, 1440, 14250, 58000, 412800];
  const short = n => n < 1e4 ? n.toLocaleString('en-US') : n < 1e6 ? +(n / 1e3).toFixed(1) + 'k' : n < 1e9 ? +(n / 1e6).toFixed(1) + 'M' : +(n / 1e9).toFixed(2) + 'B';
  let was = null;
  function board(o) {
    const m = o.m, num = n => o.n ? short(n) : n.toLocaleString('en-US'), v = { Bank: BANK[m], Purse: MONEY[m], Bits: BITS[m] }, c = { Bank: '#ffd27a', Purse: '#ffd27a', Bits: '#8fe6ff' };
    const money = [['Bank', 'Purse', 'Bits'], ['Purse', 'Bank', 'Bits'], ['Purse', 'Bits']][o.r].map(k => `<p><span>${k}</span><b style="color:${c[k]}" class="${was && was[k] !== v[k] ? 'rise' : ''}">${num(v[k])}</b></p>`).join('');
    was = v;
    return $(`<div class="wh"><b>Village</b><small>10:40pm${o.v === 2 ? '' : '<br>Late Winter 14th'}</small></div><div class="hr"></div>${money}<div class="hr"></div><div class="ob"><span>Objective</span><b>Talk to the Elder in the Village</b></div>`, `sb10 v${o.v + 1} ${o.f === 1 ? 'ba' : ''}`);
  }
  function oldBoard(m) {
    const l = (t, c = '#fff') => `<p style="color:${c}">${t || '&nbsp;'}</p>`, q = (a, b, c) => `<p><s>${a}</s><s style="color:${c}">&nbsp;${b}</s></p>`;
    return pix($(l('SKYBLOCK', '#ffff55') + l('12/19/26 m24B', '#aaa') + l('') + l('Late Winter 14th') + l('10:40pm', '#aaa') + l('Village', '#55ffff') + l('') + q('Purse:', MONEY[m].toLocaleString('en-US'), '#ffaa00') + q('Bits:', BITS[m].toLocaleString('en-US'), '#55ffff') + l('') + l('Objective') + l('Talk to the Elder', '#ffff55') + l('') + l('www.hypixel.net', '#ffff55'), 'sb old9'));
  }
  function grow(box, from) { // the board's width eases to what it now says
    if (!from || matchMedia('(prefers-reduced-motion:reduce)').matches) return;
    const to = box.offsetWidth; if (Math.abs(to - from) > 1) box.animate([{ width: from + 'px' }, { width: to + 'px' }], { duration: 260, easing: 'cubic-bezier(.2,.8,.3,1)' });
  }

  // ---- HUD cards, shared by the editor and the setup ----------------------------------------------
  const W = { coins: ['Coins/h', '1.2M', 'coin', '#f0c541'], clock: ['Dark Auction', 'in 12m', 'compass', '#8fe6ff'], pet: ['Rabbit 75', '65%', 'bone', '#ffb547'], potion: ['God Potion', '11h left', 'star', '#ff8ee0'], forge: ['Forge', '2 ready', 'gem', '#6fd8ff'],
    crop: ['Wheat/h', '77k', 'wheat', '#f0c541'], pests: ['Pests', '4 alive', 'fire', '#ff9f6b'], skill: ['Farming XP/h', '1.2M', 'book', '#b7f06a'], visit: ['Visitors', '3 waiting', 'emerald', '#5fd58a'], speed: ['Speed', '327 / 400', 'compass', '#dfe4ff'],
    tree: ['Fig tree', '88%', 'wheat', '#c98d4e'], wood: ['Logs/h', '4k', 'chest', '#c98d4e'], sweep: ['Sweep', '142', 'sword', '#dfe4ff'], whisp: ['Whispers', '48k', 'star', '#7be87b'], crit: ['Critters', '3 near', 'bone', '#ff9f6b'],
    comm: ['Commissions', '2 of 4', 'book', '#8fe6ff'], gems: ['Gem profit/h', '6.9M', 'gem', '#b58cff'], cold: ['Cold', '-24', 'star', '#6fd8ff'], fuel: ['Drill fuel', '61%', 'fire', '#ff9f43'], mall: ['Sky Mall', '+Speed', 'coin', '#f0c541'],
    sea: ['Sea creatures', '8 / 10', 'bone', '#6fd8ff'], bait: ['Bait', '212 left', 'fire', '#ffb547'], fprof: ['Profit/h', '460k', 'coin', '#f0c541'], totem: ['Totem', '1m 42s', 'star', '#b04fe0'],
    boss: ['Boss in', '24s', 'sword', '#ff8a94'], sprof: ['Slayer profit', '+4.1M', 'coin', '#f0c541'], cool: ['Ice Spray', 'in 2s', 'gem', '#6fd8ff'], rng: ['RNG meter', '42%', 'star', '#b58cff'],
    score: ['Score', '287 S', 'star', '#f0c541'], secr: ['Secrets', '6 more', 'chest', '#c98d4e'], team: ['Team', '3/4 alive', 'plate', '#7aa7ff'], bless: ['Blessings', 'Power 29', 'book', '#b58cff'], split: ['Blood open', '1:12', 'compass', '#8fe6ff'],
    rift: ['Rift Time', '4:32', 'compass', '#b04fe0'], motes: ['Motes', '58k', 'gem', '#b04fe0'] };
  const ACT = [['Always on', 'star', { coins: [4, 4], clock: [4, 30], pet: [4, 56], potion: [4, 82], forge: [4, 108] }, 'On your screen whatever you do'],
    ['Farming', 'wheat', { crop: [102, 4], skill: [102, 30], pests: [102, 56], visit: [102, 82], speed: [102, 108] }, 'While you break crops'],
    ['Foraging', 'chest', { tree: [102, 4], wood: [102, 30], sweep: [102, 56], whisp: [102, 82], crit: [102, 108] }, 'While you chop trees'],
    ['Mining', 'gem', { comm: [102, 4], gems: [102, 30], fuel: [102, 56], cold: [102, 82], mall: [102, 108] }, 'While you mine'],
    ['Fishing', 'bone', { sea: [102, 4], fprof: [102, 30], bait: [102, 56], totem: [102, 82] }, 'While your rod is out'],
    ['Combat', 'sword', { boss: [102, 4], sprof: [102, 30], rng: [102, 56], cool: [102, 82] }, 'In a slayer quest or fight'],
    ['Dungeons', 'book', { score: [102, 4], secr: [102, 30], team: [102, 56], split: [102, 82], bless: [102, 108] }, 'Inside a dungeon'],
    ['Rift', 'compass', { rift: [102, 4], motes: [102, 30] }, 'Inside the Rift']];
  const off = new Set(['mall', 'bless']), CW = 92, CH = 22, unit = () => parseFloat(getComputedStyle(document.documentElement).fontSize);
  const card = k => { const [l, v, i, c] = W[k], n = $(`<div class="tile">${it(i, '1.3rem')}</div><div class="in"><span>${l}</span><b>${v}</b></div>`, 'c10'); n.style.setProperty('--c', c); return n; };

  // ---- the guided setup ---------------------------------------------------------------------------
  const G = { look: 2, font: 0, size: 100, edge: 1, cbg: 2, ca: 60, cw: 236, ch: 7, sb: 0, money: 0, hs: 0, ha: 78, nav: 0 };
  const PRE = [{ font: 2, edge: 1, cbg: 1, sb: 1, hs: 1 }, { font: 2, edge: 1, cbg: 2, sb: 1, hs: 0 }, { font: 0, edge: 1, cbg: 2, sb: 0, hs: 0 }];
  const STEPS = ['Look', 'Text', 'Chat', 'Board', 'HUD', 'Chests', 'Done'];
  const SAY = ['Pick a look to start from', 'Make text easy to read', 'Set up your chat', 'Choose your scoreboard', 'Choose your cards', 'Choose your menu buttons', 'All set']; let step = 0;
  function chest(v) {
    const cell = x => `<div class="sl well">${x ? it(x, '1.5rem') : ''}</div>`, g = (m, n) => `<div class="grid">${Array.from({ length: n }, (_, i) => cell(m[i])).join('')}</div>`;
    const c = $(`<h3>Ender Chest</h3>${g({ 0: 'chest', 4: 'sword', 11: 'gem', 13: 'coin', 22: 'emerald' }, 27)}<div class="gap"></div>${g({ 0: 'book', 10: 'compass', 28: 'plate', 31: 'star' }, 36)}`, 'sf ch');
    c.append($(NAV.map((n, i) => `<button class="bt ${i ? '' : 'on'}" title="${n[0]}">${it(n[1], '1.2rem')}${v ? `<span>${n[0]}</span>` : ''}</button>`).join(''), ['tabs9 nav', 'sf side10 nav', 'nm10 nav'][v])); return el('div', 'cst', c);
  }
  function share() { // the choices so far, for the review page's feedback text
    send('Choices', { Look: ['Vanilla', 'Lite', 'Overhaul'][G.look], Font: ['Oxanium', 'Narrow', 'Minecraft'][G.font], Edge: ['None', 'Shadow', 'Outline'][G.edge], Size: G.size + '%', 'Chat background': ['None', 'Strips', 'Panel'][G.cbg] + ' ' + G.ca + '%', 'Chat width': G.cw, 'Chat lines': G.ch,
      Scoreboard: G.sb ? 'Hypixel’s' : 'Ours', Cards: ['Icon block', 'Plain', 'Big number'][G.hs] + ' ' + G.ha + '%', Buttons: ['Tabs', 'Side list', 'Named row'][G.nav] });
  }
  function setup() {
    const game = $('', `gm e${G.edge} ${G.font === 1 ? 'ba' : ''}`), hud = $('', `hudl z ${['', 'strip', 'pan'][G.cbg]}`), cards = $('', `cr10 z h${G.hs}`);
    for (const [c, rank, col, name, text] of CHAT.slice(-G.ch)) hud.append($(c === 's' ? text : `<s style="color:${{ p: '#7aa7ff', g: '#5fd58a', d: '#ff8ee0', a: '#8d93bd' }[c]}">${{ p: 'Party &gt; ', g: 'Guild &gt; ', d: 'From ', a: '' }[c]}</s><s style="color:${col}">${rank} ${name}</s>: ${text}`, 'cl'));
    for (const k of ['coins', 'crop', 'pests', 'pet']) cards.append(card(k));
    was = null;
    game.append(cards, el('div', 'bd10 z', G.sb ? oldBoard(3) : board({ m: 3, n: 0, r: G.money, v: 0, f: G.font })), hud);
    if (step === 5) game.append(chest(G.nav));
    if (G.font === 2) pix(game);
    const live = () => { hud.style.cssText = `--a:${G.ca / 100};width:${G.cw}rem;bottom:6rem;max-height:none`; game.style.setProperty('--z', G.size / 100); cards.style.setProperty('--a', G.ha / 100); }; live();
    const f = $(`<div class="dots">${STEPS.map((s, i) => `<button class="${i === step ? 'on' : i < step ? 'was' : ''}" data-go="${i}">${s}</button>`).join('')}</div><h3>${SAY[step]}</h3>`, `sf wz s${step}`);
    const pick = (k, l, o) => { const r = $(`<i>${l}</i>`, 'rw'); o.forEach((t, i) => { const b = $(t, 'bt ' + (G[k] === i ? 'hero' : ''), 'button'); b.onclick = () => { G[k] = i; if (k === 'look') Object.assign(G, PRE[i]); draw(); share(); }; r.append(b); }); f.append(r); };
    const slide = (k, l, lo, hi, u, redraw) => { const r = $(`<i>${l}</i><input type="range" min="${lo}" max="${hi}" value="${G[k]}" aria-label="${l}"><b>${G[k]}${u}</b>`, 'rw'), i = r.children[1]; i.oninput = () => { G[k] = +i.value; r.lastChild.textContent = G[k] + u; live(); }; i.onchange = () => { if (redraw) draw(); share(); }; f.append(r); };
    [() => pick('look', 'Look', ['Vanilla', 'Lite', 'Overhaul']),
      () => { pick('font', 'Font', ['Oxanium', 'Narrow', 'Minecraft']); pick('edge', 'Edge', ['None', 'Shadow', 'Outline']); slide('size', 'Size', 80, 140, '%'); },
      () => { pick('cbg', 'Background', ['None', 'Strips', 'Panel']); if (G.cbg) slide('ca', 'Opacity', 10, 95, '%'); slide('cw', 'Width', 150, 300, ''); slide('ch', 'Lines', 3, 8, '', 1); },
      () => { pick('sb', 'Style', ['Ours', 'Hypixel’s']); if (!G.sb) pick('money', 'Money', ['Bank, Purse, Bits', 'Purse, Bank, Bits', 'Purse, Bits']); },
      () => { pick('hs', 'Style', ['Icon block', 'Plain', 'Big number']); slide('ha', 'Opacity', 20, 100, '%'); },
      () => pick('nav', 'Buttons', ['Tabs', 'Side list', 'Named row']), () => f.append($('Change anything later in Customize.', 'rw'))][step]();
    f.append($(`<button class="bt" data-go="${Math.max(0, step - 1)}" ${step ? '' : 'disabled'}>Back</button><span class="x"></span>${step < 6 ? '<button class="bt" data-go="6">Skip</button>' : ''}<button class="bt hero" data-go="${step === 6 ? 0 : step + 1}">${step === 6 ? 'Play' : 'Next'}</button>`, 'nv'));
    f.addEventListener('click', e => { const b = e.target.closest('[data-go]'); if (b && !b.disabled) { step = +b.dataset.go; draw(); } });
    return el('div', 'full', game, f);
  }

  // ---- the HUD editor -----------------------------------------------------------------------------
  let act = 1, sel = null;
  function editor() {
    const here = ACT[act], base = ACT[0][2], n = ACT.length, pane = $('', 'ed10 n' + (st.v + 1));
    const list = $(st.v === 2 ? `<button class="bt" data-a="${(act + n - 1) % n}" aria-label="Previous">‹</button><b>${here[0]}</b><button class="bt" data-a="${(act + 1) % n}" aria-label="Next">›</button>`
      : ACT.map((a, i) => `<button class="bt ${i === act ? 'hero' : ''}" data-a="${i}">${it(a[1], '1.1rem')}<span>${a[0]}</span></button>`).join(''), 'acts');
    list.onclick = e => { const b = e.target.closest('[data-a]'); if (b) { act = +b.dataset.a; sel = null; draw(); } };
    const cv = $('', 'cv10'), side = $(`<h3>${here[0]}</h3><small>${here[3]}</small>`, 'sf wl');
    const taken = k => [...Object.entries(base), ...ACT.flatMap((a, i) => i && (i === act || !act) ? Object.entries(a[2]) : [])].filter(([o]) => o !== k && !off.has(o)).map(x => x[1]);
    function settle(k, p) { // the nearest spot no other card uses
      const w = cv.offsetWidth / unit(), h = cv.offsetHeight / unit(); let best = null;
      const free = (x, y) => x + CW <= w - 2 && y + CH <= h - 2 && taken(k).every(o => Math.abs(o[0] - x) >= CW + 2 || Math.abs(o[1] - y) >= CH + 2);
      for (let y = 4; y < h; y += 2) for (let x = 4; x < w; x += 2) { const d = (x - p[0]) ** 2 + (y - p[1]) ** 2; if (free(x, y) && (!best || d < best[2])) best = [x, y, d]; }
      if (best) { p[0] = best[0]; p[1] = best[1]; }
    }
    const put = (k, pos, mine) => {
      if (off.has(k)) return; const c = card(k), at = () => { c.style.left = pos[0] + 'rem'; c.style.top = pos[1] + 'rem'; }; c.classList.add(mine ? 'mine' : 'base'); if (sel === k) c.classList.add('sel'); at(); cv.append(c);
      if (mine) c.onpointerdown = e => { e.preventDefault(); c.setPointerCapture(e.pointerId); const u = unit(), s = [e.clientX, e.clientY, ...pos]; sel = k; c.classList.add('sel', 'drag');
        c.onpointermove = m => { pos[0] = s[2] + (m.clientX - s[0]) / u; pos[1] = s[3] + (m.clientY - s[1]) / u; at(); };
        c.onpointerup = () => { c.onpointermove = null; settle(k, pos); draw(); }; };
    };
    for (const k in base) put(k, base[k], !act); if (act) for (const k in here[2]) put(k, here[2][k], true);
    for (const k in here[2]) { const on = !off.has(k), r = $(`<span class="x">${W[k][0]}</span><span class="seg"><s>ON</s><s>OFF</s></span>`, `bt row ${on ? 'on1' : 'off'} ${sel === k ? 'pick' : ''}`, 'button');
      r.onclick = () => { if (on) off.add(k); else { settle(k, here[2][k]); off.delete(k); } sel = k; draw(); }; side.append(r); }
    pane.append(list, cv, side); return pane;
  }

  const V = {
    tooltips: { shade: 1, look: 1, def: { look: 2, t: 0, shift: 0, ...LOOKS[2] }, g: [['look', 'Look', ['Vanilla', 'Lite', 'Overhaul']], ['t', 'Item', ['Sword', 'Pet', 'Armor', 'Material']], ['d', 'Design', ['1 Like Hypixel', '2 Tidy', '3 Two columns', '4 Big stats', '5 Colour band', '6 Icon block', '7 Tiny', '8 Spine']],
      ['fr', 'Frame', ['None', 'Dark', 'Rarity', 'Double', 'Minecraft']], ['f', 'Font', ['Oxanium', 'Narrow', 'Minecraft']], ['st', 'Stats', ['Rows', 'Two per row', 'Symbols']], ['en', 'Enchants', ['Best only', 'All', 'Count', 'Hidden']], ['ab', 'Ability', ['Full', 'Name only', 'Hidden']], ['pr', 'Price', ['Last line', 'Own tag', 'Top right', 'Hidden']], ['o', 'Text edge', ['Shadow', 'Outline']]],
      r: [['w', 'Width', 120, 260, ''], ['z', 'Size', 70, 140, '%'], ['a', 'Opacity', 30, 100, '%']], extra: 'shift', draw: tooltip },
    scoreboard: { def: { v: 0, r: 0, m: 3, n: 0, f: 0, s: 0 }, g: [['v', 'Layout', ['1 Tall', '2 Number under word', '3 Centred', '4 Right edge']], ['r', 'Money', ['Bank, Purse, Bits', 'Purse, Bank, Bits', 'Purse, Bits']], ['n', 'Numbers', ['Full', 'Short']], ['m', 'You have', ['Nothing', '950', '84k', '8.4M', '324M', '10B']], ['f', 'Font', ['Oxanium', 'Narrow']], ['s', 'World', ['Sky', 'Cave', 'Snow']]], extra: 'play',
      draw() { const from = stage.querySelector('.sb10')?.offsetWidth, b = board(st); requestAnimationFrame(() => grow(b, from)); return el('div', 'side9', el('div', '', $('The normal one', 'cap'), oldBoard(st.m)), el('div', 'ours', $('Ours', 'cap'), b)); } },
    setup: { bare: 1, def: {}, g: [], draw: setup },
    editor: { def: { v: 0 }, g: [['v', 'Activities', ['1 Tabs on top', '2 List at the side', '3 One at a time']]], draw: editor } };

  const cfg = V[view], saved = {}, mem = {}; Object.assign(st, cfg.def);
  const pickLook = () => Object.fromEntries(Object.keys(LOOKS[0]).map(k => [k, st[k]]));
  const send = (key, names) => { if (parent !== window) parent.postMessage({ r10: view, key, text: Object.entries(names).map(([k, v]) => `${k} ${v}`).join(', ') }, '*'); };
  function tell() { // what is set for each look, for the review page's feedback text
    if (!cfg.look) return; const names = {};
    for (const [k, l, o] of cfg.g) if (k !== 'look' && k !== 't') names[l] = o[st[k]];
    for (const [k, l, , , u] of cfg.r) names[l] = st[k] + u;
    saved[['Vanilla', 'Lite', 'Overhaul'][st.look]] = names;
    send(['Vanilla', 'Lite', 'Overhaul'][st.look] + ' settings', names);
  }
  function draw() { document.body.classList.toggle('shade', !!cfg.shade); scene(['Sky', 'Cave', 'Snow'][st.s || 0]); stage.replaceChildren(cfg.draw()); }
  function bar() {
    if (cfg.bare) { top.hidden = true; stage.style.cssText = 'top:0;padding:0'; return; }
    const button = (t, on, f) => { const b = $(t, 'bt ' + (on ? 'hero' : ''), 'button'); b.type = 'button'; b.setAttribute('aria-pressed', !!on); b.onclick = () => { f(); bar(); draw(); }; return b; };
    top.replaceChildren(...cfg.g.map(([k, l, o]) => { const g = $(`<i>${l}</i>`, 'grp'); g.append(...o.map((t, i) => button(t, st[k] === i, () => { if (k === 'look') { mem[st.look] = pickLook(); Object.assign(st, mem[i] || LOOKS[i]); } st[k] = i; tell(); }))); return g; }));
    for (const [k, l, lo, hi, u] of cfg.r || []) { const n = $(`<i>${l}</i><input type="range" aria-label="${l}" min="${lo}" max="${hi}" value="${st[k]}"><span>${st[k]}${u}</span>`, 'grp'); n.children[1].oninput = e => { st[k] = +e.target.value; n.lastChild.textContent = st[k] + u; tell(); draw(); }; top.append(n); }
    const more = (t, on, f) => { const g = $('', 'grp'); g.append(button(t, on, f)); top.append(g); };
    if (cfg.extra === 'shift') more('Hold Shift', st.shift, () => { st.shift = !st.shift; });
    if (cfg.extra === 'play') more('Play nothing to 10B', 0, () => { clearInterval(window.run); st.m = 0; window.run = setInterval(() => { if (st.m >= 5) return clearInterval(window.run); st.m++; bar(); draw(); }, 900); });
    stage.style.top = top.offsetHeight + 'px';
  }
  await R8.ready; await Promise.all(['500 20px OX', '600 20px OX', '500 20px BA', '600 20px BA'].map(f => document.fonts.load(f)));
  bar(); draw(); R8.onScale(() => { bar(); draw(); });
  window.R10 = { go: o => { Object.assign(st, o); bar(); draw(); }, step: i => { step = i; draw(); }, G, act: i => { act = i; draw(); }, saved: () => saved };
})();
