/* Round 12: options to compare for what Marc sent back in round 11. Own drawings, sample data. */
(async () => {
  const { el, art, sprite, canvas, icon } = R8;
  const $ = (h, c = '', t = 'div') => { const n = document.createElement(t); n.className = c; n.innerHTML = h; return n; };
  const view = location.hash.slice(1) || window.R12_VIEW || 'scoreboard', st = {}, stage = document.getElementById('stage'), top = document.getElementById('top');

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

  const FONT = ['f', 'Font', ['Oxanium', 'Narrow', 'Minecraft']], SHOW = ['all', 'Show', ['One', 'All at once']], WORLD = ['s', 'World', ['Sky', 'Cave', 'Snow']];
  const V = {
    scoreboard: { def: { v: 6, all: 1, w: 1, m: 3, n: 0, f: 0, s: 0, p: 1, l: 0, c: 0 }, g: [SHOW, ['v', 'Design', SB.map((x, i) => String(i + 1))], ['p', 'Pictures', ['Off', 'On']], ['l', 'Lines', ['Only what matters', 'Bits and date too']], ['c', 'Colour', ['The island', 'Our purple', 'Quiet grey']], ['n', 'Numbers', ['Full', 'Short']], ['w', 'You are in', SIT.map(x => x[0])], ['m', 'You have', ['Nothing', '950', '84k', '8.4M', '324M', '10B']], FONT, WORLD], tell: ['p', 'l', 'c', 'n', 'f'], draw: scoreboards },
    tooltips: { shade: 1, def: { v: 0, all: 1, t: 0, q: 1, gl: 14, sh: 0, s: 46, wd: 182, by: 0, lite: 0 }, g: [SHOW, ['v', 'Example', TP.map((x, i) => String(i + 1))], ['t', 'Item', ['Sword', 'Pet', 'Armor', 'Material']], ['q', 'Embers', ['Few', 'Some', 'Many']], ['sh', 'Ember shape', ['Squares', 'Diamonds', 'Streaks']], ['by', 'Rarer item, more embers', ['No', 'Yes']], ['lite', 'Strength', ['Overhaul', 'Quiet, for Lite']]], tell: ['q', 'sh', 'by', 'lite'],
      r: [['s', 'Header colour', 20, 100, '%'], ['gl', 'Glow size', 0, 30, ''], ['wd', 'Width', 150, 230, '']], flags: [['shift', 'Hold Shift'], ['ctrl', 'Hold Ctrl']], draw: tooltips },
    cards: { def: { v: 0, all: 1, ic: 0, a: 78, d: 0, s: 0 }, g: [SHOW, ['v', 'Look', HC.map((x, i) => String(i + 1))], ['ic', 'Icons', ['Never the same twice', 'Always', 'None']], ['d', 'Dungeon card', ['Changes by itself', ...RUN.slice(1).map(x => x[0])]], WORLD], r: [['a', 'Opacity', 30, 100, '%']], tell: ['ic'], draw: cards12 },
    sounds: { def: { vol: 51 }, g: [], r: [['vol', 'Volume', 0, 100, '%']], draw: sounds } };

  const cfg = V[view]; Object.assign(st, cfg.def);
  function sendText(key, text) { if (parent !== window) parent.postMessage({ r12: view, key, text }, '*'); }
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
  window.R12 = { go: o => { Object.assign(st, o); bar(); draw(); } };
})();
