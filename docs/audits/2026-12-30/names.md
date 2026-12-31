# Names that never match (2026-12-30)

Links between two parts of the mod, and between game text and our tables, that compare two spellings of one thing.

Checked with throwaway scripts against Hypixel's item list (5,962 items), the Bazaar (2,263 products),
NotEnoughUpdates-REPO, SkyHanni-REPO and every item in our recorded menus (1,638 ids).

## Fixed

| Where | What the player saw | Proof |
| --- | --- | --- |
| `ItemCatalog.idsForName` | A drop, chest or auction known by name only had no price or the wrong one: Terminator, Warden Helmet, Yeti Sword, Spirit Boots, Adaptive Blade, Bonzo's Mask and others meant the fragged copy (`STARRED_...`), God Potion the soulbound one. | Hypixel's item list has two ids for these names; our recording shows the God Potion as `GOD_POTION_2`. |
| `visitor_rewards.csv`, `VisitorRewards` | The visitor guard never knew two of its default rewards: the game calls them Brass Dye and Farming Growth Boost since patch 0.28. A saved list with the old names works too. | Hypixel's item list. |
| `PetXp`, `PetLevelProfit` | The tooltip of the equipped T-Rex or Iron Golem never showed XP per hour and the time to the next level. The item says `TYRANNOSAURUS` and `GOLEM`, the pet card says the name. | Item ids in NotEnoughUpdates-REPO; names from a recording (Iron Golem) and Skysoft (T-Rex). |
| `ProfileCapture`, `DropNames`, `PriceTooltips`, `ExpShareReading` | The same two pets and Montezuma had no picture or price where only the name is known. One place turns a name into a type now: `PetSkills.typeOf`. | As above. |
| `fishing.notices.light` | "When bait needs changing", the default, could never speak: it waited for Light and Dark Bait, which are Legendary and Epic Bait now. No bait depends on the time of day any more, so the choice is gone instead of repaired. Off (default) and Every change stay. | Lore of both baits in our recorded Bait Sack. |

Tests with the real publisher and the real reader: `PetNamesTest` in `bench` (tab list, Pet card, tooltip).
The others: `PriceServiceTest`, `VisitorRewardsTest`, `FishingNoticesTest`, `TamingCapTest`.

## Checked and fine

- Shards, fusions, enchantments (names, jobs, worth), reforges and their stones, minions, Diana blades: every row exists in the
  game's lists. Not in ours and rightly so: vanilla or removed books (Looting without `_NEW`, Telekinesis, Smelting Touch and so on).
- Sea creatures: every catch message of SkyHanni-REPO is in our table.
- Islands: every comparison with an id of ours goes through `Islands.id`; the others use live modes that exist.
- States and kinds that features publish as words: every word a reader waits for is published somewhere.
- Slayer bosses (the tier is cut off), garden crops, Stoneworm and Scatha, trophy fish of a faction quest, Dolphin and Guardian checks.

## Still open

- "Salmon" armor by name means the old epic set, not `_NEW`. Nothing recorded says which one drops say.
- `pet_skills.tsv` has no row for `FRACTURED_MONTEZUMA_SOUL` and a few pets that only NotEnoughUpdates lists (Frost, Glacial, Subzero and
  Droplet Wisp, Eagle): no skill is shown for them.
- `visitor_needs.csv` has no row for 39 visitors of SkyHanni-REPO, because its list names no items for them either.
