'use strict';
/* Picks, map and copying. Works without the 3D view. */
const Page = (() => {
  const $ = id => document.getElementById(id);
  const LIVE = [
    ['trail', 'Trail', ['Off', 'Dots', 'Line'], 1],
    ['goal', 'Marker on the soul', ['Off', 'Marker', 'Beam'], 1],
    ['lead', 'How far ahead', ['Close', 'Normal', 'Next corner'], 1],
    ['clear', 'See-through', ['A little', 'Half', 'A lot'], 1],
    ['card', 'HUD card', ['Off', 'One line', 'Badge'], 2]];
  const ASK = [
    ['free', 'What does the free mod get?', 'SkyHanni already draws a fast route line to every soul for free, and you decided that anything free mods offer stays free.', ['Markers and a route line; the spirit is client only', 'Markers only', 'Nothing until the client is out'], 0],
    ['record', 'Who records the Hub road?', 'Someone walks it once with our recorder on, about 81 short stretches. It can be done in parts.', ['Lucas, on video', 'Marc', 'Split it by area'], 0]];
  const all = [...LIVE.map(q => [q[0], q[1], q[2], q[3]]), ...ASK.map(q => [q[0], q[1], q[3], q[4]])];
  const KEY = 'sbu-ghost-guide-v1'; let saved = {}; try { saved = JSON.parse(localStorage.getItem(KEY)) || {}; } catch (e) { /* private window */ }
  const val = Object.fromEntries(all.map(([k, , o, r]) => [k, Number.isInteger(saved[k]) && o[saved[k]] ? saved[k] : r]));
  const keep = () => { try { localStorage.setItem(KEY, JSON.stringify({ ...val, note: $('note').value })); } catch (e) { /* private window */ } };
  const btns = (k, o, r) => o.map((t, i) => `<button class="blk" data-k="${k}" data-i="${i}" ${i === r ? 'data-rec title="Recommended"' : ''} aria-pressed="${val[k] === i}">${t}</button>`).join('');
  $('opts').innerHTML = LIVE.map(([k, t, o, r]) => `<fieldset><legend>${t}</legend><div class="seg">${btns(k, o, r)}</div></fieldset>`).join('') + '<div class="key">Recommended</div>';
  $('ask').innerHTML = ASK.map(([k, t, s, o, r]) => `<div><h3>${t}</h3><p>${s}</p><div class="big">${btns(k, o, r)}</div></div>`).join('');
  $('note').value = typeof saved.note === 'string' ? saved.note : ''; $('note').addEventListener('input', keep);
  let changed = () => {};
  document.addEventListener('click', e => { const b = e.target.closest('[data-k]'); if (!b) return; const k = b.dataset.k; val[k] = +b.dataset.i; document.querySelectorAll(`[data-k=${k}]`).forEach(x => x.setAttribute('aria-pressed', x === b)); keep(); changed(k); });
  $('copy').addEventListener('click', async () => {
    const note = $('note').value.trim(), t = 'Ghost guide picks\n' + all.map(([k, n, o, r]) => `- ${n.replace('?', '')}: ${o[val[k]]}${val[k] === r ? '' : ' (not the recommended one)'}`).join('\n') + (note ? `\n- Note: ${note}` : '');
    try { await navigator.clipboard.writeText(t); $('copied').textContent = 'Copied. Paste it in the project chat.'; $('out').style.display = 'none'; }
    catch (e) { $('out').style.display = 'block'; $('out').value = t; $('out').select(); $('copied').textContent = 'Copy the text below.'; }
  });

  // --- the map: seen from above, north up
  const by = Object.fromEntries(HUB.souls.map(s => [s[0], s])), NAME = { ours: 'Our order', nearest: 'Always the nearest', list: 'Wiki list order' }, long = HUB.orders.list.blocks;
  let shown = 'ours', chosen = null;
  $('rows').innerHTML = Object.keys(NAME).map(k => `<button class="blk" data-o="${k}"><span>${NAME[k]}</span><b>${HUB.orders[k].blocks.toLocaleString('en-US')} blocks</b><i style="--w:${HUB.orders[k].blocks / long * 100}%"></i></button>`).join('');
  const AREAS = [['Village', 28, -14], ['Mining District', 14, -176], ['Graveyard', -142, -172], ['Farm', 112, -150], ['Fishing', 158, -48], ['Forest', -176, -72], ['Ruins', -238, 24], ['Mountain', -34, 20], ['Wizard Tower', 20, 114], ['Wilderness', 128, 186], ['Colosseum', 196, 96]];
  function draw() {
    const o = HUB.orders[shown].order, s0 = HUB.start, line = [[s0[0], s0[2]], ...o.map(n => [by[n][1], by[n][3]])].map(p => p.join()).join(' ');
    $('map').innerHTML = `<svg viewBox="-282 -206 516 424" role="img" aria-label="The 81 Hub souls joined in the order shown"><polyline points="${line}" fill="none" stroke="#7c74ff" stroke-width="1.8" stroke-linejoin="round" opacity=".85"/>`
      + `<rect x="${s0[0] - 5}" y="${s0[2] - 5}" width="10" height="10" fill="#4fd6a8" stroke="#060714" stroke-width="1.5"/>`
      + HUB.souls.map(([n, x, y, z]) => `<rect class="s" data-s="${n}" x="${x - 3.2}" y="${z - 3.2}" width="6.4" height="6.4" fill="${n === chosen ? '#ffc870' : `hsl(${236 - (y - 41) / 153 * 40} 90% ${62 + (y - 41) / 153 * 28}%)`}" stroke="#060714" stroke-width="1.2"/>`).join('')
      + AREAS.map(([t, x, z]) => `<text x="${x}" y="${z}" text-anchor="middle" pointer-events="none">${t}</text>`).join('') + `<text x="${s0[0]}" y="${s0[2] - 9}" text-anchor="middle" style="fill:#4fd6a8">Start</text></svg>`;
    document.querySelectorAll('[data-o]').forEach(b => b.setAttribute('aria-pressed', b.dataset.o === shown));
    if (chosen) { const s = by[chosen]; $('pick').textContent = `Soul ${chosen}, stop ${o.indexOf(chosen) + 1} of 81. ${s[4]}. At ${s[1]} ${s[2]} ${s[3]}.`; }
  }
  $('rows').addEventListener('click', e => { const b = e.target.closest('[data-o]'); if (b) { shown = b.dataset.o; draw(); } });
  $('map').addEventListener('click', e => { // the nearest soul, so fingers can hit them
    const v = $('map').firstChild, r = v.getBoundingClientRect(), x = -282 + (e.clientX - r.left) / r.width * 516, z = -206 + (e.clientY - r.top) / r.height * 424;
    const s = HUB.souls.reduce((a, b) => Math.hypot(a[1] - x, a[3] - z) < Math.hypot(b[1] - x, b[3] - z) ? a : b); if (Math.hypot(s[1] - x, s[3] - z) < 24) { chosen = s[0]; draw(); } });
  draw();
  return { val, on: f => { changed = f; } };
})();
