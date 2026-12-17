/* Round 6 shared symbols (our own vector art): four coin studies, their bank stacks, and four
   SkyBlock level emblem studies. Used by r6-pause and r6-tooltips. Each call returns an SVG (or
   HTML) string with unique ids, so several copies can live on one page.

   What the round 5 coin got wrong (Marc: "does not like the coins"): a soft cartoon bevel, a
   glossy star and five gold tones that turn to mush below 20 px. Currency icons in praised game
   UIs (Destiny 2 Glimmer, FFXIV Gil, Genshin Mora, WoW gold) share four habits: a hard silhouette
   with a dark keyline, two or three value steps, one crisp emblem cut into the face, and one hard
   highlight instead of a glossy gradient. Every study below keeps to that. */
let uid = 0;
const gold = { key:'#2e1a04', rimHi:'#ffe9a8', rim:'#e9b44c', rimLo:'#a8661a', face:'#d9982f', faceHi:'#f6cf74', ink:'#7a4510' };

/* Isometric block (the SkyBlock island cube) centred at cx, cy with half-width w. */
function cube(cx, cy, w, tones, keyline) {
  const h = w * .58, d = w * 1.05;
  const T = `M${cx} ${cy - h - d / 2}L${cx + w} ${cy - d / 2}L${cx} ${cy + h - d / 2}L${cx - w} ${cy - d / 2}Z`;
  const L = `M${cx - w} ${cy - d / 2}L${cx} ${cy + h - d / 2}L${cx} ${cy + h + d / 2}L${cx - w} ${cy + d / 2}Z`;
  const R = `M${cx + w} ${cy - d / 2}L${cx} ${cy + h - d / 2}L${cx} ${cy + h + d / 2}L${cx + w} ${cy + d / 2}Z`;
  const k = keyline ? `<path d="${T}${L.replace('M', 'M')}${R}" fill="none" stroke="${keyline}" stroke-width=".7" stroke-linejoin="round"/>` : '';
  return `<path d="${T}" fill="${tones[0]}"/><path d="${L}" fill="${tones[1]}"/><path d="${R}" fill="${tones[2]}"/>${k}`;
}

/* A · Minted. Thick rim lit from the top, a recessed face, the island cube struck in relief. */
function coinA() {
  const k = 'ca' + (uid++);
  return `<svg viewBox="0 0 32 32" aria-hidden="true"><defs>
  <linearGradient id="${k}r" x2="0" y2="1"><stop offset="0" stop-color="${gold.rimHi}"/><stop offset=".5" stop-color="${gold.rim}"/><stop offset="1" stop-color="${gold.rimLo}"/></linearGradient>
  <linearGradient id="${k}f" x2="0" y2="1"><stop offset="0" stop-color="#c4842a"/><stop offset="1" stop-color="#efc061"/></linearGradient></defs>
  <circle cx="16" cy="16" r="15" fill="${gold.key}"/>
  <circle cx="16" cy="16" r="13.8" fill="url(#${k}r)"/>
  <circle cx="16" cy="16" r="10.4" fill="#8a4f12"/>
  <circle cx="16" cy="16.5" r="9.9" fill="url(#${k}f)"/>
  <g opacity=".45" transform="translate(.7 .9)">${cube(16, 16.6, 5.6, ['#6a3a08', '#6a3a08', '#6a3a08'])}</g>
  ${cube(16, 16.6, 5.6, ['#fff0c4', '#e2a540', '#a9651a'], '#5a3208')}
  <path d="M5.2 12.6A11.4 11.4 0 0 1 12.4 4.9" fill="none" stroke="#fffbe9" stroke-width="1.6" stroke-linecap="round"/>
</svg>`;
}

/* B · Edge. The coin at a three-quarter tilt, its reeded edge showing: reads as a real, heavy
   object (the Genshin and Destiny approach) without any glossy bevel. */
