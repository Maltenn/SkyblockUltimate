// Skyblock Ultimate website. Every part checks that its elements exist, so any page may include this file.
{
  document.documentElement.classList.remove('no-js');
  const $ = id => document.getElementById(id);
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;

  // Header menu (phones): the button toggles the nav; Escape or a link closes it.
  const menuBt = document.querySelector('.menu-bt');
  const nav = menuBt && $(menuBt.getAttribute('aria-controls'));
  if (menuBt && nav) {
    const header = menuBt.closest('header');
    menuBt.hidden = false;
    const set = open => {
      menuBt.setAttribute('aria-expanded', open);
      header.classList.toggle('open', open);
    };
    menuBt.addEventListener('click', () => set(menuBt.getAttribute('aria-expanded') !== 'true'));
    nav.addEventListener('click', e => { if (e.target.closest('a')) set(false); });
    document.addEventListener('keydown', e => {
      if (e.key === 'Escape' && header.classList.contains('open')) { set(false); menuBt.focus(); }
    });
    document.addEventListener('click', e => { if (!header.contains(e.target)) set(false); });
    matchMedia('(min-width: 861px)').addEventListener('change', e => { if (e.matches) set(false); });
  }

  // Arrow keys move between buttons in a group (roving tabindex). Returns nothing; calls pick(button).
  const rove = (items, pick, vertical) => items.forEach((b, i) => b.addEventListener('keydown', e => {
    const next = { ArrowRight: 1, ArrowLeft: -1, Home: -i, End: items.length - 1 - i };
    if (vertical) { next.ArrowDown = 1; next.ArrowUp = -1; }
    if (!(e.key in next)) return;
    e.preventDefault();
    const t = items[(i + next[e.key] + items.length) % items.length];
    t.focus(); pick(t);
  }));
  const hoverOrFocus = (el, on) => {
    el.addEventListener('pointerenter', () => on(true));
    el.addEventListener('pointerleave', () => on(el.contains(document.activeElement)));
    el.addEventListener('focusin', () => on(true));
    el.addEventListener('focusout', e => on(el.contains(e.relatedTarget) || el.matches(':hover')));
  };

  // Presets: wipe from one to the next on a timer until someone picks one; pauses on hover or focus.
  const stage = $('stage');
  const tabs = [...document.querySelectorAll('.tabs [data-look]')];
  const meter = $('meter');
  if (stage && tabs.length && meter) {
    const imgs = [...stage.querySelectorAll('img')];
    const order = tabs.map(t => t.dataset.look);
    let now = order[0], auto = !still, held = false, t0 = performance.now(), heldAt = 0;
    imgs.forEach(i => i.setAttribute('aria-hidden', i.dataset.look !== now));
    const show = look => {
      if (look === now) return;
      imgs.forEach(i => i.classList.toggle('was', i.dataset.look === now));
      imgs.forEach(i => i.classList.remove('on'));
      void stage.offsetWidth;
      const img = imgs.find(i => i.dataset.look === look);
      if (img) img.classList.add('on');
      imgs.forEach(i => i.setAttribute('aria-hidden', i.dataset.look !== look));
      tabs.forEach(t => {
        const on = t.dataset.look === look;
        t.classList.toggle('on', on); t.setAttribute('aria-selected', on); t.tabIndex = on ? 0 : -1;
      });
      const tab = tabs.find(t => t.dataset.look === look);
      if (tab) stage.setAttribute('aria-labelledby', tab.id);
      now = look; t0 = performance.now();
    };
    const choose = t => { auto = false; meter.style.width = '0'; show(t.dataset.look); };
    tabs.forEach(t => t.addEventListener('click', () => choose(t)));
    rove(tabs, choose, true);
    const looks = stage.closest('.looks') || stage;
    hoverOrFocus(looks, on => {
      if (on && !held) heldAt = performance.now();
      if (!on && held) t0 += performance.now() - heldAt;
      held = on;
    });
    const tick = ts => {
      if (auto && !held && !document.hidden) {
        const f = Math.min(1, Math.max(0, (ts - t0) / 3200));
        meter.style.width = (f * 100) + '%';
        if (f >= 1) show(order[(order.indexOf(now) + 1) % order.length]);
      }
      if (auto) requestAnimationFrame(tick);
    };
    if (auto) requestAnimationFrame(tick);
  }

  // Make it yours: the sketch screen follows the chosen options; a cursor tours them until someone picks one.
  const screen = $('screen'), box = $('controls'), cursor = $('cursor'), builder = $('builder');
  if (screen && box) {
    const parts = [
      ['font', 'Font', [['oxanium', 'Oxanium'], ['grotesk', 'Grotesk'], ['chakra', 'Chakra'], ['tektur', 'Tektur'], ['zilla', 'Slab']]],
      ['accent', 'Colour', [['indigo', 'Indigo'], ['blue', 'Blue'], ['violet', 'Violet'], ['teal', 'Teal']]],
      ['panel', 'Panels', [['blocky', 'Blocky'], ['glass', 'Glass'], ['flat', 'Flat']]],
      ['board', 'Scoreboard', [['full', 'Full'], ['compact', 'Compact'], ['minimal', 'Minimal']]],
      ['bars', 'Health and mana', [['bold', 'Bold'], ['slim', 'Slim'], ['numbers', 'Numbers']]],
      ['layout', 'Layout', [['classic', 'Classic'], ['centred', 'Centred'], ['corner', 'Corners']]],
    ];
    box.innerHTML = parts.map(([k, h, os]) => `<div class="row" data-part="${k}"><h3 id="opt-${k}">${h}</h3><div class="opts" role="radiogroup" aria-labelledby="opt-${k}">${
      os.map(([v, l]) => { const on = screen.dataset[k] === v;
        return `<button type="button" class="bt${on ? ' on' : ''}" role="radio" data-v="${v}" aria-checked="${on}" tabindex="${on ? 0 : -1}">${l}</button>`; }).join('')}</div></div>`).join('');
    const pick = (k, v) => {
      screen.dataset[k] = v;
      box.querySelectorAll(`[data-part="${k}"] .bt`).forEach(b => {
        const on = b.dataset.v === v;
        b.classList.toggle('on', on); b.setAttribute('aria-checked', on); b.tabIndex = on ? 0 : -1;
      });
    };
    let touring = !still && !!cursor && !!builder, step = 0, timer = 0, visible = false, held = false;
    const stopTour = () => {
      touring = false; clearTimeout(timer);
      if (cursor) cursor.classList.remove('show');
      box.classList.remove('touring');
      box.querySelectorAll('.row.now').forEach(r => r.classList.remove('now'));
    };
    const choose = b => { stopTour(); pick(b.closest('.row').dataset.part, b.dataset.v); };
    box.addEventListener('click', e => { const b = e.target.closest('.bt'); if (b) choose(b); });
    box.querySelectorAll('.opts').forEach(g => rove([...g.querySelectorAll('.bt')], choose));
    if (touring) {
      const tour = [
        ['font', 'chakra'], ['accent', 'blue'], ['panel', 'glass'], ['layout', 'centred'], ['board', 'compact'], ['bars', 'slim'],
        ['font', 'zilla'], ['accent', 'violet'], ['panel', 'flat'], ['layout', 'corner'], ['board', 'minimal'], ['bars', 'numbers'],
        ['font', 'tektur'], ['accent', 'teal'], ['panel', 'blocky'], ['layout', 'classic'], ['board', 'full'], ['bars', 'bold'],
        ['font', 'oxanium'], ['accent', 'indigo'],
      ];
      const go = () => {
        if (!touring || !visible) return;
        if (held || document.hidden) { timer = setTimeout(go, 600); return; }
        const [k, v] = tour[step++ % tour.length];
        const row = box.querySelector(`[data-part="${k}"]`), b = row && row.querySelector(`[data-v="${v}"]`);
        if (!b) return;
        box.classList.add('touring'); box.querySelectorAll('.row').forEach(r => r.classList.toggle('now', r === row));
        // Bring a sideways-scrolling option row (phones) to the button without moving the page.
        const opts = b.parentElement;
        if (opts.scrollWidth > opts.clientWidth) opts.scrollTo({ left: b.offsetLeft - opts.clientWidth / 2 + b.offsetWidth / 2, behavior: 'smooth' });
        setTimeout(() => {
          if (!touring) return;
          const r = b.getBoundingClientRect(), o = builder.getBoundingClientRect();
          cursor.style.transform = `translate(${r.left - o.left + r.width * .62}px,${r.top - o.top + r.height * .55}px)`;
          cursor.classList.add('show');
        }, opts.scrollWidth > opts.clientWidth ? 250 : 0);
        timer = setTimeout(() => {
          if (!touring) return;
          if (held) { step--; timer = setTimeout(go, 600); return; }
          cursor.classList.add('click'); b.classList.add('press');
          setTimeout(() => { cursor.classList.remove('click'); b.classList.remove('press'); }, 140);
          pick(k, v);
          timer = setTimeout(go, 1150);
        }, 850);
      };
      hoverOrFocus(box, on => { held = on; if (cursor) cursor.classList.toggle('rest', on); });
      if ('IntersectionObserver' in window) {
        new IntersectionObserver(([e]) => {
          const was = visible; visible = e.isIntersecting;
          if (visible && !was && touring) { clearTimeout(timer); timer = setTimeout(go, 500); }
        }, { threshold: .35 }).observe(builder);
      }
    }
  }

  // Slide sections in as they come into view.
  const reveals = document.querySelectorAll('.reveal');
  if (!('IntersectionObserver' in window) || still) reveals.forEach(el => el.classList.add('in'));
  else {
    const seen = new IntersectionObserver(es => es.forEach(e => {
      if (e.isIntersecting) { e.target.classList.add('in'); seen.unobserve(e.target); }
    }), { rootMargin: '0px 0px -8% 0px' });
    reveals.forEach(el => seen.observe(el));
  }
}
