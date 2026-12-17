{
  document.documentElement.classList.remove('no-js');

  const icon = d => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">${d}</svg>`;
  const I = {
    hud: icon('<rect x="3" y="4" width="18" height="16" rx="3"/><path d="M7 9h6M7 13h10"/>'),
    coin: icon('<circle cx="12" cy="12" r="8"/><path d="M12 8v8M9.5 10h4a1.5 1.5 0 0 1 0 3h-3a1.5 1.5 0 0 0 0 3h4"/>'),
    sword: icon('<path d="M14 4h6v6L9 21l-6-6z"/><path d="M5 13l6 6"/>'),
    gate: icon('<path d="M4 21V9l8-5 8 5v12"/><path d="M9 21v-6h6v6"/>'),
    hook: icon('<path d="M12 3v10a4 4 0 1 1-4-4"/>'),
    leaf: icon('<path d="M5 19c0-8 6-14 15-14 0 9-6 15-14 15"/><path d="M5 19l7-7"/>'),
    pick: icon('<path d="M4 8c5-4 11-4 16 0"/><path d="M12 6v15"/>'),
    bolt: icon('<path d="M13 3L5 14h6l-1 7 8-11h-6z"/>'),
  };

  const areas = [
    ['hud', 'Everyday HUD', 'Event and mayor timers, coin and skill rates, a calculator in chat and signs, and commands that autocomplete by what you mean.'],
    ['coin', 'Items and prices', 'Prices on every item, protection from selling to an NPC by mistake, outbid alerts, and previews of your backpacks and sacks.'],
    ['sword', 'Combat and slayer', 'Kills left, spawn warnings, the RNG meter, profit per boss, miniboss highlights and ability cooldowns.'],
    ['gate', 'Dungeons', 'Live score, splits, Spirit Leap selector, door keys, Mimic and Prince callouts, and puzzle helpers.'],
    ['hook', 'Fishing', 'Bite alerts, rare sea creature calls, trophy fish collection, bait and profit per hour.'],
    ['leaf', 'Garden and farming', 'Visitor offer value, pest plot markers, crop milestones, speed and angle advice for your farm.'],
    ['pick', 'Mining', 'Heart of the Mountain perks and costs, commission routes, Glacite cold, corpse profit and the Metal Detector.'],
    ['bolt', 'Performance', 'Frame savings that know SkyBlock: crowded fishing spots, damage numbers and busy hubs render lighter.'],
  ];
  document.getElementById('areas').innerHTML = areas.map(([k, h, p]) =>
    `<article class="area reveal"><div class="ic">${I[k]}</div><h3>${h}</h3><p>${p}</p></article>`).join('')
    + `<article class="area reveal"><div class="ic">${icon('<path d="M12 5v14M5 12h14"/>')}</div><h3>And the rest</h3><p>The Rift, Kuudra, Diana, foraging and the Crimson Isle, with more every week.</p></article>`;

  const mods = [['Skyblock Ultimate', 'Mod', 1], ['Fabric API', 'Required', 1], ['Sodium', 'Performance', 1], ['Lithium', 'Performance', 1], ['Iris', 'Shaders', 0]];
  document.getElementById('mods').innerHTML = mods.map(([n, t, on]) =>
    `<div><span>${n} <small>${t}</small></span><span class="switch${on ? '' : ' off'}"></span></div>`).join('');

  // y = yes, p = partly, n = no
  const rows = [
    ['Free and open source', ['y', 'Yes'], ['y', 'Yes'], ['n', 'No']],
    ['Turn any value into your own widget or alert', ['y', 'Yes'], ['p', 'Fixed widgets with options'], ['n', 'Not for SkyBlock']],
    ['Text fixes without waiting for an update', ['y', 'Signed live data'], ['p', 'Some'], ['n', 'No']],
    ['One look across HUD, chat, menus and tooltips', ['y', 'Three looks to pick from'], ['p', 'Per feature'], ['p', 'Client menus only']],
    ['Performance that knows SkyBlock', ['y', 'Yes'], ['p', 'A few options'], ['p', 'General FPS only']],
    ['Ads or a store in the launcher', ['y', 'None'], ['n', 'No launcher'], ['n', 'Yes']],
    ['Performance mods unmodified', ['y', 'From their authors'], ['n', 'No launcher'], ['p', 'Not always']],
    ['Years on the live server', ['n', 'Not yet, beta soon'], ['y', 'Yes'], ['y', 'Yes']],
  ];
  document.getElementById('rows').innerHTML = rows.map(([q, ...c]) =>
    `<tr><td>${q}</td>${c.map(([k, t], i) => `<td${i ? '' : ' class="us"'}><span class="${k}">${t}</span></td>`).join('')}</tr>`).join('');

  const faqs = [
    ['Is it allowed on Hypixel?', 'Hypixel allows mods that change what you see and don\'t play for you. Skyblock Ultimate is built to that line: no automation, nothing clicked or sent for you. Any third-party mod is still used at your own risk, and Hypixel has the final word.'],
    ['Does it cost anything?', 'The mod is free, for good. Later, our launcher may offer optional extras, such as shared cosmetics, to fund development. Nothing the popular free mods offer will ever be paid.'],
    ['Do I need your launcher?', 'No. The mod is a normal Fabric mod for Minecraft 26.4: use Prism, the Modrinth App, the official launcher or ours.'],
    ['Does it work with my other mods?', 'It\'s made to sit beside performance mods like Sodium. While you switch over you can keep another SkyBlock mod installed; turn off the features that overlap.'],
    ['Is it open source?', 'Yes. The mod and the launcher are both LGPL-3.0-or-later. Read every line on GitHub.'],
    ['When is the beta?', 'Soon. Watch the GitHub repository and you\'ll hear the moment it opens.'],
  ];
  document.getElementById('faqs').innerHTML = faqs.map(([q, a]) => `<details><summary>${q}</summary><p>${a}</p></details>`).join('');

  const seen = new IntersectionObserver(es => es.forEach(e => {
    if (e.isIntersecting) { e.target.classList.add('in'); seen.unobserve(e.target); }
  }), { rootMargin: '0px 0px -8% 0px' });
  document.querySelectorAll('.reveal').forEach(el => seen.observe(el));
}
