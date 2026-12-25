# PR 1441 (parity batch 3): engine, combat, fishing, foraging, mining, world

Read against batch 2 (`refs/sw/1435`). By reading, with one regression test; nothing here was played.

| Where | What was wrong | Now |
| --- | --- | --- |
| `combat` `SpawnOwners` (Demonlord demons, Sven pups) | If the boss's "Spawned by" line was missing in the read in which a demon or pup first appeared, that mob counted as a stranger's until it had been out of sight for ten seconds: no dagger advice, no box, no pup count. | A boss keeps the owner that was read once. While no owner was ever read nothing is decided, and the next read asks again. |

## Checked, nothing to fix

Trackers by period and their saves, the PC clock check, dropped items and their labels, see-through bodies and air fog,
dangers for guide lines, carried blocks, the server line with a mineshaft code, the shard goal key; slayer view, quest
cleanup, RNG meter without a drop, area minibosses, ground loot, Zealot outlines; shard goals and catalogue; chest loot,
robot parts, Hollows pass, Forge timing, scrap button, mineshaft supplies; Rift gates, Temporal Pillar, the 56 buttons.

## Needs a live check

- Shard goals: syphon some shards with the Hunting Box open. If the box repaints before the chat line comes, the goal's
  count is too low by that amount until the box is read again.
- Sven's pups: their names since 0.28 are a guess (`mob.combat.sven_pups`, UNVERIFIED). A wrong name means no pup count.

## Not read

The end of `EnigmaSouls` (drawing), the game tests, most of the new unit tests, language files, `playtest.json`, `names.tsv`.
