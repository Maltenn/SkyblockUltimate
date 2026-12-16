/* Round 5 shared symbols (our own vector art): the coin, the bank stack and the SkyBlock level crest.
   Used by r5-pause, r5-menu and r5-tooltips. Each call returns an SVG string with unique ids. */
let uid = 0;
/* A stamped four-point star (the mod's sparkle), eight facets lit from the top left. */
function star(cx, cy, R, r, shadow) { r *= 1.25;
  const P = (a, d) => [(cx + d * Math.cos(a)).toFixed(2), (cy + d * Math.sin(a)).toFixed(2)].join(' ');
  const A = i => -Math.PI / 2 + i * Math.PI / 4;
  const lit = ['#fff6d6', '#ffe49a', '#ffd06a', '#f0a63a', '#d68a22', '#c27716', '#e7a032', '#ffdf8e'];
  let out = shadow ? `<path d="M${[0,1,2,3,4,5,6,7].map(i => P(A(i), i % 2 ? r : R)).join('L')}Z" fill="#9a520a" opacity=".55" transform="translate(.5 .8)"/>` : '';
  for (let i = 0; i < 8; i++) {
    const a = A(i), b = A(i + 1), ra = i % 2 ? r : R, rb = i % 2 ? R : r;
    out += `<path d="M${cx} ${cy}L${P(a, ra)}L${P(b, rb)}Z" fill="${lit[i]}"/>`;
  }
  return out;
}
/* The coin: 32 x 32 box. Dark outline, rim lit from the top, a recessed bevel, a domed face, a
   faceted gem stamped in the middle, a specular arc, and a glint that blinks every few seconds. */
function coinSVG(opts = {}) {
  const k = 'c' + (uid++);
  const glint = opts.glint === false ? '' :
    `<path class="glint" d="M24 4.2l.9 2.9 2.9.9-2.9.9-.9 2.9-.9-2.9-2.9-.9 2.9-.9z" fill="#fffbe8"/>`;
  return `<svg viewBox="0 0 32 32" aria-hidden="true">
  <defs>
    <linearGradient id="${k}r" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff0b8"/><stop offset=".45" stop-color="#f6c04f"/><stop offset="1" stop-color="#b8680f"/></linearGradient>
    <linearGradient id="${k}b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#a65a0c"/><stop offset="1" stop-color="#ffd977"/></linearGradient>
    <radialGradient id="${k}f" cx=".38" cy=".32" r=".75"><stop offset="0" stop-color="#ffe9a0"/><stop offset=".55" stop-color="#f7b740"/><stop offset="1" stop-color="#dc8a1c"/></radialGradient>
  </defs>
  <ellipse cx="16" cy="29.4" rx="11" ry="2" fill="#03041066"/>
  <circle cx="16" cy="16" r="14.2" fill="#5a2f06"/>
  <circle cx="16" cy="16" r="13.2" fill="url(#${k}r)"/>
  <circle cx="16" cy="16" r="10.6" fill="url(#${k}b)"/>
  <circle cx="16" cy="16" r="9.6" fill="url(#${k}f)"/>
  <g stroke="#8a4a08" stroke-opacity=".28" stroke-width=".7">${Array.from({length:24},(_,i)=>{const a=i*Math.PI/12,c=Math.cos(a),s=Math.sin(a);return `<line x1="${(16+c*11.6).toFixed(2)}" y1="${(16+s*11.6).toFixed(2)}" x2="${(16+c*12.7).toFixed(2)}" y2="${(16+s*12.7).toFixed(2)}"/>`}).join('')}</g>
  ${star(16, 16, 6.4, 1.9, true)}
  <path d="M7.4 12.2A9.6 9.6 0 0 1 13.4 6.8" fill="none" stroke="#fffbe8" stroke-width="1.5" stroke-linecap="round" opacity=".85"/>
  <path d="M4.6 17.5A11.6 11.6 0 0 0 9 25.4" fill="none" stroke="#fff1b8" stroke-width=".8" stroke-linecap="round" opacity=".35"/>
  ${glint}
</svg>`;
}
/* The bank: the same coin, three deep, seen at an angle. */
function stackSVG() {
  const k = 's' + (uid++);
  const disc = (y, top) => `
    <ellipse cx="16" cy="${y + 2.2}" rx="12.6" ry="5.2" fill="#5a2f06"/>
    <path d="M3.4 ${y} v2.2 a12.6 5.2 0 0 0 25.2 0 v-2.2z" fill="url(#${k}e)"/>
    <ellipse cx="16" cy="${y}" rx="12.6" ry="5.2" fill="#5a2f06"/>
    <ellipse cx="16" cy="${y}" rx="11.8" ry="4.6" fill="url(#${k}t)"/>
    ${top ? `<ellipse cx="16" cy="${y}" rx="8.8" ry="3.3" fill="url(#${k}b)"/><ellipse cx="16" cy="${y + .2}" rx="8" ry="2.9" fill="url(#${k}f)"/>
      <g transform="translate(0 ${y}) scale(1 .38) translate(0 ${-y})">${star(16, y, 6, 1.8, false)}</g>
      <path d="M7.8 ${y - 1.6}a8.6 3 0 0 1 6-1.6" fill="none" stroke="#fffbe8" stroke-width="1.1" stroke-linecap="round" opacity=".8"/>` : ''}`;
  return `<svg viewBox="0 0 32 32" aria-hidden="true">
  <defs>
    <linearGradient id="${k}e" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="#b86a12"/><stop offset=".35" stop-color="#ffd772"/><stop offset=".6" stop-color="#e7a131"/><stop offset="1" stop-color="#8e4b0a"/></linearGradient>
    <linearGradient id="${k}t" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#fff0b8"/><stop offset="1" stop-color="#e9a73a"/></linearGradient>
    <linearGradient id="${k}b" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="#a65a0c"/><stop offset="1" stop-color="#ffd977"/></linearGradient>
    <radialGradient id="${k}f" cx=".4" cy=".3" r=".8"><stop offset="0" stop-color="#ffe9a0"/><stop offset="1" stop-color="#e79a2a"/></radialGradient>
  </defs>
  <ellipse cx="16" cy="29.6" rx="13" ry="2" fill="#03041066"/>
  ${disc(23.4)}${disc(17.6)}${disc(11.8, true)}
</svg>`;
}
/* The SkyBlock level crest: 48 x 48 box. A hexagon in the tier colour with a faceted bevel, a dark
   plate for the number and the XP to the next level as a ring along the edge. */
