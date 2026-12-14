# Game knowledge: Hypixel SkyBlock

What the game is, area by area, for building Skyblock Ultimate. Each file covers the mechanics of
one area, the data the game shows (chat, scoreboard, tab list, menus, nametags) that a mod can read,
feature ideas for a mod, and open questions.

## Sources and how sure we are

- The **official wiki (wiki.hypixel.net) closed in July 2026**; its pages now redirect to a forum
  post. The source here is the community **Fandom wiki** (hypixel-skyblock.fandom.com).
- Researched 2026-12-14 by 10 parallel research agents. The fetch tool allows about 100 page reads
  an hour across all agents, so the **first pass read only 4 to 12 pages per area**. A second pass
  is planned to fill the gaps each file lists under "Open questions".
- Some Fandom copies the fetch tool returned were older snapshots (for example, Fishing and
  Foraging pages without the 2025 changes). Check newer systems against the live game.
- Claims are tagged by where they came from: `[wiki]` = read on a wiki page; `[recall]`,
  `[prior]`, `[background]`, `[recalled]` or `[unverified]` = the agent's general knowledge, not
  checked. Untagged sections in early files are mostly wiki-based but should be treated as
  unverified until the second pass.
- **Exact chat, scoreboard and tab-list wording is the weakest part**: the wiki rarely documents
  it. The reliable source for those strings is the regex/pattern files in the reference mods
  (`sources/`, local only) and captures from the live game.
- Facts are summarized in our own words; nothing is copied wholesale from the wiki.

## Areas

| File | Covers | First-pass depth |
| --- | --- | --- |
| [islands-events-mayors.md](islands-events-mayors.md) | Islands and locations, travel, SkyBlock calendar and time math, scheduled events, mayors and elections | Calendar and election math solid; warps, newer islands and perk lists thin |
| [skills-collections-progression.md](skills-collections-progression.md) | Skills and XP curves, collections, bestiary, museum, fairy souls, essence, stats, SkyBlock Level, profile types, Bingo | Skills, collections, Bingo solid; SkyBlock Level and profile modes unverified |
| [combat-slayers.md](combat-slayers.md) | Damage, mobs, bestiary, slayer system and every slayer boss, Spider's Den, The End | Revenant, Voidgloom, Inferno, Bloodfiend solid; Tarantula, Sven stats, dragons missing |
| [dungeons.md](dungeons.md) | Catacombs: floors, classes, rooms, secrets, score, puzzles, bosses F1-M7, loot | Score, requirements, chests solid; puzzles and bosses F1-F6 mostly unverified |
| [crimson-kuudra-rift.md](crimson-kuudra-rift.md) | Crimson Isle factions and Dojo, attributes, Kuudra tiers and phases, the Rift | Kuudra, Dojo, Rift Time solid; Rift zones and Crimson quests thin |
| [mining.md](mining.md) | Mining stats, Dwarven Mines, Crystal Hollows, Glacite, Heart of the Mountain, powders | HotM fully documented; commissions, Forge, Glacite missing |
| [farming-garden.md](farming-garden.md) | Farming fortune, crops, tools, the Garden, visitors, composter, pests, Jacob's contests | Pests, composter, contests solid; visitors list and tools thin |
| [fishing-foraging-hunting.md](fishing-foraging-hunting.md) | Fishing stats and sea creatures, trophy fishing, foraging and Galatea, Hunting and shards | Thinnest file: trophy fish, foraging rework and Hunting mostly missing |
| [economy-minions.md](economy-minions.md) | Coins, bank, Bazaar, Auction House, Booster Cookie and Bits, Dark Auction, minions and fuel | Bazaar, bank, fuel, cookie solid; AH fees, minion upgrades thin |
| [items-gear.md](items-gear.md) | Rarities, item data (NBT), reforges, enchants, Experimentation Table, pets, accessories and Magical Power, gear | Rarity, accessories, pets, enchants solid; stars, armor sets, weapons missing |

## Cross-cutting findings for the mod

1. **Most game state is computable or readable without guessing.** The SkyBlock calendar is
   deterministic (1 SkyBlock year = 124 real hours; epoch Unix 1560275700), so event timers can be
   computed locally and re-synced from the scoreboard date. Island comes from the Hypixel Mod API
   or `/locraw`.
2. **Item state lives in the item's custom data** (id, uuid, enchantments, modifier, potato
   books, recombobulated, gems, stars). Read it there, behind one adapter, never by parsing lore.
3. **Prices come from the public Hypixel API** (Bazaar, auctions) plus a lowest-BIN source. Many
   feature ideas (minion profit, slayer/kuudra/dungeon profit, compost, visitors) depend on them,
   so a price service belongs in the foundation.
4. **Every area has the same feature shapes**: trackers (drops, XP/hour, profit), timers and
   reminders, HUD readouts of scoreboard/tab data, waypoints, and highlighters/solvers. This
   supports the module/HUD/world-render foundation already planned.
5. **Rules line**: information display is fine; anything that clicks, fishes, farms, mines or
   accepts for the player is automation and banned. Each file marks such ideas "rules risk".

## Next steps

- Second research pass per file, on the pages each file lists as unread.
- Build a string catalogue (chat messages, scoreboard and tab-list patterns) from the reference
  mods and live captures, because the wiki does not document it well.
