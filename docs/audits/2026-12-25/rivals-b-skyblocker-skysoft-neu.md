# Skyblocker, Skysoft and NotEnoughUpdates-REPO since 2026-11-20

Every commit since 2026-11-20 against our own code (#1496). Skysoft is read for ideas and facts only. Releases, builds and
pure refactors are at the end of each table. "Had it" means that our code or data was read and covers the case; nothing here
was checked on the live server.

## Fixed here

| Ours | Fault or gap |
| --- | --- |
| Wiki lookup | An enchanted book opened a page made from its id (`Looting New Enchantment`, `Syphon Enchantment`, `Wise Enchantment`) |
| Consumable protection | Items that still grow were guarded only above the value limit. New setting `items.protect_use.evolving`, on |
| Confirmation prompts | A choice that carries the game's click packet instead of a command had no key |
| Ghosts | A sack compactor made the same loot count twice, raw and enchanted |
| Spade guess | A rough search area stayed next to the real burrow unless that was within 3 blocks |
| Hotspot Radar | A flame sent again after a newer one bent the curve |
| Pickobulus, mining ticks | Copper ore and the raw copper, iron and gold blocks were unknown (strength still an estimate) |
| `tools/collection/build_catalog.py` | A rebuild dropped the hand-added Packmaster Soul of #1410 |

## Skyblocker

| Commit | What it was | Verdict |
| --- | --- | --- |
| e37d416 | NPC prices only in the chest value | had it: menu value follows the valuation |
| 44d1adf | Wiki link of enchanted books | fixed here |
| 52b90da | Sweep card only with an axe in hand | had it |
| 0acb370 | Sack prices of items that share a name | had it: the Bazaar item wins |
| 4b60385 | Bazaar orders with "claim into Sacks" as last line | does not apply: we read the Filled line |
| 6549062 | Item list sorts pets by type and rarity | does not apply: the recipe book sorts by name |
| 9e4c51d | Rooms renamed to Pirate and Pipes | had it |
| a3b256f | No leap to dead or offline players | does not apply: we never click, both are dimmed |
| 05be178 | Not Very Moldy Bread protected | fixed here, with the other five growing items |
| 6ea54b9 | Sparkling mobs with hidden names | had it: only visible names are read |
| 85766a6 | Sky Mall titanium line without a full stop | had it |
| 30fce81, 3596e7c, f3ed911 | Quiz: Golemforge fairy souls, number of minions | had it (15 souls, 61 to 69 minions) |
| 26b49e7 | Prompts that answer with a click packet | fixed here |
| 9821024 | Scorpius books as rare drops | had it: Giant Killer VII in the reward list, Sharpness VII in the collection log |
| a88be8b | Gold Mine is now Golemforge | had it |
| 20a04bd, fbc26f1 | New minion types and icons | had the types; icons in the player list are not part of this review |
| 68bde01 | Profile viewer sorts accessories | does not apply |
| cb8a0fb | Brass in the tab list | had it |
| 5dea118 | Boulder solver, off the main thread | does not apply: own solver (read briefly) |
| 3284537 | Accessory bag title and missing filler | had it |
| 5209480 | Sweep warning right after loading | does not apply: no such warning |
| 9101851, 9011baf | Short names of the 0.28 enchantments | had it |
| 1a84f65 | New ores for the Pickobulus | fixed here |
| e3163bb | New Sven minibosses | had it |
| 6c4e08d, 51fece1 | Bits prices, enrichment swapper removed | had it: prices are read from the shop |
| f6fa569 | Mort's first line starts the run | had it |
| 8f54a5a | Class lost when a player dies | had it |
| fb2e2ae | Claw and Helix fossils removed | had it |
| ad4ad27 | Magic Find without a percent sign | had it |
| 2ba8ff9 | McGrubber stacks and prices with commas | does not apply: stacks come from the menu and chat |
| a153871 | One or two spaces in ability names | had it |
| 8cbd9c4 | Special rarity pets broke the profile viewer | does not apply: ours has no failing rarity table |
| 53a0499 | Room preview fixes | new feature, listed below |
| 4b0ed38 | Discord emblem | new feature, listed below |
| 1b15c97, ca3affe, 8e30cde | Player list | left to the player list work |
| 67c8ecc, 10e6927, 666dad2, d6bb005, 4df58c1, e2defed, 6cb5f22, 9f6cc6d, 90d63eb, 6d458f9, 7602759, 23ea712, 848fc8e, 69c8174, b0d519e, 07195db, d0b9c75 | Their own loading, wording, rendering, downloads and libraries | does not apply |
| a82a6ab, c8492e4, a184c97, f2c04de | Releases and the port to 26.3 | skipped |

## Skysoft

| Commit | What it was | Verdict |
| --- | --- | --- |
| b0a14ae | Items a sack compactor used up left in the profit | fixed here for Ghosts; slayer, fishing, Garden, wood, gems, hunting, Diana and custom trackers had it |
| d2353dc | Blocks cut off world labels | had it: labels that show through walls are drawn on top |
| 6eee9f4 | Wrong spade guess stays when a burrow appears within 50 blocks | fixed here for search areas; a guess that names one block stays exact |
| 76af066 | Repeated trail particles | fixed here for the Hotspot Radar; the spade and the Egglocator had it |
| d248527 | Chronomatron read twice on a full menu update | does not apply: we compare whole menus (read briefly) |
| 6896921 | Item ids with a colon in the item list | does not apply: names lead to ids, none are split |
| baf5828, bd07a30, 900b49d | Release and build | skipped |

## NotEnoughUpdates-REPO

Every generator that reads it was run on `d4765041`. Our bundled data came from `f03698a9` and `e36b8e31`.

| Data | Result |
| --- | --- |
| Recipes (4,229), enchantments, reforges and their fees, item sources, minions (69), pet skills, fairy souls, bestiary, shards | no difference |
| Essence perks | only the commit in the header, not kept |
| Collection log | the rebuild lost Packmaster Soul; the tool is fixed and the file is unchanged |

| Commit | What it was | Verdict |
| --- | --- | --- |
| 4ac32841 | Sven Packmaster has a tier V | had it (#1410) |
| 7d3fcf5b, 7a8a50f4, ccd3935b | Wolf skins, Snowrider rune, item models | does not apply: no bundled fact |
| f37dde5a | Raw Gold and Raw Iron | had it: no recipe changes |
| 87e5aea2 | Teleporter places | does not apply: ours have another source |
| d4765041 | `calendar.json` removed | does not apply: we never read it |
| older, up to e36b8e31 | 0.28 items, recipes, dye colors, Fresh Air RNG score, wiki links, crop ids | had it: in the base our data was built from |

## New features, not built

- A preview of a dungeon room outside the dungeon (Skyblocker 53a0499).
- An emblem for linked Discord users (Skyblocker 4b0ed38).
- McGrubber: an orb gives 25 + 40 Motes per stack (Skyblocker 2ba8ff9). Ours remembers what it saw instead of knowing the formula.
  **Built (#1504):** the formula is known, what was seen wins.
