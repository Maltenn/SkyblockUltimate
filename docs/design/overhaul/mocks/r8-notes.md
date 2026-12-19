# Round 8 mocks: blocky everything, motion, fonts, level, coin

From [feedback-round8.md](../feedback-round8.md). Pages: `r8-pause`, `r8-level`, `r8-fonts`,
`r8-motion`, `r8-logo`, on one shared kit (`r8-kit.css`, `r8-kit.js`). 1 rem = 1 gp, so every size in
the CSS is a size for the game. Shape is the same in both looks: square corners, a 1 gp dark outline,
a 1 gp bevel lit from the top left. Overhaul adds light, stone texture and a smooth font; Lite is flat
with the game font.

**The PNGs here use our own stand-in coin and bank**, because Hypixel's art is never committed. With
`sources/` in place the pages load the real ones: `node r8-tools.mjs shots <out> <sources> <bank.png>`.
`export` writes one standalone file per page with that art embedded: private review only.

## Coin

Marc's coin is Hypixel's `100_coin.png`: 16 x 16, the coin itself is 9 x 10 at x 4, y 3. It is drawn
as it is in both looks, whole-number scale, nearest neighbour. The round 7 vector redraw is dropped.

**In the game** (not built yet):

1. While you are on Hypixel with its resource pack accepted, the pack is loaded, so the texture is the
   resource `hypixel_skyblock:textures/item/uncategorized/100_coin.png`. Look it up in the resource
   manager after every resource reload. Never read the pack's files or keep a copy.
2. Found: blit the 9 x 10 region.
3. Not found (pack declined, title screen, another server, Hypixel moves the file): draw our own
   pixel coin, `OWN_COIN` in `r8-kit.js`. The swap happens at the reload, never mid-screen.

## Bank head

The money-sack head of the Personal Bank item, texture id
`e36e94f6c34a35465fce4a90f2e25976389eb9709a12273574ff70fd4daa6852`. The id comes from a head list in
Skyblocker's source (read for the id only). **Not checked against the live SkyBlock menu:** open the
menu while recording and compare the bank item's head with this id.

Drawn as the inventory draws a head: 45 degrees yaw, 30 degrees pitch, faces shaded 1 / 0.8 / 0.6,
hat layer on top. In the game, in this order: the head item seen in the player's own SkyBlock menu;
else the game's own skin loader with the id above; else our safe, `OWN_BANK`. We never ship the skin.

The rows always say **Purse** and **Bank**.

## Level

| # | Idea | How it shows XP |
| --- | --- | --- |
| 1 | Level bar | number block welded to a bar |
| 2 | **Ten blocks** (used on pause) | one block per 10 XP |
| 3 | Banner | cloth dyed up to the XP |
| 4 | Nameplate | `[246] Name` as in chat, lit hem |
| 5 | Block pile | ten blocks, 4 + 3 + 2 + 1 |
| 6 | Shield | field fills from the point |
| 7 | Filling number | the digits are the container |
| 8 | Rank ribbon | ribbon over the card, lit hem |

Recommended: 2. It counts in the game's own unit, stays readable at HUD size and needs no art.
`r8-pause?level=1..8` puts any of them on the pause card.

Colours change every 40 levels: gray 0, white 40, yellow 80, green 120, dark green 160, aqua 200,
dark aqua 240, blue 280, light purple 320, dark purple 360, gold 400, red 440, dark red 480. Lite uses
the game's exact colours, Overhaul the tuned ones (design-language 2.7). The thresholds are the ones SBO
uses; Skyblocker differs for yellow and green (100 and 140), so check those two live.

## Fonts

All SIL OFL 1.1, from the google/fonts repository, none with a Reserved Font Name; licence texts in
`fonts/r8/OFL-*.txt`. The files are subsets for these mocks.

| Font | Character | Digits |
| --- | --- | --- |
| Space Grotesk (today) | wide, a little quirky | has `tnum` |
| Chakra Petch | cut corners, sci-fi | no equal-width digits: the bake must pad them |
| **Oxanium** (recommended) | octagonal, arcade | already equal width |
| Tektur | built from blocks, loudest | has `tnum` |
| Barlow Semi Condensed | narrow, calm | has `tnum`, saves the most width |
| Zilla Slab | slab serif, storybook | has `tnum`, set lining figures |

Oxanium's cut corners match the square bevels and it stays clear at tooltip size. Tektur suits
titles better than long text.

## Motion

Springs are stiffness / damping at mass 1. "Settles" is the time to stay within 1 % of the end.

| Style | Open | Close | Hover, press | Switch | List | Tab | Count up |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Snap | splits from the middle, 170 ms | 110 ms | 2 gp, 70 ms | 90 ms | 120 ms | 130 ms, 18 ms apart | 8 steps, 240 ms, flash |
| Spring | 430 / 21 (settles 421 ms, 16 % over), parts 19 ms apart | 190 ms | 520 / 17; release 600 / 14 | 560 / 22, squash | 420 / 23 | 400 / 20, 32 ms apart | grows 520 ms, then 480 / 13 |
| Assemble | 8 x 9 blocks land, 200 ms each, then rows write on | blocks fall, 250 ms | 3 steps, 90 ms | 5 steps, 170 ms | 6 steps, 170 ms | blocks per row, 45 ms apart | digits roll, lock left to right |
| Stack | parts drop, 46 ms apart, squash and dust | all fall, 250 ms | 600 / 22; release 620 / 18 | knob hops, 360 ms | 230 ms | drop, 44 ms apart | digits drop, 38 ms apart |
| Page | hinge on the left edge, 135 / 17 | 270 ms | 9 degrees, 380 / 24 | knob flips, 300 ms | folds down, 230 / 17 | page turn, 340 ms | flip digits |
| Slide | layers from the left, 230 / 22.5, 22 ms apart | 170 ms | 3 gp, 420 / 27, light sweep | 330 / 27 | 330 / 34 | 250 / 26, 22 ms apart | reels, 120 / 21 |

Rules for the game, whichever wins:

- Input works from the first frame; motion never holds a click back. Every move starts from where the
  thing is now, so fast clicks never jump.
- The full open plays when a menu opens from the game. Moving between menus uses the tab motion.
- Assemble and Stack are the showiest and slowest: try them for rare moments if they tire in daily use.
- Reduced motion: a 100 ms fade and nothing else.