function crestSVG(progress = .64, tier = ['#4fd8d8', '#1f8f98', '#0c3d44']) {
  const k = 'h' + (uid++);
  const hex = r => Array.from({length:6}, (_, i) => { const a = Math.PI / 180 * (60 * i - 90);
    return [(24 + r * Math.cos(a)).toFixed(2), (24 + r * Math.sin(a)).toFixed(2)]; });
  const poly = r => hex(r).map(p => p.join(',')).join(' ');
  const o = hex(19.2), n = hex(14.6);
  const mix = (a, b, f) => '#' + [1, 3, 5].map(i => Math.round(parseInt(a.substr(i, 2), 16) * (1 - f) + parseInt(b.substr(i, 2), 16) * f).toString(16).padStart(2, '0')).join('');
  const shades = [mix(tier[0], '#ffffff', .6), mix(tier[0], '#ffffff', .25), tier[1], mix(tier[1], tier[2], .55), mix(tier[0], tier[1], .5), mix(tier[0], '#ffffff', .45)];
  const facets = o.map((p, i) => { const q = o[(i + 1) % 6], a = n[i], b = n[(i + 1) % 6];
    return `<polygon points="${p} ${q} ${b} ${a}" fill="${shades[i]}"/>`; }).join('');
  const ring = hex(22.6); const ringPath = 'M' + ring.map(p => p.join(' ')).join('L') + 'Z';
  return `<svg viewBox="0 0 48 48" aria-hidden="true">
  <defs>
    <linearGradient id="${k}p" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${mix(tier[2], tier[1], .35)}"/><stop offset="1" stop-color="${mix(tier[2], '#000000', .4)}"/></linearGradient>
    <linearGradient id="${k}g" x1="0" y1="0" x2="1" y2="0"><stop offset="0" stop-color="${tier[1]}"/><stop offset="1" stop-color="${mix(tier[0], '#ffffff', .4)}"/></linearGradient>
    <filter id="${k}s" x="-30%" y="-30%" width="160%" height="160%"><feGaussianBlur stdDeviation="2.2"/></filter>
  </defs>
  <polygon points="${poly(22)}" fill="${tier[0]}" opacity=".28" filter="url(#${k}s)"/>
  <path d="${ringPath}" fill="none" stroke="#070a1c" stroke-width="4.4" stroke-linejoin="round"/>
  <path d="${ringPath}" fill="none" stroke="#262b50" stroke-width="2.6" stroke-linejoin="round"/>
  <path d="${ringPath}" fill="none" stroke="url(#${k}g)" stroke-width="2.6" stroke-linejoin="round" pathLength="100"
    stroke-dasharray="${(progress * 100).toFixed(1)} 100"/>
  <polygon points="${poly(20.2)}" fill="#050817"/>
  ${facets}
  <polygon points="${poly(14.6)}" fill="#04121a"/>
  <polygon points="${poly(13.7)}" fill="url(#${k}p)"/>
  <path d="M${hex(13.7)[5].join(' ')}L${hex(13.7)[0].join(' ')}L${hex(13.7)[1].join(' ')}" fill="none" stroke="${tier[0]}" stroke-opacity=".45" stroke-width=".9"/>
  <path d="M${o[5].join(' ')}L${o[0].join(' ')}L${o[1].join(' ')}" fill="none" stroke="#e9fffd" stroke-opacity=".8" stroke-width=".9" stroke-linejoin="round"/>
</svg>`;
}

