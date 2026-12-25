# Sweep 22: world, classes A to H

Read as an evening of play: join, warp, late profile id, second profile, features toggled half way.

| Fault | Fix | Test |
| --- | --- | --- |
| **Medium.** Crown of Avarice (`world.diana_crown`): live the helmet is read on landing, the profile id and server name seconds later. Each of them threw the reading away, and the helmet is not read again until the crown takes coins. So the first gain after every warp only became the new baseline: it was not counted and the card stayed away until the second one. | The profile remembers the UUID of the crown worn last. If the same crown is still on when the id arrives, its count is the baseline at once. A crown this profile never wore still starts with a baseline. | `DianaCrownTest.firstGainAfterAWarpCountsAlthoughTheProfileComesLate` (failed before the fix) |

Diana loot reads the crown's count to tell coins that went into the crown from profit, so it should
sort the first coins after a warp correctly too. That follows from the code and has no test of its own.

## Read without a fault

- Areas: guide, list, search, round, atlas.
- Diana: burrows, chains, arrows, routes, rare mobs, sharing, lobby, loot, rates, gear, history, times, Magic Find, mob info, Sphinx, spade sound.
- Hoppity: eggs, calls and fish. Fairy Souls and Enigma Souls.
- Rift: Berberis, Bacte, Crux, effigies, dance, Gecko, craft room.
- Chat coordinates and coordinate sharing, guide line, descent, barn clues, Glowing Mushrooms, block outline.

The reference mods were not compared again, and no game text was changed.

## Not proven

- `world.diana_share`: coordinates typed by hand with a rare mob's name, before any mob was read, may be taken for another player's share.
- `world.barn_clues`: a treasure clue is forgotten after a warp away and back.

## Only live Hypixel can settle

- Crown: warp to another Hub with the crown on, kill one Diana mob. The card should show the coins of that first kill.
