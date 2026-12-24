# World places (PRs 1282, 1285, 1290), 2026-12-24

| Where | What was wrong | Now |
| --- | --- | --- |
| Enigma Souls, `SoulBook` | Souls found before the list was bundled were saved where the player stood. More than 3 blocks from the real place, the list's soul still counted as missing: marks and beam led back to a soul already found | An old find within 8 blocks ticks the listed soul (the closest one not ticked yet). The place where someone stood is no longer a second mark |
| Hoppity egg spots, `EggSpots` | Egg places are shared between profiles, visits are not. When one profile found an egg, an old approximate place next to a bundled one was dropped from the shared list, and another profile that had found it there lost its "found" (4 to 6 blocks off) | A visit within 6 blocks of a bundled place still counts, unless an exact place of your own is there |
| Mirrorverse, `MirrorRoutes` | Best times moved to their own route only when a run started on a platform. A visit that began with a lava fall saved the new time over a better old one | The old best is moved first |
| Fairy Souls, shared eggs | Targets for warp suggestions were stored under our island id, while the suggestion looks under Hypixel's name. Outside the Hub, Crimson Isle and others where both match there was no suggestion | Stored under the live name |
| Fairy Souls, relics | Warp suggestions follow the newest target, and that was the farthest of the three marks | The nearest one is added last |

Tests: one per row in `SoulBookTest`, `EggSpotsTest`, `MirrorRoutesTest`, `FairySoulsTest`, `HoppityEggsWarnTest`, `RelicsTest`; each failed before.

## Checked, nothing to fix

- All five SkyHanni-REPO lists rebuilt from commit cf1cf3a7: identical files, no fractions rounded. Fairy souls compared with NEU commit
  7d3fcf5b: same 277 places on 16 islands, maximum 295. All six licence files equal their repository's.
- Heights: the Mirrorverse offset (minus one, two wide) and standing height match SkyHanni's code, shortcut numbers count from 1. The effigies
  are Skyblocker's six in the same order at the foot, six blocks lower.
- Closest pairs: eggs 9.4 blocks, relics 11, Enigma Souls 6.4, fairy souls 2.4 (Hub). A second click ticks no neighbour.
- Chat and menu patterns against SkyHanni and Skyblocker; island names in the guide against SkyHanni's list; profile, warp and damaged saves.
- `treasure_hunter.csv` and `kloon_terminals.csv`: only comments changed, no places. Words, playtest steps and docs of these features.

## Needs a live check or a decision

- No bundled place was seen in the game by us. The effigy tag height (two blocks above the foot) is still an estimate.
- A fairy soul clicked in the moments after a warp, before the profile id, ticks its place but does not raise a Guide count above the places
  we know. The next look at the Guide corrects it.
- `BarnClues` stores its target under `farming_islands` too, so it would get no warp suggestion. It has no places yet; change it with the first one.
- Python tools: only `tools/fairysouls` has tests. `tools/world/build_places.py` was checked by rebuilding.
