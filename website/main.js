{
  document.documentElement.classList.remove('no-js');

  const areas = [
    ['Everyday', 'Event timers, profit per hour, calm chat with tabs.'],
    ['Items', 'Prices, sale protection, storage previews.'],
    ['Combat', 'Slayer kills left, RNG meter, boss timers.'],
    ['Dungeons', 'Score, splits, puzzle and terminal helpers.'],
    ['Fishing', 'Bite alerts, rare sea creatures, trophy fish.'],
    ['Garden', 'Visitors, pests, milestones, speed and angles.'],
    ['Mining', 'HotM, commissions, Glacite, corpse profit.'],
    ['And more', 'Rift, Kuudra, Diana, foraging, Crimson Isle.'],
  ];
  document.getElementById('areas').innerHTML = areas.map(([h, p]) =>
    `<div class="area sf"><h3>${h}</h3><p>${p}</p></div>`).join('');

  // y = yes, p = partly, n = no
  const rows = [
    ['Free, open-source mod', ['y', 'Yes'], ['y', 'Yes'], ['n', 'No']],
    ['Restyle every screen', ['y', 'Font, colours, panels, layout'], ['p', 'Per feature'], ['p', 'Client menus only']],
    ['Your own widgets and alerts', ['y', 'From any value'], ['p', 'Fixed widgets'], ['n', 'Not for SkyBlock']],
    ['Fixes without an update', ['y', 'Signed live data'], ['p', 'Some'], ['n', 'No']],
    ['Launcher ads', ['y', 'None'], ['n', 'No launcher'], ['n', 'Yes']],
  ];
  document.getElementById('rows').innerHTML = rows.map(([q, ...c]) =>
    `<tr><td>${q}</td>${c.map(([k, t], i) => `<td${i ? '' : ' class="us"'}><span class="${k}">${t}</span></td>`).join('')}</tr>`).join('');

  const faqs = [
    ['Is it allowed on Hypixel?', 'It\'s built to Hypixel\'s rules: no automation, nothing done for you. Any third-party mod is still at your own risk.'],
    ['Do I need the client?', 'No. The mod is free and works in any Fabric launcher. The client adds our launcher, progression and social features.'],
    ['What do I get for $10?', 'The client on one Minecraft account, the full mod pack and starter cosmetics. Prices are set at launch.'],
    ['Does it work with my other mods?', 'Yes, including Sodium. Running another SkyBlock mod too? Turn off what overlaps.'],
    ['How much can I change?', 'Nearly everything: font, colours, menus, scoreboard, chat, bars and where every widget sits. Start from a preset and change what you like.'],
    ['Is it open source?', 'The mod and the launcher are, under LGPL-3.0-or-later.'],
    ['When is the beta?', 'Soon. Downloads open here when it starts.'],
  ];
  document.getElementById('faqs').innerHTML = faqs.map(([q, a]) => `<details class="sf"><summary>${q}</summary><p>${a}</p></details>`).join('');

  // Looks: wipe from one look to the next, on a timer until someone picks one.
  const imgs = [...document.querySelectorAll('#stage img')];
  const tabs = [...document.querySelectorAll('.tabs [data-look]')];
  const meter = document.getElementById('meter');
  const order = tabs.map(t => t.dataset.look);
  const still = matchMedia('(prefers-reduced-motion: reduce)').matches;
  let now = 'vanilla', auto = !still, t0 = performance.now();
  const show = look => {
    if (look === now) return;
    imgs.forEach(i => i.classList.toggle('was', i.dataset.look === now));
    imgs.forEach(i => i.classList.remove('on'));
    void imgs[0].offsetWidth;
    imgs.find(i => i.dataset.look === look).classList.add('on');
    tabs.forEach(t => { const on = t.dataset.look === look; t.classList.toggle('on', on); t.setAttribute('aria-selected', on); });
    now = look; t0 = performance.now();
  };
  tabs.forEach(t => t.addEventListener('click', () => { auto = false; meter.style.width = '0'; show(t.dataset.look); }));
  const tick = ts => {
    if (auto) {
      const f = Math.min(1, (ts - t0) / 3200);
      meter.style.width = (f * 100) + '%';
      if (f >= 1) show(order[(order.indexOf(now) + 1) % order.length]);
    }
    requestAnimationFrame(tick);
  };
  requestAnimationFrame(tick);

  // Make it yours: the sketch screen follows the chosen options; a cursor tours them until someone clicks.
  const screen = document.getElementById('screen');
  const box = document.getElementById('controls');
  const parts = [
    ['font', 'Font', [['oxanium', 'Oxanium'], ['grotesk', 'Grotesk'], ['chakra', 'Chakra'], ['tektur', 'Tektur'], ['zilla', 'Slab']]],
    ['accent', 'Colour', [['indigo', 'Indigo'], ['blue', 'Blue'], ['violet', 'Violet'], ['teal', 'Teal']]],
    ['panel', 'Panels', [['blocky', 'Blocky'], ['glass', 'Glass'], ['flat', 'Flat']]],
    ['board', 'Scoreboard', [['full', 'Full'], ['compact', 'Compact'], ['minimal', 'Minimal']]],
    ['bars', 'Health and mana', [['bold', 'Bold'], ['slim', 'Slim'], ['numbers', 'Numbers']]],
    ['layout', 'Layout', [['classic', 'Classic'], ['centred', 'Centred'], ['corner', 'Corners']]],
  ];
  box.innerHTML = parts.map(([k, h, os]) => `<div class="row" data-part="${k}"><h4>${h}</h4><div class="opts">${
    os.map(([v, l]) => `<button class="bt${screen.dataset[k] === v ? ' on' : ''}" data-v="${v}" aria-pressed="${screen.dataset[k] === v}">${l}</button>`).join('')}</div></div>`).join('');
  const pick = (k, v) => {
    screen.dataset[k] = v;
    box.querySelectorAll(`[data-part="${k}"] .bt`).forEach(b => { const on = b.dataset.v === v; b.classList.toggle('on', on); b.setAttribute('aria-pressed', on); });
  };
  const cursor = document.getElementById('cursor');
  const builder = document.getElementById('builder');
  let touring = !still, step = 0, timer = 0, visible = false;
  const stopTour = () => { touring = false; clearTimeout(timer); cursor.classList.remove('show'); box.classList.remove('touring'); };
  box.addEventListener('click', e => {
    const b = e.target.closest('.bt'); if (!b) return;
    stopTour(); pick(b.closest('.row').dataset.part, b.dataset.v);
  });
  const tour = [
    ['font', 'chakra'], ['accent', 'blue'], ['panel', 'glass'], ['layout', 'centred'], ['board', 'compact'], ['bars', 'slim'],
    ['font', 'zilla'], ['accent', 'violet'], ['panel', 'flat'], ['layout', 'corner'], ['board', 'minimal'], ['bars', 'numbers'],
    ['font', 'tektur'], ['accent', 'teal'], ['panel', 'blocky'], ['layout', 'classic'], ['board', 'full'], ['bars', 'bold'],
    ['font', 'oxanium'], ['accent', 'indigo'],
  ];
  const go = () => {
    if (!touring || !visible) return;
    const [k, v] = tour[step++ % tour.length];
    const row = box.querySelector(`[data-part="${k}"]`), b = row.querySelector(`[data-v="${v}"]`);
    box.classList.add('touring'); box.querySelectorAll('.row').forEach(r => r.classList.toggle('now', r === row));
    const r = b.getBoundingClientRect(), o = builder.getBoundingClientRect();
    cursor.style.transform = `translate(${r.left - o.left + r.width * .62}px,${r.top - o.top + r.height * .55}px)`;
    cursor.classList.add('show');
    timer = setTimeout(() => {
      if (!touring) return;
      cursor.classList.add('click'); b.classList.add('press');
      setTimeout(() => { cursor.classList.remove('click'); b.classList.remove('press'); }, 140);
      pick(k, v);
      timer = setTimeout(go, 1150);
    }, 750);
  };
  new IntersectionObserver(([e]) => {
    const was = visible; visible = e.isIntersecting;
    if (visible && !was && touring) { clearTimeout(timer); timer = setTimeout(go, 500); }
  }, { threshold: .35 }).observe(builder);

  const seen = new IntersectionObserver(es => es.forEach(e => {
    if (e.isIntersecting) { e.target.classList.add('in'); seen.unobserve(e.target); }
  }), { rootMargin: '0px 0px -8% 0px' });
  document.querySelectorAll('.reveal').forEach(el => seen.observe(el));
}
