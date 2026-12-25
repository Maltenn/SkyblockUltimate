# Round 10, part C: PR 1476 in combat, fishing, world and performance

The diff of the four areas, and the largest new classes whole. Four faults fixed, each with a test that failed before.

| Where | What was wrong | Now |
| --- | --- | --- |
| `BossHighlight`, `SlayerMinibosses`, `Packmaster` | the crosshair line (off by default) also went to a boss behind a wall. Its near end stayed visible and gave the direction away | drawn only with a clear line to the mob's middle or head (`CrosshairLine`), as `ZealotMarks` already did |
| `VerminMarks`, `Tarantula`, `ShinyPigs` | they are "helper" marks, so the look "always through walls" showed vermin, the boss, egg sacs and the pig through walls. The first two came with this PR, `ShinyPigs` with #1380 | marked `living()`: walls hide them whatever the look. The pig's orb shares the group, so it no longer follows that look either |
| `SpadeGuesser` | right clicks that dig a burrow counted as casts without a trail. Three of them gave the wrong hint "No spade particles · try /pq extreme". A good cast cut short by the next one did not reset the count | digs and clicks on a known burrow do not count, and any trail or arrow resets the count |
| `Etherwarp` (short teleport, off by default) | the block of the short jump stayed while sneaking at a target that cannot be judged, and it took the warning colour of the last failed Etherwarp | removed, and always its own colour |

## Checked, nothing to fix

| Where | Why it holds |
| --- | --- |
| `LynxMark`, `MobHighlight`, `PlayerTags`, `Cocoons` | marks are not through walls and have no look category |
| `RouteSight`, `OrderedRoute` | only blocks in sight are asked for; the line ends with the route, the setting and the island |
| `OdgerMark` | a bundled place, not learned from the NPC; needs the Crimson Isle, spare fish and 30 quiet seconds |
| `FishingNotices`, `BiteAlert`, `SeaCreatureAlerts`, `TrophyLine` | one notice per item, catch or cast; reads dropped items only with the Dirt Rod in hand |
| `SlayerBest` | the quest start survives a warp for a short time only, and ends with a failed quest or another profile |
| `DamageNumbers` | hidden numbers are still counted |

## Open

- `PestFinder` (garden) and `VisitorWorld` (garden) mark pests and visitors as "helper" marks without `living()`: the same
  fault as in the second row. `JerryMarker` (everyday) needs a look too. Not this part's area.
- Etherwarp's short jump: a wither blade without scrolls has no teleport, but the preview shows one (Skyblocker does the same).
- `FishingCosts`: bait used while trackers are paused and given back after the pause is taken off the count, though it was
  never added. Found by reading, not tested; it needs a pause within seconds of a cast.
- `PlayerTags.leave_alert` (off): if Hypixel's tab list leaves names out in a full lobby, a tagged player could "leave" and
  "join" again and again. Needs a live check in a full Hub.
- Live: dig four burrows of a chain without casting (no `/pq` line); cast three times at `/pq low` (one line).
- Odger's place comes from NotEnoughUpdates-REPO and is not checked live.

## Not covered

The game itself and the drawing code. `SeaCreatureSpecies`, `TrophyCollectionFeature`, `TrophyFrogs`, `DianaRare`, `DianaShare`,
`DianaInfo`, `HoppityEggs`, `DianaBurrows`, `SlayerCleanup`, `Ghosts`, `SlayerProfit`, `FishingProfit` and the other small changes were
read around the change, not whole. The PR's own tests were read only where they touch a fix.
