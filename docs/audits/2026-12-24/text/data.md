# Bundled tables

Every table added or changed since 114ffe088, and the ids and names in Java files added or changed since then.

Proof: Hypixel's own item list was not reachable from here. NotEnoughUpdates-REPO (d4765041, "NEU" below) stood in for it: every one of the
1,743 item ids in our live recordings is in it, except seven generic ones (`PET`, `RUNE`, `ATTRIBUTE_SHARD` and the like). Names and numbers were
compared with SkyHanni-REPO (cf1cf3a7), the mod named in each file, and our recordings.

| | |
| --- | --- |
| Tables checked | all changed ones: 57 data tables, plus 17 path files for guide lines |
| Item ids | every id in them and 384 different ids in Java code |
| Names in Java enums and lists | every one that looks like a game name |
| Fixed | 12 joins and tables below |
| Rebuilt from their source, same bytes | recipes, sources, minions, minion XP, essence perks, reforge fees, menu focus, collection log, fairy souls and every generated place, route and way |
| Not proven | 14 lines in the shared list of unproven text |

## Fixed

| Where | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| Prices by name (`PriceService.idForName`) | Hypixel's item list has no books and no shards, so "Looting V" or "Bogged Shard" had no price anywhere | NEU items; Bazaar ids in our recordings | `ProductNames` (new, `api.item`) knows the ids the game kept when it renamed things |
| Shards in the inventory | All have the id `ATTRIBUTE_SHARD`, which has no price | recordings | The name decides: `SHARD_...` |
| Renamed enchantments (`EnchantBlock`, `AnvilPlan`, `EnchantValue`, shopping list, recipe book, chests, corpses, gifts) | Looting, Drain, Gravity, Prismatic, Pyroclasm, Woodsplitter, Dragon Tracer, Duplex, the Vitality ones and Turbo-Cacti are other words in the id | SkyHanni-REPO `Enchants.json`, NEU | Same list for all |
| `EnchantTable` | Old top levels | SkyHanni-REPO `Enchants.json` | Taken over |
| `ShardIds` | Seven shards had an id that does not exist (Bogged, Inkling, Beetle, Field Mouse, Earthworm, Packrat, Inferno Demonlord) | NEU `attribute_shards.json` | Their Bazaar ids |
| `GiftLoot` | Chameleon and Hummingbird Shard used NEU's own ids | the same | `SHARD_...` |
| `DianaLoot`, `DianaDrops` | `MYTHOLOGICAL_DYE` is no item | NEU | `DYE_MYTHOLOGICAL` |
| `recipes.json`, `sources.tsv` | Shards under NEU's own ids, so no price and no cost | NEU `attribute_shards.json` | Bazaar ids, in the build scripts |
| `reforges.tsv` | 32 reforges missing, some stats and Mining levels old | NEU `reforges.json`, `reforgestones.json`; two tooltips in our recordings agree | Built by `tools/recipes/build_reforges.py` |
| `reforge_stones.tsv` | "Dirt Bottle" is called Bottle of Sand | recordings, NEU | Name, and two more spellings |
| Collection log, books | A book in the inventory is called "Enchanted Book" with the key `ENCHANTMENT_SMITE_6`; the log knew only `SMITE;6`, so no book was ever filled from a chest or after a drop. The old test used a key the game never gives | `PriceService.key`, recordings | Both keys lead to the slot, and one book cannot count twice |
| `collection_log.json` | "Looting New", "Arcane", "Magmarizer", "Reiterate", "Counter Strike" | SkyHanni-REPO `Enchants.json` | Looting, Woodsplitter, Pyroclasm, Duplex, Counter-Strike |

## Noted, not changed

- `ShardIds`: what was saved under the seven old ids is dropped until the menu is read again.
- `menu_focus.tsv` lists nine armor pieces that no longer exist (Flaming, Moogma and Sniper sets). Harmless.
- `mining.weight`: a collection the player has not found yet is grey, without an id, in the live menu. It stays "open the menu" instead of 0.
- Frosty and Nurse Shark: we, SkyHanni and Skyblocker say Common, NEU says Uncommon.
- Warp names and their islands are looked at in another report.
- `RecipeStacks` in `platform` (JEI and REI) shows a shard's id instead of its name and "LOOTING NEW 5" for a book; `ProductNames.shardName`
  and `enchantmentName` have the words. `platform` was not compiled in this audit.