function coinB() {
  const k = 'cb' + (uid++);
  const reeds = Array.from({length:13}, (_, i) => { const x = 5.2 + i * 1.8; return `<line x1="${x}" y1="${18.6 + Math.sin((x - 4) / 24 * Math.PI) * 4.6}" x2="${x}" y2="${21.8 + Math.sin((x - 4) / 24 * Math.PI) * 4.6}"/>`; }).join('');
  return `<svg viewBox="0 0 32 32" aria-hidden="true"><defs>
  <linearGradient id="${k}e" x2="1" y2="0"><stop offset="0" stop-color="#8f5414"/><stop offset=".35" stop-color="#e8ae46"/><stop offset=".7" stop-color="#c07a22"/><stop offset="1" stop-color="#7a440e"/></linearGradient>
  <linearGradient id="${k}f" x2="0" y2="1"><stop offset="0" stop-color="${gold.faceHi}"/><stop offset="1" stop-color="${gold.face}"/></linearGradient></defs>
  <ellipse cx="16" cy="19.4" rx="14.2" ry="10.2" fill="${gold.key}"/>
  <path d="M3 15.2v4a13 9 0 0 0 26 0v-4z" fill="url(#${k}e)"/>
  <g stroke="#5e340a" stroke-opacity=".55" stroke-width=".55">${reeds}</g>
  <ellipse cx="16" cy="15.2" rx="13" ry="9" fill="${gold.rimHi}"/>
  <ellipse cx="16" cy="15.6" rx="12.2" ry="8.3" fill="url(#${k}f)"/>
  <ellipse cx="16" cy="15.8" rx="9.2" ry="6.1" fill="none" stroke="#a8661a" stroke-width=".9"/>
  <g transform="translate(0 15.8) scale(1 .7) translate(0 -15.8)">${cube(16, 15.8, 4.6, ['#fff0c4', '#e2a540', '#a9651a'], '#5a3208')}</g>
  <path d="M6.6 12.2a12 8 0 0 1 6.4-3.6" fill="none" stroke="#fffbe9" stroke-width="1.3" stroke-linecap="round"/>
</svg>`;
}

/* C · Mon. An octagonal coin with a square hole and a cut bevel lit from the top left: a
   silhouette no other currency on screen shares, readable as "money" from its shape alone. */
function coinC() {
  const k = 'cc' + (uid++);
  const oct = r => Array.from({length:8}, (_, i) => { const a = Math.PI / 8 + i * Math.PI / 4; return [16 + r * Math.cos(a), 16 + r * Math.sin(a)]; });
  const o = oct(14.4), n = oct(10.6);
  const shades = ['#c07a22', '#a8661a', '#b8741f', '#e7ad45', '#ffe9a8', '#ffdf8a', '#f2c060', '#d6952f'];
  const facets = o.map((p, i) => { const q = o[(i + 1) % 8], a = n[i], b = n[(i + 1) % 8];
    return `<polygon points="${p.join(',')} ${q.join(',')} ${b.join(',')} ${a.join(',')}" fill="${shades[i]}"/>`; }).join('');
  const poly = pts => pts.map(p => p.map(v => v.toFixed(2)).join(',')).join(' ');
  return `<svg viewBox="0 0 32 32" aria-hidden="true"><defs>
  <linearGradient id="${k}f" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${gold.faceHi}"/><stop offset="1" stop-color="${gold.face}"/></linearGradient></defs>
  <polygon points="${poly(oct(15.6))}" fill="${gold.key}"/>
  ${facets}
  <polygon points="${poly(n)}" fill="url(#${k}f)"/>
  <rect x="12.4" y="12.4" width="7.2" height="7.2" rx=".6" fill="${gold.key}"/>
  <path d="M12.4 19.6V12.4H19.6" fill="none" stroke="#7a4510" stroke-width="1.1"/>
  <path d="M19.6 12.9V19.6H12.9" fill="none" stroke="#fff0c4" stroke-width=".9" opacity=".85"/>
  <circle cx="16" cy="16" r="6.4" fill="none" stroke="#a8661a" stroke-width=".7" stroke-dasharray="1.1 1.4" opacity=".7"/>
</svg>`;
}

