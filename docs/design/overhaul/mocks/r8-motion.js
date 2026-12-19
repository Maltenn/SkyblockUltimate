/* Round 8 motion lab (r8-motion.html). One menu, six personalities. Each personality answers the
   same eight moments: open, close, hover, press, toggle, expand, tab, count. */
(async () => {
  await R8.ready; const { el, q, button, icon } = R8;
  let speed = +(q.get('speed') || 1), P, open = true, busy = 0, purse = 2481630, tab = 0, touring = 0;
  const u = n => n * R8.scale; // gp to px

  /* ---------- springs: simulated once, baked into linear() ---------- */
  const cache = {};
  function spring(k, c) {
    const id = k + ',' + c; if (cache[id]) return cache[id];
    let x = 0, v = 0, t = 0, still = 0; const dt = 1 / 480, pts = [0];
    while (t < 2 && still < 24) { v += (k * (1 - x) - c * v) * dt; x += v * dt; t += dt; pts.push(x); still = Math.abs(1 - x) < .002 && Math.abs(v) < .03 ? still + 1 : 0; }
    const n = Math.min(90, Math.ceil(t * 110)), s = Array.from({ length: n + 1 }, (_, i) => +pts[Math.round(i / n * (pts.length - 1))].toFixed(4)); s[n] = 1;
    return cache[id] = { duration: Math.round(t * 1000), easing: `linear(${s})` };
  }
  const ease = (duration, easing = 'cubic-bezier(.16,1,.3,1)') => ({ duration, easing });
  const fall = 'cubic-bezier(.55,0,1,.7)', inn = 'cubic-bezier(.6,0,.9,.4)';
  function an(n, frames, t, delay = 0, fill = 'backwards') { const a = n.animate(frames, { ...t, delay, fill }); a.playbackRate = speed; return a; }
  /* Moves a property to a target from wherever it is now, so spamming a control never jumps. */
  function to(n, prop, value, t, delay = 0) {
    const now = getComputedStyle(n)[prop]; n._a ??= {}; n._a[prop]?.cancel(); n.style[prop] = value;
    return n._a[prop] = an(n, [{ [prop]: prop === 'transform' && now === 'none' ? 'translate(0)' : now }, { [prop]: value }], t, delay);
  }
  const wait = ms => new Promise(r => setTimeout(r, ms / speed)), done = (...a) => Promise.all(a.flat().map(x => x.finished.catch(() => {})));

  /* ---------- the menu ---------- */
  const TABS = [['hud', 'HUD', ['Event timers', ['Show next', '3 events'], ['Warn me', '2 min early']], ['Purse and bits', 1], ['Action bar', 0], ['Boss bar', 1]],
    ['sword', 'Combat', ['Slayer tracker', ['Show', 'Kills left'], ['Boss health', 'Large']], ['Rare mob outline', 1], ['Damage numbers', 0], ['Mob health', 1]],
    ['wheat', 'Garden', ['Pest alerts', ['Sound', 'Bell'], ['On screen', '4 seconds']], ['Visitor offers', 1], ['Plot map', 0], ['Crop milestones', 1]]];
  const hold = document.querySelector('.hold'), num = el('span', 'num2'), ind = el('i', 'ind'), body = el('div', 'body'), flash = el('i', 'flash'), shade = el('i', 'shade');
  const tabs = TABS.map((t, i) => { const b = el('button', '', icon(t[0], '#c9ccf2'), el('span', '', t[1])); b.onclick = () => setTab(i); b.setAttribute('role', 'tab'); return b; });
  const sell = button('hero', 'Sell crops', () => count(purse + 148250)), back = button('', 'Close', () => toggleMenu(false));
  const panel = el('div', 'sf', flash), head = el('div', 'head', el('b', '', 'Settings'), el('span', 'grow'), el('span', 'purse', R8.coin('1rem'), el('span', 'w', 'Purse'), num));
  const tabbar = el('div', 'tabs', ind, ...tabs), foot = el('div', 'foot', sell, back), menu = el('section', 'mn', panel, head, tabbar, body, foot, shade); hold.append(menu);
  function sw(on, label) {
    const f = el('i', 'fill'), k = el('i', 'kn'), b = el('button', 'sw' + (on ? ' on' : ''), f, k);
    b.setAttribute('role', 'switch'); b.setAttribute('aria-checked', !!on); b.setAttribute('aria-label', label);
    if (on) { f.style.transform = 'scaleX(1)'; k.style.transform = 'translateX(11rem)'; }
    b.onclick = e => { e.stopPropagation(); const v = b.classList.toggle('on'); b.setAttribute('aria-checked', v); P.toggle(f, k, v, 11); }; return b;
  }
  function list(i) {
    const [, , ex, ...rest] = TABS[i], chev = icon('down', '#a9adda'), x = el('div', 'rw');
    const top = el('div', 'top', chev, el('span', '', ex[0]), el('span', 'grow'), sw(1, ex[0])), inner = el('div', '', ...ex.slice(1).map(o => el('div', 'o', el('span', 'muted', o[0]), el('b', '', o[1])))), sub = el('div', 'sub', inner);
    top.style.cursor = 'pointer'; top.tabIndex = 0; top.setAttribute('role', 'button'); top.setAttribute('aria-expanded', false); x.append(top, sub);
    const flip = () => { x.open = !x.open; top.setAttribute('aria-expanded', x.open); P.expand(sub, inner, x.open, inner.offsetHeight, chev); };
    top.onclick = flip; top.onkeydown = e => { if (e.key === 'Enter' && e.target === top) flip(); };
    const l = el('div', 'list', x, ...rest.map(r => el('div', 'rw', el('div', 'top', el('span', '', r[0]), el('span', 'grow'), sw(r[1], r[0]))))); [...l.children].forEach(n => feel(n, true)); return l;
  }
  function feel(n, quiet) {
    n.addEventListener('pointerenter', e => { if (e.pointerType === 'touch') return; n.classList.add('hot'); P.hover(n, true, quiet); });
    n.addEventListener('pointerleave', () => { n.classList.remove('hot', 'down'); P.hover(n, false, quiet); });
    if (quiet) return;
    n.addEventListener('pointerdown', () => { n.classList.add('down'); P.press(n, true); });
    for (const k of ['pointerup', 'pointercancel']) n.addEventListener(k, () => { n.classList.remove('down'); P.press(n, false, n.matches(':hover')); });
  }
  let cur = list(0); body.append(cur); tabs[0].classList.add('on'); [sell, back].forEach(n => feel(n));
  const rows = () => [...cur.children], parts = () => [head, tabbar, ...rows(), foot];
  function setTab(i) {
    if (i === tab) return; const dir = Math.sign(i - tab), old = cur; tab = i; tabs.forEach((b, k) => { b.classList.toggle('on', k === i); b.setAttribute('aria-selected', k === i); });
    body.querySelectorAll('.list').forEach(l => l !== old && l.remove()); cur = list(i); body.append(cur); old.style.pointerEvents = 'none';
    P.tab(old, cur, dir, v => to(ind, 'transform', `translateX(calc(${i * 100}% + ${i * 4}rem))`, v)); wait(760).then(() => old !== cur && old.remove());
  }

  /* ---------- the number: one cell per digit, so each personality can move digits alone ---------- */
  const fmt = n => n.toLocaleString('en-US');
  function cells(text) { num.textContent = ''; return [...text].map(c => { const s = el('span', c === ',' ? 'c' : 'd', c); num.append(s); return s; }); }
  let countId = 0;
  async function count(next) { const from = purse, id = ++countId; purse = next; num.getAnimations().forEach(a => a.cancel()); await P.count(from, next, () => id !== countId); if (id === countId) { num.classList.remove('clip'); if (num.textContent !== fmt(next)) cells(fmt(next)); } }
  function tween(a, b, ms, e, dead) { return new Promise(r => { const t0 = performance.now(); cells(fmt(a)); (function f(t) { if (dead()) return r(); const p = Math.max(0, Math.min(1, (t - t0) * speed / ms)), s = fmt(Math.round(a + (b - a) * e(p))), c = num.children; if (c.length !== s.length) cells(s); else [...s].forEach((ch, i) => { if (c[i].textContent !== ch) c[i].textContent = ch; }); p < 1 ? requestAnimationFrame(f) : r(); })(t0); }); }
  const changed = (a, b) => { const A = fmt(a).padStart(fmt(b).length), B = fmt(b); return cells(B).map((n, i) => ({ n, from: A[i], to: B[i], r: B.length - i })).filter(x => x.from !== x.to && x.to !== ','); };

  const hov = (big, small, t, off) => (n, on, quiet) => to(n, 'transform', on ? (quiet ? small : big) : off || 'translate(0)', t);
  const bouncy = spring(520, 17);
  function dust(y, n) {
    for (let i = 0; i < n; i++) { const d = el('i', 'dust'), side = i % 2 ? 1 : -1; d.style.cssText = `left:${side > 0 ? 240 - i * 3 : 2 + i * 3}rem;top:${y}rem`; menu.append(d);
      an(d, [{ transform: 'translate(0,0)', opacity: 1 }, { transform: `translate(${side * (6 + i * 3)}rem,${-5 - i * 1.5}rem)`, opacity: .9, offset: .45, easing: 'cubic-bezier(.4,0,1,1)' }, { transform: `translate(${side * (9 + i * 4)}rem,3rem)`, opacity: 0 }], ease(420, 'cubic-bezier(0,.6,.4,1)')).finished.catch(() => {}).finally(() => d.remove()); }
  }
  const bottom = n => n.offsetTop + n.offsetHeight + (n.classList.contains('rw') ? body.offsetTop : 0), topOf = n => n.offsetTop + (n.classList.contains('rw') ? body.offsetTop : 0);
  const COLS = 8, ROWS = 9, rnd = (x, y) => { const v = Math.sin(x * 91.7 + y * 47.3) * 9731.1; return v - Math.floor(v); };
  function tiles() { const a = []; for (let y = 0; y < ROWS; y++) for (let x = 0; x < COLS; x++) { const t = el('i', 'tile'); t.style.cssText = `left:${x / COLS * 100}%;top:${y * 30}rem;width:${100 / COLS}%;height:30rem`; t.x = x; t.y = y; menu.append(t); a.push(t); } return a; }
  const FULL = 'inset(-4rem -3rem -9rem -3rem)';

  const KINDS = [
    // Destiny 2: short, no overshoot, the edge leads and the content is already there.
    { name: 'Snap', why: 'Fast, hard stops',
      open: () => done(an(panel, [{ clipPath: 'inset(49% -3rem 49% -3rem)' }, { clipPath: FULL }], ease(170)), an(flash, [{ opacity: .3 }, { opacity: 0 }], ease(160, 'ease-out')),
        parts().map((n, i) => an(n, [{ opacity: 0, transform: 'translateX(-9rem)' }, { opacity: 1, transform: 'translateX(0)' }], ease(150), 55 + i * 16))),
      close: () => done(parts().map(n => an(n, [{ opacity: 1 }, { opacity: 0 }], ease(50, 'linear'), 0, 'both')), an(panel, [{ clipPath: FULL }, { clipPath: 'inset(49.5% -3rem 49.5% -3rem)' }], ease(110, inn), 20, 'both')),
      hover: hov('translateX(2rem)', 'translateX(3rem)', ease(70)), press(n, on, h) { to(n, 'transform', on ? 'translate(2rem,1rem)' : h ? 'translateX(2rem)' : 'translate(0)', ease(on ? 30 : 80)); },
      toggle(f, k, on, d) { to(k, 'transform', `translateX(${on ? d : 0}rem)`, ease(90)); to(f, 'transform', `scaleX(${+on})`, ease(90)); },
      expand(s, inner, on, h, c) { to(s, 'height', (on ? h : 0) + 'px', ease(120)); to(c, 'transform', `rotate(${on ? 180 : 0}deg)`, ease(100)); if (on) an(inner, [{ opacity: 0 }, { opacity: 1 }], ease(80, 'linear'), 50); },
      tab(o, n, d, move) { move(ease(110)); an(o, [{ opacity: 1 }, { opacity: 0 }], ease(40, 'linear'), 0, 'both'); [...n.children].forEach((r, k) => an(r, [{ opacity: 0, transform: `translateX(${12 * d}rem)` }, { opacity: 1, transform: 'translateX(0)' }], ease(130), 25 + k * 18)); },
      async count(a, b, dead) { await tween(a, b, 240, p => Math.ceil(p * 8) / 8, dead); if (!dead()) an(num, [{ color: '#fff' }, { color: '#fff', offset: .4 }, { color: '#ffb547' }], ease(260, 'linear')); } },

    // Balatro: everything squashes, overshoots and settles.
    { name: 'Spring', why: 'Soft, elastic bounce',
      open() { menu.style.transformOrigin = '50% 60%'; return done(an(menu, [{ transform: 'scale(.72,.6)', opacity: 0 }, { opacity: 1, offset: .12 }, { transform: 'scale(1)', opacity: 1 }], spring(430, 21)),
        parts().map((n, i) => an(n, [{ transform: 'translateY(13rem) scale(.94)', opacity: 0 }, { opacity: 1, offset: .2 }, { transform: 'translateY(0) scale(1)', opacity: 1 }], spring(380, 20), 30 + i * 19))); },
      close() { menu.style.transformOrigin = '50% 60%'; return done(an(menu, [{ transform: 'scale(1)', opacity: 1 }, { transform: 'scale(1.035)', opacity: 1, offset: .35, easing: inn }, { transform: 'scale(.78,.7)', opacity: 0 }], ease(190, 'ease-out'), 0, 'both')); },
      hover: hov('scale(1.035,1.07)', 'scale(1.015,1.05)', bouncy, 'scale(1)'), press(n, on, h) { to(n, 'transform', on ? 'scale(.95,.86)' : h ? 'scale(1.035,1.07)' : 'scale(1)', on ? ease(60) : spring(600, 14)); },
      toggle(f, k, on, d) { an(k, [{ scale: '1 1' }, { scale: '1.5 .74', offset: .22 }, { scale: '.82 1.16', offset: .5 }, { scale: '1 1' }], ease(420, 'ease-out')); to(k, 'transform', `translateX(${on ? d : 0}rem)`, spring(560, 22)); to(f, 'transform', `scaleX(${+on})`, ease(160)); },
      expand(s, inner, on, h, c) { to(s, 'height', (on ? h : 0) + 'px', on ? spring(420, 23) : ease(150)); to(c, 'transform', `rotate(${on ? 180 : 0}deg)`, bouncy); if (on) [...inner.children].forEach((r, i) => an(r, [{ transform: 'scale(.8)', opacity: 0 }, { opacity: 1, offset: .2 }, { transform: 'scale(1)', opacity: 1 }], bouncy, 40 + i * 45)); },
      tab(o, n, d, move) { move(spring(430, 21)); an(o, [{ transform: 'scale(1)', opacity: 1 }, { transform: 'scale(.92)', opacity: 0 }], ease(80, 'ease-in'), 0, 'both'); [...n.children].forEach((r, k) => an(r, [{ transform: `translateX(${22 * d}rem) scale(.9)`, opacity: 0 }, { opacity: 1, offset: .15 }, { transform: 'translateX(0) scale(1)', opacity: 1 }], spring(400, 20), 35 + k * 32)); },
      async count(a, b, dead) { const g = an(num, [{ transform: 'scale(1)' }, { transform: 'scale(1.18)' }], ease(520, 'ease-out'), 0, 'both'); await tween(a, b, 520, p => 1 - (1 - p) ** 3, dead); g.cancel(); if (!dead()) an(num, [{ transform: 'scale(1.26)', color: '#fff6da' }, { transform: 'scale(1)', color: '#ffb547' }], spring(480, 13)); } },

    // The game's own idea: the menu is placed, block by block, and written on.
    { name: 'Assemble', why: 'Built from blocks',
      async open() {
        const T = tiles(); panel.style.opacity = 0;
        const c = parts().map((n, i) => an(n, [{ opacity: 0, clipPath: 'inset(-2rem 100% -4rem -2rem)' }, { opacity: 1, offset: .05 }, { opacity: 1, clipPath: 'inset(-2rem -2rem -4rem -2rem)' }], { duration: 200, easing: 'steps(8)' }, 330 + i * 22));
        await done(T.map(t => an(t, [{ transform: `translate(${(t.x - 3.5) * 9}rem,${-44 - rnd(t.y, t.x) * 40}rem) scale(.55)`, opacity: 0 }, { opacity: 1, offset: .3 }, { transform: 'translate(0,0) scale(1)', opacity: 1 }], ease(200, 'cubic-bezier(.3,.1,.35,1.12)'), (ROWS - 1 - t.y) * 15 + Math.abs(t.x - 3.5) * 8 + rnd(t.x, t.y) * 26)));
        panel.style.opacity = ''; T.forEach(t => an(t, [{ opacity: 1 }, { opacity: 0 }], ease(150, 'ease-out'), 0, 'forwards').finished.catch(() => {}).finally(() => t.remove())); await done(c);
      },
      async close() { const T = tiles(); panel.style.opacity = 0; parts().forEach(n => an(n, [{ opacity: 1 }, { opacity: 0 }], ease(60, 'steps(2)'), 0, 'both'));
        await done(T.map(t => an(t, [{ transform: 'translate(0,0) rotate(0deg)', opacity: 1 }, { opacity: 1, offset: .6 }, { transform: `translate(${(t.x - 3.5) * 8}rem,${70 + rnd(t.x, t.y) * 46}rem) rotate(${(rnd(t.y, t.x) - .5) * 60}deg)`, opacity: 0 }], ease(250, fall), (ROWS - 1 - t.y) * 9 + rnd(t.x, t.y) * 50, 'both'))); T.forEach(t => t.remove()); },
      hover: hov('translateY(-2rem)', 'translateY(-1rem)', ease(90, 'steps(3)')), press(n, on, h) { to(n, 'transform', on ? 'translateY(1rem)' : h ? 'translateY(-2rem)' : 'translate(0)', ease(on ? 40 : 90, 'steps(3)')); },
      toggle(f, k, on, d) { to(k, 'transform', `translateX(${on ? d : 0}rem)`, ease(170, 'steps(5)')); to(f, 'transform', `scaleX(${+on})`, ease(170, 'steps(5)')); },
      expand(s, inner, on, h, c) { to(s, 'height', (on ? h : 0) + 'px', ease(170, 'steps(6)')); to(c, 'transform', `rotate(${on ? 180 : 0}deg)`, ease(120, 'steps(2)')); if (on) [...inner.children].forEach((r, i) => an(r, [{ clipPath: 'inset(0 100% 0 0)' }, { clipPath: 'inset(0 0% 0 0)' }], ease(170, 'steps(9)'), 90 + i * 50)); },
      tab(o, n, d, move) { move(ease(180, 'steps(6)')); o.style.opacity = 0; const N = 8;
        [...n.children].forEach((r, k) => { an(r, [{ opacity: 0 }, { opacity: 1 }], ease(1, 'linear'), 200 + k * 45); const y = k * 33;
          for (let j = 0; j < N; j++) { const t = el('i', 'tile'), at = d > 0 ? j : N - 1 - j; t.style.cssText = `left:${j / N * 100}%;top:${y}rem;width:${100 / N}%;height:28rem;opacity:0`; body.append(t);
            const a = 110 + at * 11 + k * 45, all = 330 + k * 45; an(t, [{ transform: 'translateY(-14rem) scale(.6)', opacity: 0, offset: 0 }, { transform: 'translateY(-14rem) scale(.6)', opacity: 0, offset: (a - 110) / all }, { transform: 'translateY(0) scale(1)', opacity: 1, offset: a / all, easing: 'linear' }, { opacity: 1, offset: (215 + k * 45) / all }, { transform: 'translateY(0) scale(1)', opacity: 0, offset: 1 }], ease(all, 'linear')).finished.catch(() => {}).finally(() => t.remove()); } }); },
      async count(a, b, dead) { const c = changed(a, b); await Promise.all(c.map(async (x, i) => { for (let k = 0; k < 4 + i * 2; k++) { if (dead()) return; x.n.textContent = rnd(i, k) * 10 | 0; x.n.style.color = '#c08a3a'; await wait(34); } if (dead()) return; x.n.textContent = x.to; x.n.style.color = ''; an(x.n, [{ color: '#fff', transform: 'translateY(-2rem)' }, { color: '#fff', transform: 'translateY(0)', offset: .4 }, { color: '#ffb547' }], ease(200, 'steps(4)')); })); } },

    // Stacked stone: gravity, a squash on landing, a little dust, the whole menu takes the hit.
    { name: 'Stack', why: 'Drops and lands with weight',
      open() {
        const ps = parts().reverse(), n = ps.length, G = 46, hit = i => i * G + 189, T = hit(n - 1) + 80, H = menu.offsetHeight, id = busy;
        const cut = i => i === n - 1 ? FULL : `inset(${(topOf(ps[i]) - u(5)) / H * 100}% -3rem -9rem -3rem)`, steps = [{ clipPath: 'inset(99% -3rem -9rem -3rem)', offset: 0 }], shake = [{ transform: 'translateY(0)', offset: 0 }];
        ps.forEach((_, i) => { const t = hit(i) / T; steps.push({ clipPath: i ? cut(i - 1) : steps[0].clipPath, offset: t - 40 / T }, { clipPath: cut(i), offset: t }); shake.push({ transform: 'translateY(0)', offset: t - 1 / T }, { transform: `translateY(${i === n - 1 ? 2 : 1}rem)`, offset: t + 12 / T }, { transform: 'translateY(0)', offset: t + 45 / T }); });
        steps.push({ clipPath: FULL, offset: 1 }); shake.push({ transform: 'translateY(0)', offset: 1 }); an(hold, shake, ease(T, 'linear'));
        ps.forEach((p, i) => wait(hit(i)).then(() => id === busy && dust((bottom(p) - u(2)) / R8.scale, i ? 4 : 8)));
        return done(an(panel, steps, ease(T, 'linear')), ps.map((p, i) => { p.style.transformOrigin = '50% 100%'; return an(p, [{ transform: 'translateY(-120rem)', opacity: 0, easing: fall }, { transform: 'translateY(0) scale(1,1)', opacity: 1, offset: .46, easing: 'ease-out' }, { transform: 'translateY(0) scale(1.03,.8)', offset: .57, easing: 'ease-in-out' }, { transform: 'translateY(-3rem) scale(.995,1.04)', offset: .76, easing: 'ease-in-out' }, { transform: 'translateY(0) scale(1,1)', opacity: 1 }], ease(410, 'linear'), i * G); }));
      },
      close: () => done(parts().reverse().map((p, i) => an(p, [{ transform: 'translateY(0) rotate(0deg)', opacity: 1 }, { opacity: 1, offset: .6 }, { transform: `translateY(130rem) rotate(${i % 2 ? 4 : -3}deg)`, opacity: 0 }], ease(250, fall), i * 24, 'both')), an(panel, [{ transform: 'translateY(0)', opacity: 1 }, { opacity: 1, offset: .6 }, { transform: 'translateY(120rem)', opacity: 0 }], ease(250, fall), 90, 'both')),
      hover(n, on, quiet) { to(n, 'transform', on ? `translateY(${quiet ? -1 : -2}rem) scale(1,1)` : 'translateY(0) scale(1,1)', spring(600, 22)); }, press(n, on, h) { n.style.transformOrigin = '50% 100%'; to(n, 'transform', on ? 'translateY(1rem) scale(1.01,.84)' : h ? 'translateY(-2rem) scale(1,1)' : 'translateY(0) scale(1,1)', on ? ease(55, 'ease-in') : spring(620, 18)); },
      toggle(f, k, on, d) { k.style.transformOrigin = '50% 100%'; an(k, [{ translate: '0 0', easing: 'ease-out' }, { translate: '0 -9rem', offset: .38, easing: fall }, { translate: '0 0', offset: .7, easing: 'ease-out' }, { translate: '0 -2rem', offset: .85, easing: 'ease-in' }, { translate: '0 0' }], ease(360, 'linear')); an(k, [{ scale: '1 1' }, { scale: '1 1', offset: .69 }, { scale: '1.25 .72', offset: .76 }, { scale: '1 1' }], ease(360, 'linear')); to(k, 'transform', `translateX(${on ? d : 0}rem)`, ease(250, 'linear')); to(f, 'transform', `scaleX(${+on})`, ease(100), 200); },
      expand(s, inner, on, h, c) { to(s, 'height', (on ? h : 0) + 'px', on ? ease(230, 'cubic-bezier(.5,0,.7,1)') : ease(140, fall)); to(c, 'transform', `rotate(${on ? 180 : 0}deg)`, spring(500, 20)); if (on) [...inner.children].forEach((r, i, all) => an(r, [{ transform: 'translateY(-26rem)', opacity: 0, easing: fall }, { transform: 'translateY(0)', opacity: 1, offset: .55 }, { transform: 'translateY(-2rem)', offset: .75 }, { transform: 'translateY(0)' }], ease(340, 'ease-in-out'), (all.length - 1 - i) * 70)); },
      tab(o, n, d, move) { move(spring(520, 24)); [...o.children].forEach((r, k) => an(r, [{ transform: 'translateY(0)', opacity: 1 }, { transform: 'translateY(46rem)', opacity: 0 }], ease(140, fall), (3 - k) * 12, 'both')); [...n.children].reverse().forEach((r, k) => { r.style.transformOrigin = '50% 100%'; an(r, [{ transform: 'translateY(-60rem)', opacity: 0, easing: fall }, { transform: 'translateY(0) scale(1,1)', opacity: 1, offset: .5, easing: 'ease-out' }, { transform: 'translateY(0) scale(1.025,.82)', offset: .62, easing: 'ease-in-out' }, { transform: 'translateY(0) scale(1,1)', opacity: 1 }], ease(330, 'linear'), 50 + k * 44); }); },
      async count(a, b, dead) { const c = changed(a, b); num.classList.add('clip'); await done(c.map(x => an(x.n, [{ transform: 'translateY(-15rem)', opacity: 0, easing: fall }, { opacity: 1, offset: .2, easing: fall }, { transform: 'translateY(0)', opacity: 1, offset: .5, easing: 'ease-out' }, { transform: 'translateY(-3rem)', offset: .7, easing: 'ease-in' }, { transform: 'translateY(0)', offset: .86 }, { transform: 'translateY(0)' }], ease(430, 'linear'), x.r * 38))); if (!dead()) an(num, [{ transform: 'scale(1.06,.86)' }, { transform: 'scale(1,1)' }], spring(600, 16)); } },

    // A hero book: everything hangs on a hinge, and the sheet catches the light as it turns.
    { name: 'Page', why: 'Turns like a book',
      open() { menu.style.transformOrigin = '0 50%'; return done(an(menu, [{ transform: 'rotateY(-96deg)', opacity: 0 }, { opacity: 1, offset: .06 }, { transform: 'rotateY(0deg)', opacity: 1 }], spring(135, 17)), an(shade, [{ opacity: .72 }, { opacity: 0 }], ease(420, 'ease-out')), parts().slice(2).map((n, i) => an(n, [{ opacity: 0 }, { opacity: 1 }], ease(160, 'ease-out'), 130 + i * 26))); },
      close() { menu.style.transformOrigin = '0 50%'; return done(an(menu, [{ transform: 'rotateY(0deg)', opacity: 1 }, { opacity: 1, offset: .9 }, { transform: 'rotateY(-96deg)', opacity: 0 }], ease(270, 'cubic-bezier(.6,0,.85,.5)'), 0, 'both'), an(shade, [{ opacity: 0 }, { opacity: .75 }], ease(270, 'ease-in'), 0, 'both')); },
      hover(n, on, quiet) { n.style.transformOrigin = '0 50%'; to(n, 'transform', `perspective(300rem) rotateY(${on ? (quiet ? 4 : 9) : 0}deg)`, spring(380, 24)); }, press(n, on, h) { to(n, 'transform', `perspective(300rem) rotateY(${on ? -7 : h ? 9 : 0}deg)`, on ? ease(70) : spring(380, 17)); },
      toggle(f, k, on, d) { const x0 = new DOMMatrix(getComputedStyle(k).transform).m41, rem = R8.scale, x1 = on ? d : 0, xm = (x0 / rem + x1) / 2, s = on ? 1 : -1; to(k, 'transform', `translateX(${x1}rem)`, ease(300, 'linear')); an(k, [{ transform: `translateX(${x0 / rem}rem) rotateY(0deg)`, easing: 'ease-in' }, { transform: `translateX(${xm}rem) rotateY(${s * 88}deg)`, offset: .5 }, { transform: `translateX(${xm}rem) rotateY(${s * -88}deg)`, offset: .5, easing: 'ease-out' }, { transform: `translateX(${x1}rem) rotateY(0deg)` }], ease(300, 'linear')); to(f, 'transform', `scaleX(${+on})`, ease(240, 'ease-in-out'), 30); },
      expand(s, inner, on, h, c) { to(s, 'height', (on ? h : 0) + 'px', ease(on ? 260 : 190)); to(c, 'transform', `rotateX(${on ? 180 : 0}deg)`, ease(240, 'ease-in-out')); an(inner, on ? [{ transform: 'perspective(260rem) rotateX(-92deg)' }, { transform: 'perspective(260rem) rotateX(0deg)' }] : [{ transform: 'perspective(260rem) rotateX(0deg)' }, { transform: 'perspective(260rem) rotateX(-80deg)' }], on ? spring(230, 17) : ease(180, 'ease-in')); },
      tab(o, n, d, move) { move(ease(280, 'cubic-bezier(.5,0,.2,1)')); const flat = { transform: 'perspective(900rem) rotateY(0deg)', filter: 'brightness(1)', opacity: 1 }, up = { transform: 'perspective(900rem) rotateY(-94deg)', filter: 'brightness(.35)', opacity: 0 };
        if (d > 0) { o.style.zIndex = 3; an(o, [flat, { opacity: 1, offset: .85 }, up], ease(340, 'cubic-bezier(.45,0,.75,.6)'), 0, 'both'); an(n, [{ filter: 'brightness(.4)', opacity: 0 }, { opacity: 1, offset: .3 }, { filter: 'brightness(1)', opacity: 1 }], ease(340, 'ease-in')); }
        else { n.style.zIndex = 3; an(n, [up, { opacity: 1, offset: .15 }, flat], ease(360, 'cubic-bezier(.2,.5,.3,1)')); an(o, [{ filter: 'brightness(1)', opacity: 1 }, { filter: 'brightness(.35)', opacity: 0 }], ease(260, 'ease-out'), 0, 'both'); } },
      async count(a, b, dead) { const c = changed(a, b); await Promise.all(c.map(async (x, i) => { x.n.textContent = x.from; await wait(i * 30); for (let k = 2; k >= 0; k--) { if (dead()) return; const off = an(x.n, [{ transform: 'perspective(60rem) rotateX(0deg)' }, { transform: 'perspective(60rem) rotateX(-90deg)' }], ease(45, 'ease-in'), 0, 'both'); await done(off); x.n.textContent = (+x.to + 10 - k) % 10; off.cancel(); await done(an(x.n, [{ transform: 'perspective(60rem) rotateX(90deg)', color: '#fff' }, { transform: 'perspective(60rem) rotateX(0deg)', color: '#ffb547' }], ease(k ? 50 : 120, 'ease-out'))); } })); } },

    // Hades and Guild Wars 2: layers travel one way at different speeds and settle on each other.
    { name: 'Slide', why: 'Glides in, settles in layers',
      open: () => done(an(panel, [{ transform: 'translateX(-150rem)', opacity: 0 }, { opacity: 1, offset: .25 }, { transform: 'translateX(0)', opacity: 1 }], spring(210, 24)), parts().map((n, i) => an(n, [{ transform: 'translateX(-210rem) skewX(9deg)', opacity: 0 }, { opacity: 1, offset: .3 }, { transform: 'translateX(0) skewX(0deg)', opacity: 1 }], spring(230, 22.5), 20 + i * 22))),
      close: () => done(parts().map((n, i) => an(n, [{ transform: 'translateX(0) skewX(0deg)', opacity: 1 }, { transform: 'translateX(130rem) skewX(-9deg)', opacity: 0 }], ease(170, inn), i * 13, 'both')), an(panel, [{ transform: 'translateX(0)', opacity: 1 }, { transform: 'translateX(110rem)', opacity: 0 }], ease(180, inn), 60, 'both')),
      hover(n, on, quiet) { to(n, 'transform', `translateX(${on ? (quiet ? 4 : 3) : 0}rem)`, spring(420, 27)); n.querySelector('.swp')?.remove(); if (!on) return; const s = el('i', 'swp'); s.style.cssText = 'position:absolute;inset:1rem;pointer-events:none;background:#ffffff1f'; n.append(s); an(s, [{ clipPath: 'polygon(-30% 0,-10% 0,-20% 100%,-40% 100%)' }, { clipPath: 'polygon(110% 0,140% 0,130% 100%,100% 100%)' }], ease(380, 'cubic-bezier(.3,0,.3,1)')).finished.catch(() => {}).finally(() => s.remove()); },
      press(n, on, h) { to(n, 'transform', `translateX(${on ? 7 : h ? 3 : 0}rem)`, on ? ease(70) : spring(420, 20)); },
      toggle(f, k, on, d) { to(k, 'transform', `translateX(${on ? d : 0}rem)`, spring(330, 27)); to(f, 'transform', `scaleX(${+on})`, spring(260, 33)); },
      expand(s, inner, on, h, c) { to(s, 'height', (on ? h : 0) + 'px', spring(330, 34)); to(c, 'transform', `rotate(${on ? 180 : 0}deg)`, spring(420, 24)); if (on) [...inner.children].forEach((r, i) => an(r, [{ transform: 'translateX(-40rem)', opacity: 0 }, { opacity: 1, offset: .4 }, { transform: 'translateX(0)', opacity: 1 }], spring(260, 25), 50 + i * 45)); },
      tab(o, n, d, move) { move(spring(260, 26)); body.style.clipPath = 'inset(-2rem -5rem)'; const id = ++busy; [...o.children].forEach((r, k) => an(r, [{ transform: 'translateX(0)' }, { transform: `translateX(${-244 * d}rem)` }], spring(250, 29), k * 22, 'both')); [...n.children].forEach((r, k) => an(r, [{ transform: `translateX(${244 * d}rem)` }, { transform: 'translateX(0)' }], spring(250, 26), k * 22)); wait(740).then(() => { if (id === busy) body.style.clipPath = ''; }); },
      async count(a, b) { const c = changed(a, b); num.classList.add('clip'); await done(c.map((x, i) => { const s = +x.from || 0, n = (+x.to - s + 10) % 10 || 10, strip = el('span', ''); strip.style.cssText = 'display:block;line-height:14rem'; strip.append(...Array.from({ length: n + 1 }, (_, j) => { const e = el('span', '', String((s + j) % 10)); e.style.display = 'block'; return e; })); x.n.textContent = ''; x.n.append(strip); return an(strip, [{ transform: 'translateY(0)' }, { transform: `translateY(${-14 * n}rem)` }], spring(120, 21), (c.length - 1 - i) * 45, 'both'); })); } }];

  /* ---------- page controls ---------- */
  const left = document.querySelector('.side'), right = document.querySelector('.side.r');
  function clear() {
    for (const n of [hold, menu, panel, shade, flash, ...parts()]) { n.getAnimations().forEach(a => a.cancel()); n.style.transformOrigin = ''; }
    panel.style.opacity = body.style.clipPath = ''; menu.querySelectorAll('.tile,.dust,.swp').forEach(n => n.remove()); [...body.children].forEach(l => l !== cur && l.remove());
    for (const n of [sell, back, ...rows()]) { n._a = {}; n.style.transform = ''; }
  }
  async function toggleMenu(v) {
    const id = ++busy; open = v; openBtn.lastChild.textContent = v ? 'Close menu' : 'Open menu'; clear();
    if (v) { menu.classList.remove('off'); await P.open(); return; }
    await P.close(); if (id !== busy) return; menu.classList.add('off'); clear();
  }
  const picks = KINDS.map((k, i) => button('', '', () => choose(i), el('b', '', k.name), el('span', '', k.why)));
  function choose(i, quiet) { if (!quiet) touring = 0; P = KINDS[i]; picks.forEach((b, k) => b.classList.toggle('on', k === i)); if (!quiet) toggleMenu(true); }
  const tourBtn = button('', 'Play all six', tour, icon('play')), openBtn = button('hero', 'Close menu', () => { touring = 0; toggleMenu(!open); });
  async function poke(n) { P.hover(n, true); await wait(260); P.press(n, true); await wait(110); P.press(n, false, true); await wait(200); P.hover(n, false); }
  async function tour() {
    if (touring) { touring = 0; return; } const id = touring = performance.now(); tourBtn.classList.add('on');
    const go = async (f, ms) => { if (touring !== id) return; f(); await wait(ms); };
    for (let i = 0; i < 6 && touring === id; i++) { choose(i, true); clear();
      await go(() => toggleMenu(true), 1050); await go(() => poke(sell), 650); await go(() => sell.click(), 950); await go(() => cur.querySelector('.top').click(), 620); await go(() => rows()[2].querySelector('.sw').click(), 520); await go(() => setTab((tab + 1) % 3), 900); await go(() => toggleMenu(false), 560); }
    if (touring === id) { touring = 0; toggleMenu(true); } tourBtn.classList.remove('on');
  }
  const RATES = [['Full', 1], ['Half', .5], ['Slow', .2]], speeds = RATES.map(([t, v]) => button('', t, () => { speed = v; speeds.forEach((b, i) => b.classList.toggle('on', RATES[i][1] === v)); document.getAnimations().forEach(a => { a.playbackRate = v; }); }));
  left.append(...picks); right.append(openBtn, tourBtn, el('div', 'spd', ...speeds), el('p', '', 'Hover and press the buttons. Flip a switch. Open the first row. Change tabs. Sell crops to count the purse.'));
  addEventListener('keydown', e => { if (e.key >= 1 && e.key <= 6) choose(e.key - 1); else if (e.key === ' ' && document.activeElement === document.body) { e.preventDefault(); toggleMenu(!open); } });
  R8.onScale(() => rows().forEach(r => { const s = r.querySelector('.sub'); if (r.open) s.style.height = s.firstChild.offsetHeight + 'px'; }));
  cells(fmt(purse)); choose(+(q.get('p') || 0), true); (speeds[RATES.findIndex(r => r[1] === speed)] || speeds[0]).classList.add('on'); toggleMenu(true);
  window.R8Motion = { KINDS, choose, toggleMenu, count, setTab }; document.body.dataset.ready = 1;
})();
