/* Round 11: options to compare for what Marc sent back in round 10. Own drawings, sample data. */
(async () => {
  const { el, art, sprite, canvas, icon } = R8;
  const $ = (h, c = '', t = 'div') => { const n = document.createElement(t); n.className = c; n.innerHTML = h; return n; };
  const view = location.hash.slice(1) || window.R11_VIEW || 'tooltips', st = {}, stage = document.getElementById('stage'), top = document.getElementById('top');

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
  const B = (s, c) => `<b style="color:${c}">${s}</b>`;
  const words = t => t.split(' ').map(w => `<span>${w}</span>`).join('');
  const MONEY = [0, 950, 84200, 8412906, 324500000, 10482906114], BANK = [0, 25000, 1500000, 52000000, 1200000000, 10000000000], BITS = [0, 120, 1440, 14250, 58000, 412800];
  const short = n => n < 1e4 ? n.toLocaleString('en-US') : n < 1e6 ? +(n / 1e3).toFixed(1) + 'k' : n < 1e9 ? +(n / 1e6).toFixed(1) + 'M' : +(n / 1e9).toFixed(2) + 'B';
  const W = { coins: ['Coins/h', '1.2M', 'coin', '#f0c541'], clock: ['Dark Auction', 'in 12m', 'compass', '#8fe6ff'], pet: ['Rabbit 75', '65%', 'bone', '#ffb547'], potion: ['God Potion', '11h left', 'star', '#ff8ee0'], forge: ['Forge', '2 ready', 'gem', '#6fd8ff'],
    crop: ['Wheat/h', '77k', 'wheat', '#f0c541'], pests: ['Pests', '4 alive', 'fire', '#ff9f6b'], skill: ['Farming XP/h', '1.2M', 'book', '#b7f06a'], visit: ['Visitors', '3 waiting', 'emerald', '#5fd58a'], speed: ['Speed', '327 / 400', 'compass', '#dfe4ff'],
    tree: ['Fig tree', '88%', 'wheat', '#c98d4e'], wood: ['Logs/h', '4k', 'chest', '#c98d4e'], sweep: ['Sweep', '142', 'sword', '#dfe4ff'], whisp: ['Whispers', '48k', 'star', '#7be87b'], crit: ['Critters', '3 near', 'bone', '#ff9f6b'],
    comm: ['Commissions', '2 of 4', 'book', '#8fe6ff'], gems: ['Gem profit/h', '6.9M', 'gem', '#b58cff'], cold: ['Cold', '-24', 'star', '#6fd8ff'], fuel: ['Drill fuel', '61%', 'fire', '#ff9f43'], mall: ['Sky Mall', '+Speed', 'coin', '#f0c541'],
    sea: ['Sea creatures', '8 / 10', 'bone', '#6fd8ff'], bait: ['Bait', '212 left', 'fire', '#ffb547'], fprof: ['Profit/h', '460k', 'coin', '#f0c541'], totem: ['Totem', '1m 42s', 'star', '#b04fe0'],
    boss: ['Boss in', '24s', 'sword', '#ff8a94'], sprof: ['Slayer profit', '+4.1M', 'coin', '#f0c541'], cool: ['Ice Spray', 'in 2s', 'gem', '#6fd8ff'], rng: ['RNG meter', '42%', 'star', '#b58cff'],
    score: ['Score', '287 S', 'star', '#f0c541'], secr: ['Secrets', '6 more', 'chest', '#c98d4e'], team: ['Team', '3/4 alive', 'plate', '#7aa7ff'], bless: ['Blessings', 'Power 29', 'book', '#b58cff'], split: ['Blood open', '1:12', 'compass', '#8fe6ff'],
    rift: ['Rift Time', '4:32', 'compass', '#b04fe0'], motes: ['Motes', '58k', 'gem', '#b04fe0'] };
  const card = k => { const [l, v, i, c] = W[k], n = $(`<div class="tile">${it(i, '1.3rem')}</div><div class="in"><span>${l}</span><b>${v}</b></div>`, 'c10'); n.style.setProperty('--c', c); return n; };

  // ---- tooltips: round 7's shape, with the colour band to choose ------------------------------------
  const BANDS = ['Fade', 'Solid', 'Corner glow', 'Slash', 'Pixel steps', 'Diamonds', 'Two colours', 'Big icon', 'Moving shine', 'Embers'], DIVS = ['Gem', 'Line', 'Notches', 'None'];
  const TL = [ // Marc's round 10 settings for each look
    { b: 10, cov: 0, dv: 3, sp: 1, fr: 2, f: 2, en: 1, st: 0, w: 190, s: 60, a: 94 },
    { b: 4, cov: 0, dv: 1, sp: 1, fr: 0, f: 2, en: 0, st: 0, w: 176, s: 70, a: 92 },
    { b: 8, cov: 0, dv: 0, sp: 1, fr: 1, f: 0, en: 0, st: 1, w: 175, s: 80, a: 100 } ];
  const light = c => '#' + [1, 3, 5].map(i => Math.round(parseInt(c.slice(i, i + 2), 16) * .6 + 102).toString(16).padStart(2, '0')).join('');
  function tip(o, t) {
    const mc = o.f === 2, all = o.en === 1 || o.ctrl, col = mc && o.look === 0 ? t.mc : t.rar;
    const stars = t.stars ? `<span class="stars">${'<i class="star"></i>'.repeat(t.stars)}</span>` : '';
    const en = !t.best.length ? '' : `<div class="en11"><h4>${t.best[0]}</h4><div>${[...t.best.slice(1).map(x => `<span class="mx">${x}</span>`), ...(all ? t.rest.map(x => `<span>${x}</span>`) : [])].join('')}</div>${all ? '' : `<small>+${t.rest.length} more with Ctrl</small>`}</div>`;
    const stat = !t.stats.length ? '' : `<div class="st11 ${o.st ? 'two11' : ''}">${t.stats.map(s => o.st ? `<p>${B(s[1], s[2])}<span>${s[0]}</span></p>` : `<p><span>${s[0]}</span>${B(s[1], s[2])}</p>`).join('')}</div>`;
    const ab = !t.ab ? '' : `<div class="ab11"><p>${B(t.ab[0], '#ffc46b')}${t.ab[2] ? `<small class="key">RIGHT · ${t.ab[2]}</small>` : ''}</p><div class="say">${words(t.ab[1])}</div></div>`;
    const open = `<div class="st11">${t.parts.map(p => `<p><span>${p[0]}</span><b>${p[1]}</b></p>`).join('')}</div>`;
    const fx = o.b === 9 ? Array.from({ length: 12 }, (_, i) => `<i style="--x:${(i * 37) % 100}%;--t:${2 + i % 4 * .7}s;--d:${-i * .41}s"></i>`).join('') : o.b === 7 ? it(t.icon, '4.2rem') : '';
    const band = `<div class="fx">${fx}</div>`, n = $(`${o.cov === 2 ? band : ''}<div class="hd11">${o.cov === 2 ? '' : band}<div class="pic">${it(t.icon, '2rem')}</div><div class="x"><h3 style="color:${light(col)}">${t.name}</h3><small>${t.rarity} ${t.kind.toLowerCase()}</small>${stars}</div><b class="gold">${t.val}</b></div>${o.dv < 3 ? `<div class="dv dv${o.dv}"></div>` : ''}<div class="bd11">${o.shift ? open : stat + en + ab || '<p>Right-click to view recipes!</p>'}</div>`,
      `t11 b${o.b} cov${o.cov} sp${o.sp} fr11-${o.fr} ${mc ? 'mc' : ''} ${o.f === 1 ? 'ba' : ''}`);
    n.style.cssText = `--rar:${col};--s:${o.s}%;--a:${o.a / 100};width:${o.w}rem`;
    return mc ? pix(n) : n;
  }

  // ---- scoreboards -----------------------------------------------------------------------------------
  const SIT = [['Hub', { place: 'Village', icon: 'compass', c: '#8fe6ff', task: 'Talk to the Elder', rows: [] }],
    ['Garden', { place: 'The Garden', icon: 'wheat', c: '#b7f06a', task: 'Plot 4 has 3 pests', rows: [['Copper', '1,204', '#ff9f6b', 'fire'], ['Visitors', '3', '#5fd58a', 'emerald']] }],
    ['Slayer', { place: 'Void Sepulture', icon: 'sword', c: '#ff8a94', task: 'Voidgloom Seraph IV', p: [1420, 2400, 'XP'], rows: [['Boss in', '980 XP', '#ff8a94', 'sword']] }],
    ['Dungeon', { place: 'Catacombs F7', icon: 'book', c: '#b58cff', task: 'Clear the rooms', p: [62, 100, '%'], rows: [['Time', '4:12', '#8fe6ff', 'compass'], ['Keys', '1 Wither', '#dfe4ff', 'star']] }]];
  const BOARDS = ['Solid block', 'Icons, no panel', 'Loose tags', 'Text only', 'Ledger', 'Top strip', 'Corner pair', 'Beside the hotbar', 'Wooden sign', 'Place header', 'Goal first', 'Tiles', 'Opens on change', 'Cleaned Hypixel', 'Map', 'Hanging banner', 'Receipt', 'Compass top'];
  const SAYS = ['No see-through at all, like a menu block.', 'A small picture instead of every word. Nothing behind it.', 'Every line is its own small tag, as wide as its text.', 'Outlined text and nothing else. Numbers are what you read.', 'A dark block with a colour edge and lines between rows.', 'One slim line at the top. The right side stays free.',
    'Place at the top right, money at the bottom right.', 'Place left of the hotbar, money right of it, where your eyes already are.', 'Planks and a post, like a sign in the world.', 'The same header as the tooltips, in the colour of the island.', 'What you are doing is big, with its progress. Money is small.', 'Every number in its own small block.',
    'One line most of the time. It opens for a few seconds when something changes: switch the money to see it.', 'Hypixel’s own order and font, without the empty lines, date and web address.', 'Paper, like a map in your hand.', 'A cloth banner in the colour of the island.', 'Word, dots, number, like a shop receipt.', 'Place under a compass in the middle, money beside the hotbar.'];
  let last = null;
  function board11(i, o) {
    const sit = SIT[o.w][1], num = n => o.n ? short(n) : n.toLocaleString('en-US'), purse = num(MONEY[o.m]), bits = num(BITS[o.m]);
    const time = '10:40pm', day = 'Late Winter 14', rows = [['Purse', purse, '#ffd27a', 'coin'], ['Bits', bits, '#8fe6ff', 'gem'], ...sit.rows];
    const pct = sit.p ? sit.p[0] / sit.p[1] * 100 : 0, prog = sit.p ? `<div class="pg"><i style="width:${pct}%"></i></div>` : '', amount = sit.p ? (sit.p[2] === '%' ? sit.p[0] + '%' : `${sit.p[0].toLocaleString('en-US')} / ${sit.p[1].toLocaleString('en-US')}`) : '';
    const P = f => rows.map(f).join(''), kv = r => `<p><span>${r[0]}</span><b style="color:${r[2]}">${r[1]}</b></p>`, ic = r => `<p><b style="color:${r[2]}">${r[1]}</b>${it(r[3], '1.1rem')}</p>`;
    const small = amount ? `<small>${amount}</small>` : '', task = `<div class="tk"><b>${sit.task}</b>${prog}${small}</div>`, hr = '<div class="hr11"></div>';
    const key = purse + bits + o.w, opened = i === 12 && last !== null && last !== key; if (i === 12) last = key;
    const h = [
      () => `<div class="top11">${it(sit.icon, '1.2rem')}<b>${sit.place}</b><small>${time}</small></div><div class="in11">${P(kv)}${hr}${task}</div>`,
      () => `<p><b>${sit.place}</b>${it(sit.icon, '1.1rem')}</p><p><small>${time}</small>${it('compass', '1.1rem')}</p>${P(ic)}<p><b class="ye">${sit.task} ${amount}</b>${it('book', '1.1rem')}</p>`,
      () => `<p><b>${sit.place}</b><small>${time}</small></p>${P(r => `<p>${it(r[3], '1rem')}<b style="color:${r[2]}">${r[1]}</b></p>`)}<p><b class="ye">${sit.task}</b>${small}</p>`,
      () => `<b class="big">${sit.place}</b><small>${time}, ${day}</small>${P(r => `<p><b style="color:${r[2]}">${r[1]}</b><span>${r[0]}</span></p>`)}<b class="ye">${sit.task}</b>${small}`,
      () => `<p><b>${sit.place}</b><small>${time}</small></p>${P(kv)}${task}`,
      () => `${it(sit.icon, '1.1rem')}<b>${sit.place}</b><small>${time}</small><u></u>${P(r => `${it(r[3], '1rem')}<b style="color:${r[2]}">${r[1]}</b>`)}<u></u><b class="ye">${sit.task}</b>${small}`,
      () => `<div class="a11"><b>${sit.place}</b><small>${time}</small><b class="ye">${sit.task}</b>${prog}</div><div class="z11">${P(ic)}</div>`,
      () => `<div class="l11"><b>${sit.place}</b><small>${time}</small><b class="ye">${sit.task}</b>${small}</div><div class="m11">${P(ic)}</div>`,
      () => `<div class="bo"><b class="big">${sit.place}</b><small>${time}</small>${P(kv)}<b>${sit.task}</b>${small}</div><u></u>`,
      () => `<div class="top11"><div class="pic">${it(sit.icon, '1.5rem')}</div><div><b>${sit.place}</b><small>${time}, ${day}</small></div></div><div class="in11">${P(kv)}${task}</div>`,
      () => `<div class="top11">${it(sit.icon, '1.2rem')}<small>${sit.place}</small><small>${time}</small></div><b class="big">${sit.task}</b>${prog}${small}<div class="ft">${P(r => `<span>${it(r[3], '1rem')}<b style="color:${r[2]}">${r[1]}</b></span>`)}</div>`,
      () => `<div class="w2"><b>${sit.place}</b><small>${time}, ${day}</small></div>${P(r => `<div><small>${r[0]}</small><b style="color:${r[2]}">${r[1]}</b></div>`)}<div class="w2">${task}</div>`,
      () => `<p>${it(sit.icon, '1.1rem')}<b>${sit.place}</b>${it('coin', '1rem')}<b class="gold">${short(MONEY[o.m])}</b></p><div class="mo">${P(kv)}${hr}${task}</div>`,
      () => `<b class="tt">SKYBLOCK</b><p><span>${sit.place}</span></p><p><span class="mu">${day} ${time}</span></p>${P(r => `<p><span>${r[0]}:</span><b style="color:${r[2]}">${r[1]}</b></p>`)}<p><span class="ye">${sit.task}</span></p>${amount ? `<p><span class="mu">${amount}</span></p>` : ''}`,
      () => `<b class="big">${sit.place}</b><small>${time}, ${day}</small>${P(r => `<p><span>${r[0]}</span><b>${r[1]}</b></p>`)}<b>${sit.task}</b>${prog}`,
      () => `<u></u><div class="cl11">${it(sit.icon, '1.7rem')}<b class="big">${sit.place}</b><small>${time}</small>${P(ic)}<b>${sit.task}</b>${prog}</div>`,
      () => `<b class="big">${sit.place}</b><small>${day} ${time}</small>${P(r => `<p><span>${r[0]}</span><u></u><b style="color:${r[2]}">${r[1]}</b></p>`)}<p><span class="ye">${sit.task}</span><u></u><b>${amount}</b></p>`,
      () => `<div class="a11"><div class="cpass"><s>W</s><s>NW</s><s class="on">N</s><s>NE</s><s>E</s></div><b>${sit.place}</b><small>${time}</small><b class="ye">${sit.task} ${amount}</b></div><div class="z11">${P(ic)}</div>`][i]();
    const n = $(h, `bd11b kb${i + 1} ${[5, 6, 7, 17].includes(i) ? '' : 'rt'} ${opened ? 'opened' : ''} ${o.f === 1 ? 'ba' : ''}`); n.style.setProperty('--c', sit.c);
    return o.f === 2 || i === 13 ? pix(n) : n;
  }
  const hot = () => $(['sword', 'bone', 'compass', '', 'wheat', 'gem', '', 'chest', 'star'].map((x, i) => `<div class="sl well ${i ? '' : 'on'}">${x ? it(x, '1.4rem') : ''}</div>`).join(''), 'hb11');
  function oldBoard(m) {
    const l = (t, c = '#fff') => `<p style="color:${c}">${t || '&nbsp;'}</p>`, q = (a, b, c) => `<p><s>${a}</s><s style="color:${c}">&nbsp;${b}</s></p>`;
    return pix($(l('SKYBLOCK', '#ffff55') + l('12/19/26 m24B', '#aaa') + l('') + l('Late Winter 14th') + l('10:40pm', '#aaa') + l('The Garden', '#55ffff') + l('') + q('Purse:', MONEY[m].toLocaleString('en-US'), '#ffaa00') + q('Bits:', BITS[m].toLocaleString('en-US'), '#55ffff') + l('') + l('Objective') + l('Talk to the Elder', '#ffff55') + l('') + l('www.hypixel.net', '#ffff55'), 'sb old9'));
  }
  const kept = new Set();
  function keepBtn(i) {
    const b = $(kept.has(i) ? 'Kept' : 'Keep', 'bt ' + (kept.has(i) ? 'hero' : ''), 'button');
    b.onclick = () => { kept.has(i) ? kept.delete(i) : kept.add(i); sendText('Kept', [...kept].sort((a, c) => a - c).map(k => `${k + 1} ${BOARDS[k]}`).join(', ') || 'None'); draw(); }; return b;
  }
  function scoreboards() {
    if (st.all) return el('div', 'gal', ...BOARDS.map((n, i) => {
      const c = $(`<h3>${i + 1} ${n}</h3>`, 'gl'); c.append(el('div', 'glb', board11(i, st)), keepBtn(i));
      c.onclick = e => { if (!e.target.closest('button')) { st.all = 0; st.v = i; bar(); draw(); stage.scrollTop = 0; } }; return c; }));
    const cards = $('', 'cr10'); ['pet', ['clock', 'crop', 'boss', 'score'][st.w]].forEach(k => cards.append(card(k)));
    return el('div', 'full', cards, board11(st.v, st), hot(), el('div', 'say11', $(`<b>${st.v + 1} ${BOARDS[st.v]}</b> ${SAYS[st.v]}`, '', 'span'), keepBtn(st.v)));
  }

  // ---- first launch setup -----------------------------------------------------------------------------
  const G = { look: 2, font: 0, edge: 1, cbg: 1, ca: 70, cz: 100, cw: 236, ch: 7, sb: 9, hs: 0, ha: 78, bars: 0, bn: 1, band: 8, dv: 0, en: 0, ml: 2, nav: 0, lv: 0, snd: 1, vol: 60, mo: 0, act: 0, few: 0 };
  const PRE = [{ font: 2, edge: 1, cbg: 1, ca: 50, sb: 13, hs: 0, ha: 60, bars: 2, band: 10, dv: 3, en: 1, ml: 0, lv: 1, snd: 0, mo: 1 }, { font: 2, edge: 1, cbg: 1, ca: 60, sb: 0, hs: 0, ha: 78, bars: 1, band: 4, dv: 1, en: 0, ml: 1, lv: 0, snd: 1, mo: 0 }, { font: 0, edge: 1, cbg: 1, ca: 70, sb: 9, hs: 0, ha: 78, bars: 0, band: 8, dv: 0, en: 0, ml: 2, lv: 0, snd: 1, mo: 0 }];
  const O = { look: ['Look', ['Vanilla', 'Lite', 'Overhaul']], font: ['Font', ['Oxanium', 'Narrow', 'Minecraft']], edge: ['Edge', ['None', 'Shadow', 'Outline', 'Outline plus shadow']], cbg: ['Background', ['None', 'Panel']], sb: ['Style', BOARDS.map((n, i) => `${i + 1} ${n}`).concat('Hypixel’s own')], hs: ['Style', ['Icon block', 'Plain', 'Big number']],
    bars: ['Style', ['Carved bars', 'Flat bars', 'Hearts']], bn: ['Numbers', ['Hidden', 'On the bars']], band: ['Colour band', [...BANDS, 'None']], dv: ['Under it', DIVS], en: ['Enchants', ['Best only', 'All']], ml: ['Menus', ['Minecraft grey', 'Dark blocks', 'Purple blocks']], nav: ['Chest buttons', ['Tabs on top', 'Short side list']], lv: ['Level', ['Ten blocks', 'Level bar', 'Banner', 'Filling number']],
    snd: ['Our sounds', ['Off', 'Soft', 'Full']], mo: ['Motion', ['Full', 'Less', 'None']], act: ['Activities', ['List at the side', 'Tabs on top']], few: ['Start with', ['A few cards', 'Most cards', 'No cards']] };
  const RNG = { ca: ['Opacity', 10, 100, '%'], cz: ['Chat size', 80, 140, '%'], cw: ['Width', 150, 300, ''], ch: ['Lines', 3, 8, ''], ha: ['Opacity', 20, 100, '%'], vol: ['Volume', 0, 100, '%'] };
  const STEPS = [['Look', 'Pick a look to start from', ['look']], ['Text', 'Make text easy to read', ['font', 'edge']], ['Chat', 'Set up your chat', ['cbg', 'ca', 'cz', 'cw', 'ch']], ['Scoreboard', 'Choose your scoreboard', ['sb']], ['Cards', 'Choose your cards', ['hs', 'ha']], ['Bars', 'Health, mana and defense', ['bars', 'bn']], ['Tooltips', 'Choose your tooltips', ['band', 'dv', 'en']],
    ['Menus', 'Choose how menus look', ['ml', 'nav']], ['Level', 'Show your SkyBlock level', ['lv']], ['Sounds', 'Choose your sounds', ['snd', 'vol']], ['Motion', 'How much should move?', ['mo']], ['HUD editor', 'Choose how you place cards', ['act', 'few']], ['Done', 'All set', []]];
  let step = 0, ac = null;
  function beep(a) { // our own tones, only when the player presses a Listen button
    ac = ac || new AudioContext(); const vol = G.vol / 100 * (G.snd === 1 ? .05 : .12); if (!vol) return;
    ({ click: [[660, 0, .04]], drop: [[523, 0, .12], [659, .1, .12], [784, .2, .12], [1047, .3, .3]], alert: [[880, 0, .1], [880, .16, .1]] })[a].forEach(([f, t, d]) => { const x = ac.createOscillator(), g = ac.createGain(), at = ac.currentTime + t; x.type = 'triangle'; x.frequency.value = f; g.gain.setValueAtTime(vol, at); g.gain.exponentialRampToValueAtTime(.0001, at + d); x.connect(g).connect(ac.destination); x.start(at); x.stop(at + d); });
  }
  const share = () => { const t = {}; for (const [n, , ks] of STEPS) for (const k of ks) { const l = (O[k] || RNG[k])[0]; t[l.startsWith(n) ? l : `${n} ${l.toLowerCase()}`] = O[k] ? O[k][1][G[k]] : G[k] + RNG[k][3]; } send('Choices', t); };
  function chest(v) {
    const cell = x => `<div class="sl well">${x ? it(x, '1.5rem') : ''}</div>`, g = (m, n) => `<div class="grid">${Array.from({ length: n }, (_, i) => cell(m[i])).join('')}</div>`;
    const c = $(`<h3>Ender Chest</h3>${g({ 0: 'chest', 4: 'sword', 11: 'gem', 13: 'coin', 22: 'emerald' }, 27)}<div class="gap"></div>${g({ 0: 'book', 10: 'compass', 28: 'plate', 31: 'star' }, 36)}`, 'sf ch m' + G.ml);
    c.append($(NAV.map((n, i) => `<button class="bt ${i ? '' : 'on'}" title="${n[0]}">${it(n[1], '1.2rem')}${v ? `<span>${n[0]}</span>` : ''}</button>`).join(''), ['tabs9 nav', 'sf side10 nav'][v])); return el('div', 'cst', c);
  }
  function bars() {
    const b = [[2840, 3120, '#e5484d', '#8b1e2b'], [1460, 1790, '#4aa8ff', '#1d4ea3'], [912, 912, '#3fbf6b', '#1b6b3b']];
    if (G.bars === 2) return $(`<div class="hearts">${'<i></i>'.repeat(10)}</div><div class="hearts food">${'<i></i>'.repeat(10)}</div>`, 'br11');
    return $(b.map(x => `<div class="br" style="--p:${x[0] / x[1] * 100}%;--x:${x[2]};--y:${x[3]}"><i></i>${G.bn ? `<b>${x[0].toLocaleString('en-US')} / ${x[1].toLocaleString('en-US')}</b>` : ''}</div>`).join(''), 'br11 ' + ['carved', 'flat'][G.bars]);
  }
  function level() {
    const t = [`<div class="ten">${Array.from({ length: 10 }, (_, i) => `<i class="${i < 7 ? 'on' : ''}"></i>`).join('')}</div>`, '<div class="pg"><i style="width:72%"></i></div>', '<div class="ban">412</div>', '<div class="fill11">412</div>'][G.lv];
    const face = sprite(art(['hhhhhhhh', 'hhhhhhhh', 'hssssssh', 'ssssssss', 'swbssbws', 'sssnnsss', 'ssmmmmss', 'ssssssss'], { h: '#5a3a22', s: '#e0ac86', w: '#ffffff', b: '#4a3fb0', n: '#c98d6b', m: '#a5604a' }), '5rem').outerHTML;
    return $(`${face}<div><h3>Marc</h3>${G.lv < 2 ? '<b style="color:#ffaa00">Level 412</b>' : ''}${t}<small>72 of 100 XP</small></div>`, 'sf lv11 m' + G.ml);
  }
  function mini() { // the editor, small
    const l = $(['Always on', 'Farming', 'Mining', 'Combat', 'Dungeons'].map((x, i) => `<div class="bt ${i === 1 ? 'hero' : ''}">${x}</div>`).join(''), 'sf ma'), p = $('', 'mc11');
    if (G.few === 2) p.append($('Nothing yet. Switch on what you want.', 'cap'));
    else (G.few ? ['crop', 'pests', 'skill', 'visit', 'speed'] : ['crop', 'pests']).forEach(k => p.append(card(k)));
    return el('div', 'ed11 v' + G.act, l, p);
  }
  function setup() {
    const game = $('', `gm e${G.edge} mo${G.mo} ${G.font === 1 ? 'ba' : ''}`), hud = $('', `hudl ${G.cbg ? 'pan' : ''}`), cards = $('', `cr10 h${G.hs}`), name = STEPS[step][0];
    const split = t => t.split(' ').map(w => `<span>${w}</span>`).join('');
    for (const [c, rank, col, who, text] of CHAT.slice(-G.ch)) hud.append($(c === 's' ? text.replace(/<s (.*?)>(.*?)<\/s>|(\S+)/g, (m, a, w, p) => a ? `<span ${a}>${w}</span>` : `<span>${p}</span>`) : `<span class="${c === 'a' ? 'nil' : ''}" style="color:${{ p: '#7aa7ff', g: '#5fd58a', d: '#ff8ee0', a: '#8d93bd' }[c]}">${{ p: 'Party &gt;', g: 'Guild &gt;', d: 'From', a: '' }[c]}</span><span style="color:${col}">${rank} ${who}:</span>${split(text)}`, 'cl'));
    if (G.few !== 2) for (const k of G.few ? ['pet', 'crop', 'pests', 'coins', 'visit', 'clock'] : ['pet', 'crop', 'pests']) cards.append(card(k));
    game.append(cards, G.sb === BOARDS.length ? el('div', 'bd10', oldBoard(3)) : board11(G.sb, { w: 1, m: 3, n: 0, f: G.font }), hud);
    if (name !== 'Menus') game.append(hot(), bars());
    if (name === 'Menus') game.append(chest(G.nav));
    if (name === 'Level') game.append(level());
    if (name === 'HUD editor') { cards.remove(); game.append(mini()); }
    if (name === 'Tooltips') game.append(el('div', 'tip11', tip({ ...TL[G.look], look: G.look, b: G.band, dv: G.dv, en: G.en, f: G.font }, ITEMS[0])));
    if (G.font === 2) pix(game);
    const live = () => { hud.style.cssText = `--a:${G.ca / 100};width:${G.cw}rem;bottom:6rem;max-height:none;zoom:${G.cz / 100}`; cards.style.setProperty('--a', G.ha / 100); }; live();
    const f = $(`<div class="sg11">${STEPS.map((s, i) => `<button class="${i === step ? 'on' : i < step ? 'was' : ''}" data-go="${i}" title="${s[0]}" aria-label="${s[0]}"></button>`).join('')}</div><small>${step + 1} of ${STEPS.length} · ${name}</small><h3>${STEPS[step][1]}</h3>`, 'sf wz w11');
    for (const k of STEPS[step][2]) {
      if (k === 'ca' && !G.cbg) continue;
      const [l] = O[k] || RNG[k], r = $(`<i>${l}</i>`, 'rw');
      if (O[k]) {
        const o = O[k][1], set = i => { G[k] = i; if (k === 'look') Object.assign(G, PRE[i]); draw(); share(); };
        if (o.length > 5) {
          const s = $(o.map((t, i) => `<option value="${i}" ${G[k] === i ? 'selected' : ''}>${t}</option>`).join(''), 'sel11', 'select'), go = (t, d, n) => { const b = $(t, 'bt', 'button'); b.setAttribute('aria-label', n); b.onclick = () => set((G[k] + d + o.length) % o.length); return b; };
          s.setAttribute('aria-label', l); s.onchange = () => set(+s.value); r.append(go('‹', -1, 'Previous'), s, go('›', 1, 'Next'));
        } else o.forEach((t, i) => { const b = $(t, 'bt ' + (G[k] === i ? 'hero' : ''), 'button'); b.onclick = () => set(i); r.append(b); });
      } else {
        const [, lo, hi, u] = RNG[k]; r.innerHTML += `<input type="range" min="${lo}" max="${hi}" value="${G[k]}" aria-label="${l}"><b>${G[k]}${u}</b>`; const i = r.children[1];
        i.oninput = () => { G[k] = +i.value; r.lastChild.textContent = G[k] + u; live(); }; i.onchange = () => { if (k === 'ch') draw(); share(); };
      }
      f.append(r);
    }
    if (name === 'Sounds') { const r = $('<i>Listen</i>', 'rw'); [['Click', 'click'], ['Rare drop', 'drop'], ['Alert', 'alert']].forEach(([t, a]) => { const b = $(t, 'bt', 'button'); b.disabled = !G.snd; b.onclick = () => beep(a); r.append(b); }); f.append(r); }
    if (name === 'Done') f.append($('Change anything later in Customize. Move your scoreboard and cards in the HUD editor.', 'rw'));
    const end = STEPS.length - 1;
    f.append($(`<button class="bt" data-go="${Math.max(0, step - 1)}" ${step ? '' : 'disabled'}>Back</button><span class="x"></span>${step < end ? `<button class="bt" data-go="${end}">Skip</button>` : ''}<button class="bt hero" data-go="${step === end ? 0 : step + 1}">${step === end ? 'Play' : 'Next'}</button>`, 'nv'));
    f.addEventListener('click', e => { const b = e.target.closest('[data-go]'); if (b && !b.disabled) { step = +b.dataset.go; draw(); } });
    return el('div', 'full' + (['Menus', 'Level', 'HUD editor', 'Tooltips'].includes(name) ? ' busy' : ''), game, f);
  }

  const V = {
    tooltips: { shade: 1, look: 1, def: { look: 2, t: 0, ...TL[2] }, g: [['look', 'Look', ['Vanilla', 'Lite', 'Overhaul']], ['t', 'Item', ['Sword', 'Pet', 'Armor', 'Material']], ['b', 'Colour band', [...BANDS.map((x, i) => `${i + 1} ${x}`), 'None']], ['cov', 'Band covers', ['Header', 'Thin strip', 'Whole card']], ['dv', 'Under it', DIVS], ['sp', 'Spacing', ['Tight', 'Normal', 'Roomy']], ['fr', 'Frame', ['Rarity corners', 'Rarity line', 'Minecraft', 'Glow']], ['f', 'Font', ['Oxanium', 'Narrow', 'Minecraft']]],
      r: [['s', 'Band strength', 20, 100, '%'], ['w', 'Width', 150, 230, ''], ['a', 'Opacity', 60, 100, '%']], flags: [['cmp', 'Compare all bands'], ['shift', 'Hold Shift'], ['ctrl', 'Hold Ctrl']],
      draw: () => st.cmp ? el('div', 'gal tg', ...BANDS.map((n, i) => el('div', 'gl', $(`${i + 1} ${n}`, '', 'h3'), tip({ ...st, b: i, w: 176 }, { ...ITEMS[st.t], best: [], ab: null })))) : tip(st, ITEMS[st.t]) },
    scoreboard: { def: { v: 0, all: 1, w: 1, m: 3, n: 0, f: 0, s: 0 }, g: [['all', 'Show', ['One, in play', 'All at once']], ['v', 'Design', BOARDS.map((x, i) => String(i + 1))], ['w', 'You are in', SIT.map(x => x[0])], ['m', 'You have', ['Nothing', '950', '84k', '8.4M', '324M', '10B']], ['n', 'Numbers', ['Full', 'Short']], ['f', 'Font', ['Oxanium', 'Narrow', 'Minecraft']], ['s', 'World', ['Sky', 'Cave', 'Snow']]], draw: scoreboards },
    setup: { bare: 1, def: {}, g: [], draw: setup } };

  const cfg = V[view], saved = {}, mem = {}; Object.assign(st, cfg.def);
  function sendText(key, text) { if (parent !== window) parent.postMessage({ r11: view, key, text }, '*'); }
  function send(key, names) { sendText(key, Object.entries(names).map(([k, v]) => `${k} ${v}`).join(', ')); }
  function tell() { // what is set for each look, for the review page's feedback text
    if (!cfg.look) return; const names = {}, look = ['Vanilla', 'Lite', 'Overhaul'][st.look];
    for (const [k, l, o] of cfg.g) if (k !== 'look' && k !== 't') names[l] = o[st[k]];
    for (const [k, l, , , u] of cfg.r) names[l] = st[k] + u;
    saved[look] = names; send(look + ' settings', names);
  }
  function draw() { const y = stage.scrollTop; document.body.classList.toggle('shade', !!cfg.shade); scene(['Sky', 'Cave', 'Snow'][st.s || 0]); stage.replaceChildren(cfg.draw()); stage.scrollTop = y; }
  function bar() {
    if (cfg.bare) { top.hidden = true; stage.style.cssText = 'top:0;padding:0'; return; }
    const y = top.scrollTop, button = (t, on, f) => { const b = $(t, 'bt ' + (on ? 'hero' : ''), 'button'); b.type = 'button'; b.setAttribute('aria-pressed', !!on); b.onclick = () => { f(); bar(); draw(); }; return b; };
    top.replaceChildren(...cfg.g.filter(([k]) => !(k === 'v' && st.all)).map(([k, l, o]) => { const g = $(`<i>${l}</i>`, 'grp'); g.append(...o.map((t, i) => button(t, st[k] === i, () => { if (k === 'look') { mem[st.look] = Object.fromEntries(Object.keys(TL[0]).map(x => [x, st[x]])); Object.assign(st, mem[i] || TL[i]); } st[k] = i; tell(); }))); return g; }));
    for (const [k, l, lo, hi, u] of cfg.r || []) { const n = $(`<i>${l}</i><input type="range" aria-label="${l}" min="${lo}" max="${hi}" value="${st[k]}"><span>${st[k]}${u}</span>`, 'grp'); n.children[1].oninput = e => { st[k] = +e.target.value; n.lastChild.textContent = st[k] + u; tell(); draw(); }; top.append(n); }
    if (cfg.flags) { const g = $('', 'grp'); g.append(...cfg.flags.map(([k, t]) => button(t, st[k], () => { st[k] = !st[k]; }))); top.append(g); }
    stage.style.top = top.offsetHeight + 'px'; top.scrollTop = y;
  }
  await R8.ready; await Promise.all(['500 20px OX', '600 20px OX', '500 20px BA', '600 20px BA'].map(f => document.fonts.load(f)));
  bar(); draw(); R8.onScale(() => { bar(); draw(); });
  window.R11 = { go: o => { Object.assign(st, o); bar(); draw(); }, step: i => { step = i; draw(); }, set: o => { Object.assign(G, o); draw(); }, look: i => { Object.assign(G, PRE[i], { look: i }); draw(); }, steps: STEPS.length };
})();