/* D · Sigil. Flat and UI-native: two gold values, a dark keyline, a fine engraved ring and a
   four-point spark cut out of the face. The cleanest at 16 px; the least "object". */
function coinD() {
  const k = 'cd' + (uid++);
  return `<svg viewBox="0 0 32 32" aria-hidden="true"><defs>
  <clipPath id="${k}t"><rect x="0" y="0" width="32" height="15"/></clipPath></defs>
  <circle cx="16" cy="16" r="15" fill="${gold.key}"/>
  <circle cx="16" cy="16" r="13.6" fill="${gold.rim}"/>
  <circle cx="16" cy="16" r="13.6" fill="#fff3c8" opacity=".28" clip-path="url(#${k}t)"/>
  <circle cx="16" cy="16" r="10.3" fill="none" stroke="${gold.ink}" stroke-width="1.1"/>
  <path d="M16 8.6 18 14 23.4 16 18 18 16 23.4 14 18 8.6 16 14 14Z" fill="${gold.ink}"/>
  <path d="M16 10.8 17.2 14.8 16 16 14.8 14.8Z" fill="#fff3c8" opacity=".9"/>
  <path d="M4.6 13.4A11.6 11.6 0 0 1 10.4 5.6" fill="none" stroke="#fffbe9" stroke-width="1.4" stroke-linecap="round" opacity=".9"/>
</svg>`;
}

/* Bank stacks: the chosen coin's language, three coins seen edge-on, in a short pile. */
function stackOf(style) {
  const k = 'st' + (uid++);
  const disc = (y, top) => `
    <ellipse cx="16" cy="${y + 2.4}" rx="13.2" ry="5.2" fill="${gold.key}"/>
    <path d="M3.4 ${y}v2.4a12.6 4.6 0 0 0 25.2 0V${y}z" fill="url(#${k}e)"/>
    <g stroke="#5e340a" stroke-opacity=".5" stroke-width=".5">${Array.from({length:11}, (_, i) => { const x = 5.6 + i * 2.1; const dy = Math.sin((x - 3.4) / 25.2 * Math.PI) * 4.4; return `<line x1="${x}" y1="${y + dy}" x2="${x}" y2="${y + dy + 2.2}"/>`; }).join('')}</g>
    <ellipse cx="16" cy="${y}" rx="12.6" ry="4.6" fill="${gold.rimHi}"/>
    <ellipse cx="16" cy="${y + .3}" rx="11.8" ry="4" fill="${top ? gold.faceHi : gold.rim}"/>
    ${top ? (style === 'D'
      ? `<ellipse cx="16" cy="${y + .3}" rx="8.6" ry="2.9" fill="none" stroke="${gold.ink}" stroke-width=".8"/><path d="M16 ${y - 2.1}l1.4 1.8 4 .6-4 .6-1.4 1.8-1.4-1.8-4-.6 4-.6z" fill="${gold.ink}"/>`
      : style === 'C'
      ? `<rect x="13.4" y="${y - .9}" width="5.2" height="2.4" fill="${gold.key}"/>`
      : `<g transform="translate(0 ${y + .3}) scale(1 .42) translate(0 ${-(y + .3)})">${cube(16, y + .3, 4.4, ['#fff0c4', '#e2a540', '#a9651a'], '#5a3208')}</g>`) : ''}`;
  return `<svg viewBox="0 0 32 32" aria-hidden="true"><defs>
  <linearGradient id="${k}e" x2="1" y2="0"><stop offset="0" stop-color="#8f5414"/><stop offset=".35" stop-color="#e8ae46"/><stop offset=".7" stop-color="#c07a22"/><stop offset="1" stop-color="#7a440e"/></linearGradient></defs>
  ${disc(23)}${disc(17.4)}${disc(11.8, true)}
  <path d="M7.2 10.6a12 4 0 0 1 6-1.9" fill="none" stroke="#fffbe9" stroke-width="1" stroke-linecap="round"/>
</svg>`;
}

const coins = { A:coinA, B:coinB, C:coinC, D:coinD };

