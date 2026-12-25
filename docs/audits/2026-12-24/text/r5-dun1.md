# Game text audit, round 5: boss phases, Blood room, terminals and puzzles (PR 1433)

**Counts.** 13 text patterns checked: 8 confirmed in a reference mod, 0 fixed, 0 relabelled, 3 already `UNVERIFIED` and still so, 2 not
re-checkable here. The tables, wait times, item ids, positions and tab reads below were checked too. No dead text and no hidden read was found.
Marc's recordings have no boss fight, Blood room or puzzle of this kind, so everything rests on the reference mods' code, not on a live line.

## Fixes

None. One suspicion was tested and cleared: `mob.dungeon.watcher` knows only the old `♃`, while his tag now most likely has a private-use icon.
`MobReader` removes brackets and icons before the feature sees the name, so both forms work. A test now sends such a tag through the whole path
(`BloodCampTest.theWatchersOwnTag`). The exact icon on his tag was not seen.

## Confirmed

| What | Against |
| --- | --- |
| `boss_scarf_rise`, `boss_scarf_joins`, `boss_phase_over`, phase cues, all wait times | SkyHanni MobFinder.kt, Odin SplitsManager.kt |
| `ultimate_ready` (four abilities), `BOSS_SPIRIT_BOW` | SkyHanni DungeonChatFilter.kt, QuiverApi.kt |
| `blood_move`, 410 ticks, 16.1 and 11.9 blocks, 38 and 78 ticks | Odin BloodCamp.kt; the line also in SkyHanni and Skyblocker |
| `mob.dungeon.watcher` (the name) | SkyHanni IslandExceptions.kt |
| `quiz.start`, `quiz.more`, 220 and 100 ticks | Odin QuizSolver.kt |
| Terminal titles, Melody items and rows, Order numbers, colours | Odin |
| Simon Says stages and blocks, Goldor gate and progress lines | Odin, Skyblocker, SkyHanni |
| Creeper Beams (11 pairs), Boulder (8 boards) | Odin; Creeper row by row, Boulder boards counted and several converted by hand |
| Water Board (80 rows, levers, gates) | Skyblocker watertimes.json, Odin: no difference |
| Ice Fill, Ice Path and Teleport Maze positions, room names, Blaze order | Odin, Skyblocker |

Arrow Align's walls are covered by the test table; the solution of the two-way wall was not worked out again cell by cell.

## Still open

- `f7.necron_drop` and `f7.storm_crushed` name OdinLegacy and NoammAddons, read once each. Neither source is in this checkout, and no other
  mod or recording has the lines. The labels stay `OBSERVED` on the word of that earlier reading.
- `wish_ready`, `blood_summon` (except its `Let's see how you can handle this.`) and `blood_failed`: no reference.
- Latest Watcher move (720 ticks) and the spread of flights: OdinLegacy only, not re-checkable here.
- `PuzzleEnd`: that the tab goes from `✖` back to `✦` after Architect's First Draft. No reference reads it.

## For others

No logic fault found. Our mob total is 9 + floor (wiki), Odin's boss bar uses 8 + floor; ours is shown with `~`.
