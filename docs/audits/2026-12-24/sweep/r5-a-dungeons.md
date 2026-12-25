# Round 5, part a: PR 1433 (dungeons)

A sceptical read of the main code of PR 1433 (`09a1a2874..46e513a80`), and a trial merge with the sweep branch `r31-mod`.
Each fault has a test that failed on the old code. The dungeons module passes with all fixes (1516 tests); no other
module and no game test was run.

## Faults fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. Some terminal menus show half filled for a tick (57 of 1003 in our live menus). The new `TermView` read that half as the whole board: `terminal_opened` told a wrong total, and a reset or a solved terminal could be told too. | An incomplete board fires nothing (cbd7e1628). | `TerminalOrderTest.aHalfFilledScreenIsNeitherSolvedNorReset` (fails on the wrong total) |
| Medium. After a lost boss fight the Next card kept "Kill Bonzo" until the warp: only the "Defeated" line ended the guide. | The Team Score line ends it too (4ec2e4f39). | `BossGuideTest.aLostFightIsOver` |
| Medium. In rooms with chests side by side (Knight, Logs, Slabs; two apart in Lava Ravine) the second chest got no way, and the count was one short. | Only a placed mark is merged with a secret, never two found or listed ones (7a35faa78). | `RoomMarksTest.twoChestsSideBySideAreTwoSecrets` |
| Low. A pasted route code of any number of rows was read on the client thread (130,000 bad rows froze about half a second in round 3). | More rows than rooms times 24 are refused unread (7b32813e9). | `RoomMarksTest.aCodeWithMoreRoutesThanRoomsHoldIsNotRead` |

The chest fix needs the sweep's `SecretSignals.single` and `exact` in `RoomMarks`. Without them the click on the second
chest is still taken for the first one, so its way stays.

## Where PR 1433 undoes or contradicts the sweep

Git reports conflicts in most of these files. Auto-merge is clean for `SecretSignals`, but it does nothing without its callers in `RoomMarks`.

| File | What to keep |
| --- | --- |
| `DungeonRun` | The sweep's `ezpz()`, which also knows the minister and Jerry's borrowed perk. The PR reads the mayor only. |
| `DungeonRun`, `DungeonStats` | One owner for `dungeon.floor` and `dungeon.seconds`. The PR publishes them in `DungeonRun`; the sweep's `DungeonClock` does so with the score card off. Keep `DungeonClock`: the boss guide, map and Blood timers read these values. |
| `DungeonScore` | One formula. Both rewrote it. The PR also has the Entrance factor and the secrets needed; the sweep takes 36 rooms when unknown. The fields of `Run` are in another order. |
| `TerminalOrder`, `TerminalLights`, `TerminalText`, `ColorTerminal` | Either `TermView` or the sweep's `TerminalVisit`, not both. With `TermView`, keep its new `complete()`. |
| `RoomMarks` | The sweep's `DoorKeys.LINE_SHOWN` check: the PR knows only the role line, so a way to a door and one to a secret show together. |
| `RoomMarks` | The sweep's sack refill handling (`SecretSignals.REFILL`): without it a refill passes for a found item. |
| `RoomMarks`, `RoomMarkBook` | `signals.single(...)` and `exact` for chests side by side. |
| `RouteRecorder` | The chest goes where it was clicked: the PR places it at the confirmation, after a quick warp. Also `NECRON_BLADE` as a warp item. The sweep's "no way before the rotation is known" test no longer fits: the PR keeps the way for later. |
| `RoomRoutes` | The PR's limit of rooms times 24 rows. The sweep's limit (one row per room) refuses valid new codes. |
| `RouteGuide` | Check the sweep's first landing mark against the new guide, which marks every landing itself. |
| `PersonalSecrets` | Both: the sweep's ledger kept over a warp, and the PR's `known()` guards. |

## Found, not fixed

- Low: a rejoin that missed "Blood done" or the boss entry keeps that room as pending, so the score is a few points high.
- For Marc: `secrets.csv` grew by about 30 rows and still names no project, commit or licence (rule 4). The other new data files do.

## Read without a fault

Boss phases, timers and patterns (chat cues are whole lines, most of them `[BOSS]` ones), relics, dragons, puzzles
(Water Board, Boulder, Ice Fill, Ice Path, Teleport Maze, Creeper Beams), crypts, map, roles, party finder, chest profit,
practice, and the new ground reader and its budget. New files in `api`, `core`, `domain` and `platform` were read as a diff.

## Only live Hypixel can settle

- Wish ready line (`BossGuidePatterns.WISH_READY`, no reference): play Healer, fill Wish, compare the chat line.
- Opened doors on the map (`MapDoors.passed`): open a Wither door and look whether its mark goes at once.
- Lost run: fail a boss on purpose and check that the Next card is empty when the Team Score shows.
