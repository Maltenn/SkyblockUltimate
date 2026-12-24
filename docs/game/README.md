# Game knowledge: Hypixel SkyBlock

What the game is, area by area, for building Skyblock Ultimate. Each file covers the mechanics of
one area, the data the game shows (chat, scoreboard, tab list, menus, nametags) that a mod can read,
feature ideas for a mod, and open questions.

## Sources and how sure we are

- The **official wiki (wiki.hypixel.net) closed in July 2026**; its pages now redirect to a forum
  post. The source here is the community **Fandom wiki** (hypixel-skyblock.fandom.com).
- **Second pass (2026-12-14):** all 6,309 wiki articles (revisions up to that day) were loaded
  through the wiki's own API, and 10 agents rewrote one area each, reading 40-75 pages per area,
  including the `/UI` pages that describe in-game menus slot by slot. The first pass (4-12 pages
  per area) is replaced.
- Where the wiki still doesn't support a claim it is tagged `[unverified]`. Where wiki pages
  disagree with each other, the file gives both values under "Open questions".
- **Exact scoreboard, tab-list and action-bar text, and many system chat lines, are still the
  weakest part**: the wiki rarely documents them. Boss dialogue (`[BOSS] ...`), event and some
  island messages are well covered. For the rest, use the reference mods' pattern files
  (`sources/`, local only) and live-game captures.
- Facts are summarized in our own words; nothing is copied wholesale from the wiki.

## Areas

| File | Covers | Notes |
| --- | --- | --- |
| [islands-events-mayors.md](islands-events-mayors.md) | Every island and unlock, Fast Travel warps, Abiphone, SkyBlock clock formulas, full event calendar, all mayors/ministers and perks, elections | Election history on the wiki stops around year 257: read the current mayor in game or from the API |
| [skills-collections-progression.md](skills-collections-progression.md) | Skill XP tables (1-60, Catacombs, Runecrafting, Social), Hunting, collections, bestiary, museum, fairy souls (267 in the snapshot; 295 after 0.28, see guides/fairy-souls.md), essence, harp, stats, SkyBlock Level, profile modes, Bingo | Skill level-up and collection chat lines not on the wiki |
| [combat-slayers.md](combat-slayers.md) | Damage/EHP/ferocity/mana formulas, bestiary, every slayer boss and tier (incl. Tarantula V), slayer levels, RNG meter, Spider's Den, The End, dragon loot weight, Zealots | Slayer quest chat and "Spawned by" nametag unverified |
| [dungeons.md](dungeons.md) | Catacombs XP, classes, floors, score formula, every puzzle with solutions, every boss F1-F7/M7 by phase, chests, Croesus, RNG meter, stars | Scoreboard/tab text and system chat for secrets/keys unverified |
| [crimson-kuudra-rift.md](crimson-kuudra-rift.md) | Crimson Isle factions, reputation, quests, minibosses, Dojo, attributes (Hunting Box system), Kuudra tiers/phases/loot, the Rift zones, Rift Time, Enigma Souls, Timecharms, Vampire slayer | |
| [mining.md](mining.md) | Mining formulas, reworked HotM tree, commissions, Forge recipes, Dwarven events, Crystal Hollows, Glacite mineshafts and corpses, fossils, drills | Forge/commission completion chat not on wiki |
| [farming-garden.md](farming-garden.md) | Fortune, crops, tools, Garden levels/plots, 137 visitors, composter, pests, Greenhouse and mutations, chips, Jacob's contests, Anita | Garden scoreboard/tab text unverified |
| [fishing-foraging-hunting.md](fishing-foraging-hunting.md) | Rods and parts, sea creatures by location with spawn messages, all 18 trophy fish, hotspots, Galatea foraging, Heart of the Forest, Hunting skill, shards and tools | |
| [economy-minions.md](economy-minions.md) | Purse, bank tiers and interest, Bazaar and AH rules, Booster Cookie, Bits, Fame, Dark Auction, sacks, minions, fuel, upgrades, slots | Per-minion speed table not in the text snapshot: read it from the game |
| [items-gear.md](items-gear.md) | Rarities, item data, Recombobulator, books, reforges and stones, power stones, enchants, Experimentation Table, pets, accessories and Magical Power, sets, equipment, stars, gems | Pet XP table and pet chat lines not on wiki |

## How-to guides

Step-by-step guides (how to do things, in what order, and when each fact last changed) live in
[guides/](guides/README.md), with a coverage list (topics, status, priority) and a research log.
Written so far: [Abiphone contacts](guides/abiphone-contacts.md), [SkyBlock Level](guides/skyblock-level.md),
[first day](guides/first-day.md), [fairy souls](guides/fairy-souls.md),
[islands and travel scrolls](guides/islands-and-travel-scrolls.md), [skills](guides/skills.md), [slayers](guides/slayers.md),
[dungeons](guides/dungeons.md), [mining chapters](guides/mining-chapters.md), [the Garden](guides/garden.md),
[accessories](guides/accessories.md), [making money](guides/making-money.md), [collections](guides/collections.md),
[Heart of the Mountain](guides/heart-of-the-mountain.md), [commissions](guides/commissions.md), [Crystal Hollows](guides/crystal-hollows.md), [Glacite Tunnels](guides/glacite-tunnels.md),
[Jacob's contests](guides/jacobs-contests.md), [fishing](guides/fishing.md), [Fishing Outpost chapters](guides/fishing-outpost-chapters.md),
[Crimson Isle](guides/crimson-isle.md), [the Rift](guides/rift.md), [the Museum](guides/museum.md), [pets](guides/pets.md), [minions](guides/minions.md),
[Hoppity's Hunt with the Chocolate Factory](guides/hoppity.md) and [the events calendar](guides/events-calendar.md). The
[coverage list](guides/README.md#coverage) shows what is still to come. Sources there include the second community wiki,
<https://hypixelskyblock.minecraft.wiki/>.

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

- Close each file's "Open questions", mostly by reading the reference mods' patterns and
  capturing scoreboard, tab list and chat in the live game.
- Build a string catalogue (chat messages, scoreboard and tab-list patterns) from the reference
  mods and live captures, because the wiki does not document it well.
