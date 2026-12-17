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
     colours and no others, with the stair steps straightened into an octagon. No gradients, no
     gloss, no emblem we made up: it is the in-game coin, only sharp at 40 px.
   - The bank is three of the same coin in a short fan (hyStack / hyPixelStack). */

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
/* One coin, viewBox in texture pixels so it lines up with the 16 x 16 art. */
function hyCoin() {
  const k = 'hy' + (hyUid++);
  // Lit from the top left like the texture: keyline and groove dark there, rim pale at the top,
  // yellow round the left and bottom, a step darker down the right; the face carries the
  // texture's one hard highlight, an arc along the top and right of its raised inner ring.
  return `<svg viewBox="3.6 2.6 9.8 10.8" aria-hidden="true"><defs>
  <clipPath id="${k}o"><path d="${hyPath(1)}"/></clipPath>
  <clipPath id="${k}r"><path d="${hyPath(.86)}"/></clipPath>
  <clipPath id="${k}g"><path d="${hyPath(.64)}"/></clipPath>
  <clipPath id="${k}f"><path d="${hyPath(.54, .06, .06)}"/></clipPath></defs>
  <g clip-path="url(#${k}o)"><rect x="0" y="0" width="20" height="20" fill="${HY.key}"/><path d="M0 0H17.5L0 17.5Z" fill="${HY.body}"/></g>
  <g clip-path="url(#${k}r)">
    <rect x="0" y="0" width="20" height="20" fill="${HY.yellow}"/>
    <path d="M11.4 0H20V20H11.4Z" fill="${HY.gold}"/>
    <path d="M0 0H20V4.4H0Z" fill="${HY.pale}"/>
  </g>
  <g clip-path="url(#${k}g)"><rect x="0" y="0" width="20" height="20" fill="${HY.amber}"/><path d="M0 0H16.2L0 16.2Z" fill="${HY.body}"/></g>
  <g clip-path="url(#${k}f)">
    <rect x="0" y="0" width="20" height="20" fill="${HY.amber}"/>
    <path d="M7.35 6.3A2.15 2.3 0 0 1 10.55 8.2 2.15 2.3 0 0 1 10.1 9.55" fill="none" stroke="${HY.yellow}" stroke-width=".62"/>
  </g>
</svg>`;
}

/* Bank: three of the coin, fanned and overlapping, each a keyline apart. */
function hyStack() {
  const one = (x, y) => `<svg x="${x}" y="${y}" width="22" height="24.2" viewBox="3.6 2.6 9.8 10.8">${hyCoin().replace(/^<svg[^>]*>|<\/svg>$/g, '')}</svg>`;
  return `<svg viewBox="0 0 34 34" aria-hidden="true">${one(12, 9.8)}${one(0, 9.8)}${one(6, 1)}</svg>`;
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
  .pxstack { position:relative; display:inline-block; width:calc(17px * var(--s)); height:calc(14px * var(--s)) }
  .pxstack .pxcoin { position:absolute }
  .pxstack .pxcoin:nth-child(1) { left:0; top:calc(3px * var(--s)) }
  .pxstack .pxcoin:nth-child(2) { left:calc(7px * var(--s)); top:calc(3px * var(--s)) }
  .pxstack .pxcoin:nth-child(3) { left:calc(4px * var(--s)); top:0 }`;
