# PR 1500 review: world, fishing, mining, items, tools

Scope: `git diff c82bbc7fc 19a662a88` in those folders. Nothing here was checked on the live server.

| Where | What was wrong | Now |
| --- | --- | --- |
| `world.diana_loot` | Claws supercrafted into the inventory were never settled, because no sack line names them. For 40 seconds the next real Enchanted Ancient Claws counted as crafted and were lost from the profit | What a menu moved into the inventory settles the craft, as My profit already did |
| `world.diana_burrows`, chain step | A burrow lost its step and chain end color when another one lay closer to that step, even when the other one belonged to the step of another chain | Only burrows that match the same step compete for it |
| `world.diana_burrows`, spade guess | An area guess now counts as found within its radius plus 3 blocks (up to 15) of a known burrow. The first estimate, after eight points, could land there and end the whole cast, so the better later points were ignored | Only a guess that names a block ends the cast |

## Checked, nothing to fix

- Supercraft, sack line, sack compactor and chat line together: each claw counts once, and a drop beside the craft still counts.
- `FoundCoins` as Diana profit uses it, and crown coins on NPC prices (also in Diana history).
- Rough guess and a new burrow within 50 blocks: Skysoft does the same. One block guesses and arrows keep 3 blocks.
- Hotspot flames, "an a" in treasure lines, raw ore blocks (blocks proven by Skyblocker, strength marked as an estimate),
  growing items (the same six ids as Skyblocker), wiki titles of enchanted books, Magic Find title check, Packmaster Soul in the catalog tool.

## Needs a live check

- Supercraft Enchanted Ancient Claws during Diana with and without room in the sack: the profit must not change, and the next claw must count.
- A new burrow within 50 blocks of an area guess removes the guess, also when it starts another chain. Cast again and see whether the first area comes back.
- Copper and raw ore strength at the Golemforge.
