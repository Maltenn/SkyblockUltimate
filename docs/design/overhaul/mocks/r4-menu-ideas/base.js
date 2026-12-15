/* Shared helpers for the round 4 SkyBlock menu idea mocks.
   Textures are read from the git-ignored sources/ folder by relative path; nothing from it is committed. */
const SBU = (() => {
  const ROOT = '../../../../../sources/';
  const PACK = ROOT + 'hypixel-pack/assets/hypixel_skyblock/textures/item/';
  const VAN = ROOT + 'vanilla-26.4/assets/minecraft/textures/';

  /* 128 x 128 two-sided grain, one texel per CSS px */
  function grain(seed = 1234567) {
    const c = document.createElement('canvas'); c.width = c.height = 128;
    const ctx = c.getContext('2d'); const img = ctx.createImageData(128, 128);
    let s = seed; const rnd = () => (s = (Math.imul(s, 1664525) + 1013904223) >>> 0) / 4294967296;
    const noise = Float32Array.from({ length: 128 * 128 }, rnd);
    for (let i = 0; i < noise.length; i++) {
      let sum = 0;
      for (let y = -1; y <= 1; y++) for (let x = -1; x <= 1; x++) sum += noise[(((i >> 7) + y) & 127) * 128 + ((i + x) & 127)];
      const n = noise[i] - sum / 9, v = n >= 0 ? 255 : 0;
      img.data[i * 4] = img.data[i * 4 + 1] = img.data[i * 4 + 2] = v;
      img.data[i * 4 + 3] = Math.round(Math.min(1, Math.abs(n) * 1.6) * 255);
    }
    ctx.putImageData(img, 0, 0);
    const url = `url(${c.toDataURL()})`;
    document.documentElement.style.setProperty('--grain', url);
    return url;
  }

  const loadImg = (src) => new Promise(res => { const i = new Image(); i.onload = () => res(i); i.onerror = () => res(null); i.src = src; });

  function flat(src) { const im = document.createElement('img'); im.className = 'icon'; im.src = src; return im; }
  function tinted(base, overlay, tint) {
    const c = document.createElement('canvas'); c.width = c.height = 16; c.className = 'icon';
    Promise.all([loadImg(base), overlay ? loadImg(overlay) : null]).then(([b, o]) => {
      if (!b) return; const x = c.getContext('2d');
      x.drawImage(b, 0, 0); x.globalCompositeOperation = 'multiply'; x.fillStyle = tint; x.fillRect(0, 0, 16, 16);
      x.globalCompositeOperation = 'destination-in'; x.drawImage(b, 0, 0);
      x.globalCompositeOperation = 'source-over'; if (o) x.drawImage(o, 0, 0);
    });
    return c;
  }
  function face(parts, w, h, shade) {
    const c = document.createElement('canvas'); c.width = w; c.height = h; c.className = 'face';
    const list = Array.isArray(parts[0]) ? parts : [parts];
    Promise.all(list.map(p => loadImg(p[0]))).then(imgs => {
      const x = c.getContext('2d'); x.imageSmoothingEnabled = false; let y = 0;
      list.forEach((p, i) => { if (!imgs[i]) return; const [, sx, sy, sw, sh] = p; const dh = sh * (w / sw);
        x.drawImage(imgs[i], sx, sy, sw, sh, 0, y, w, dh); y += dh; });
      x.globalCompositeOperation = 'source-atop'; x.fillStyle = `rgba(0,0,0,${shade})`; x.fillRect(0, 0, w, h);
    });
    return c;
  }
  function cube({ top, front, side, edge, height = edge, texel }) {
    const wrap = document.createElement('div'); wrap.className = 'iso';
    const cb = document.createElement('div'); cb.className = 'cube'; wrap.appendChild(cb);
    const mk = (cnv, w, h, t) => { cnv.style.width = w + 'px'; cnv.style.height = h + 'px';
      cnv.style.left = (-w / 2) + 'px'; cnv.style.top = (-h / 2) + 'px'; cnv.style.transform = t; cb.appendChild(cnv); };
    mk(face(top, texel.w, texel.d, 0), edge, edge, `rotateX(90deg) translateZ(${height / 2}px)`);
    mk(face(front, texel.w, texel.h, .20), edge, height, `translateZ(${edge / 2}px)`);
    mk(face(side, texel.d, texel.h, .42), edge, height, `rotateY(90deg) translateZ(${edge / 2}px)`);
    cb.style.transform = `translateY(2px) rotateX(-30deg) rotateY(-45deg)`;
    return wrap;
  }
  const STEVE = VAN + 'entity/player/wide/steve.png';
  const items = {
    head: () => cube({ edge: 22, texel: { w: 8, h: 8, d: 8 }, top: [STEVE, 8, 0, 8, 8], front: [STEVE, 8, 8, 8, 8], side: [STEVE, 0, 8, 8, 8] }),
    craftingTable: () => cube({ edge: 22, texel: { w: 16, h: 16, d: 16 },
      top: [VAN + 'block/crafting_table_top.png', 0, 0, 16, 16], front: [VAN + 'block/crafting_table_front.png', 0, 0, 16, 16], side: [VAN + 'block/crafting_table_side.png', 0, 0, 16, 16] }),
    chest: () => { const CH = VAN + 'entity/chest/normal.png'; return cube({ edge: 20, height: 21, texel: { w: 14, h: 15, d: 14 },
      top: [CH, 14, 0, 14, 14], front: [[CH, 14, 14, 14, 5], [CH, 14, 33, 14, 10]], side: [[CH, 0, 14, 14, 5], [CH, 0, 33, 14, 10]] }); },
    wardrobe: () => tinted(VAN + 'item/leather_chestplate.png', VAN + 'item/leather_chestplate_overlay.png', '#A06540'),
  };
  const V = (p) => () => flat(VAN + 'item/' + p);
  const P = (p) => () => flat(PACK + p);

  /* The SkyBlock Menu as Hypixel lays it out (54 slots). group: for regrouping ideas.
     glance: one live value parsed from the button's own lore (mock values). */
  const MENU = {
    13: { item: items.head, name: 'Your SkyBlock Profile', key: 'profile', group: 'you', glance: { text: 'Lv 287', ring: .64 } },
    19: { item: V('diamond_sword.png'), name: 'Your Skills', key: 'skills', group: 'progress', glance: { text: 'avg 42.6', ring: .76 } },
    20: { item: V('painting.png'), name: 'Collections', key: 'collections', group: 'progress', glance: { text: '62/78 maxed', ring: .79 } },
    21: { item: V('book.png'), name: 'Recipe Book', key: 'recipes', group: 'progress', glance: { text: '77%', ring: .77 } },
    22: { item: V('experience_bottle.png'), name: 'SkyBlock Leveling', key: 'leveling', group: 'progress', glance: { text: '64/100 XP', ring: .64 } },
    23: { item: V('writable_book.png'), name: 'Quest Log', key: 'quests', group: 'progress', glance: { text: '2 new', pip: true } },
    24: { item: V('clock_00.png'), name: 'Calendar and Events', key: 'calendar', group: 'travel', glance: { text: 'Spooky in 1h 12m' } },
    25: { item: items.chest, name: 'Storage', key: 'storage', group: 'gear', glance: { text: '9 of 18 pages' } },
    29: { item: V('bundle.png'), name: 'Your Bags', key: 'bags', group: 'gear', glance: { text: 'Sacks 71%', ring: .71 } },
    30: { item: V('bone.png'), name: 'Pets', key: 'pets', group: 'gear', glance: { text: 'Golden Dragon' } },
    31: { item: items.craftingTable, name: 'Crafting Table', key: 'crafting', group: 'gear' },
    32: { item: items.wardrobe, name: 'Wardrobe', key: 'wardrobe', group: 'gear', glance: { text: 'Set 3' } },
    33: { item: P('uncategorized/1000000_coin.png'), name: 'Personal Bank', key: 'bank', group: 'travel', glance: { text: '12.4M' } },
    47: { item: V('map.png'), name: 'Fast Travel', key: 'travel', group: 'system' },
    48: { item: V('name_tag.png'), name: 'Profile Management', key: 'profiles', group: 'system' },
    49: { item: V('barrier.png'), name: 'Close', key: 'close', group: 'system', danger: true },
    50: { item: () => flat(VAN + 'block/redstone_torch.png'), name: 'Settings', key: 'settings', group: 'system' },
    51: { item: V('cookie.png'), name: 'Booster Cookie', key: 'cookie', group: 'system', glance: { text: '3d 4h' } },
  };
  const INV = {
    1: { item: P('island_relevant/dungeons/spirit_leap.png'), rarity: 'rare', count: '16' },
    2: { item: P('uncategorized/mithril.png'), count: '64' },
    3: { item: P('uncategorized/refined_mithril.png'), rarity: 'rare', count: '3' },
    5: { item: P('uncategorized/titanium.png'), rarity: 'rare', count: '12' },
    8: { item: P('uncategorized/aspect_of_the_dragon.png'), rarity: 'legendary' },
    10: { item: P('collections/gemstone/ruby/fine_ruby_gem.png'), rarity: 'uncommon', count: '6' },
    13: { item: P('uncategorized/stonk.png'), rarity: 'epic' },
    16: { item: P('uncategorized/emerald_ring.png'), rarity: 'uncommon' },
    19: { item: V('carrot.png'), count: '64' },
    22: { item: P('uncategorized/summoning_eye.png'), rarity: 'epic', count: '2' },
    24: { item: P('slayer/wolf/wolf_talisman.png'), rarity: 'common' },
  };
  const HOT = {
    0: { item: P('uncategorized/aspect_of_the_end.png'), rarity: 'rare' },
    1: { item: P('slayer/enderman/weapons/juju_shortbow.png'), rarity: 'epic' },
    2: { item: P('fishing/rod/rod_of_the_sea.png'), rarity: 'legendary' },
    3: { item: P('island_relevant/garden/tools/basic_gardening_hoe.png'), rarity: 'uncommon' },
    4: { item: V('ender_pearl.png'), count: '9' },
    5: { item: P('uncategorized/titanium_pickaxe.png'), rarity: 'rare' },
    8: { item: V('nether_star.png') },
  };

  /* Builds n cells into el. decorate(slotEl, entry, index) lets each idea add wells, glows, rings. */
  function grid(el, map, n, decorate) {
    const out = [];
    for (let i = 0; i < n; i++) {
      const e = map[i]; const s = document.createElement('div'); s.className = 'slot'; s.dataset.slot = i;
      if (e) { s.classList.add('full'); if (e.rarity) s.style.setProperty('--rc', `var(--rarity-${e.rarity})`); }
      else s.classList.add('filler');
      if (decorate) decorate(s, e, i);
      if (e && e.item) { const it = e.item(); it.classList.add('item'); s.appendChild(it); }
      if (e && e.count) s.dataset.count = e.count;
      el.appendChild(s); out.push(s);
    }
    return out;
  }

  /* Game-font stack count from ascii.png with the vanilla shadow */
  let ASCII = null;
  function drawCount(slotEl, text) {
    const c = document.createElement('canvas'); c.className = 'count'; c.width = 18; c.height = 18;
    c.style.width = '36px'; c.style.height = '36px'; slotEl.appendChild(c);
    const x = c.getContext('2d'); x.imageSmoothingEnabled = false;
    const width = text.length * 6 - 1; const px0 = 18 - width, py0 = 10;
    const tint = (col) => { const t = document.createElement('canvas'); t.width = t.height = 128; const tx = t.getContext('2d');
      tx.drawImage(ASCII, 0, 0); tx.globalCompositeOperation = 'source-in'; tx.fillStyle = col; tx.fillRect(0, 0, 128, 128); return t; };
    [[tint('#3F3F3F'), 1], [tint('#FFFFFF'), 0]].forEach(([atlas, off]) => {
      let cx = px0; for (const ch of text) { const code = ch.charCodeAt(0);
        x.drawImage(atlas, (code % 16) * 8, Math.floor(code / 16) * 8, 8, 8, cx + off, py0 + off, 8, 8); cx += 6; }
    });
  }

  /* Pixel arrow cursor, tip placed at fraction (fx, fy) of el */
  function cursorAt(el, fx = .72, fy = .7) {
    const cur = document.createElement('canvas'); cur.className = 'cursor'; cur.width = 12; cur.height = 16;
    const cx = cur.getContext('2d');
    ['X...........','XX..........','XWX.........','XWWX........','XWWWX.......','XWWWWX......','XWWWWWX.....','XWWWWWWX....',
     'XWWWWWWWX...','XWWWWWXXXX..','XWWXWWX.....','XWX.XWWX....','XX..XWWX....','X....XWWX...','.....XWWX...','......XX....']
      .forEach((row, y) => [...row].forEach((ch, x) => { if (ch !== '.') { cx.fillStyle = ch === 'X' ? '#0B0C1D' : '#FFFFFF'; cx.fillRect(x, y, 1, 1); } }));
    const r = el.getBoundingClientRect();
    cur.style.left = Math.round(r.left + r.width * fx) + 'px'; cur.style.top = Math.round(r.top + r.height * fy) + 'px';
    document.body.appendChild(cur); return cur;
  }

  function ready(fn) {
    Promise.all([document.fonts.ready, loadImg(VAN + 'font/ascii.png')]).then(([, a]) => {
      ASCII = a; if (a) document.querySelectorAll('.slot[data-count]').forEach(s => drawCount(s, s.dataset.count));
      requestAnimationFrame(() => { fn && fn(); document.body.dataset.ready = '1'; });
    });
  }

  return { ROOT, PACK, VAN, grain, loadImg, flat, tinted, cube, items, V, P, MENU, INV, HOT, grid, cursorAt, ready };
})();
