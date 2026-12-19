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
    ['Any value as your own widget or alert', ['y', 'Yes'], ['p', 'Fixed widgets'], ['n', 'Not for SkyBlock']],
    ['Text fixes without an update', ['y', 'Signed live data'], ['p', 'Some'], ['n', 'No']],
    ['One look across every screen', ['y', 'Three looks'], ['p', 'Per feature'], ['p', 'Client menus only']],
    ['Launcher ads', ['y', 'None'], ['n', 'No launcher'], ['n', 'Yes']],
    ['Years on the live server', ['n', 'Not yet, beta soon'], ['y', 'Yes'], ['y', 'Yes']],
  ];
  document.getElementById('rows').innerHTML = rows.map(([q, ...c]) =>
    `<tr><td>${q}</td>${c.map(([k, t], i) => `<td${i ? '' : ' class="us"'}><span class="${k}">${t}</span></td>`).join('')}</tr>`).join('');

  const faqs = [
    ['Is it allowed on Hypixel?', 'It\'s built to Hypixel\'s rules: no automation, nothing done for you. Any third-party mod is still at your own risk.'],
    ['Do I need the client?', 'No. The mod is free and works in any Fabric launcher. The client adds our launcher, progression and social features.'],
    ['What do I get for $10?', 'The client on one Minecraft account, the full mod pack and starter cosmetics. Prices are set at launch.'],
    ['Does it work with my other mods?', 'Yes, including Sodium. Running another SkyBlock mod too? Turn off what overlaps.'],
    ['Is it open source?', 'The mod and the launcher are, under LGPL-3.0-or-later.'],
    ['When is the beta?', 'Soon. Watch the repository on GitHub.'],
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

  const seen = new IntersectionObserver(es => es.forEach(e => {
    if (e.isIntersecting) { e.target.classList.add('in'); seen.unobserve(e.target); }
  }), { rootMargin: '0px 0px -8% 0px' });
  document.querySelectorAll('.reveal').forEach(el => seen.observe(el));
}
