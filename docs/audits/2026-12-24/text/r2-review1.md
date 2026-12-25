# Round 2, review of round 1: api, core, domain, testkit, bench, processor, combat, dungeons

Second reading of the round 1 changes in these modules (`git diff 2bed05178^1 c86ba7297`), with the recordings and the
reference mods open. **No fault found; no code changed.**

## What was checked

| Check | How | Result |
| --- | --- | --- |
| `Mob.boss()`, `mob.boss_line`, owner line | `MobReader` over every name tag stack in the raw recordings (117 distinct) | every slayer boss (own and others', also `Name' SLAYER BOSS`) and Arachne with her `BOSS` line is a boss; no `SLAYER MINIBOSS` is; no wrong name |
| `menu.bazaar_item` exclusions | `MenuTypes` over all 501 recorded titles | all 117 Bazaar titles keep their type; Stats, Tasks, Guide and `X ➜ Flat Bonuses` pages lose it; `Bestiary ➜ Your Island` is `bestiary` |
| Match counts | `/work/scan.sh` before and after | 29 keys changed; none lost a match except `menu.bazaar_item` (162 to 118, intended) |
| Near misses | every anchored pattern of these modules against corpus lines that share its words | 48 rows, all right not to match |
| `ProductNames` | against NotEnoughUpdates-REPO | all 326 shard names and 155 enchantment book names give the Bazaar id (one shard has no id there) |
| Claimed proofs | opened each one | real: slayer RNG meter and Boss Leveling Rewards lore, Sven Packmaster V, tab lines of The End and the Spider's Den, Arachne chat order, Fast Travel, the pet star, the mana glyph, SkyHanni's Croesus and Diana lines |
| Consumers | read every use, `platform` included | Bazaar title users are all Bazaar-only; `platform` uses none of the changed shared patterns; no pattern key, value or setting id was removed; no data override exists |
| Tests | removed assertions compared with their replacements | none weakened |

## Left as it is, for others

- `performance.distance` (off by default): of a far slayer boss only the `X's SLAYER BOSS` line is kept; the name and health
  line has no keep word now that `☠` is gone from it.
- Bestiary family pages (`The End ➜ Zealot`) still read as a Bazaar page (already in engine.md).
- A shard's price key is `SHARD_X`, and the item list has no name for it: `CustomProfit` and `NetWorthTracker` show the id
  when the item gave no name. Before round 1 the key was the shared item id, so this is no step back.
- `ProductNames.shard` compiles its patterns on each call from `PriceService.key`; small.

Unproven rows: `/work/unproven2/review1.tsv` (3).
