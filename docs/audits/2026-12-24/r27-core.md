# Round 17: share codes, the widget and rule editor, and what stood beside the new code

Read: PR 1333 (`ShareCode`, `ForeignPattern`, `ShareFacts`, the studio pages and names, `/sbu area` list) and PR 1332
(deployables, Hypixel's item flags), and PR 1336 (whose deployable it is, one guide line at a time), which merged during this round. The places and dungeon parts are in [r27-world](r27-world.md) and [r27-mines](r27-mines.md).

## Share codes and text patterns from strangers: no fault found

- A code is bounded before and after unpacking, so a small code cannot unpack into a huge one. Unknown fields are refused.
- A pasted code is only shown; nothing is added before **Add**. The preview says when a rule hides chat, reads a value this
  player does not have, or is already there.
- Patterns with empty or nested repeats and rare notations are refused; all others still run under the `SlowPattern` step limit.
- Templates, expressions, line counts, names and cooldowns are all bounded.
- PR 1332: no fault found.
- PR 1336: no fault found. Its bell round and this round's fix for a list press on a dropped entrance changed the same lines of
  `AreaGuide`; both hold after the merge.

## Older faults found beside it, fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Diana loot priced Looting VII by its old id, which has no orders, and did not count a book under today's id | `DianaDrops.price` asks for `ENCHANTMENT_LOOTING_NEW_7` first; both ids are one drop, saves keep the old one | `DianaLootTest.aLootingBookCountsUnderItsNewId` |
| Tooltips, anvil plan and book labels did not know `looting_new` and `PROSECUTE`, the keys items hold today | `EnchantTable`, `EnchantBlock`, `EnchantShort`, `AnvilPlan`, `Part.name` | `EnchantTableTest`, `EnchantBlockTest`, `AnvilPlanTest` |
| The dungeon map card vanished while your arrow was between two squares (doorways, the middle of a big room) | once a run has its grid, `DungeonMap` keeps it for the same map | `DungeonMapTest.theCardStaysInADoorway` |

Sources for the item keys: SBO `ItemPrices.kt` and `AchievementManager.kt`, Skyblocker `EnchantmentAbbreviationAdder.java`.
Nothing here was checked on the live server.
