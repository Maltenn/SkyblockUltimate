# PR 1479 and 1478: garden, foraging, mining, world

Read on 2026-12-25 at `d9cc73f6c` (main, our fixes, the looks branch and text audit round six). Nothing here was checked on live Hypixel.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `FusionCard.made` | The word "new" became "New", but the check that leaves it out still asked for "new": the shard just made read "made · New" | Left out again |
| `CommissionTarget` | Its marks follow mobs, but a waypoint look set to "always" showed them through walls | `living()`, as pests and visitors have |
| `GardenHud` | The merge of the looks branch brought back two rows that main had moved into the details: Sowdust per hour and its goal stood there twice on the open card | Once, in the details |

Each has a test that failed before.

## Checked, nothing to fix

- **The join `d9cc73f6c`.** `SpadeGuesser`: digs, known burrows and open guesses do not count as silent casts, an answered cast starts the
  count anew, and the hint comes once at the third. `DianaBurrowsTest` kept the tests of both sides. `Todos` notes the header of a tab
  section at the first look and at every change alike.
- **Merge accidents.** A script compared the changed files of the four modules with four older states of main: only the Sowdust rows had come back.
  What is missing against main is reworded on purpose.
- **Text that is read again** (`topRows`, Hoppity eggs, Harvest Feast, sweep penalties, Diana gear): what writes it always has the part that is cut at.
- **Proofs of 1478:** the tool ids are in SkyHanni's `CropType.kt`, the Sprayonator minutes in `SprayonatorType.kt`.
- Pausing the trackers in `ShardTracker`, menus in `HuntLoot`, `VisitorClock.replaced`.

## Open, not faults enough to change

- The open Hoppity card writes "ready" in the plain colour, the closed one "Ready" in green.
- The visitor panel no longer says what a Brass is worth in the shop ("Brass best spent on X"), only what it costs from this visitor. Marc's call.
- A shard whose two chat lines come just before and just after a pause of the trackers is announced twice or counted once. Very rare.
