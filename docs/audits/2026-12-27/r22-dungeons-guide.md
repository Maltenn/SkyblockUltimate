# The mod against the Dungeons guide of #1555, and a review of PR 1553

Read against our code, the reference mods in `sources/` and the tests. Nothing here was played live.

| Point in the guide | In the mod | Verdict |
| --- | --- | --- |
| Giga Heal: 20 hits, 42 on M3 | No text or number about it | Nothing to change. No reference mod in `sources/` reads it, and its chat line needs a recording |
| Terracottas back after 15 s, 12 on M6 | `dungeons.terracotta`: 300 and 240 ticks | Agrees. Same numbers as Odin's TerracottaTimer.kt |
| A wrong Livid heals the clones by 25% | The Livid finder says nothing about healing | Nothing to change |
| A run lasts about 62 minutes | No feature counts down to the limit | Nothing to change |

The area file `docs/game/dungeons.md` still had the old hits, Terracotta time and run limit. It follows the guide now.

## PR 1553

| Where | What was wrong | Now |
| --- | --- | --- |
| Contest reminder | "Wheat on Plot 7" also came with **Farm start and last stop** (`garden.farm_start`) switched off, from farms saved before | A player who switched it off gets no directions |

No fault found in the login card's news over a second warp (#1551) or in the fortune loss beside the pest count.
