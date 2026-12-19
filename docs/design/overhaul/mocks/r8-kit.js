/* Round 8 kit: GUI scale, pixel sprites, the game-font text of Lite, textures, the coin, the bank
   head and the backdrop. Shared by r8-pause, r8-level, r8-fonts and r8-motion.

   Third-party art is never in this repository. Two pictures are read at view time:
   - ?coin=  Hypixel's gold coin, 100_coin.png of the SkyBlock server pack
   - ?bank=  the Personal Bank head skin (texture id in r8-notes.md)
   and ?font= the vanilla ascii.png for Lite. Each falls back to a drawing of our own below. */
const R8 = (() => {
  const q = new URLSearchParams(location.search), src = '../../../../sources/', embed = window.R8_ASSETS;
  const urls = embed || {
    coin: q.get('coin') || src + 'hypixel-pack/assets/hypixel_skyblock/textures/item/uncategorized/100_coin.png',
    bank: q.get('bank') || src + 'hypixel-items/heads/personal_bank.png',
    font: q.get('font') || src + 'vanilla-26.4/assets/minecraft/textures/font/ascii.png' };
  let scale = 3;
  const listeners = [];
  function fit() {
    const vw = innerWidth, vh = innerHeight, d = devicePixelRatio || 1, tall = vw < vh * 1.15;
    const exact = tall ? Math.min(vw / 236, 4) : Math.min(vw / 640, vh / 360), whole = Math.floor(exact * d + .02) / d;
    scale = whole / exact > .88 ? whole : exact;
    document.documentElement.style.fontSize = scale + 'px';
    // One "texel" for coins, names and money: a third larger than 1 gp, snapped to whole screen pixels.
    document.documentElement.style.setProperty('--k', Math.max(1, Math.round(scale * d * 1.34)) / d + 'px');
    document.body.classList.toggle('tall', tall);
    listeners.forEach(f => f(scale));
  }
  const canvas = (w, h) => Object.assign(document.createElement('canvas'), { width: w, height: h });
  const el = (tag, cls, ...kids) => { const n = document.createElement(tag); if (cls) n.className = cls; n.append(...kids.filter(k => k != null)); return n; };

  /* ---- sprites: every one is an <i> with a data URL, so nodes can be cloned for page turns ---- */
  function sprite(c, unit = '1rem', cls = '') {
    const i = el('i', 'px ' + cls); i.setAttribute('aria-hidden', 'true');
    i.style.cssText = `width:calc(${c.width} * ${unit});height:calc(${c.height} * ${unit});background-image:url(${c.toDataURL()})`;
    return i;
  }
  function art(rows, pal) {
    const c = canvas(Math.max(...rows.map(r => r.length)), rows.length), g = c.getContext('2d');
    rows.forEach((r, y) => [...r].forEach((p, x) => { if (pal[p]) { g.fillStyle = pal[p]; g.fillRect(x, y, 1, 1); } }));
    return c;
  }
  const ICONS = {
    play: ['##.......', '####.....', '######...', '########.', '########+', '######++.', '####++...', '##++.....'],
    options: ['..##.....', '##++#####', '..##.....', '.........', '.....##..', '#####++##', '.....##..'],
    cube: ['....##....', '..######..', '##########', '++######::', '++++##::::', '+++++:::::', '+++++:::::', '+++++:::::', '..+++:::..', '....+:....'],
    trophy: ['..#####..', '###+++###', '#.#+++#.#', '#.#+++#.#', '.##+++##.', '...#+#...', '....#....', '....#....', '..#####..'],
    bars: ['......##', '......##', '...##.##', '...##.##', '...##.##', '##.##.##', '##.##.##', '##.##.##', '##.##.##'],
    chat: ['#########', '#.......#', '#.##+##.#', '#.......#', '#.###...#', '#.......#', '#########', '.##......', '.#.......'],
    shield: ['.#######.', '#+++#...#', '#+++#...#', '#+++#...#', '#+++#...#', '.#++#..#.', '.#++#..#.', '..#+#.#..', '...###...'],
    link: ['.####.####.', '#....#....#', '#..#####..#', '#....#....#', '.####.####.'],
    exit: ['#####....', '#......#.', '#......##', '#..######', '#..######', '#......##', '#......#.', '#####....'],
    clock: ['..#####..', '.#..#..#.', '#...#...#', '#...#...#', '#...###.#', '#.......#', '#.......#', '.#.....#.', '..#####..'],
    hud: ['#########', '#.......#', '#.###...#', '#.......#', '#....+++#', '#....+++#', '#########'],
    sword: ['......###', '.....#+#.', '....#+#..', '#..#+#...', '.##+#....', '.###.....', '##.##....', '#...#....'],
    wheat: ['....#....', '...###...', '.#..#..#.', '.##.#.##.', '..#####..', '.#..#..#.', '.##.#.##.', '..#####..', '....#....'],
    down: ['#.....#', '##...##', '.##.##.', '..###..', '...#...'],
    right: ['#..', '##.', '.##', '##.', '#..'],
    check: ['......#', '.....##', '#...##.', '##.##..', '.###...', '..#....'],
    spark: ['...#...', '...#...', '..#+#..', '##+++##', '..#+#..', '...#...', '...#...'] };
  const rgba = (hex, a) => hex + Math.round(a * 255).toString(16).padStart(2, '0');
  const icon = (name, colour = '#c9ccf2', unit) => sprite(art(ICONS[name], { '#': colour, '+': rgba(colour, .55), ':': rgba(colour, .28) }), unit, 'ic');

  /* ---- Lite text: the vanilla bitmap font when it is there, else our own 5 x 7 letters ---- */
  const OWN = { A:'0E111F11111111', B:'1E111E1111111E', C:'0E11101010110E', D:'1E11111111111E', E:'1F101C1010101F', F:'1F101C10101010', G:'0F10131111110E',
    H:'11111F11111111', I:'0E04040404040E', J:'0101010101110E', K:'11121C12111111', L:'1010101010101F', M:'111B1511111111', N:'11191513111111', O:'0E11111111110E',
    P:'1E111E10101010', Q:'0E11111111120D', R:'1E111E11111111', S:'0F100E0101110E', T:'1F040404040404', U:'1111111111110E', V:'111111110A0A04', W:'11111111151B11',
    X:'110A040A111111', Y:'110A0404040404', Z:'1F01020408101F', a:'00000E010F110F', b:'1010161911111E', c:'00000E1110110E', d:'01010D1311110F', e:'00000E111F100F',
    f:'06081E08080808', g:'00000F11110F011E', h:'10101619111111', i:'10001010101010', j:'0100010101010E', k:'10101214181412', l:'10101010101008', m:'00001A15151111',
    n:'00001E11111111', o:'00000E1111110E', p:'00001619111E1010', q:'00000D13110F0101', r:'00001619101010', s:'00000F100E011E', t:'081C0808080804', u:'0000111111110F',
    v:'00001111110A04', w:'0000111115150F', x:'0000110A040A11', y:'00001111110F011E', z:'00001F0204081F', 0:'0E11131519110E', 1:'040C040404041F', 2:'0E11010608111F',
    3:'0E11010601110E', 4:'030509111F0101', 5:'1F101E0101110E', 6:'0608101E11110E', 7:'1F110102040404', 8:'0E11110E11110E', 9:'0E11110F01020C',
    '>':'10080402040810', '.':'00000000001010', ',':'0000000000101010', ':':'00101000001010', '/':'01020204080810', '-':'0000001F000000', '+':'0004041F040400', '%':'11120204080911',
    '(':'04080808080804', ')':'10080808080810', '[':'1C10101010101C', ']':'1C04040404041C', '!':'10101010100010', '?':'0E110102040004', "'":'10100000000000', '×':'0000110A040A11', '·':'00000010000000' };
  let atlas = null; const widths = {};
  function glyph(ch) {
    const code = ch.charCodeAt(0);
    if (atlas && code > 32 && code < 127) {
      if (!widths[ch]) { const d = atlas.getContext('2d').getImageData(code % 16 * 8, (code >> 4) * 8, 8, 8).data; let w = 0;
        for (let i = 0; i < 64; i++) if (d[i * 4 + 3]) w = Math.max(w, i % 8 + 1); widths[ch] = { w, d }; }
      return { w: widths[ch].w, on: (x, y) => widths[ch].d[(y * 8 + x) * 4 + 3] > 0 };
    }
    const hex = OWN[ch] || OWN['?'], rows = hex.match(/../g).map(h => parseInt(h, 16)), all = rows.reduce((a, b) => a | b);
    let left = 0; while (!(all >> 4 - left & 1)) left++; let right = 4; while (!(all >> 4 - right & 1)) right--;
    return { w: right - left + 1, on: (x, y) => rows[y] >> 4 - left - x & 1 };
  }
  function textCanvas(str, colour = '#ffffff', shadow = true, paint) {
    const gl = [...str].map(c => c === ' ' ? null : glyph(c)), w = gl.reduce((a, g) => a + (g ? g.w + 1 : 4), 0), c = canvas(Math.max(1, w), 9), g = c.getContext('2d');
    const rgb = colour.match(/\w\w/g).slice(0, 3).map(h => parseInt(h, 16)), dark = `rgb(${rgb.map(v => v >> 2)})`;
    for (const [off, col] of shadow ? [[1, dark], [0, colour]] : [[0, colour]]) { let x = off;
      for (const k of gl) { if (k) for (let y = 0; y < 8; y++) for (let i = 0; i < k.w; i++) if (k.on(i, y)) { g.fillStyle = !off && paint ? paint(x + i, y, w) : col; g.fillRect(x + i, y + off, 1, 1); } x += k ? k.w + 1 : 4; } }
    return c;
  }
  const toHex = css => '#' + css.match(/[\d.]+/g).slice(0, 3).map(v => Math.round(v).toString(16).padStart(2, '0')).join('');
  /* Turns every text node under root into game-font pixels; .k text is drawn a third larger. */
  function pixelate(root) {
    const w = document.createTreeWalker(root, NodeFilter.SHOW_TEXT), list = [];
    while (w.nextNode()) if (w.currentNode.data.trim() && !w.currentNode.parentElement.closest('.sr,.smooth')) list.push(w.currentNode);
    for (const n of list) { const p = n.parentElement, t = n.data.replace(/\s+/g, ' ').trim().replace('’', "'");
      const s = sprite(textCanvas(t, toHex(getComputedStyle(p).color)), p.closest('.k') ? 'var(--k)' : '1rem', 'pt');
      n.replaceWith(s, el('span', 'sr', t)); }
  }

  /* ---- our own stand-ins ---- */
  const OWN_COIN = art(['...kkkk...', '.kkwwwykk.', '.kwyyyygk.', 'kwyykkygok', 'kwyykyygok', 'kwyykyygok', 'kyyykkygok', '.kyyyygok.', '.kkgggokk.', '...kkkk...'],
    { k:'#5a2c06', w:'#fff3b8', y:'#f0c541', g:'#d1932a', o:'#a8641a' });
  const OWN_BANK = art(['.kkkkkkkkkkkk.', 'kssssssssssssk', 'ksddddddddddsk', 'ksdmmmmmmmmdsk', 'ksdmmggggmmdsk', 'ksdmgmmmmgmdsk', 'ksdmgmwwmgmdsk', 'ksdmgmwwmgmdsk', 'ksdmgmmmmgmdsk', 'ksdmmggggmmdsk', 'ksdmmmmmmmmdsk', 'ksddddddddddsk', 'kkkkkkkkkkkkkk', '.kk........kk.'],
    { k:'#0b0d1f', s:'#8d95bd', d:'#4a5178', m:'#656d98', g:'#e0b04a', w:'#fff0c0' });
  const img = {};
  const load = (k, u) => new Promise(r => { if (!u) return r(); const i = new Image(); i.onload = () => { img[k] = i; r(); }; i.onerror = () => r(); i.src = u; });
  const crop = (i, x, y, w, h) => { const c = canvas(w, h); c.getContext('2d').drawImage(i, x, y, w, h, 0, 0, w, h); return c; };
  /* The coin, texel for texel: the 9 x 10 coin inside the 16 x 16 texture, nearest neighbour. */
  const coin = (unit = 'var(--k)') => sprite(img.coin ? crop(img.coin, 4, 3, 9, 10) : OWN_COIN, unit, 'coin');
  /* The bank head, projected the way the inventory draws a player head (45 degrees round, 30 down,
     top full light, left .8, right .6), both skin layers, at real screen pixels. */
  function bankHead(gp = 16) {
    if (!img.bank) return sprite(OWN_BANK, `${gp / 14}rem`);
    const n = Math.round(gp * scale * (devicePixelRatio || 1)), c = canvas(n, n), x = c.getContext('2d'); x.imageSmoothingEnabled = false;
    const a = canvas(64, 16), p = a.getContext('2d'); p.drawImage(img.bank, 0, 0); p.globalCompositeOperation = 'source-atop';
    for (const u of [0, 32]) { p.fillStyle = '#0003'; p.fillRect(u + 8, 8, 8, 8); p.fillStyle = '#0006'; p.fillRect(u + 16, 8, 8, 8); }
    const edge = n / (1.0625 * (Math.SQRT1_2 + Math.cos(Math.PI / 6)));
    for (const [u, s] of [[0, 1], [32, 1.0625]]) { const X = edge * s * Math.SQRT1_2, Y = X / 2, H = edge * s * Math.cos(Math.PI / 6), m = n / 2, t = m - H / 2;
      x.setTransform(X, Y, -X, Y, m, t - Y); x.drawImage(a, u + 8, 0, 8, 8, 0, 0, 1, 1);
      x.setTransform(X, Y, 0, H, m - X, t); x.drawImage(a, u + 8, 8, 8, 8, 0, 0, 1, 1);
      x.setTransform(X, -Y, 0, H, m, t + Y); x.drawImage(a, u + 16, 8, 8, 8, 0, 0, 1, 1); }
    const i = sprite(c, '1px'); i.style.width = i.style.height = gp + 'rem'; return i;
  }
  const FACE = ['01121210', '11221121', '01113110', '01345431', '14455441', '06755760', '34433443', '13444431'];
  const face = () => sprite(art(FACE, Object.fromEntries(['#241b35', '#422944', '#774453', '#bd755f', '#f5af83', '#ffce9f', '#fcf6ff', '#5653b3'].map((c, i) => [i, c]))), '3rem', 'face');

  /* ---- texture: quiet pixel stone, 32 x 32 gp, seeded, light and dark texels in equal measure ---- */
  function texture(name, power) {
    const n = 32, c = canvas(n, n), g = c.getContext('2d'); let s = 77; const r = () => (s = s * 16807 % 2147483647) / 2147483647;
    for (let i = 0; i < 150; i++) { const x = r() * n | 0, y = r() * n | 0, w = 1 + (r() * 3 | 0), light = r() > .5;
      g.fillStyle = light ? `rgba(190,196,255,${(.014 + r() * .024) * power})` : `rgba(2,3,16,${(.04 + r() * .08) * power})`; g.fillRect(x, y, w, 1); if (x + w > n) g.fillRect(0, y, x + w - n, 1); }
    document.documentElement.style.setProperty(name, `url(${c.toDataURL()}) 0 0 / 32rem 32rem`);
  }
  function world() {
    const c = canvas(332, 192), g = c.getContext('2d'), R = (x, y, w, h, f) => { g.fillStyle = f; g.fillRect(x, y, w, h); };
    ['#3b5aa8', '#4a68b4', '#6380c4', '#8a9bd0', '#c3a9cf', '#f0b8a8'].forEach((f, i) => R(0, i * 16, 332, 192, f)); R(250, 52, 18, 18, '#fff1d6');
    for (let x = 0; x < 332; x += 6) R(x, 92 + Math.round(Math.sin(x / 23) * 4), 6, 100, '#41608a');
    R(0, 104, 332, 88, '#3f7a3c'); for (let y = 112; y < 192; y += 6) R(0, y, 332, 3, y % 12 ? '#5a9a3e' : '#c8a64a');
    R(200, 64, 56, 44, '#b0443a'); R(196, 56, 64, 10, '#6e2a2a'); R(220, 86, 14, 22, '#5a2620'); R(276, 74, 30, 34, '#8a6a4a'); R(272, 68, 38, 8, '#4a3a5a');
    for (const [x, y] of [[40, 60], [70, 70], [150, 66], [320, 72]]) { R(x + 6, y + 20, 4, 24, '#4a3424'); R(x - 4, y, 24, 24, '#2f6a32'); R(x, y - 6, 16, 8, '#3c8040'); }
    c.className = 'world'; document.body.prepend(c, el('div', 'dim'), el('div', 'lit'));
  }
  const ready = (async () => {
    await Promise.all([load('coin', urls.coin), load('bank', urls.bank), load('font', urls.font), document.fonts.load('500 20px SG')]);
    if (img.font && img.font.width === 128) { atlas = canvas(128, 128); atlas.getContext('2d', { willReadFrequently: true }).drawImage(img.font, 0, 0); }
    fit(); texture('--tex', 1); texture('--tex2', .45); world(); let t; addEventListener('resize', () => { clearTimeout(t); t = setTimeout(fit, 60); });
    if (q.has('clean')) document.body.classList.add('clean');
    await document.fonts.ready;
  })();
  const button = (cls, label, on, ...before) => { const b = el('button', 'bt ' + cls, ...before, label ? el('span', '', label) : null); b.type = 'button'; if (on) b.addEventListener('click', on); return b; };
  return { q, ready, el, canvas, art, sprite, icon, coin, bankHead, face, textCanvas, pixelate, button, toHex, onScale: f => listeners.push(f), get scale() { return scale; }, get has() { return { coin: !!img.coin, bank: !!img.bank, font: !!atlas }; } };
})();