/* ---------------------------------------------------------------------------------------------
   SkyBlock level emblems. Tier colours follow Hypixel's level colours (246 is the teal tier).
   Each returns an HTML string: an SVG plus the number set in Space Grotesk on top.
   --------------------------------------------------------------------------------------------- */
const tiers = { white:['#e8eaf6', '#8c90b0'], green:['#5ee08a', '#2a8a4a'], teal:['#4fd8d8', '#1f8f98'],
  blue:['#7a9bff', '#3d58c8'], pink:['#ff73d9', '#b03a95'], gold:['#ffb547', '#c07a1a'] };
const mixHex = (a, b, f) => '#' + [1, 3, 5].map(i => Math.round(parseInt(a.substr(i, 2), 16) * (1 - f) + parseInt(b.substr(i, 2), 16) * f).toString(16).padStart(2, '0')).join('');

/* A · Ring. A dark disc, the XP to the next level as a ring in the tier colour, a small notch at
   12 o'clock. The quietest: the number does the work (Destiny's rank, Apex's level badge). */
function levelA(n, p, t) {
  const k = 'la' + (uid++), C = 2 * Math.PI * 20;
  return `<svg viewBox="0 0 48 48" aria-hidden="true"><defs>
  <linearGradient id="${k}g" x1="0" y1="0" x2="1" y2="1"><stop offset="0" stop-color="${mixHex(t[0], '#ffffff', .35)}"/><stop offset="1" stop-color="${t[1]}"/></linearGradient>
  <radialGradient id="${k}p" cy=".2" r=".9"><stop offset="0" stop-color="${mixHex(t[1], '#0b0e22', .55)}"/><stop offset="1" stop-color="#090b1c"/></radialGradient></defs>
  <circle cx="24" cy="24" r="23" fill="#05061280"/>
  <circle cx="24" cy="24" r="20" fill="url(#${k}p)" stroke="#262b50" stroke-width="3.2"/>
  <circle cx="24" cy="24" r="20" fill="none" stroke="url(#${k}g)" stroke-width="3.2" stroke-linecap="round"
    stroke-dasharray="${(C * p).toFixed(2)} ${C.toFixed(2)}" transform="rotate(-90 24 24)"/>
  <circle cx="24" cy="24" r="16.6" fill="none" stroke="${t[0]}" stroke-opacity=".22" stroke-width=".8"/>
  <path d="M24 1.6l2 2.6h-4z" fill="${t[0]}"/>
</svg><span class="n">${n}</span>`;
}

/* B · Hex, refined. The round 5 crest with the busy facets gone: a flat dark hexagon, one fine
   inner line in the tier colour, the progress run along a second hexagon outside. */
function levelB(n, p, t) {
  const k = 'lb' + (uid++);
  const hex = r => Array.from({length:6}, (_, i) => { const a = Math.PI / 180 * (60 * i - 90); return [(24 + r * Math.cos(a)).toFixed(2), (24 + r * Math.sin(a)).toFixed(2)]; });
  const path = r => 'M' + hex(r).map(q => q.join(' ')).join('L') + 'Z';
  return `<svg viewBox="0 0 48 48" aria-hidden="true"><defs>
  <linearGradient id="${k}p" x2="0" y2="1"><stop offset="0" stop-color="${mixHex(t[1], '#0b0e22', .45)}"/><stop offset="1" stop-color="#080a1a"/></linearGradient>
  <linearGradient id="${k}g" x2="1" y2="0"><stop offset="0" stop-color="${t[1]}"/><stop offset="1" stop-color="${mixHex(t[0], '#ffffff', .35)}"/></linearGradient></defs>
  <path d="${path(22.6)}" fill="none" stroke="#262b50" stroke-width="2.6" stroke-linejoin="round"/>
  <path d="${path(22.6)}" fill="none" stroke="url(#${k}g)" stroke-width="2.6" stroke-linejoin="round" pathLength="100" stroke-dasharray="${(p * 100).toFixed(1)} 100"/>
  <path d="${path(19)}" fill="url(#${k}p)" stroke="#05061a" stroke-width="1.2"/>
  <path d="${path(16.8)}" fill="none" stroke="${t[0]}" stroke-opacity=".7" stroke-width="1"/>
  <path d="M${hex(19)[5].join(' ')}L${hex(19)[0].join(' ')}L${hex(19)[1].join(' ')}" fill="none" stroke="#ffffff" stroke-opacity=".35" stroke-width=".8"/>
</svg><span class="n">${n}</span>`;
}

