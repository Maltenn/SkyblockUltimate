# Round 2, review of round 1: everyday, items, garden, foraging, mining, fishing, world

Read again with the recordings and the reference mods open: every line round 1 changed in these seven modules
(`git diff 2c857530a c86ba7297`, 155 files), and the data tables that came with it.

| | |
| --- | --- |
| Patterns whose expression changed | 18, plus 5 new ones: each run over all recordings and reference strings, before and after. None lost a line it matched before |
| Labels raised to VERIFIED in the changed files | 169: each has a line in a recording that it matches |
| Labels raised to OBSERVED | the named file opened for a sample of 8 (DNA Analyzer, Autopet rules, Myth the Fish, the dye, mining ability, Carnival prompt, Volt and Odonata skins): all true |
| Tables compared with their source | enchantment ids (142 books) and top levels (all of `Enchants.json`), shard product ids (325), reforge stones and fees, head skins, the three warp lists |
| Faults fixed | 3 |
| Not proven, new | 2 lines in the shared list |

## Fixed

| Where | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| `domain` `WarpCatalog`, `features/world` `warps.csv`, `features/everyday` `warp_aliases.csv` | The three lists did not hold the same words. Ten words that `/sbu area` and the short commands know (`trees`, `foraging`, `canyon`, `torrhus_canyon`, `spring`, `deeper`, `mound`, `dragon`, `sepulture`, `safari`) were not completed after `/warp`; `crystal_nucleus` stood in `warps.csv` alone | SkyHanni-REPO `constants/Warps.json`: its `warpCommands` has the ten and not `crystal_nucleus` | The ten added to `WarpCatalog`, `crystal_nucleus` removed. `WarpCatalogTest.theFeaturesKnowTheSameWords` reads both feature files and fails on the next difference (`hub` needs no short command) |
| `warp_aliases.LICENSE.txt`, `EnchantTable` | The first did not say what came from where; the top levels taken from SkyHanni-REPO had the licence's name in a comment and no notice | rule 4 | One opening sentence; `data/items/enchant_levels.LICENSE.txt` |
| `DarkAuctionItems` | A book level written in digits is now parsed as a number; a long run of digits would throw | the code | Levels of up to three digits only |

`docs/everyday.md` lists the short command `safari` now.

## Looked for and not found

- **Saved data.** The warp ids `gold` and `galatea` became `golem` and `moonglade`: saved landings are read through
  the alias, so they survive. Collection log slots are saved by source and item id, so the five corrected names
  change nothing saved. An older Diana save with `MYTHOLOGICAL_DYE` is priced and named; it stays a second row beside a
  new dye, which nobody will meet.
- **Matching too much.** `chat.format.public` now takes `Word: text` without level and rank for a player. In our
  recordings all 43 such lines are players and no server line fits; a server line of exactly one word before the colon
  would be styled as chat. Both features that use it are off by default. `world.warp.menu_locked` takes
  "Scroll bought from NPC!": in the recordings that line stands only on locked warps.
- **Tables.** `reforges.tsv` has a Divine column now; `ReforgeTable` reads twelve columns. Every stone name is the
  item's name in NotEnoughUpdates-REPO, and "Bottle of Sand" is in our Bazaar recording.
- **The maxed skill line** is the whole XP, as SkyHanni `SkillApi.kt` `onUpdateMax` reads it, and all four recorded
  values are above the XP of their top level.

## For others

- `GiftLoot.java` still says in a comment that `sources.tsv` holds `ATTRIBUTE_SHARD_` ids; it holds `SHARD_` ids now.
- The Fusion Box rule (shards only in slots 9 to 44) rests on the Hunting Box; already in round 1's list.
