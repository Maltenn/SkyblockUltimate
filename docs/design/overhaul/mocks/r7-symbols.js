/* Round 7 coin (load after r6-symbols.js, which keeps the level emblems; the pick is B Hex).

   Marc on the round 6 coins: "I don't like any of those coins, they look really cartoony and AI
   looking. Look up what SkyBlock coins actually look like." So the coin is no longer ours: it is
   Hypixel's own SkyBlock coin, the gold tier of the nine tiered coin textures in Hypixel's SkyBlock
   server resource pack (assets/hypixel_skyblock/textures/item/uncategorized/<n>_coin.png, 16 x 16,
   the coin itself 9 x 10 pixels: a dark keyline, a rim lit pale gold at the top and amber at the
   bottom right, a groove, and a face with a raised inner ring). Source and reasoning: README.

   - Lite draws the texture itself at its native resolution, scaled by whole numbers with nearest
     neighbour (hyPixelCoin). The mock reads it by path from the git-ignored sources/ folder; the
     game reads it from the server pack Hypixel already sends, so we ship no copy.
   - Overhaul draws hyCoin: the same coin traced facet by facet on the pixel grid, in the pack's six
     colours and no others, with the stair steps straightened into an octagon, each band shaded
     across itself like the pixels. No gloss, no emblem we made up: it is the in-game coin, only sharp at 40 px.
   - The bank is a short pile of the same coin, lower coins a step darker (hyStack / hyPixelStack). */

const HY = { key:'#712d00', body:'#a0450a', amber:'#b16712', gold:'#deb12d', yellow:'#ecd93f', pale:'#fffd90' };
const HY_TIERS = ['1', '10', '100', '1000', '10000', '100000', '1000000', '10000000', '100000000'];
const hyTexture = (tier = '100', base = '../../../../sources/hypixel-pack') =>
  `${base}/assets/hypixel_skyblock/textures/item/uncategorized/${tier}_coin.png`;

/* The coin's outline on the texture's own pixel grid (x 4..13, y 3..13), corners cut where the
   pixel art steps. Scaled about the centre for each ring. */
const HY_OUTLINE = [[7, 3], [10, 3], [12, 4], [13, 6], [13, 10], [12, 12], [10, 13], [7, 13], [5, 12], [4, 10], [4, 6], [5, 4]];
const HY_C = [8.5, 8];
const hyRing = (s, dx = 0, dy = 0) => HY_OUTLINE.map(([x, y]) =>
  [(HY_C[0] + (x - HY_C[0]) * s + dx).toFixed(3), (HY_C[1] + (y - HY_C[1]) * s + dy).toFixed(3)]);
const hyPath = (s, dx, dy) => 'M' + hyRing(s, dx, dy).map(p => p.join(' ')).join('L') + 'Z';

let hyUid = 0;
/* One coin, viewBox in texture pixels so it lines up with the 16 x 16 art.
   Round 7 polish: the first trace filled each facet flat and ringed it in the texture's darkest
   brown, which at 40 px read as a sticker. This one keeps the texture's structure (a rim lit pale at the top left, a sunken groove, a raised inner ring, a sunken centre)
   and its six colours, but lets each band shade across itself the way the pixels do, from the lit
   top left to the shadowed bottom right. The edge is a hairline, not a keyline. No gloss, no glow.
   dim darkens the whole coin (the lower coins of the bank pile). */
function hyCoin(dim = 0) {
  const k = 'hy' + (hyUid++);
  const lin = (id, stops, x1 = 0, y1 = 0, x2 = 1, y2 = 1) => `<linearGradient id="${k}${id}" x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}">${
    stops.map(([o, c]) => `<stop offset="${o}" stop-color="${c}"/>`).join('')}</linearGradient>`;
  return `<svg viewBox="3.6 2.6 9.8 10.8" aria-hidden="true"><defs>
  ${lin('e', [[0, '#b8661a'], [.55, HY.body], [1, '#5c2500']])}
  ${lin('r', [[0, HY.pale], [.3, HY.yellow], [.65, HY.gold], [1, HY.amber]], .15, 0, .7, 1)}
  ${lin('g', [[0, '#8f4208'], [.35, HY.amber], [.78, HY.gold], [1, HY.yellow]], .2, 0, .75, 1)}
  ${lin('i', [[0, '#fff1a0'], [.4, HY.yellow], [1, HY.gold]], .2, 0, .75, 1)}
  ${lin('c', [[0, '#b8701a'], [.55, '#cf9426'], [1, '#e6bd3a']], .2, 0, .75, 1)}</defs>
  <ellipse cx="8.5" cy="8" rx="4.62" ry="5.12" fill="url(#${k}e)"/>
  <ellipse cx="8.5" cy="8" rx="4.3" ry="4.77" fill="url(#${k}r)"/>
  <ellipse cx="8.56" cy="8.06" rx="3.3" ry="3.68" fill="url(#${k}g)"/>
  <ellipse cx="8.64" cy="8.14" rx="2.7" ry="3" fill="url(#${k}i)"/>
  <ellipse cx="8.7" cy="8.2" rx="1.92" ry="2.16" fill="url(#${k}c)"/>
  ${dim ? `<ellipse cx="8.5" cy="8" rx="4.62" ry="5.12" fill="#1a0800" fill-opacity="${dim}"/>` : ''}
</svg>`;
}

/* Bank: a short pile of the same coin, each lower coin a step darker, its lip showing under the
   one above. Reads as savings without a new symbol. */
function hyStack() {
  const one = (x, y, dim) => `<svg x="${x}" y="${y}" width="22" height="24.2" viewBox="3.6 2.6 9.8 10.8">${hyCoin(dim).replace(/^<svg[^>]*>|<\/svg>$/g, '')}</svg>`;
  return `<svg viewBox="0 0 34 34" aria-hidden="true">${one(5, 9.2, .42)}${one(7, 5.6, .22)}${one(6, 2, 0)}</svg>`;
}

/* Lite: the texture itself, cropped to the coin, at a whole-number scale with nearest neighbour. */
function hyPixelCoin(scale = 2, tier = '100') {
  return `<span class="pxcoin" style="--s:${scale};background-image:url(${hyTexture(tier)})"></span>`;
}
function hyPixelStack(scale = 2) {
  return `<span class="pxstack" style="--s:${scale}">${[0, 1, 2].map(i =>
    `<span class="pxcoin" style="--s:${scale};background-image:url(${hyTexture('100')})"></span>`).join('')}</span>`;
}
/* CSS for the pixel coin: the 9 x 10 coin sits at x 4, y 3 of the 16 x 16 texture. */
const HY_PIXEL_CSS = `
  .pxcoin { display:inline-block; width:calc(10px * var(--s)); height:calc(11px * var(--s));
    background-repeat:no-repeat; background-size:calc(16px * var(--s)) calc(16px * var(--s));
    background-position:calc(-4px * var(--s)) calc(-3px * var(--s)); image-rendering:pixelated; vertical-align:middle;
    filter:drop-shadow(0 calc(1px * var(--s)) 0 #04051640) }
  .pxstack { position:relative; display:inline-block; width:calc(11px * var(--s)); height:calc(15px * var(--s)) }
  .pxstack .pxcoin { position:absolute }
  .pxstack .pxcoin:nth-child(1) { left:0; top:calc(4px * var(--s)); filter:brightness(.7) }
  .pxstack .pxcoin:nth-child(2) { left:calc(1px * var(--s)); top:calc(2px * var(--s)); filter:brightness(.86) }
  .pxstack .pxcoin:nth-child(3) { left:0; top:0 }`;
