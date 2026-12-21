/* Round 15: options to compare for what Marc sent back in round 14. Own drawings, sample data. */
(async () => {
  const { el, art, sprite, canvas, icon } = R8;
  const $ = (h, c = '', t = 'div') => { const n = document.createElement(t); n.className = c; n.innerHTML = h; return n; };
  const view = location.hash.slice(1) || window.R15_VIEW || 'dungeon', st = {}, stage = document.getElementById('stage'), top = document.getElementById('top');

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
  let it = (n, u = '1.35rem') => sprite(art(A[n], P), u).outerHTML;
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

  // ==== round 12 =========================================================================================
  const LOOK3 = ['Vanilla', 'Lite', 'Overhaul'], picks = {};
  const pickText = names => LOOK3.map((l, i) => picks[i] === undefined ? null : `${l} ${names[picks[i]]}`).filter(Boolean).join(', ') || 'None';
  function pickRow(i, names) { // one design can be picked for each look
    const g = $('', 'pk12');
    LOOK3.forEach((l, k) => { const b = $(l, 'bt ' + (picks[k] === i ? 'hero' : ''), 'button'); b.type = 'button'; b.setAttribute('aria-pressed', picks[k] === i); b.onclick = () => { picks[k] === i ? delete picks[k] : picks[k] = i; sendText('Picked for each look', pickText(names)); draw(); }; g.append(b); });
    return g;
  }
  const gallery = (names, cell, cls = '', tags = {}) => el('div', 'gal ' + cls, ...names.map((n, i) => {
    const c = $(`<h3>${i + 1} ${n}${tags[i] ? `<em>${tags[i]}</em>` : ''}</h3>`, 'gl'); c.append(el('div', 'glb', cell(i)), pickRow(i, names)); return c; }));

  // ---- scoreboards: the six he kept, cleaned up, and two that mix them --------------------------------
  const SB = ['Cleaned Hypixel', 'Solid block', 'Ledger', 'Place header', 'Tiles', 'Receipt', 'Header and tiles', 'Header and receipt'];
  const COL = ['#b58cff', '#8f97c4'];
  function sb12(i, o) {
    const sit = SIT[o.w][1], num = n => o.n ? short(n) : n.toLocaleString('en-US'), c = o.c === 0 ? sit.c : COL[o.c - 1];
    const rows = [['Purse', num(MONEY[o.m]), '#ffd27a', 'coin'], ...(o.l ? [['Bits', num(BITS[o.m]), '#8fe6ff', 'gem']] : []), ...sit.rows];
    const when = o.l ? '10:40pm, Late Winter 14' : '10:40pm', pic = (n, u) => o.p ? it(n, u) : '';
    const amount = sit.p ? (sit.p[2] === '%' ? sit.p[0] + '%' : `${sit.p[0].toLocaleString('en-US')} / ${sit.p[1].toLocaleString('en-US')}`) : '';
    const prog = sit.p ? `<div class="pg"><i style="width:${sit.p[0] / sit.p[1] * 100}%"></i></div>` : '';
    const task = `<div class="tk"><p><b>${sit.task}</b>${amount ? `<small>${amount}</small>` : ''}</p>${prog}</div>`;
    const kv = rows.map(r => `<p>${pic(r[3], '1rem')}<span>${r[0]}</span><u></u><b style="color:${r[2]}">${r[1]}</b></p>`).join('');
    const tiles = rows.map(r => `<div>${pic(r[3], '1.3rem')}<small>${r[0]}</small><b style="color:${r[2]}">${r[1]}</b></div>`).join('');
    const head = `<div class="hh">${o.p ? `<div class="pic">${it(sit.icon, '1.5rem')}</div>` : ''}<div><b>${sit.place}</b><small>${when}</small></div></div>`;
    const h = [
      () => `<b class="tt">SKYBLOCK</b><p><span>${sit.place}</span></p><p><span class="mu">${when}</span></p>${rows.map(r => `<p><span>${r[0]}:</span><b style="color:${r[2]}">${r[1]}</b></p>`).join('')}<p><span class="ye">${sit.task}</span></p>${amount ? `<p><span class="mu">${amount}</span></p>` : ''}`,
      () => `<div class="hh">${pic(sit.icon, '1.2rem')}<b>${sit.place}</b><small>${when}</small></div><div class="in">${kv}${task}</div>`,
      () => `<p class="pl">${pic(sit.icon, '1.1rem')}<b>${sit.place}</b><u></u><small>${when}</small></p>${kv}${task}`,
      () => `${head}<div class="in">${kv}${task}</div>`,
      () => `<div class="w2 pl"><b>${sit.place}</b><small>${when}</small></div>${tiles}<div class="w2">${task}</div>`,
      () => `<b class="big">${sit.place}</b><small>${when}</small><div class="dts">${kv}</div>${task}`,
      () => `${head}<div class="gr">${tiles}</div><div class="in">${task}</div>`,
      () => `${head}<div class="in dts">${kv}${task}</div>`][i]();
    const n = $(h, `sb12 s${i}`); n.style.setProperty('--c', c); if (o.f === 1) n.classList.add('ba');
    return o.f === 2 || i === 0 ? pix(n) : n;
  }
  function scoreboards() {
    if (st.all) return gallery(SB, i => sb12(i, st), '', { 0: 'stays', 2: 'my Lite pick', 6: 'my Overhaul pick' });
    const cards = $('', 'cr10'); ['pet', ['clock', 'crop', 'boss', 'score'][st.w]].forEach(k => cards.append(card(k)));
    return el('div', 'full', cards, sb12(st.v, st), hot(), el('div', 'say11', $(`<b>${st.v + 1} ${SB[st.v]}</b>`, '', 'span'), pickRow(st.v, SB)));
  }

  // ---- tooltips around his combo: Embers, header, gem, roomy, glow, Oxanium, 46 %, 182 ----------------
  const TP = ['Your combo', 'Hot edge', 'Sparks from the gem', 'Burning frame', 'Aurora', 'Forge light', 'Falling ash', 'Gem on the price'];
  const TSAY = ['Exactly what you set in round 11.', 'The line under the header glows like coal.', 'The embers start at the gem instead of the bottom edge.', 'Embers climb the outside of the card too.', 'Slow light moves behind the embers.', 'The icon lights the header, brightest around the block.', 'Embers sink and fade into the card instead of rising.', 'The gem marks the price, with no line across the card.'];
  const MANY = [10, 18, 34];
  function tip12(i, o, t) {
    const heat = o.by ? ({ Rare: 0, Legendary: 1, Mythic: 2 })[t.rarity] : o.q;
    const n = tip({ look: 2, b: 9, cov: 0, dv: i === 7 ? 3 : 0, sp: 2, fr: 3, f: o.lite ? 2 : 0, en: 0, st: 0, w: o.wd, s: o.s, a: 100, shift: o.shift, ctrl: o.ctrl }, t);
    n.classList.add('t12', 'tv' + i, 'sh' + o.sh); if (o.lite) n.classList.add('lite'); n.style.setProperty('--gl', o.gl + 'rem');
    const spark = k => `<i style="--x:${(k * 37 + 11) % 100}%;--y:${(k * 53) % 100}%;--t:${(2 + k % 5 * .6).toFixed(1)}s;--d:${(-k * .43).toFixed(2)}s;--z:${[1, 1.4, 1.9][k % 3]}rem;--m:${(k % 7 - 3) * 4}rem"></i>`;
    const sparks = c => Array.from({ length: c }, (_, k) => spark(k)).join('');
    n.querySelector('.fx').innerHTML = sparks(o.lite ? Math.min(6, MANY[heat]) : MANY[heat]);
    if (i === 2) { const d = n.querySelector('.dv'); if (d) d.insertAdjacentHTML('beforeend', `<div class="gs">${sparks(o.lite ? 5 : 14)}</div>`); }
    if (i !== 3) return n;
    const w = el('div', 'wr12', n, $(sparks(o.lite ? 6 : 18), 'of')); w.style.setProperty('--rar', t.rar); return w;
  }
  const tooltips = () => st.all ? gallery(TP, i => tip12(i, st, { ...ITEMS[st.t], best: ITEMS[st.t].best.slice(0, 3), ab: null }), 'tg')
    : el('div', 'one12', $(`<b>${st.v + 1} ${TP[st.v]}</b> ${TSAY[st.v]}`, 'cap12'), tip12(st.v, st, ITEMS[st.t]), pickRow(st.v, TP));

  // ---- HUD cards ------------------------------------------------------------------------------------------
  A.hoe = ['.kkkkk...', 'kgggggk..', 'kGkkkggk.', '.k..kbkgk', '...kbk.kk', '..kbk....', '.kbk.....', 'kbk......', 'kk.......'];
  A.skull = ['.kkkkkkk.', 'ksssssssk', 'kswwwwwsk', 'kskkwkksk', 'kskkwkksk', 'kssskssdk', '.ksdsdsk.', '.kkkkkkk.'];
  const CD = { // name, the card's icon, colour, rows [label, value, its own picture, colour], progress
    garden: ['Garden', 'wheat', '#f0c541', [['Wheat/h', '77.4k', 'wheat'], ['Profit/h', '462k', 'coin']], 0],
    skill: ['Farming', 'hoe', '#b7f06a', [['XP/h', '1.25M'], ['Next level in', '18m']], 64],
    pests: ['Pests', 'fire', '#ff9f6b', [['Alive', '4', 0, '#ffb14a'], ['In plot', '7']], 0],
    boss: ['Voidgloom', 'skull', '#ff8a94', [['Spawns in', '980 XP']], 59],
    coins: ['Coins', 'coin', '#f0c541', [['Per hour', '1.2M'], ['Session', '+3.4M', 0, '#7be88f']], 0] };
  const RUN = [['Catacombs F7', 'star', '#f0c541', [['Score', '287 S'], ['Secrets', '6 more', 'chest']], 95], ['Blood room', 'skull', '#ff5d6c', [['Next spawn in', '2.1s'], ['Killed', '12 / 52']], 23],
    ['Quiz', 'book', '#b58cff', [['Answer', 'B', 0, '#7be88f'], ['Question', '2 / 3']], 66], ['Simon Says', 'emerald', '#5fd58a', [['Press', 'B3', 0, '#7be88f'], ['Then', 'A1, D4']], 60], ['Livid', 'sword', '#ff5d6c', [['Real one', 'Red, 8 blocks', 0, '#ff8a94'], ['Health', '4.1M']], 58]];
  const HC = ['Icon block', 'Colour header', 'One line', 'Big number', 'Edge', 'Ring', 'Tiles', 'No panel', 'Badge', 'Fills up'];
  const HSAY = ['What is in the mod, now without a second picture of the same thing.', 'The place header from the tooltips and scoreboard.', 'As slim as it gets. The rest shows with the details key.', 'The number you look for, big.', 'A colour edge and lines, matches the Ledger scoreboard.', 'Progress runs around the icon.', 'Every number in its own small block, matches Tiles.', 'Outlined text straight on the world.', 'The icon sits over the corner.', 'The card itself fills up as you get closer.'];
  function hc(i, d, o) {
    const [name, ico, col, rows, p] = d, twice = rows.some(r => r[2] === ico), none = o.ic === 2, u = o.ic === 1 || !none && !twice, one = rows[0], tint = x => `style="color:${x[3] || '#fff'}"`;
    const rs = (list, pics = true) => list.map(x => `<p>${pics && x[2] && !none ? it(x[2], '1rem') : ''}<span>${x[0]}</span><b ${tint(x)}>${x[1]}</b></p>`).join('');
    const bar = p ? `<div class="pg"><i style="width:${p}%"></i></div>` : '', big = it(ico, '1.7rem');
    const h = [
      () => `${u ? `<div class="tl">${big}</div>` : ''}<div class="in"><small>${name}</small>${rs(rows)}${bar}</div>`,
      () => `<div class="hh">${u ? it(ico, '1.2rem') : ''}<b>${name}</b></div><div class="in">${rs(rows)}${bar}</div>`,
      () => `${none ? '' : it(ico, '1.2rem')}<span>${one[0]}</span><b ${tint(one)}>${one[1]}</b>`,
      () => `<small>${none ? '' : it(ico, '1rem')}${name}, ${/^[A-Z][A-Z]/.test(one[0]) ? one[0] : one[0][0].toLowerCase() + one[0].slice(1)}</small><b class="num" ${tint(one)}>${one[1]}</b>${rs(rows.slice(1))}${bar}`,
      () => `<div class="in"><p class="pl">${u ? it(ico, '1rem') : ''}<b>${name}</b></p>${rs(rows)}${bar}</div>`,
      () => `${none ? '' : `<div class="rg" style="--p:${p}%">${it(ico, '1.4rem')}</div>`}<div class="in"><small>${name}</small>${rs(rows, o.ic === 1)}</div>`,
      () => `<div class="w2">${none ? '' : it(ico, '1rem')}<b>${name}</b></div>${rows.map(x => `<div ${rows.length === 1 ? 'class="w2"' : ''}><small>${x[0]}</small><b ${tint(x)}>${x[1]}</b></div>`).join('')}`,
      () => `${u ? big : ''}<div class="in">${rs(rows)}</div>`,
      () => `${none ? '' : `<div class="bg">${it(ico, '1.4rem')}</div>`}<div class="in"><b>${name}</b>${rs(rows, o.ic === 1)}${bar}</div>`,
      () => `${p ? `<div class="fl" style="width:${p}%"></div>` : ''}${u ? it(ico, '1.4rem') : ''}<div class="in"><small>${name}</small>${rs(rows)}</div>`][i]();
    const n = $(h, `hc12 hk${i}`); n.style.setProperty('--c', col); n.style.setProperty('--a', o.a / 100); return n;
  }
  let run = 0, timer = 0;
  function dungeon(i) { const n = hc(i, RUN[st.d || run], st); n.classList.add('run'); n.dataset.i = i; return n; }
  function turns() { // the dungeon card changes by itself, as it does in a run
    clearInterval(timer); if (st.d || matchMedia('(prefers-reduced-motion:reduce)').matches) return;
    timer = setInterval(() => { run = (run + 1) % RUN.length; document.querySelectorAll('.run').forEach(x => { const n = dungeon(+x.dataset.i); n.classList.add('in12'); x.replaceWith(n); }); }, 2600);
  }
  const setOf = i => el('div', 'set12', ...Object.values(CD).map(d => hc(i, d, st)), dungeon(i));
  function cards12() {
    turns(); if (st.all) return gallery(HC, setOf, 'cg');
    const c = setOf(st.v); c.classList.add('play12'); return el('div', 'full', c, hot(), el('div', 'say11', $(`<b>${st.v + 1} ${HC[st.v]}</b> ${HSAY[st.v]}`, '', 'span'), pickRow(st.v, HC)));
  }

  // ---- sounds: found, not made. Every file is CC0; sources in snd12/SOURCES.md -----------------------
  const SETS = ['Soft', 'Glass', 'Fantasy', 'Arcade'], SND = window.SND12 || [], chosen = {}; let player = null, queue = 0;
  const play = f => { if (player) player.pause(); player = new Audio('snd12/' + f + '.mp3'); player.volume = st.vol / 100; return player.play().catch(() => {}); };
  const tellSnd = () => sendText('Picked', SND.filter(r => chosen[r[0]]).map(r => `${r[0]}: ${chosen[r[0]]}`).join(', ') || 'None');
  async function wholeSet(k, box) {
    const me = ++queue, mark = role => box.querySelectorAll('.srw').forEach(x => x.classList.toggle('now', x.dataset.r === role));
    for (const r of SND) { if (me !== queue) return; mark(r[0]); await play(r[2][k][0]); await new Promise(z => setTimeout(z, Math.max(420, r[2][k][2] * 1000 + 200))); }
    if (me === queue) mark('');
  }
  function sounds() {
    const box = $('', 'so12'), hear = $('<i>Hear a whole set</i>', 'srw hd'), pick = $('<i>Pick a whole set</i>', 'srw hd');
    SETS.forEach((s, k) => {
      const a = $('▶ ' + s, 'bt', 'button'), b = $(s, 'bt', 'button'); a.onclick = () => wholeSet(k, box); hear.append(a);
      b.onclick = () => { SND.forEach(r => chosen[r[0]] = r[2][k][1]); tellSnd(); draw(); }; pick.append(b); });
    box.append(hear, pick);
    for (const [role, when, list] of SND) {
      const r = $(`<i><b>${role}</b><small>${when}</small></i>`, 'srw'); r.dataset.r = role;
      const choose = (b, name) => { chosen[role] = name; tellSnd(); r.querySelectorAll('.sn').forEach(x => { x.classList.toggle('hero', x === b); x.setAttribute('aria-pressed', x === b); }); };
      list.forEach(([f, name, d], k) => { const b = $(`<s>▶</s><span>${name}<small>${SETS[k] || 'Extra'}, ${d.toFixed(1)}s</small></span>`, 'bt sn ' + (chosen[role] === name ? 'hero' : ''), 'button'); b.onclick = () => { queue++; play(f); choose(b, name); }; r.append(b); });
      const none = $('<span>None</span>', 'bt sn no ' + (chosen[role] === 'None' ? 'hero' : ''), 'button'); none.onclick = () => choose(none, 'None'); r.append(none); box.append(r);
    }
    return box;
  }


  // ==== round 13 =========================================================================================
  // Real item art: the game's own textures and Hypixel's SkyBlock pack, read from the git-ignored sources/
  // folder (never copied into the repo). A name without a texture falls back to our drawing.
  const BASE = window.R15_TEX || '../../../../sources/', VI = 'vanilla-26.4/assets/minecraft/textures/', HP = 'hypixel-pack/assets/hypixel_skyblock/textures/item/';
  const TEX = { wheat: VI + 'item/wheat.png', hoe: VI + 'item/golden_hoe.png', sunflower: VI + 'block/sunflower_front.png', seeds: VI + 'item/wheat_seeds.png',
    composter: VI + 'block/composter_side.png', cropie: HP + 'island_relevant/garden/cropie.png', box_of_seeds: HP + 'island_relevant/garden/box_of_seeds.png',
    coin: HP + 'uncategorized/100_coin.png', gem: VI + 'item/diamond.png', emerald: VI + 'item/emerald.png', book: VI + 'item/book.png', bone: VI + 'item/bone.png',
    compass: VI + 'item/compass_00.png', star: VI + 'item/nether_star.png', pearl: VI + 'item/ender_pearl.png', sword: HP + 'uncategorized/hyperion.png',
    trap: HP + 'island_relevant/garden/pests/pest_trap.png', vacuum: HP + 'island_relevant/garden/vacuum/skymart_vacuum.png', livid: HP + 'uncategorized/livid_dagger.png',
    lantern: VI + 'block/sea_lantern.png', frame: VI + 'item/item_frame.png', redstone: VI + 'item/redstone.png',
    melon: VI + 'item/glistering_melon_slice.png', clock: VI + 'item/clock_00.png', chest: VI + 'item/chest_minecart.png', rotten: VI + 'item/rotten_flesh.png',
    bottle: VI + 'item/experience_bottle.png', key: HP + 'uncategorized/dungeon_chest_key.png', cookie: VI + 'item/cookie.png', pick: VI + 'item/stone_pickaxe.png',
    rod: VI + 'item/fishing_rod.png', compost: HP + 'island_relevant/garden/compost.png', ghast: VI + 'item/ghast_tear.png', sorrow: HP + 'uncategorized/sorrow.png',
    command: VI + 'block/command_block_front.png', kbook: VI + 'item/knowledge_book.png', ink: VI + 'item/ink_sac.png', gold: VI + 'item/gold_ingot.png' };
  it = (n, u = '1.35rem') => TEX[n] ? `<img class="tx13" alt="" src="${BASE + TEX[n]}" style="width:calc(${u} * 9);height:calc(${u} * 9)">` : (A[n] ? sprite(art(A[n], P), u).outerHTML : '');

  // ---- the one dungeon card, moment by moment ------------------------------------------------------------
  // Always: the floor, the time, the score. Secrets until the boss. Each chip only while it can still change
  // the score. A section only while you are doing that thing. Blood stays once it has started.
  const MOM = [ // what, what you are doing, the card (null = no card)
    ['Waiting', 'In the start room before the run starts. Nothing to act on, so there is no card.', null],
    ['Clearing', 'Rooms, secrets and crypts. The chips say what can still raise the score.', { t: '1:48', s: 118, sec: [3, 40], chips: [['Crypts', '0/5'], ['Puzzles', '0/2']] }],
    ['Quiz room', 'Standing in a puzzle room: its answer joins the card, and leaves when it is solved.', { t: '3:10', s: 146, sec: [9, 40], chips: [['Crypts', '2/5'], ['Puzzles', '0/2']], sec2: ['Quiz', 'book', '#b58cff', [['Answer', 'B, Professor', '#7be88f'], ['Question', '2 of 3']]] }],
    ['Blood room', 'The blood door is open. Blood stays on the card from now on.', { t: '5:02', s: 214, sec: [22, 40], chips: [['Crypts', '4/5'], ['Puzzles', '1/2']], blood: [12, 52, '2.1s'] }],
    ['Blood done', 'Blood is done and the run is nearly clear: crypts are full, so that chip is gone.', { t: '6:20', s: 271, sec: [34, 40], chips: [['Puzzles', '1/2']], blood: 'done' }],
    ['Boss', 'In the boss room secrets and crypts can no longer change, so they leave. Only the score stays.', { boss: 'Maxor', t: '7:05', s: 288, blood: 'done' }],
    ['Livid (F5)', 'Only during the Livid fight: which one is real.', { f: 'F5', boss: 'Livid', t: '8:12', s: 292, blood: 'done', sec2: ['Livid', 'livid', '#ff5d6c', [['Real one', 'Red, 8 blocks', '#ff8a94'], ['Health', '4.1M']]] }],
    ['Goldor', 'F7, phase 3: what is left in this section. The tick timer is a card of its own.', { boss: 'Goldor', t: '9:40', s: 296, blood: 'done', sec2: ['Section 2', 'command', '#ffb547', [['Terminals', '3 of 5'], ['Levers', '2 of 2', '#7be88f'], ['Device', 'Simon Says']]], tick: '0.6s' }],
    ['Simon Says', 'Only while you are at the device.', { boss: 'Goldor', t: '10:02', s: 296, blood: 'done', sec2: ['Simon Says', 'lantern', '#8fe6ff', [['Press', 'B3', '#7be88f'], ['Then', 'A1, D4']]], tick: '1.4s' }],
    ['Run done', 'The result, until you leave the dungeon.', { boss: 'Done', t: '12:41', s: 301, blood: 'done', end: [['Boss', '4:58'], ['Clear', '7:43']] }]];
  const RANK = s => s >= 300 ? ['S+', '#ffd27a'] : s >= 270 ? ['S', '#ffd27a'] : s >= 230 ? ['A', '#b58cff'] : s >= 160 ? ['B', '#7be88f'] : s >= 100 ? ['C', '#8fe6ff'] : ['D', '#aeb3dc'];
  function dun(m, look) {
    if (!m) return $('<span>No card</span>', 'none13');
    const [rk, rc] = RANK(m.s), row = (l, v, c) => `<p><span>${l}</span><b style="color:${c || '#fff'}">${v}</b></p>`;
    let body = row('Score', `${m.s} <i style="color:${rc}">${rk}</i>`);
    if (m.sec) body += row('Secrets', m.sec[0] >= m.sec[1] ? 'all' : `${m.sec[1] - m.sec[0]} more`, m.sec[0] >= m.sec[1] ? '#7be88f' : '');
    if (m.chips && m.chips.length) body += `<div class="ch13">${m.chips.map(([l, v]) => `<s>${l} <b>${v}</b></s>`).join('')}</div>`;
    if (m.blood === 'done') body += `<div class="ch13"><s class="ok">Blood done</s></div>`;
    else if (m.blood) body += `<div class="sec13" style="--c:#ff5d6c"><small>Blood room</small>${row('Killed', `${m.blood[0]} / ${m.blood[1]}`)}${row('Next in', m.blood[2])}</div>`;
    if (m.sec2) { const [n, ico, c, rows] = m.sec2; body += `<div class="sec13" style="--c:${c}"><small>${it(ico, '1rem')}${n}</small>${rows.map(r => row(r[0], r[1], r[2])).join('')}</div>`; }
    if (m.end) body += m.end.map(r => row(r[0], r[1])).join('');
    const name = `Catacombs ${m.f || 'F7'}${m.boss ? ', ' + m.boss : ''}`, head = `<small>${name}<em>${m.t}</em></small>`, ico = it('star', look === 2 ? '1.2rem' : '1.4rem');
    let n;
    if (!look) { // One line: one slim strip for the run, one for what you are doing now
      const parts = [`<b style="color:#fff">${m.s} <i style="color:${rc}">${rk}</i></b>`]; if (m.sec) parts.push(m.sec[0] >= m.sec[1] ? 'All secrets' : `${m.sec[1] - m.sec[0]} secrets`); (m.chips || []).forEach(([l, v]) => parts.push(`${l} ${v}`)); if (m.blood === 'done') parts.push('<b style="color:#7be88f">Blood done</b>');
      const strip = (c, h) => { const x = $(h, 'hc12 hk2 ol14'); x.style.setProperty('--c', c); x.style.setProperty('--a', .86); return x; }, dot = '<u></u>';
      n = el('div', 'os14', strip('#f0c541', `${it('star', '1.2rem')}<span>${m.f || 'F7'}${m.boss ? ' ' + m.boss : ''}</span><em>${m.t}</em>${dot}${parts.join(dot)}`));
      if (m.blood && m.blood !== 'done') n.append(strip('#ff5d6c', `${it('rotten', '1.2rem')}<span>Blood</span><b>${m.blood[0]} / ${m.blood[1]}</b>${dot}next in <b>${m.blood[2]}</b>`));
      if (m.sec2) { const [t, ic2, c, rows] = m.sec2; n.append(strip(c, `${it(ic2, '1.2rem')}<span>${t}</span>${rows.map(r => `${dot}${r[0]} <b style="color:${r[2] || '#fff'}">${r[1]}</b>`).join('')}`)); }
      if (m.end) n.append(strip('#f0c541', m.end.map(r => `${r[0]} <b>${r[1]}</b>`).join(dot)));
    } else {
      const h = look === 2 ? `<div class="hh">${ico}<b>${name}</b><em>${m.t}</em></div><div class="in">${body}</div>` : look === 3 ? `<div class="in">${head}${body}</div>` : `<div class="rg" style="--p:${Math.min(100, m.s / 3)}%">${ico}</div><div class="in">${head}${body}</div>`;
      n = $(h, `hc12 dun13 ${['', 'hk5', 'hk1', 'hk7 np14'][look]}`); n.style.setProperty('--c', '#f0c541'); n.style.setProperty('--a', .86); n.style.setProperty('--np', (st.np ?? 7) / 100);
    }
    if (!m.tick) return n;
    const T = ['Tick timer', 'clock', '#8fe6ff', [['Next tick', m.tick]], 60], tk = hc([2, 5, 1, 7][look], T, { ic: 0, a: 86 }); if (look === 3) { tk.classList.add('np14'); tk.style.setProperty('--np', (st.np ?? 7) / 100); }
    return el('div', 'os14 gp14', n, tk);
  }
  let auto = 0;
  function dungeon13() {
    clearInterval(auto);
    const card = $('', 'dw13'), say = $('', 'say13'), steps = $('', 'steps13');
    const show = k => { st.m = k; card.replaceChildren(dun(MOM[k][2], st.lk)); card.firstChild.classList.add('in12'); say.innerHTML = `<b>${k + 1} ${MOM[k][0]}</b> ${MOM[k][1]}`; steps.querySelectorAll('button').forEach((b, i) => { b.classList.toggle('hero', i === k); b.setAttribute('aria-pressed', i === k); }); };
    MOM.forEach((m, k) => { const b = $(`${k + 1} ${m[0]}`, 'bt', 'button'); b.type = 'button'; b.onclick = () => { st.play = 0; clearInterval(auto); show(k); }; steps.append(b); });
    show(st.m || 0);
    if (st.play && !matchMedia('(prefers-reduced-motion:reduce)').matches) auto = setInterval(() => show((st.m + 1) % MOM.length), 2600);
    const all = $('', 'all13' + (st.lk ? '' : ' ol')); MOM.forEach((m, k) => all.append(el('div', 'cell13', $(`${k + 1} ${m[0]}`, 'cap13'), dun(m[2], st.lk))));
    return st.all ? el('div', 'full13', all) : el('div', 'full13', el('div', 'side13', card), el('div', 'ctl13', steps, say));
  }

  // ---- shared bits of round 14 -------------------------------------------------------------------------
  const MARK = `<img class="mk14" alt="Skyblock Ultimate" src="${window.R15_MARK || '../logo/mark.svg'}">`, HUB = window.R15_HUB || 'r14-hub.png';
  const logo = (cls = '') => `<div class="lg14 ${cls}">${MARK}<div><b>SKYBLOCK</b><i>ULTIMATE</i></div></div>`;
  const ic = (n, c = '#c9ccf2', u = '1rem') => icon(n, c, u).outerHTML;
  const sw = (on = 1) => `<span class="sw14" role="switch" aria-checked="${!!on}" tabindex="0"><i class="${on ? 'on' : ''}">ON</i><i class="${on ? '' : 'on'}">OFF</i></span>`;
  addEventListener('click', e => { const s = e.target.closest && e.target.closest('.sw14'); if (!s) return; [...s.children].forEach(x => x.classList.toggle('on')); s.setAttribute('aria-checked', s.firstChild.classList.contains('on')); });
  addEventListener('keydown', e => { if (e.key === ' ' && e.target.classList && e.target.classList.contains('sw14')) { e.preventDefault(); e.target.click(); } });
  const caption = (names, says, i) => el('div', 'cp14', $(`<b>${i + 1} ${names[i]}</b> ${says[i]}`, 'say13'));

  // ---- title screen: the round 6 mockup with the instant join, and the mark drawn since ---------------------
  const SY = { isl: '<path stroke="none" fill-opacity="1" d="M10 2.6 17.4 6.2 10 9.8 2.6 6.2Z"/><path stroke="none" fill-opacity=".5" d="M2.6 6.2 10 9.8v7.6L5.6 12 2.6 8.8Z"/><path stroke="none" fill-opacity=".75" d="M17.4 6.2 10 9.8v7.6l4.4-5.4 3-3.2Z"/>',
    one: '<circle cx="10" cy="5.8" r="3.3"/><path d="M3.3 17c0-4 3-5.9 6.7-5.9s6.700 1.900 6.700 5.900Z"/>', two: '<circle cx="7" cy="6.400" r="2.900"/><path d="M1.500 16.500c0-3.500 2.500-5.200 5.500-5.200s5.500 1.700 5.500 5.200Z"/><path fill="none" d="M12.500 3.700a2.900 2.900 0 0 1 0 5.300M14.500 11.700c2.300.500 4 2.100 4 4.800"/>',
    cog: '<circle cx="10" cy="10" r="2.600" fill="none"/><circle cx="10" cy="10" r="5.300"/><path d="M10 1.800v2.900M10 15.300v2.900M1.800 10h2.900M15.300 10h2.900M4.200 4.200l2 2M13.800 13.800l2 2M4.200 15.800l2-2M13.800 6.200l2-2"/>', globe: '<circle cx="10" cy="10" r="7.500"/><ellipse fill="none" cx="10" cy="10" rx="3.200" ry="7.500"/><path d="M2.500 10h15"/>',
    acc: '<circle cx="10" cy="10" r="7.800"/><circle cx="10" cy="5.900" r="1.200" stroke="none" fill-opacity="1"/><path fill="none" d="M5.800 8.500h8.400M10 8.500v3.200L7.700 15.200M10 11.700l2.300 3.500"/>', pow: '<path fill="none" d="M5.900 4.950a6.850 6.850 0 1 0 8.200 0M10 2.200V10"/>' };
  const sy = k => `<svg viewBox="0 0 20 20" aria-hidden="true">${SY[k]}</svg>`;
  function title14() {
    const t = (k, l, c = '') => `<button type="button" class="${c || 'tb14'}">${sy(k)}<span>${l}</span></button>`, small = (k, l) => `<button type="button" class="tb14 sq14" aria-label="${l}" title="${l}">${sy(k)}</button>`;
    const n = $(`<img class="bk14" alt="" src="${st.bg ? 'data:,' : HUB}"><div class="sc14"></div>${logo('big14')}<nav><button type="button" class="tb14 go14">${sy('isl')}<span>${['Hypixel', 'Play Hypixel', 'Play SkyBlock'][st.lb]}</span><em><i></i>28 ms</em></button>${t('one', 'Singleplayer')}${t('two', 'Multiplayer')}<div>${t('cog', 'Options')}${small('globe', 'Language')}${small('acc', 'Accessibility')}${small('pow', 'Quit')}</div></nav><footer><span>Minecraft 26.4</span><span>Copyright Mojang AB. Do not distribute!</span></footer>`, 'ti14 ' + (st.bt ? 'blk14' : ''));
    if (st.bg) n.querySelector('.bk14').remove(); n.classList.toggle('pan14', !!st.bg);
    return n;
  }

  // ---- pause menu: our logo, and what More is --------------------------------------------------------------
  const MORE = [['trophy', 'Advancements'], ['bars', 'Statistics'], ['chat', 'Friends'], ['shield', 'Report a player'], ['link', 'Report bugs']];
  let open14 = false;
  function pause14() {
    const b = (l, c = '') => `<button type="button" class="bt ${c}">${l}</button>`, i = st.lg;
    const more = st.mo === 0 ? `<div class="ir14">${MORE.map(([k, l]) => `<button type="button" class="bt" aria-label="${l}" data-l="${l}">${ic(k, '#c9ccf2', '1.1rem')}</button>`).join('')}</div><small class="tip14">Point at one to see its name</small>`
      : st.mo === 1 ? `<button type="button" class="qt14" aria-expanded="${open14}">Stats and reports ${ic('down', '#aeb3dc', '.8rem')}</button>` : `<button type="button" class="qt14" aria-expanded="${open14}">More ${ic('down', '#aeb3dc', '.8rem')}</button>`;
    const face = R8.face().outerHTML, lvl = `<div class="sf lv14">${i === 1 ? logo('mid') : ''}<div>${face}<section><p class="well"><i>[246]</i> <b>Player0</b></p><div class="bl14">${Array.from({ length: 10 }, (_, k) => `<s class="${k < 6 ? 'on' : ''}"></s>`).join('')}</div></section></div></div>`;
    const n = $(`${i === 3 ? logo('sky14') : ''}<div class="cl14">${i === 0 ? logo('mid') : `<small>Hypixel, <b>The Garden</b></small>`}${b('Back to game', 'hero')}${b('Options')}${b('Mod settings')}<span></span>${b('Disconnect')}${more}</div><div class="rt14">${open14 && st.mo ? `<div class="li14">${MORE.map(([k, l]) => `<button type="button" class="bt">${ic(k, '#c9ccf2', '1rem')}${l}</button>`).join('')}</div>` : lvl}</div>${i === 2 ? logo('cor14') : ''}`, 'pa14');
    n.querySelectorAll('.ir14 .bt').forEach(x => x.onmouseenter = x.onfocus = () => { n.querySelector('.tip14').textContent = x.dataset.l; });
    const q = n.querySelector('.qt14'); if (q) q.onclick = () => { open14 = !open14; draw(); };
    return n;
  }

  // ---- boss bars -------------------------------------------------------------------------------------------------
  const BB = [['PASSIVE EVENT 2X POWDER RUNNING FOR 06:34', '2x Powder', '6:34', 'gem', '#8b7bff', 68], ['The Watcher', 'The Watcher', '60%', 'bone', '#ff6d7d', 60], ['Bacte', 'Bacte', '35%', 'rotten', '#5fd58a', 35]];
  const BN = ['As it is now', 'One line', 'Name inside', 'Name and value above', 'Name plate', 'Name under'], BS = ['The text sits on top, straight on the world, in Hypixel’s capitals.', 'Icon, name, bar and value on one line, the same shape as the One line cards.', 'A taller bar with the name and the value inside it.', 'Name on the left, value on the right, a slim bar under both.', 'The name in a small plate that sits on the middle of the bar.', 'A thin bar at the very top with small text under it.'];
  function boss14() {
    const i = st.v, w = $('', `bb14 b${i}`);
    BB.slice(0, st.n2 + 1).forEach(([raw, nice, val, ico, c, p]) => { const nm = st.wd2 ? raw : nice, v = st.wd2 && /\d\d$/.test(raw) ? '' : `<em>${val}</em>`, bar = `<div class="br14"><i style="width:${p}%"></i></div>`, pic = it(ico, '1.1rem');
      const d = $([`<b>${raw}</b>${bar}`, `${pic}<b>${nm}</b>${bar}${v}`, `<div class="br14"><i style="width:${p}%"></i><span>${pic}<b>${nm}</b>${v}</span></div>`, `<p><b>${nm}</b>${v}</p>${bar}`, `${bar}<span>${pic}<b>${nm}</b>${v}</span>`, `${bar}<p><b>${nm}</b>${v}</p>`][i]); d.style.setProperty('--c', c); w.append(d); });
    const left = el('div', 'set12 tg13', ...Object.values(CD).slice(0, 2).map(d => hc(2, d, { ...st, ic: 0, a: 80 }))), sb = el('div', 'tgs13', sb12(5, { ...st, p: 1, l: 1, c: 0, n: 0, f: 0, w: 1, m: 3 }));
    return el('div', 'sc15', w, left, sb, hot(), caption(BN, BS, i));
  }

  // ---- pop-ups: "Inventory full", "Outbid", "No Bits left" ----------------------------------------------------
  const AL = [['Inventory full', 'Your sacks still have room', 'chest', '#ffb547'], ['Outbid', 'Hyperion, now 912M', 'gold', '#ff8a94'], ['No Bits left', 'Your Booster Cookie runs on', 'cookie', '#8fe6ff'], ['Runic Zombie', '18 blocks away', 'rotten', '#b58cff']];
  const AN = ['As it is now', 'One line', 'Icon card', 'Ribbon', 'Quiet text', 'Side note'], AS = ['Big orange text in a box, in the middle of your view.', 'The shape of your default cards: a picture, what happened, and the detail.', 'The picture in its own tile, two short lines, and a line that runs out as it leaves.', 'A soft band that fades out to both sides, no box.', 'Just the words with a thin line in their colour under them.', 'Slides in from the edge of the screen with a colour bar, out of your way.'];
  function alert14() {
    const [t, d, i, c] = AL[st.w2], v = st.v, h = [`<b>${t}</b>`, `${it(i, '1.3rem')}<b>${t}</b><span>${d}</span>`, `<div class="ti15">${it(i, '1.9rem')}</div><p><b>${t}</b><span>${d}</span></p><u></u>`, `${it(i, '1.5rem')}<b>${t}</b><span>${d}</span>`, `<b>${t}</b><span>${d}</span>`, `${it(i, '1.6rem')}<p><b>${t}</b><span>${d}</span></p>`][v];
    const n = $(h, `al14 a${v} pl${v === 0 ? 0 : v === 5 ? 2 : st.pl}`); n.style.setProperty('--c', c); const again = $('▶ Show it again', 'bt ag14', 'button'); again.type = 'button'; again.onclick = () => { const x = n.cloneNode(true); document.querySelector('.al14').replaceWith(x); };
    return el('div', 'sc15', n, el('div', 'set12 tg13', ...Object.values(CD).slice(0, 2).map(q => hc(2, q, { ...st, ic: 0, a: 80 }))), el('div', 'tgs13', sb12(5, { ...st, p: 1, l: 1, c: 0, n: 0, f: 0, w: 1, m: 3 })), $('', 'xh14'), hot(), el('div', 'cp14 ca14', $(`<b>${v + 1} ${AN[v]}</b> ${AS[v]}`, 'say13'), again));
  }

  // ---- what each setting offers: One line is the card default, Header and tiles is gone -----------------------
  CD.garden[1] = 'sunflower'; CD.pests[1] = 'trap'; CD.boss[1] = 'pearl';
  const offer = (title, names, list, cell, say) => el('div', 'of13', $(`<b>${title}</b><small>${say}</small>`, 'oh13'),
    el('div', 'gal og13', ...list.map((i, k) => { const c = $(`<h3>${k + 1} ${names[i]}${k ? '' : '<em>default</em>'}</h3>`, 'gl'); c.append(el('div', 'glb', cell(i))); return c; })));
  function offered() {
    const sbo = { ...st, p: 1, l: 1, c: 0, n: 0, f: 0, w: 1, m: 3 }, cdo = { ...st, ic: 0, a: 86 };
    return el('div', 'ofs13',
      offer('HUD cards', HC, [2, 5, 3, 6, 7, 8], i => el('div', 'set12', ...Object.values(CD).slice(0, 4).map(d => { const n = hc(i, d, cdo); if (i === 7) { n.classList.add('np14'); n.style.setProperty('--np', .24); } return n; })), 'One line is now the default in every look. No panel gets the same light backing as on the dungeon card.'),
      offer('Scoreboard', SB, [5, 0, 2, 3, 4, 7], i => sb12(i, sbo), 'Receipt first. Header and tiles is gone.'));
  }

  // ---- sounds: sets built from the research, then his picks ------------------------------------------------------
  const SN = window.SND15 || [], chosen13 = {}; let pl13 = null;
  const play13 = f => { if (pl13) pl13.pause(); pl13 = new Audio(window.SNDDATA ? window.SNDDATA[f] : 'snd15/' + f + '.mp3'); pl13.volume = st.vol / 100; return pl13.play().catch(() => {}); };
  // ---- round 15: the words alone, no island --------------------------------------------------------------------
  const word = (cls = '') => `<div class="wd15 ${cls}"><b>SKYBLOCK</b><i>ULTIMATE</i></div>`;
  function title15() {
    const n = title14(), w = $(word(`z${st.sz} y${st.st}`), '', 'span').firstChild; n.querySelector('.lg14').replaceWith(w); n.classList.add('blk14'); return n;
  }
  function pause15() {
    st.lg = 1; st.mo = 0; const n = pause14(), l = n.querySelector('.lg14'); l.replaceWith($(word('z0 y' + st.st), '', 'span').firstChild);
    if (st.fc) { const c = n.querySelector('.lv14'); c.append(c.querySelector('.wd15')); } return n;
  }

  // ---- settings: Branch, with a feature that has many options --------------------------------------------------------
  const BIG = [['Show', [['Wheat per hour', 1], ['Profit per hour', 1], ['Time to next milestone', 1], ['Best crop right now', 0], ['Pests alive', 1]]], ['Alerts', [['Pest spawned', 1], ['Visitor waiting', 1], ['Composter empty', 0], ['Warn before', '5 min', 40]]], ['Look', [['Style', 'Badge'], ['Size', '100%', 50], ['See-through', '20%', 20], ['Icons', 1]]], ['When', [['Only in the Garden', 1], ['Hide in menus', 1]]]];
  const BRN = ['All on one branch', 'Groups that fold', 'Main ones first', 'Opens beside it', 'Two columns'], BRS = ['Every option under the feature. Fine for three, long for fifteen.', 'The branch splits into named groups. Only the one you open unfolds, and each says how many are on.', 'The options people change most, then one line that shows the rest.', 'The list stays short. The options of the feature you picked open in a panel on the right.', 'The same branch, folded into two columns so nothing scrolls.'];
  let fold15 = 0, all15 = 0;
  function branch15() {
    const v = st.v, ctl = o => typeof o[1] === 'number' ? sw(o[1]) : o[2] != null ? `<span class="sl15"><i style="width:${o[2]}%"></i><b style="left:${o[2]}%"></b></span><em>${o[1]}</em>` : `<span class="ch15">${ic('right', '#aeb3dc', '.7rem')}<em>${o[1]}</em>${ic('right', '#aeb3dc', '.7rem')}</span>`;
    const opt = o => `<p class="ch14"><span>${o[0]}</span>${ctl(o)}<u></u></p>`, flat = BIG.flatMap(g => g[1]);
    const head = (n, d, on, more = 1) => `<p class="hd14 ${on ? 'on15' : ''}"><span><b>${n}</b>${d ? `<small>${d}</small>` : ''}</span>${sw()}<u>${more ? ic(on && v !== 3 ? 'down' : 'right', '#aeb3dc', '.9rem') : ''}</u></p>`;
    const grp = (g, k) => { const on = g[1].filter(o => o[1] !== 0).length, o = fold15 === k; return `<button type="button" class="gr15 ${o ? 'on' : ''}" data-k="${k}" aria-expanded="${o}"><span>${g[0]}</span><small>${on} of ${g[1].length} on</small>${ic(o ? 'down' : 'right', '#aeb3dc', '.9rem')}</button>${o ? `<div class="in15">${g[1].map(opt).join('')}</div>` : ''}`; };
    const body = v === 0 ? flat.map(opt).join('') : v === 1 ? BIG.map(grp).join('') : v === 2 ? (all15 ? flat : [flat[0], flat[1], flat[5], flat[9]]).map(opt).join('') + `<button type="button" class="gr15 mo15"><span>${all15 ? 'Show fewer' : '11 more options'}</span>${ic(all15 ? 'down' : 'right', '#aeb3dc', '.9rem')}</button>` : v === 4 ? `<div class="tw15">${flat.map(opt).join('')}</div>` : '';
    const list = `<div class="bo14"><h4>Garden</h4><div class="ft14">${head('Garden card', 'Crops, pests and visitors in one card.', 1)}${body}</div><div class="ft14">${head('Composter', 'Tells you when it runs out.')}</div><div class="ft14">${head('Visitor offers', '')}</div></div>`;
    const n = $(`<div class="sh14"><div class="well"><svg class="mg14" viewBox="0 0 20 20" aria-hidden="true"><circle cx="8" cy="8" r="5"/><path d="M12 12l6 6"/></svg><span>Search</span></div><small></small><em>×</em></div>${v === 3 ? `<div class="sp15">${list}<div class="pn15"><b>Garden card</b>${BIG.map(g => `<h5>${g[0]}</h5>${g[1].map(opt).join('')}`).join('')}</div></div>` : `<div class="sc16">${list}</div>`}`, `sf se14 sv2 br15 bv${v}`);
    n.querySelectorAll('.gr15[data-k]').forEach(b => b.onclick = () => { fold15 = fold15 === +b.dataset.k ? -1 : +b.dataset.k; draw(); });
    const m = n.querySelector('.mo15'); if (m) m.onclick = () => { all15 = !all15; draw(); };
    return el('div', 'mid14', n, caption(BRN, BRS, v));
  }

  // ---- the tab list, from what Hypixel really puts in it ----------------------------------------------------------------
  const PN = ['Oakstep', 'BlueWisp', 'Mallow', 'Sunfinch', 'Corvid', 'Lumen', 'Pip', 'Tarn', 'Juniper', 'Mosswood', 'Fennel', 'Harrow', 'Quill', 'Bramble', 'Sable', 'Wren', 'Kestrel', 'Dapple', 'Rook', 'Thistle', 'Ember'], LV = [405, 366, 338, 310, 287, 264, 237, 214, 186, 153, 128, 97, 87, 75, 63, 54, 51, 30, 22, 21, 8];
  const LC = l => l >= 360 ? '#aa00aa' : l >= 320 ? '#ff55ff' : l >= 280 ? '#5555ff' : l >= 240 ? '#00aaaa' : l >= 200 ? '#55ffff' : l >= 160 ? '#00aa00' : l >= 120 ? '#55ff55' : l >= 80 ? '#ffff55' : l >= 40 ? '#ffffff' : '#aaaaaa';
  const HAIR = ['#c98d4e', '#8e5fd0', '#3fae7c', '#d0556a', '#5b8cff', '#e0b04a'];
  const SOON = [['Harvest Feast', 'ends in 5h', 'wheat'], ['Election', '3d, Paul leads 60%', 'book'], ['Bank interest', 'in 14h', 'gold']], SK = [['Farming', 54, 100, 'hoe'], ['Combat', 48, 81, 'sword'], ['Mining', 45, 12, 'pick'], ['Foraging', 37, 64, 'sunflower'], ['Fishing', 32, 35, 'rod']];
  const AR = {
    Garden: { n: 3, ico: 'sunflower', extra: ['Level XV', 'Rain in 28m'], here: [['Pests', 'trap', '#ff9f6b', [['Alive', '8', '#ff9f6b'], ['Plots', '2, 4, 9, 11'], ['Spray', 'none']]], ['Visitors', 'emerald', '#7be88f', [['Waiting', '5, queue full', '#ffb547'], ['First', 'Pearl Dealer']]], ['Contest', 'wheat', '#ffd27a', [['Starts in', '8m'], ['Crops', 'Mushroom, Carrot, Pumpkin']]], ['Composter', 'compost', '#c98d4e', [['Time left', 'stopped', '#ff8a94'], ['Stored', '60']]]], stats: [['Speed', 320], ['Farming Fortune', 410], ['Strength', 640], ['Pest chance', 90]] },
    Hub: { n: 21, ico: 'compass', extra: ['Fairy Souls 62 of 81'], here: [['Fire sale', 'fire2', '#ff9f6b', [['Next', 'in 44h']]]], stats: [['Speed', 330], ['Strength', 814], ['Crit chance', '100%'], ['Crit damage', '705%']] },
    'Crimson Isle': { n: 7, ico: 'ghast', extra: ['Ashfall in 28m', 'Volcano quiet'], here: [['Mage reputation', 'pearl', '#b58cff', [['Trusted', '2,400'], ['To Honored', '40%']]], ['Faction quests', 'kbook', '#ffb547', [['Done', '0 of 5'], ['Next', 'Ashfang']]], ['Daily bosses', 'rotten', '#ff8a94', [['Aranya', 'ready', '#7be88f'], ['Matriarch', 'ready', '#7be88f']]], ['Trophy fish', 'rod', '#8fe6ff', [['Diamond', '0 of 18'], ['Gold', '4 of 18']]]], stats: [['Speed', 330], ['Strength', 733], ['Crit chance', '100%'], ['Crit damage', '776%']] } };
  const T15 = ['Dashboard', 'Two halves', 'Pages', 'Only what matters', 'Tiles'], T15S = ['A strip about you on top, then three columns: here, you, soon. The players sit below in small print.', 'Players on the left, everything else on the right, one group under the other.', 'One clean page at a time. Scroll while you hold Tab to go from Here to Players to You.', 'What this place is about and who is here. Hold Shift for the rest.', 'Every part is its own tile with a picture, sorted by what you need here.'];
  let page15 = 0;
  function tab15() {
    const A5 = AR[Object.keys(AR)[st.ar]], area = Object.keys(AR)[st.ar], v = st.v;
    const row = ([a, b, c]) => `<p><span>${a}</span><b ${c ? `style="color:${c}"` : ''}>${b}</b></p>`, grp = (n, i, c, body, cls = '') => `<section class="${cls}" style="--c:${c}"><h4>${i ? it(i, '1.05rem') : ''}${n}</h4>${body}</section>`;
    const here = A5.here.map(([n, i, c, r]) => grp(n, i, c, r.map(row).join(''))), skills = grp('Skills', 'bottle', '#7be88f', SK.map(([n, l, p]) => `<p class="sk15"><span>${n}</span><b>${l}</b><i><u style="width:${p}%"></u></i></p>`).join('')), stats = grp('Stats', 'sword', '#ff8a94', A5.stats.map(row).join('')), soon = grp('Soon', 'clock', '#8fe6ff', SOON.map(([a, b]) => row([a, b])).join(''));
    const pl = (k, c = '') => `<div class="pp15 ${c}">${PN.slice(0, A5.n).map((n, i) => `<p><i class="fc14" style="background:${HAIR[i % 6]}"></i><b style="color:${LC(LV[i])}">${LV[i]}</b><span>${n}</span></p>`).join('')}</div>`;
    const plg = k => grp(`Players <em>${A5.n}</em>`, '', '#aeb3dc', pl(k), 'pg15'), you = `<div class="yo15">${it(A5.ico, '1.7rem')}<p><b>${area}</b><small>m24B${A5.extra.map(x => ', ' + x).join('')}</small></p><u></u><p><b>Kiwi</b><small>Level 246, bank 24.6M</small></p><u></u>${it('bone', '1.5rem')}<p><b>Wolf</b><small>Level 100, max</small></p><u></u><p><b>1,204</b><small>Gems</small></p></div>`;
    const nav = `<div class="nv15">${['Here', 'Players', 'You'].map((x, i) => `<button type="button" class="${page15 === i ? 'on' : ''}" data-i="${i}">${x}</button>`).join('')}<small>scroll to turn</small></div>`;
    const h = [`${you}<div class="c315"><div>${here.join('')}</div><div>${skills}${stats}</div><div>${soon}</div></div>${plg()}`,
      `<div class="ha15"><div>${plg()}</div><div>${you}<div class="m215">${here.join('')}${skills}${stats}${soon}</div></div></div>`,
      `${nav}${[`${you}<div class="m215">${here.join('')}${soon}</div>`, plg(), `<div class="m215">${skills}${stats}</div>`][page15]}`,
      `${you}<div class="m215">${here.join('')}</div>${plg()}<small class="hn15">Shift: skills, stats and events</small>`,
      `<div class="ti16">${you}${[...here, skills, stats, soon].join('')}${plg()}</div>`][v];
    const n = $(h, `tb16 w${v}`); n.style.setProperty('--a', st.op / 100);
    n.querySelectorAll('.nv15 button').forEach(b => b.onclick = () => { page15 = +b.dataset.i; draw(); });
    if (v === 2) n.onwheel = e => { e.preventDefault(); page15 = Math.min(2, Math.max(0, page15 + Math.sign(e.deltaY))); draw(); };
    return el('div', 'top14', n, caption(T15, T15S, v));
  }

  // ---- everything picked so far, in one scene ----------------------------------------------------------------------------
  function together15() {
    if (st.sc) { SIT[3][1].rows[0][1] = st.sc === 1 ? '5:02' : '9:40'; SIT[3][1].task = st.sc === 1 ? 'Clear the blood room' : 'Finish the terminals'; }
    const o = { ...st, ic: 0, a: 84, p: 1, l: 1, c: 0, n: 0, f: 0, w: 1, m: 3 }, S5 = st.sc, cards = el('div', 'set12 tg13' + (S5 ? ' dn15' : ''));
    if (S5) cards.append(dun(MOM[S5 === 1 ? 3 : 7][2], 1)); else cards.append(...['garden', 'pests', 'skill'].map(k => hc(8, CD[k], o)));
    const w = $('', 'bb14 b3'); [[S5 ? ['Goldor', '72%', '#ffb547', 72] : ['2x Powder', '6:34', '#8b7bff', 68]], S5 === 1 ? [['The Watcher', '60%', '#ff6d7d', 60]] : []].flat().slice(S5 === 1 ? 1 : 0).forEach(([n, v, c, p]) => { const d = $(`<p><b>${n}</b><em>${v}</em></p><div class="br14"><i style="width:${p}%"></i></div>`); d.style.setProperty('--c', c); w.append(d); });
    const [t, d, i, c] = [AL[0], ['Blood door open', 'The Watcher is awake', 'rotten', '#ff5d6c'], ['Terminal done', '2 left in this section', 'command', '#7be88f']][S5], al = $(`<div class="ti15">${it(i, '1.9rem')}</div><p><b>${t}</b><span>${d}</span></p><u></u>`, 'al14 a2 pl2'); al.style.setProperty('--c', c);
    return el('div', 'sc15 to15', w, al, cards, el('div', 'tgs13', sb12(5, { ...o, w: S5 ? 3 : 1 })), hot());
  }
  function dungeon15() { return dungeon13(); }

  const chosen15 = {};
  function sounds15() {
    const D = window.SND15, box = $('', 'so15'), tellS = () => sendText('Picked', Object.entries(chosen15).map(([k, v]) => `${k}: ${v}`).join(', '));
    const btn = (label, f, after) => { const b = $(`▶ ${label}`, 'bt', 'button'); b.type = 'button'; b.onclick = () => { play13(f); if (after) after(b); }; return b; };
    const part = (name, when, list, words) => { const g = $('', 'rw15'); list.forEach(([t, say, a, b], k) => { const c = $(`<b>${k + 1} ${t}</b><small>${say}</small>`, 'cd16 ' + (chosen15[name] === t ? 'on' : '')), r = el('div', '', btn(words[0], a[0]), b ? btn(words[1], b[0]) : null);
        const p = $(chosen15[name] === t ? 'Picked' : 'Pick', 'bt ' + (chosen15[name] === t ? 'hero' : ''), 'button'); p.type = 'button'; p.onclick = () => { chosen15[name] = t; tellS(); draw(); }; r.append(p); c.append(r); g.append(c); }); return el('div', '', $(`${name}<small>${when}</small>`, '', 'h3'), g); };
    D.pairs.forEach(([n, w, l], i) => box.append(part(n, w, l, i ? ['Open', 'Close'] : ['On', 'Off']))); D.big.forEach(([n, w, l]) => box.append(part(n, w, l, ['Play'])));
    const kept = $('', 'rw15'); D.keep.forEach(([n, f]) => kept.append(btn(n, f))); kept.querySelectorAll('.bt').forEach(b => { b.style.justifyContent = 'center'; b.style.height = '17rem'; }); box.append(el('div', '', $('Kept from round 14<small>Your picks for everything else</small>', '', 'h3'), kept)); return box;
  }

  CD.garden[1] = 'sunflower'; CD.pests[1] = 'trap'; TEX.fire2 = VI + 'item/blaze_powder.png';
  const WORLD = ['s', 'World', ['Sky', 'Cave', 'Snow']];
  const V = {
    tab: { def: { v: 0, op: 80, ar: 0, s: 0 }, g: [['v', 'Layout', T15], ['ar', 'Where you are', Object.keys(AR)], WORLD], r: [['op', 'Panel', 15, 95, '%']], draw: tab15, tell: ['v'] },
    sounds: { def: { vol: 51 }, g: [], r: [['vol', 'Volume', 0, 100, '%']], draw: sounds15 },
    settings: { shade: 1, def: { v: 1, s: 0 }, g: [['v', 'Many options', BRN]], draw: branch15, tell: ['v'] },
    title: { def: { sz: 1, st: 0, bt: 1, lb: 0, bg: 0, s: 0 }, g: [['sz', 'Size', ['Big', 'Bigger', 'Huge']], ['st', 'Letters', ['Smooth', 'Blocks', 'Outlined']]], draw: title15, tell: ['sz', 'st'] },
    pause: { shade: 1, def: { fc: 0, st: 0, s: 0 }, g: [['fc', 'Name of the mod', ['Above your level', 'Under your level']], ['st', 'Letters', ['Smooth', 'Blocks', 'Outlined']]], draw: pause15, tell: ['fc', 'st'] },
    dungeon: { def: { all: 0, m: 1, lk: 1, play: 1, s: 0, np: 7 }, g: [['all', 'Show', ['Step through', 'Whole run']], ['lk', 'Look', ['One line', 'Ring', 'Colour header', 'No panel']], WORLD], r: [['np', 'No panel backing', 0, 60, '%']], draw: dungeon15, tell: ['lk'] },
    together: { def: { sc: 0, s: 0 }, g: [['sc', 'Playing', ['In the Garden', 'Blood room', 'F7 boss']], WORLD], draw: together15 } };
  const cfg = V[view]; Object.assign(st, cfg.def);
  function sendText(key, text) { if (parent !== window) parent.postMessage({ r15: view, key, text }, '*'); }
  function tell() { // the settings, for the review page's feedback text
    sendText('Settings', [...cfg.g.filter(([k]) => (cfg.tell || []).includes(k)).map(([k, l, o]) => `${l} ${o[st[k]]}`), ...(cfg.r || []).map(([k, l, , , u]) => `${l} ${st[k]}${u}`)].join(', '));
  }
  function draw() { const y = stage.scrollTop; document.body.classList.toggle('shade', !!cfg.shade); scene(['Sky', 'Cave', 'Snow'][st.s || 0]); stage.replaceChildren(cfg.draw()); stage.scrollTop = y; }
  function bar() {
    const y = top.scrollTop, button = (t, on, f) => { const b = $(t, 'bt ' + (on ? 'hero' : ''), 'button'); b.type = 'button'; b.setAttribute('aria-pressed', !!on); b.onclick = () => { f(); bar(); draw(); }; return b; };
    top.replaceChildren(...cfg.g.filter(([k]) => !(k === 'v' && st.all)).map(([k, l, o]) => { const g = $(`<i>${l}</i>`, 'grp'); g.append(...o.map((t, i) => button(t, st[k] === i, () => { st[k] = i; tell(); }))); return g; }));
    for (const [k, l, lo, hi, u] of cfg.r || []) { const n = $(`<i>${l}</i><input type="range" aria-label="${l}" min="${lo}" max="${hi}" value="${st[k]}"><span>${st[k]}${u}</span>`, 'grp'); n.children[1].oninput = e => { st[k] = +e.target.value; n.lastChild.textContent = st[k] + u; tell(); if (k !== 'vol') draw(); }; top.append(n); }
    if (cfg.flags) { const g = $('', 'grp'); g.append(...cfg.flags.map(([k, t]) => button(t, st[k], () => { st[k] = !st[k]; }))); top.append(g); }
    stage.style.top = top.offsetHeight + 'px'; top.scrollTop = y;
  }
  await R8.ready; await Promise.all(['500 20px OX', '600 20px OX', '500 20px BA', '600 20px BA'].map(f => document.fonts.load(f)));
  bar(); draw(); R8.onScale(() => { bar(); draw(); });
  window.R15 = { go: o => { Object.assign(st, o); bar(); draw(); } };
})();
