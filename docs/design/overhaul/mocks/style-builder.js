/* "Make it yours" prototype. Every part of the screen is one function of its chosen option, so the
   option tiles and the big scene are the same drawing. A style is one short list of choices. */
(async () => {
  await R8.ready;
  const { el, button, icon, q } = R8, app = document.getElementById('app');
  const FONTS = [['Space Grotesk', 'SG'], ['Chakra Petch', 'Chakra'], ['Oxanium', 'Oxanium'], ['Tektur', 'Tektur'], ['Barlow', 'Barlow'], ['Zilla Slab', 'Zilla'], ['Minecraft', '']];
  await Promise.all(FONTS.filter(f => f[1]).flatMap(f => [500, 600].map(w => document.fonts.load(`${w} 20px ${f[1]}`))));
  const family = name => FONTS.find(f => f[0] === name)[1];
  const ACCENTS = {
    indigo: ['#8f88ff', '#7a72fb', '#675ee9', '#b5b0ff', '#4138ad'],
    blue: ['#86a0ff', '#6e8bff', '#5b78ee', '#b3c3ff', '#3148ad'],
    violet: ['#a88bff', '#9472ff', '#8060ee', '#cdbcff', '#5336ad'] };
  const accent = (n, o) => ['--a1', '--a2', '--a3', '--ahi', '--alo'].forEach((k, i) => n.style.setProperty(k, ACCENTS[o][i]));
  const worldUrl = document.querySelector('canvas.world').toDataURL();
  const S = (cls, t) => el('span', cls, t), B = t => el('b', '', t), row = (cls, a, b) => el('div', 'r ' + cls, S('', a), B(b));

  /* ---- the parts of the screen ---- */
  const ITEMS = { 0: ['sword', '#ffb547'], 1: ['spark', '#bc85ff'], 3: ['shield', '#7a9bff'], 4: ['wheat', '#e2c34a'], 6: ['trophy', '#ffb547'], 8: ['cube', '#5ee08a'], 10: ['clock', '#c9ccf2'],
    11: ['cube', '#b0865a'], 13: ['chat', '#c9ccf2'], 14: ['spark', '#ff73d9'], 16: ['wheat', '#9ccf4a'], 18: ['bars', '#5ee3ff'], 20: ['sword', '#c9ccf2'], 22: ['cube', '#7a9bff'], 24: ['shield', '#ff7a8a'], 26: ['link', '#c9ccf2'] };
  const HOTBAR = { 0: ['sword', '#ffb547'], 1: ['spark', '#bc85ff'], 2: ['shield', '#7a9bff'], 3: ['wheat', '#e2c34a'], 7: ['cube', '#5ee08a'], 8: ['trophy', '#ffb547'] };
  const HEART = ['.##.##.', '#######', '#######', '.#####.', '..###..', '...#...'];
  const FOOD = ['...###.', '..#####', '..#####', '.+####.', '++.....', '+......'];
  const times = (n, f) => Array.from({ length: n }, (_, i) => f(i));
  const draw = {
    menus: o => el('div', `sk chest ${o}`, el('div', 'ttl', S('', 'SkyBlock Menu')), el('div', 'grid', ...times(27, i => {
      const it = ITEMS[i], n = el('i', 's' + (it ? ' r' : '') + (i ? '' : ' on'), it ? icon(...it) : null);
      if (it) n.style.setProperty('--r', it[1]);
      return n; }))),
    tips: o => el('div', `sk tip2 ${o}`, S('nm2', 'Heroic Hyperion'),
      ...[['Damage', '+326'], ['Strength', '+255'], ['Intelligence', '+660']].map(([a, b]) => el('div', 'r', S('', a), S('red', b))),
      el('div', 'r foot', S('', 'Estimated value'), S('go2', '842.6M')), S('rar', 'LEGENDARY DUNGEON SWORD')),
    cards: o => el('div', `sk hud1 ${o}`, S('h', 'Farming'), row('', 'Coins per hour', '8,214,000'), row('', 'Level 48 in', '2h 16m'), el('div', 'm', el('i'))),
    board: o => {
      if (o === 'hyp') return el('div', 'brd hyp', el('div', 't', S('', 'SKYBLOCK')), ...['12/19/26 m84', '', 'Late Winter 14th', '4:20pm', 'Village', '', 'Purse: 2,481,630', 'Bits: 3,120', '', 'Objective', 'Talk to the Farmer']
        .map(t => el('div', 'l' + (/Purse/.test(t) ? ' go2' : /Bits/.test(t) ? ' cy' : ''), t ? S('', t) : null)));
      const few = o === 'compact' || o === 'minimal', skin = { pixel: 'sk flat', card: 'sk full' }[o] || '';
      return el('div', `brd ${o} ${skin}`, el('div', 'r', S('loc', 'Village'), S('', '4:20pm')), few ? null : S('', 'Late Winter 14th'), el('div', 'sp'),
        row('g', 'Purse', '2,481,630'), row('a', 'Bits', '3,120'), ...(few ? [] : [el('div', 'sp'), S('', 'Objective'), B('Talk to the Farmer')])); },
    tab: o => {
      const people = ['Maltenn', 'Lucas', 'Oakley', 'Pip', 'Juno', 'Moss'], skin = ['#f5af83', '#bd755f', '#7a9bff', '#5ee08a', '#ffb547', '#bc85ff'];
      const person = (n, i) => { const d = el('i', 'dot'); d.style.setProperty('--c', skin[i]); return el('div', '', d, el('em', '', S('', `[${246 - i * 31}]`)), S('', n)); };
      const col = (h, ...k) => el('div', '', el('div', 'h', S('', h)), ...k), t = x => el('div', '', S('', x));
      return el('div', `sk tab ${o}`, col('Players', ...people.map(person)), col('Area', t('Village'), t('Server m84'), t('Gems 1,204'), t('Profile Strawberry')),
        col('Skills', t('Farming 48'), t('Combat 41'), t('Mining 52'), t('Fishing 36'))); },
    chat: o => {
      const line = (...k) => el('div', '', ...k.map(([c, t]) => el('em', c, t)));
      return el('div', `chatb ${o}`, o === 'smooth' ? el('div', 'tabs', S('', 'All'), S('', 'Party'), S('', 'Guild')) : null, el('div', 'msgs',
        line(['cy', 'Party >'], ['pl', 'Lucas: ready for the run?']), line(['gr', 'RARE DROP!'], ['go2', 'Enchanted Book']), line(['pl', 'Warping you to your island...']))); },
    health: o => {
      const pips = (shape, c) => el('div', '', ...times(10, () => { const s = R8.sprite(R8.art(shape, { '#': c, '+': '#f0e2c8' })); s.style.marginRight = '1rem'; return s; }));
      const bar = (v, c, t) => { const n = el('div', 'mb', S('', t)); n.style.cssText = `--v:${v}%;--c:${c}`; return n; };
      return el('div', 'hot', el('div', 'st', ...(o === 'bars' ? [bar(82, '#d93a55', '1,642 / 2,000'), bar(94, '#3f7cf0', '880 / 940')] : [pips(HEART, '#ff1313'), pips(FOOD, '#b0743a')])),
        el('div', 'xp', el('i')), el('div', 'hotb', ...times(9, i => el('i', '', HOTBAR[i] ? icon(...HOTBAR[i]) : null)))); },
    boss: o => el('div', `boss ${o}`, S('', 'Magma Boss'), el('div', 'b', el('i'))),
    level: (o, s) => el('div', `sk lvbox ${s.menus === 'full' ? 'full' : 'flat'}`, Level.build('hud', +o, Level.state(246, 64, s.text === 'Minecraft'))),
    pause: (o, s) => {
      const names = ['Back to game', 'Options', 'Mod settings', 'Disconnect'];
      if (o === 'van') return el('div', 'pz van', el('div', 'acts', ...names.map(n => el('div', 'vb', S('', n)))));
      return el('div', 'pz', el('div', 'acts', ...names.map((n, i) => button(i ? '' : 'hero', n))), draw.level(s.level, s)); }
  };
  const fontTile = o => { const n = el('div', 'aa', B('Aa 123'), S('', '8,214,000')); if (family(o)) n.style.fontFamily = family(o); return n; };
  const colourTile = o => { const n = el('div', 'sw'); accent(n, o); return n; };
  const motionTile = o => el('div', 'sk full mini mv-' + o, el('i'), el('i'), el('i'));

  /* ---- the steps: id, title, which scene shows it, options [value, label], a tile of its own ---- */
  const SKINS = [['full', 'Textured'], ['flat', 'Pixel'], ['van', 'Minecraft']];
  const STEPS = [
    ['text', 'Font', 'play', FONTS.map(f => [f[0], f[0]]), fontTile],
    ['accent', 'Colour', 'pause', [['indigo', 'Indigo'], ['blue', 'Blue'], ['violet', 'Violet']], colourTile],
    ['menus', 'Menus and inventory', 'menu', SKINS],
    ['tips', 'Item tooltips', 'menu', SKINS],
    ['board', 'Scoreboard', 'play', [['glass', 'Glass'], ['fade', 'Fade'], ['compact', 'Compact'], ['minimal', 'Minimal'], ['strip', 'Edge'], ['pixel', 'Pixel'], ['card', 'Card'], ['hyp', 'Hypixel']]],
    ['health', 'Health and mana', 'play', [['bars', 'Bars'], ['hearts', 'Hearts']]],
    ['boss', 'Boss bar', 'play', [['ours', 'Clean'], ['van', 'Minecraft']]],
    ['cards', 'HUD cards', 'play', [...SKINS, ['text', 'Text only']]],
    ['chat', 'Chat', 'play', [['smooth', 'Roomy, with tabs'], ['game', 'Minecraft']]],
    ['tab', 'Tab list', 'tab', [['full', 'Textured'], ['flat', 'Pixel'], ['van', 'Hypixel']]],
    ['level', 'SkyBlock level', 'pause', Level.IDEAS.map((x, i) => [String(i), x.name])],
    ['pause', 'Pause menu', 'pause', [['ours', 'Ours'], ['van', 'Minecraft']]],
    ['motion', 'Menu motion', 'menu', [['slide', 'Slide'], ['spring', 'Spring'], ['snap', 'Snap'], ['drop', 'Drop'], ['page', 'Page'], ['none', 'None']], motionTile]];
  const LOOKS = {
    Overhaul: ['Everything restyled, smooth and lit', { text: 'Space Grotesk', accent: 'indigo', menus: 'full', tips: 'full', board: 'glass', health: 'bars', boss: 'ours', cards: 'full', chat: 'smooth', tab: 'full', level: '1', pause: 'ours', motion: 'slide' }],
    Lite: ["Our menus, crisp like Minecraft's own", { text: 'Minecraft', accent: 'indigo', menus: 'flat', tips: 'flat', board: 'hyp', health: 'hearts', boss: 'van', cards: 'flat', chat: 'game', tab: 'flat', level: '1', pause: 'van', motion: 'snap' }],
    Classic: ['SkyBlock as it is, every feature kept', { text: 'Minecraft', accent: 'indigo', menus: 'van', tips: 'van', board: 'hyp', health: 'hearts', boss: 'van', cards: 'van', chat: 'game', tab: 'van', level: '3', pause: 'van', motion: 'none' }] };
  const encode = s => 'SBU1-' + STEPS.map(([k, , , o]) => o.findIndex(x => x[0] === s[k]).toString(36)).join('');
  function decode(c) {
    const m = /^SBU1-([0-9a-z]+)$/i.exec(c.trim()), s = {};
    if (!m || m[1].length !== STEPS.length) return null;
    for (let i = 0; i < STEPS.length; i++) { const o = STEPS[i][3][parseInt(m[1][i], 36)]; if (!o) return null; s[STEPS[i][0]] = o[0]; }
    return s;
  }

  /* ---- drawing ---- */
  const VANILLA = new Set(['van', 'hyp', 'game']); // these always use the game's font
  let fits = [];
  R8.onScale(() => setTimeout(() => fits.forEach(f => f()), 0));
  function put(host, key, opt, s) {
    const own = STEPS.find(x => x[0] === key)[4], n = (own || draw[key])(opt, s);
    host.append(n);
    if (own ? opt === 'Minecraft' : s.text === 'Minecraft' || VANILLA.has(opt)) R8.pixelate(n);
    return n;
  }
  /* The whole screen in a style, as wide or tall as its frame. moving: play the menu motion. */
  function scene(frame, kind, s, { focus, moving } = {}) {
    const f = family(s.text) || 'SG', sc = el('div', 'scene');
    sc.style.setProperty('--f', f); sc.style.setProperty('--ui', f); accent(sc, s.accent);
    sc.append(Object.assign(new Image(), { src: worldUrl, className: 'bgw', alt: '' }));
    frame.replaceChildren(sc);
    const spot = (key, css) => { const h = el('div', 'slot'); h.style.cssText = css; sc.append(h); const n = put(h, key, s[key], s); if (focus === key && !moving) n.classList.add('focus'); return h; };
    const move = h => { if (moving) h.firstChild.classList.add('mv-' + s.motion); };
    if (kind === 'play') {
      spot('boss', 'left:50%;top:8rem;translate:-50%'); spot('cards', 'left:10rem;top:12rem'); spot('board', 'right:8rem;top:25%');
      spot('chat', 'left:8rem;bottom:52rem'); spot('health', 'left:50%;bottom:6rem;translate:-50%');
    } else {
      sc.append(el('div', 'veil'));
      if (kind === 'menu') { move(spot('menus', 'left:calc(50% - 172rem);top:50%;translate:0 -50%')); spot('tips', 'left:calc(50% + 14rem);top:50%;translate:0 -50%'); }
      if (kind === 'tab') spot('tab', 'left:50%;top:18%;translate:-50%');
      if (kind === 'pause') { move(spot('pause', 'left:50%;top:50%;translate:-50% -50%')); if (s.pause === 'van' && focus === 'level') spot('level', 'left:50%;top:14rem;translate:-50%'); }
    }
    const fit = () => { const a = frame.clientWidth, b = frame.clientHeight, z = Math.min(a / 480, b / 252) / R8.scale; Object.assign(sc.style, { width: a / z + 'px', height: b / z + 'px', transform: `scale(${z})` }); };
    fit(); fits.push(fit);
  }
  /* Scales a part to fit its tile. */
  function fitTile(v, n) {
    const mid = el('div', 'mid'), pad = 8 * R8.scale; n.replaceWith(mid); mid.append(n);
    const fit = () => { mid.style.transform = `translate(-50%,-50%) scale(${Math.min((v.clientWidth - pad) / mid.offsetWidth, (v.clientHeight - pad) / mid.offsetHeight, 1.1)})`; };
    fit(); fit.keep = true; fits.push(fit);
  }

  /* ---- the three screens ---- */
  const last = STEPS.length - 1;
  let base = 'Overhaul', style = { ...LOOKS.Overhaul[1] }, step = 0, seen = new Set(), keys = null, name = 'My style';
  const presetOf = s => Object.keys(LOOKS).find(n => STEPS.every(([k]) => LOOKS[n][1][k] === s[k]));

  function start() {
    fits = []; accent(document.body, 'indigo');
    const looks = el('div', 'looks'), code = el('button', 'link', 'Have a code?'), cards = [];
    const mark = () => cards.forEach(([n, b]) => b.setAttribute('aria-checked', n === base));
    looks.setAttribute('role', 'radiogroup');
    app.replaceChildren(el('section', 'screen pick', el('h1', '', 'Pick your style'), looks,
      el('div', 'go', button('hero', 'Use this style', finish), button('', 'Customize', () => { seen.clear(); step = 0; builder(); }, icon('options'))), code));
    for (const [n, [line, s]] of Object.entries(LOOKS)) {
      const v = el('div', 'view'), b = el('button', 'bt look', v, B(n), el('small', '', line));
      b.setAttribute('role', 'radio'); b.onclick = () => { base = n; style = { ...s }; mark(); };
      cards.push([n, b]); looks.append(b); scene(v, 'play', s);
    }
    style = { ...LOOKS[base][1] }; mark();
    code.onclick = () => {
      const i = el('input', 'code'); i.placeholder = 'SBU1-…'; i.setAttribute('aria-label', 'Style code');
      i.oninput = () => { const s = decode(i.value); if (s) { style = s; finish(); } };
      code.replaceWith(i); i.focus();
    };
    keys = e => { const d = { ArrowLeft: -1, ArrowRight: 1 }[e.key]; if (d && e.target.tagName !== 'INPUT') cards[(cards.findIndex(c => c[0] === base) + d + 3) % 3][1].click(); };
  }

  function go(to) { step = to; builder(); }
  function builder() {
    fits = []; seen.add(step); accent(document.body, style.accent);
    const [key, title, kind, opts] = STEPS[step], moving = key === 'motion';
    const top = el('nav', 'top'), view = el('div', 'view'), tiles = el('div', 'tiles'), compare = button('cmpb', 'Hold to compare');
    STEPS.forEach(([, t], i) => { const c = el('button', 'chip' + (i === step ? ' on' : seen.has(i) ? ' seen' : ''), t); c.onclick = () => go(i); top.append(c); });
    app.replaceChildren(el('section', 'screen build', top, view, el('div', 'dock', el('div', 'dhead', el('h2', '', title), el('span', 'step', `${step + 1} of ${STEPS.length}`), el('span', 'grow'), compare,
      button('', 'Back', () => step ? go(step - 1) : start()), button(step === last ? 'hero' : '', 'Done', finish), step === last ? null : button('hero', 'Next', () => go(step + 1))), tiles)));
    top.children[step].scrollIntoView({ inline: 'center', block: 'nearest' });
    tiles.setAttribute('role', 'radiogroup'); tiles.setAttribute('aria-label', title);
    const show = (s, opt) => { accent(document.body, s.accent); fits = fits.filter(f => f.keep); scene(view, kind, s, opt); };
    const all = opts.map(([o, label]) => {
      const v = el('div', 'view'), b = el('button', 'bt tile', v, S('', label));
      v.style.background = `linear-gradient(#0a0c1e73,#0a0c1e73),url(${worldUrl}) center/cover`; b.setAttribute('role', 'radio'); tiles.append(b);
      fitTile(v, put(v, key, o, { ...style, [key]: o }));
      b.onclick = () => { style[key] = o; mark(); show(style, { focus: key, moving }); };
      return [o, b];
    });
    const mark = () => all.forEach(([o, b]) => b.setAttribute('aria-checked', style[key] === o));
    fits.forEach(f => f()); // every tile is in place now, so their sizes are final
    mark(); show(style, { focus: key, moving });
    const on = all.find(([o]) => o === style[key])[1]; tiles.scrollLeft = on.offsetLeft - tiles.clientWidth / 2;
    let held = false;
    compare.title = 'Shows ' + base;
    compare.onpointerdown = () => { held = true; show(LOOKS[base][1]); };
    compare.onpointerup = compare.onpointerleave = () => { if (held) show(style); held = false; };
    keys = e => {
      const d = { ArrowLeft: -1, ArrowRight: 1 }[e.key], i = all.findIndex(([o]) => o === style[key]);
      if (d) all[(i + d + all.length) % all.length][1].click();
      if (e.key === 'Enter' && e.target === document.body) step === last ? finish() : go(step + 1);
    };
  }

  function finish() {
    fits = []; keys = null; accent(document.body, style.accent); clearInterval(finish.timer);
    const preset = presetOf(style), v = el('div', 'view'), code = el('span', 'code', encode(style)), input = el('input'), kinds = ['play', 'menu', 'tab', 'pause'];
    const copy = button('', 'Copy code', async () => { try { await navigator.clipboard.writeText(encode(style)); } catch { getSelection().selectAllChildren(code); } copy.lastChild.textContent = 'Copied'; });
    input.value = preset || name; input.maxLength = 24; input.disabled = !!preset; input.setAttribute('aria-label', 'Name'); input.oninput = () => { name = input.value; };
    app.replaceChildren(el('section', 'screen fin', el('h1', '', 'Looking good'), v, el('div', 'go', input, code, copy), el('div', 'go', button('', 'Keep editing', builder), button('', 'Start over', start))));
    let k = 0; scene(v, 'play', style);
    finish.timer = setInterval(() => { if (!v.isConnected) return clearInterval(finish.timer); fits = []; scene(v, kinds[++k % 4], style, { moving: true }); }, 2600);
  }

  addEventListener('keydown', e => keys && keys(e));
  if (q.has('step')) go(Math.min(last, +q.get('step') || 0)); else start();
  document.body.dataset.ready = 1;
})();
