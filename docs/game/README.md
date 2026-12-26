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
| [skills-collections-progression.md](skills-collections-progression.md) | Skill XP tables (1-60, Catacombs, Runecrafting, Social), Hunting, collections, bestiary, museum, fairy souls (295), essence, harp, stats, SkyBlock Level, profile modes, Bingo | Skill level-up and collection chat lines not on the wiki |
| [combat-slayers.md](combat-slayers.md) | Damage/EHP/ferocity/mana formulas, bestiary, every slayer boss and tier (incl. Tarantula V), slayer levels, RNG meter, Spider's Den, The End, dragon loot weight, Zealots | Slayer quest chat and "Spawned by" nametag unverified |
| [dungeons.md](dungeons.md) | Catacombs XP, classes, floors, score formula, every puzzle with solutions, every boss F1-F7/M7 by phase, chests, Croesus, RNG meter, stars | Scoreboard/tab text and system chat for secrets/keys unverified |
| [crimson-kuudra-rift.md](crimson-kuudra-rift.md) | Crimson Isle factions, reputation, quests, minibosses, Dojo, attributes (Hunting Box system), Kuudra tiers/phases/loot, the Rift zones, Rift Time, Enigma Souls, Timecharms, Vampire slayer | |
| [mining.md](mining.md) | Mining formulas, reworked HotM tree, commissions, Forge recipes, Dwarven events, Crystal Hollows, Glacite mineshafts and corpses, fossils, drills | Forge/commission completion chat not on wiki |
| [farming-garden.md](farming-garden.md) | Fortune, crops, tools, Garden levels/plots, 137 visitors, composter, pests, Greenhouse and mutations, chips, Jacob's contests, Anita | Garden scoreboard/tab text unverified |
| [fishing-foraging-hunting.md](fishing-foraging-hunting.md) | Rods and parts, sea creatures by location with spawn messages, all 18 trophy fish, hotspots, Galatea foraging, Heart of the Forest, Hunting skill, shards and tools | |
| [economy-minions.md](economy-minions.md) | Purse, bank tiers and interest, Bazaar and AH rules, Booster Cookie, Bits, Fame, Dark Auction, sacks, minions, fuel, upgrades, slots | Per-minion speed table not in the text snapshot: read it from the game |
| [items-gear.md](items-gear.md) | Rarities, item data, Recombobulator, books, reforges and stones, power stones, enchants, Experimentation Table, pets, accessories and Accessory Power, sets, equipment, stars, gems | Pet XP table and pet chat lines not on wiki |

## How-to guides

Step-by-step guides (how to do things, in what order, and when each fact last changed) live in
[guides/](guides/README.md), with a coverage list (topics, status, priority) and a research log.
All 49 are written and were checked by a second reader on 2026-12-25; the [coverage list](guides/README.md#coverage)
says what is still open in each, and [what Hypixel has announced](guides/README.md#announced-not-in-the-game-yet) but not released. They read [both wikis whole](guides/read-sources.md), the second being
<https://hypixelskyblock.minecraft.wiki/>. Where a guide and an area file differ, the later Checked date wins.

- [Every Abiphone contact](guides/abiphone-contacts.md)
- [Raising SkyBlock Level fast (every XP source)](guides/skyblock-level.md)
- [First day: from new profile to first minion upgrades](guides/first-day.md)
- [Fairy souls: all of them, by island and route](guides/fairy-souls.md)
- [Unlocking every island and Fast Travel scroll](guides/islands-and-travel-scrolls.md)
- [Skills 0 to 50 the cheapest way, each skill](guides/skills.md)
- [Collections that unlock key recipes](guides/collections.md)
- [Slayers: first boss of each, gear and order](guides/slayers.md)
- [Dungeons: entry to F7, class picks, gear by floor](guides/dungeons.md)
- [Mining Remastered: Golemforge and Deep Caverns chapters](guides/mining-chapters.md)
- [Heart of the Mountain and powder, best path](guides/heart-of-the-mountain.md)
- [Commissions and Dwarven Mines progression](guides/commissions.md)
- [Crystal Hollows: Nucleus run and gemstones](guides/crystal-hollows.md)
- [Glacite Tunnels, mineshafts and fossils](guides/glacite-tunnels.md)
- [Garden: levels, visitors, milestones, pests](guides/garden.md)
- [Jacob's contests: medals and brackets](guides/jacobs-contests.md)
- [Fishing: rods, sea creatures and trophy fish](guides/fishing.md)
- [Fishing Outpost chapters for new players](guides/fishing-outpost-chapters.md)
- [Crimson Isle: factions, reputation and minibosses](guides/crimson-isle.md)
- [The Rift: every Enigma Soul and Timecharm](guides/rift.md)
- [Museum: donations and milestones](guides/museum.md)
- [Pets: leveling, Kat upgrades, best pets per area](guides/pets.md)
- [Accessories and Accessory Power, cheapest path](guides/accessories.md)
- [Magic Find and Pet Growth after the 0.27.3 and 0.28 reworks](guides/magic-find-pet-growth.md)
- [Minions: best setups and upgrades](guides/minions.md)
- [Bestiary milestones](guides/bestiary.md)
- [Hoppity's Hunt and the Chocolate Factory](guides/hoppity.md)
- [Events calendar: what to do at each event](guides/events-calendar.md)
- [Mayors: which perks change what you should do](guides/mayors.md)
- [Making money at each stage](guides/making-money.md)
- [Foraging: the Park, Galatea and Heart of the Forest](guides/foraging.md)
- [Hunting: shards, attributes and fusion](guides/hunting.md)
- [Bingo profiles](guides/bingo.md)
- [The Private Island: size, tools, storage, visitors](guides/private-island.md)
- [Quests from NPCs across islands (one per island)](guides/npc-quests.md)
- [Dungeon runs: puzzles, secrets and an S+ score](guides/dungeon-runs.md)
- [Master Mode: floors, gear and stars](guides/master-mode.md)
- [Kuudra: gear, roles and phases per tier](guides/kuudra.md)
- [Gear by stage: armor, weapons and equipment](guides/gear-progression.md)
- [Upgrading items: reforges, stars, gems, books and recombobulators](guides/item-upgrades.md)
- [Enchanting and the Experimentation Table](guides/enchanting.md)
- [The Forge: what to make and when](guides/forge.md)
- [Diana and the Mythological Ritual](guides/diana.md)
- [Dragons and The End](guides/dragons-and-the-end.md)
- [Bazaar, Auction House and Dark Auction](guides/trading.md)
- [Booster Cookies, Bits, Fame, potions and God Potions](guides/cookies-bits-potions.md)
- [The Greenhouse: mutations and chips](guides/greenhouse.md)
- [Dojo, Melody's Harp and other skill tests](guides/skill-tests.md)
- [Ironman, Stranded and co-op profiles](guides/profile-types.md)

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