/* C · Gem. A cut diamond (a square on its point) in the tier colour: four facets, lit from the
   top left, a dark table for the number. Jewel-like, the most "earned" of the four. */
function levelC(n, p, t) {
  const k = 'lc' + (uid++);
  const O = [[24, 1.5], [46.5, 24], [24, 46.5], [1.5, 24]], I = [[24, 9], [39, 24], [24, 39], [9, 24]];
  const sh = [mixHex(t[0], '#ffffff', .5), t[0], t[1], mixHex(t[0], t[1], .4)];
  const facets = O.map((q, i) => `<polygon points="${q.join(',')} ${O[(i + 1) % 4].join(',')} ${I[(i + 1) % 4].join(',')} ${I[i].join(',')}" fill="${sh[i]}"/>`).join('');
  return `<svg viewBox="0 0 48 48" aria-hidden="true"><defs>
  <linearGradient id="${k}p" x2="0" y2="1"><stop offset="0" stop-color="${mixHex(t[1], '#0b0e22', .5)}"/><stop offset="1" stop-color="#070918"/></linearGradient></defs>
  <polygon points="24,0 48,24 24,48 0,24" fill="#05061a"/>
  ${facets}
  <polygon points="${I.map(q => q.join(',')).join(' ')}" fill="url(#${k}p)"/>
  <polyline points="9.6,24 24,9.6 38.4,24" fill="none" stroke="#ffffff" stroke-opacity=".3" stroke-width=".8"/>
  <rect x="12" y="43.6" width="24" height="2.4" rx="1.2" fill="#262b50"/>
  <rect x="12" y="43.6" width="${(24 * p).toFixed(1)}" height="2.4" rx="1.2" fill="${t[0]}"/>
</svg><span class="n">${n}</span>`;
}

/* D · Crest. A heraldic shield with a flat top, a tier-coloured chevron band and the number on a
   dark field; the XP runs along the band. Reads as rank (MMO guild ranks, Ghost of Tsushima). */
function levelD(n, p, t) {
  const k = 'ld' + (uid++);
  const shield = 'M6 4H42V24C42 35 33 42 24 46 15 42 6 35 6 24Z';
  return `<svg viewBox="0 0 48 48" aria-hidden="true"><defs>
  <linearGradient id="${k}p" x2="0" y2="1"><stop offset="0" stop-color="${mixHex(t[1], '#0b0e22', .55)}"/><stop offset="1" stop-color="#070918"/></linearGradient>
  <linearGradient id="${k}b" x2="0" y2="1"><stop offset="0" stop-color="${mixHex(t[0], '#ffffff', .35)}"/><stop offset="1" stop-color="${t[1]}"/></linearGradient>
  <clipPath id="${k}c"><path d="${shield}"/></clipPath></defs>
  <path d="${shield}" fill="#05061a" stroke="#05061a" stroke-width="3" stroke-linejoin="round"/>
  <path d="${shield}" fill="url(#${k}p)"/>
  <g clip-path="url(#${k}c)"><rect x="0" y="0" width="48" height="9" fill="#262b50"/><rect x="0" y="0" width="${(48 * p).toFixed(1)}" height="9" fill="url(#${k}b)"/>
    <path d="M6 9H42" stroke="#05061a" stroke-width="1"/></g>
  <path d="${shield}" fill="none" stroke="${t[0]}" stroke-opacity=".55" stroke-width="1.1" stroke-linejoin="round"/>
  <path d="M15 40l9 4 9-4" fill="none" stroke="${t[0]}" stroke-opacity=".5" stroke-width="1"/>
</svg><span class="n">${n}</span>`;
}

const levels = { A:levelA, B:levelB, C:levelC, D:levelD };
