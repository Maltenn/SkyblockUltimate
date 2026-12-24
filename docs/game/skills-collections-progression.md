# Skills, Collections and Overall Progression

> **Out of date in places (organizer, 2026-12-20):** the Collections section is pre-0.28 (`x/83`, old mining tiers). 0.28 (2026-12-08) added the Copper Ingot collection and cut or reshuffled Iron, Gold, Lapis, Cobblestone, Coal and Sand tiers; every tier and key unlock from Hypixel's game data 0.28.0.13 is in [guides/collections.md](guides/collections.md), and SkyBlock Level maximums after 0.28 are in [guides/skyblock-level.md](guides/skyblock-level.md). The guides win where they differ.

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Skills, Skills/UI, Skill XP Calculation, Hunting, Hunting/Skill UI, Hunting/Leveling Rewards, Attributes, Carpentry, Taming, George, Collections, Collections/UI, Collections/List, Bestiary, Bestiary/UI, Museum, Museum/Milestones, Curator/UI, Fairy Souls, Fairy Souls/UI, Essence, Stats, Magical Power, Harp, Melody/UI, SkyBlock Levels, SkyBlock Levels/UI, SkyBlock Levels/Tasks, SkyBlock Guide, Settings, Profile, Profile/UI, Co-op, Ironman, Stranded, Bingo.
>
> Wiki caveats: several pages carry an "Outdated" banner (Museum, Fairy Souls, Stranded). Stat icons and many chat messages are not on the wiki; those items are tagged `[unverified]`. Chat/action-bar strings that are not quoted from a wiki page must be checked in game before a mod depends on them.

## Overview

SkyBlock progression is a set of parallel number-go-up systems, and nearly all of them feed one meta number, the **SkyBlock Level** (1 level per 100 SkyBlock XP, hard cap 500).

- **Skills** (12 real skills plus 2 cosmetic ones) give coins, stats, unlocks and SkyBlock XP per level.
- **Collections** (cumulative item counts) give recipes and 4 SkyBlock XP per tier.
- **Fairy Souls, Museum, Bestiary, Magical Power, Pet Score, Minions, Harp, Dojo, Garden, Heart of the Mountain/Forest** and dozens more all pay SkyBlock XP once (see the task table).
- **Stats** (Health, Strength, Fortunes, Wisdoms ...) come from gear, skills, pets and accessories and decide how fast the next activity goes.
- **Profile types** (Classic, co-op, Ironman, Stranded, Bingo) change what is allowed (trading, Auction House, Bazaar, Museum, travel).

The in-game guide for all of this is the **SkyBlock Guide** (7 stages, 1,619 tasks in total, each stage unlocks at 50% completion of the previous one) and the **SkyBlock Levels** menu.

## Mechanics

### Skills overview

The wiki counts twelve skills. Ranks and cap numbers below are current as of the 2026 pages.

| Skill | Base max level | Main XP source | Per-level rewards (besides coins and SkyBlock XP) |
| --- | --- | --- | --- |
| Combat | 60 | Killing mobs, slayer bosses, combat minions, Bestiary milestones | Crit Chance, +% damage to mobs |
| Farming | 60 (base cap 50, +10 via Anita's Shop upgrades) | Harvesting natural crops, shearing sheep, farming minions | Health, Farming Fortune |
| Fishing | 50 | Fishing up loot, killing sea creatures, fishing minions | Health, Treasure Chance, unlocks sea creatures |
| Mining | 60 | Mining ores/stone, Commissions and milestones, Snow Minions | Defense, Mining Fortune, unlocks reforge stones |
| Foraging | 54 (the Skills table prints LIV) | Chopping trees, picking flowers, foraging minions | Strength, Foraging Fortune |
| Enchanting | 60 | Enchanting table, anvil with books (book+book gives none), Experimentation Table | Intelligence, Ability Damage, +% XP orbs, unlocks enchantments |
| Alchemy | 50 | Brewing potions, Alchemy minions | Intelligence, +% potion duration |
| Carpentry | 50 | Crafting items (3% of NPC sell value of ingredients) | Health, furniture recipes |
| Taming | 60 (base 50, raised by George) | Pet XP gained (pets get a quarter of any skill XP) | Pet Luck, extra pet XP, Exp Share rate |
| Hunting | 50 | Hunting mobs, fusing and syphoning shards, Trap/Salt milestones | Hunter Fortune, Charm chance |
| Dungeoneering (Catacombs + 5 classes) | 50 (class levels separate) | Dungeon runs | Health, +% stats of dungeon items |
| Runecrafting (cosmetic) | 25 | Runic mobs and bosses (Ender Dragons), fusing runes | Higher level runes |
| Social (cosmetic) | 25 | Unique visitors on your island, visiting others | Amelia's Shop items and coins |

Facts:
- Hunting was added on 2025-06-05 (alpha) / 2025-06-23 (live, v0.23). Its max level is 50 and it uses the universal XP table.
- Foraging's wiki table says level 54; the other pages state 50 for Foraging in older text. The Skills page of this snapshot is authoritative: `LIV (54)`. `[unverified]` whether the cap was raised again by a 2026 update.
- Skill average (SkyBlock Menu, Skills item) is the mean over all skills except Social, Runecrafting and Dungeoneering. Carpentry became non-cosmetic and counts for Health since 2022-08-18. Hunting is a normal skill in the table.
- Runecrafting and Carpentry used to scale XP by rank; the rank multipliers still listed for Runecrafting are Default x1.0, VIP x1.1, VIP+ x1.25, MVP x1.5, MVP+ x2, MVP++ x3 (unranked players are stuck at Runecrafting level 3).
- Players get no combat XP for mobs killed on the Private Island (since 2020-05-21).
- There is an internal "level 0" (50 XP is needed for level I).

### Skill XP formulas

`Skill XP = BaseExp x CookieBoost x PotionBoost x PetBoost x ReforgeBoost` (Skill XP Calculation page).

- Booster Cookie factor 1.2 when the cookie buff is active.
- Skill XP Boost potions give Wisdom: +5/+10/+20 (potion tiers I-III, 12/24/36 minutes), displayed as 1.05/1.1/1.2 in the formula page. Potions exist for Farming, Mining, Combat, Foraging, Fishing, Enchanting, Alchemy (gifts).
- Pets: Rabbit (Farming), Silverfish (Mining), Wolf (Combat), Squid (Fishing), Ocelot (Foraging), Guardian (Enchanting); there is no Alchemy pet.
- Wisdom stats exist for every skill: Combat, Farming, Fishing, Mining, Foraging, Enchanting, Alchemy, Carpentry, Runecrafting, Taming, Social, Hunting.
- Bestiary combat XP is not affected by Combat Wisdom but by pet XP boosts.
- Example from the Wheat page: collecting Wheat gives +4 Farming XP.
- Past boosts: +20% skill XP March-October 2020, 2x skill XP 2021-06-23 to 2021-07-02.

### Universal skill XP table (all skills except Runecrafting, Social, Dungeoneering)

Columns: level, XP needed for that level, cumulative XP, coin reward for reaching it. (Hunting uses the same XP numbers; its reward columns differ, see below.)

| Lvl | XP to reach | Cumulative | Coins | Lvl | XP to reach | Cumulative | Coins |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 50 | 50 | 100 | 31 | 1,300,000 | 9,322,425 | 375,000 |
| 2 | 125 | 175 | 250 | 32 | 1,400,000 | 10,722,425 | 400,000 |
| 3 | 200 | 375 | 500 | 33 | 1,500,000 | 12,222,425 | 425,000 |
| 4 | 300 | 675 | 750 | 34 | 1,600,000 | 13,822,425 | 450,000 |
| 5 | 500 | 1,175 | 1,000 | 35 | 1,700,000 | 15,522,425 | 475,000 |
| 6 | 750 | 1,925 | 2,000 | 36 | 1,800,000 | 17,322,425 | 500,000 |
| 7 | 1,000 | 2,925 | 3,000 | 37 | 1,900,000 | 19,222,425 | 550,000 |
| 8 | 1,500 | 4,425 | 4,000 | 38 | 2,000,000 | 21,222,425 | 600,000 |
| 9 | 2,000 | 6,425 | 5,000 | 39 | 2,100,000 | 23,322,425 | 650,000 |
| 10 | 3,500 | 9,925 | 7,500 | 40 | 2,200,000 | 25,522,425 | 700,000 |
| 11 | 5,000 | 14,925 | 10,000 | 41 | 2,300,000 | 27,822,425 | 750,000 |
| 12 | 7,500 | 22,425 | 15,000 | 42 | 2,400,000 | 30,222,425 | 800,000 |
| 13 | 10,000 | 32,425 | 20,000 | 43 | 2,500,000 | 32,722,425 | 850,000 |
| 14 | 15,000 | 47,425 | 25,000 | 44 | 2,600,000 | 35,322,425 | 900,000 |
| 15 | 20,000 | 67,425 | 30,000 | 45 | 2,750,000 | 38,072,425 | 1,000,000 |
| 16 | 30,000 | 97,425 | 40,000 | 46 | 2,900,000 | 40,972,425 | 1,000,000 |
| 17 | 50,000 | 147,425 | 50,000 | 47 | 3,100,000 | 44,072,425 | 1,000,000 |
| 18 | 75,000 | 222,425 | 65,000 | 48 | 3,400,000 | 47,472,425 | 1,000,000 |
| 19 | 100,000 | 322,425 | 80,000 | 49 | 3,700,000 | 51,172,425 | 1,000,000 |
| 20 | 200,000 | 522,425 | 100,000 | 50 | 4,000,000 | 55,172,425 | 1,000,000 |
| 21 | 300,000 | 822,425 | 125,000 | 51 | 4,300,000 | 59,472,425 | 1,000,000 |
| 22 | 400,000 | 1,222,425 | 150,000 | 52 | 4,600,000 | 64,072,425 | 1,000,000 |
| 23 | 500,000 | 1,722,425 | 175,000 | 53 | 4,900,000 | 68,972,425 | 1,000,000 |
| 24 | 600,000 | 2,322,425 | 200,000 | 54 | 5,200,000 | 74,172,425 | 1,000,000 |
| 25 | 700,000 | 3,022,425 | 225,000 | 55 | 5,500,000 | 79,672,425 | 1,000,000 |
| 26 | 800,000 | 3,822,425 | 250,000 | 56 | 5,800,000 | 85,472,425 | 1,000,000 |
| 27 | 900,000 | 4,722,425 | 275,000 | 57 | 6,100,000 | 91,572,425 | 1,000,000 |
| 28 | 1,000,000 | 5,722,425 | 300,000 | 58 | 6,400,000 | 97,972,425 | 1,000,000 |
| 29 | 1,100,000 | 6,822,425 | 325,000 | 59 | 6,700,000 | 104,672,425 | 1,000,000 |
| 30 | 1,200,000 | 8,022,425 | 350,000 | 60 | 7,000,000 | 111,672,425 | 1,000,000 |

The cumulative coin rewards for all eight main skills through level 50 total 9,644,400 coins (wiki trivia, for the whole set).

Other skills with their own curves:

**Runecrafting (cap 25)**: per level 50, 100, 125, 160, 200, 250, 315, 400, 500, 625 (lvl 1-10, cum 2,725 at 10), 785, 1000, 1250, 1600, 2000, 2465, 3125, 4000, 5000, 6200 (lvl 11-20, cum 30,200 at 20), 7800, 9800, 12200, 15300, 19050 (lvl 21-25, cum 94,450).

**Social (cap 25)**: per level 50, 100, 150, 250, 500, 750, 1000, 1250, 1500, 2000 (cum 7,550 at 10), 2500, 3000, 3750, 4500, 6000, 8000, 10000, 12500, 15000, 20000 (cum 92,800 at 20), 25000, 30000, 35000, 40000, 50000 (cum 272,800 at 25).

**Dungeoneering (Catacombs and each class, cap 50)**:

| Lvl | To reach | Cumulative | Lvl | To reach | Cumulative |
| --- | --- | --- | --- | --- | --- |
| 1 | 50 | 50 | 26 | 243,000 | 911,640 |
| 2 | 75 | 125 | 27 | 328,000 | 1,239,640 |
| 3 | 110 | 235 | 28 | 445,000 | 1,684,640 |
| 4 | 160 | 395 | 29 | 600,000 | 2,284,640 |
| 5 | 230 | 625 | 30 | 800,000 | 3,084,640 |
| 6 | 330 | 955 | 31 | 1,065,000 | 4,149,640 |
| 7 | 470 | 1,425 | 32 | 1,410,000 | 5,559,640 |
| 8 | 670 | 2,095 | 33 | 1,900,000 | 7,459,640 |
| 9 | 950 | 3,045 | 34 | 2,500,000 | 9,959,640 |
| 10 | 1,340 | 4,385 | 35 | 3,300,000 | 13,259,640 |
| 11 | 1,890 | 6,275 | 36 | 4,300,000 | 17,559,640 |
| 12 | 2,665 | 8,940 | 37 | 5,600,000 | 23,159,640 |
| 13 | 3,760 | 12,700 | 38 | 7,200,000 | 30,359,640 |
| 14 | 5,260 | 17,960 | 39 | 9,200,000 | 39,559,640 |
| 15 | 7,380 | 25,340 | 40 | 12,000,000 | 51,559,640 |
| 16 | 10,300 | 35,640 | 41 | 15,000,000 | 66,559,640 |
| 17 | 14,400 | 50,040 | 42 | 19,000,000 | 85,559,640 |
| 18 | 20,000 | 70,040 | 43 | 24,000,000 | 109,559,640 |
| 19 | 27,600 | 97,640 | 44 | 30,000,000 | 139,559,640 |
| 20 | 38,000 | 135,640 | 45 | 38,000,000 | 177,559,640 |
| 21 | 52,500 | 188,140 | 46 | 48,000,000 | 225,559,640 |
| 22 | 71,500 | 259,640 | 47 | 60,000,000 | 285,559,640 |
| 23 | 97,000 | 356,640 | 48 | 75,000,000 | 360,559,640 |
| 24 | 132,000 | 488,640 | 49 | 93,000,000 | 453,559,640 |
| 25 | 180,000 | 668,640 | 50 | 116,250,000 | 569,809,640 |

(Level 50 Catacombs gives +465% dungeon item stats at most; going beyond 50 adds no more. Catacombs level 15 on Combat is required to enter: "Requires Combat Level 15 to enter a Dungeon".)

### Per-skill rewards seen in the Skills menu (level I)

Exact lore taken from Skills/UI for level I, useful for parsing the menu:

| Skill | Level I rewards |
| --- | --- |
| Combat | Access to Spider's Den; Warrior I (deal 4% more damage to mobs); +0.5% Crit Chance; 100 coins; +5 SkyBlock XP |
| Farming | Access to The Barn; Farmhand I (+4 Farming Fortune); +2 Health; 100 coins; +5 SkyBlock XP |
| Fishing | ??? Sea Creature x2; Treasure Hunter I (+0.1 Treasure Chance); +2 Health; 100 coins; +5 SkyBlock XP |
| Mining | Access to Gold Mine; Spelunker I (+4 Mining Fortune); +1 Defense; Jerry Stone reforge; 100 coins; +5 SkyBlock XP |
| Foraging | Access to The Park; Logger I (+4 Foraging Fortune); +1 Strength; 100 coins; +5 SkyBlock XP |
| Enchanting | Conjurer I (5% more XP orbs); +0.5% Ability Damage; +1 Intelligence; Scavenger enchantment; 100 coins; +5 SkyBlock XP |
| Alchemy | Brewer I (1% longer potions); +1 Intelligence; 100 coins; +5 SkyBlock XP |
| Taming | Zoologist I (+1% extra pet XP, +0.2% Exp Share rate); +1 Pet Luck; 100 coins; +5 SkyBlock XP |
| Hunting | Charming I (0.04% charm chance); +1 Hunter Fortune; 100 coins; +5 SkyBlock XP (older UI page); the later Leveling Rewards page lists +20 SkyBlock XP per level, see below |
| Social | Ability to buy Parkour Blocks from Amelia; 100 coins |
| Runecrafting | Access to Level 1 Runes |
| Carpentry | Locked until you talk to the Carpenter in the Hub ("Not unlocked!"); needs 64 Wool; Quick Crafting at Carpentry 3 (VIP+ only; free on Bingo; VIP+ on Stranded) |
| Dungeoneering | Menu item "Mort Skull"; opens the Catacombs/class page |

Max-level totals (all skills at their normal cap):
- +7,700 SkyBlock XP (= 77 SkyBlock Levels)
- Health +534 (242 Farming, 192 Fishing, 100 Catacombs), Defense +106 (Mining), Crit Chance +30% (Combat), Strength +86 (Foraging), Intelligence +192 (106 Enchanting, 86 Alchemy), Ability Damage +30 (Enchanting), Pet Luck +50 (divided by 5 effectively), Farming Fortune +240, Mining Fortune +240, Foraging Fortune +200, Hunter Fortune +25.
- +210% damage to mobs (Combat), +10% treasure chance (Fishing), +300% XP orbs (Enchanting), +50% potion duration (Alchemy), +50% pet XP (Taming), +465% dungeon item stats (Catacombs 1-50), +1% charm chance (Hunting).
- Carpentry cumulative: level 25 = 25 Health, 1,334,100 coins, 200 SkyBlock XP; level 50 = 49 Health, 17,259,100 coins, 700 SkyBlock XP.

### Hunting, shards and attributes

- **Hunting menu** (Skill UI): title `Hunting Skill`. Slots: Lead item (progress), a `Hunting Box` chest ("This is where all your Shards are stored!", "Shards: N"), an `Attribute Menu` lead ("View a complete list of all Attributes!"), and a pane per level ("Hunting Level I ...").
- **Rewards**: every level +1 Hunter Fortune, coins and SkyBlock XP. The current Leveling Rewards page lists +20 SkyBlock XP per level, coins equal to the universal table (100 at level 1 up to 1,000,000 at 45-50), and `Charming N` stage per level: +0.04% charm chance per level (0.04, 0.08, ... up to 1% at level 25, continuing to level 50). The older UI page showed +5 / +10 SkyBlock XP and a 25 level cap; the snapshot 2026-08 says max level 50.
- **Hunting XP from a shard**: Common 75, Uncommon 150, Rare 300, Epic 500, Legendary 1000 (per shard captured). Syphoning gives less per shard (wiki notes: Coralot 10, Harpy 10, Goldfin 150, Zombie Soldier and Revenant about 15-20; marked as needing info). Also from Trap Hunts and Salt Hunts milestones (David Hunterborough), and collections Lushlilac IV, Tender Wood VIII, Vinesap VIII.
- **Methods**: Forest (Lasso: cast and wait for stamina to empty until `REEL` appears; Abysmal Lasso or better), Water (Fishing Net, damage by the Pull stat), Combat (Huntaxe, use melee weapon inside; reduce mob to 1 HP; below 10% HP place a Pocket Black Hole to absorb it), Salt Hunts (kill while a Salt is active for a small charm chance), Trap Hunts (Huntraps capture shards over time).
- **Attributes** (1 to X): upgraded by syphoning Attribute Shards in the Hunting Box (right-click shard to put into Box; left-click an attribute in the box to syphon). Shards needed for max (cumulative at level X): Common 96, Uncommon 64, Rare 48, Epic 32, Legendary 24. Level requirement to syphon: Common 0, Uncommon 5, Rare 10, Epic 15, Legendary 20 Hunting. Five attributes can be fused (2 for Reptilian, Elemental and Amphibian). Hunting adds the stats Hunter Fortune (base 20; every 100 gives one extra shard), Pull (fishing net strength) and Hunting Wisdom.

### Collections

- Menu path: SkyBlock Menu -> `Collections` (Painting), or the `/collection` command (searchable since 2023-12-12). Menu title `Collections` with category items: `Farming Collections` (17 items), `Mining Collections` (25), `Combat Collections` (11), `Foraging Collections` (12), `Fishing Collections` (11), `Boss Collections` (8), `Rift Collections` (7), plus `Crafted Minions`. Total unlocked line: `Collections Unlocked: N%` with a bar and `x/83`.
- Item lore: `Progress to Cactus I: 0%` then bar `0/100`, `Cactus I Reward:` with recipe or trade lines and `+4 SkyBlock XP`.
- Each tier gives recipes, minion recipes, trades, items, SkyBlock XP (+4 per resource tier; boss tiers more). From 25,000 collected a global ranking can be shown. Bazaar, merchant and trade acquisitions do not count. Since patch 0.19.10 a maxed collection shows the total in a tooltip; since 0.20.2 all collection items show their collection in lore.
- Thresholds vary per item: Cactus I = 100, Carrot I = 100, Cocoa I = 75, Feather I = 50, Melon I = 250, Mushroom I = 50 (from the Farming menu).
- Sources: Collections/List describes where items come from (for example Cactus in the Mushroom Desert, Carrot in the Barn, Seeds from Wheat).
- Farming items on the list: Cactus, Carrot, Cocoa Beans, Feather, Leather, Melon, Mushroom, Mutton, Nether Wart, Potato, Pumpkin, Raw Chicken, Raw Porkchop, Raw Rabbit, Seeds, Sugar Cane, Wheat (17). Mining items include Coal, Cobblestone, Diamond, Emerald, End Stone, Gemstone, Glacite, Glowstone Dust, Gold Ingot, Gravel, Hard Stone, Ice, Iron Ingot, Lapis, Mithril, Mycelium, Red Sand, Redstone, Quartz, Obsidian, Sand, Sulphur, Tungsten, Umber, ... (25).
- Collections added over time (history): Gemstone and Hard Stone (0.12), Mycelium/Red Sand/Sulphur/Magmafish (0.13), Chili Pepper (2022-08), Kuudra boss collection (0.17.1), Agaricus Cap, Caducous Stem, Half-Eaten Carrot, Living Metal Heart, Wilted Berberis, Hemovibe (Rift, 2023-05), Glacite/Umber/Tungsten (0.20).
- Co-op: unlocking a collection recipe unlocks it for the whole co-op; the menu shows each member's contribution (Co-op page). Ironman co-ops share collections too.
- Collections give 4 SkyBlock XP per milestone, max 3,024 XP in the task table (`Per Collection Milestone: +4`).
- Taming and Hunting have their own collections-like milestones (Lushlilac, Tender Wood, Vinesap).

### Bestiary

- Starts by talking to **Bramass Beastslayer**. The wiki says **214** mobs/families (menu header: `Families Found: ... /218` in the UI snapshot; the wiki prose says 214). Menu title `Bestiary` (Book and Quill). Sub menus per area: Private Island, Hub, The Farming Islands, Garden (pests), Spider's Den, The End, Crimson Isle, Deep Caverns, Dwarven Mines, Crystal Hollows, The Park, Galatea, Spooky Festival, The Catacombs, Fishing, Mythological Creatures, Jerry, Kuudra. Slots also include `Search Bestiary` (Sign) and the Bestiary Milestone item (`Bestiary Milestone XIX` style).
- Credit: top 5 damage dealers get credit. Dungeon and Kuudra mobs share credit in the instance; a fisher always gets the sea creature.
- **Kill brackets** (cumulative kills to reach tier N, by bracket 1-7):

| Tier | B1 | B2 | B3 | B4 | B5 | B6 | B7 |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 20 | 5 | 4 | 2 | 1 | 1 | 1 |
| 2 | 40 | 10 | 8 | 4 | 2 | 2 | 2 |
| 3 | 60 | 15 | 12 | 6 | 3 | 3 | 3 |
| 4 | 100 | 25 | 16 | 10 | 5 | 5 | 5 |
| 5 | 200 | 50 | 20 | 15 | 7 | 7 | 7 |
| 6 | 400 | 100 | 40 | 20 | 10 | 9 | 9 |
| 7 | 800 | 200 | 80 | 25 | 15 | 14 | 11 |
| 8 | 1,400 | 350 | 140 | 35 | 20 | 17 | 14 |
| 9 | 2,000 | 500 | 200 | 50 | 25 | 21 | 17 |
| 10 | 3,000 | 750 | 300 | 75 | 30 | 25 | 20 |
| 11 | 6,000 | 1,500 | 600 | 150 | 60 | 50 | 30 |
| 12 | 12,000 | 3,000 | 1,200 | 300 | 120 | 80 | 40 |
| 13 | 20,000 | 5,000 | 2,000 | 500 | 200 | 125 | 55 |
| 14 | 30,000 | 7,500 | 3,000 | 750 | 300 | 175 | 75 |
| 15 | 40,000 | 10,000 | 4,000 | 1,000 | 400 | 250 | 100 |
| 16 | 50,000 | 12,500 | 5,000 | 1,350 | 500 | 325 | 150 |
| 17 | 60,000 | 15,000 | 6,000 | 1,650 | 600 | 425 | 200 |
| 18 | 72,000 | 18,000 | 7,200 | 2,000 | 720 | 525 | 275 |
| 19 | 86,000 | 21,500 | 8,600 | 2,500 | 860 | 625 | 375 |
| 20 | 100,000 | 25,000 | 10,000 | 3,000 | 1,000 | 750 | 500 |
| 21 | 200,000 | 50,000 | 20,000 | 5,000 | 2,000 | 1,500 | 1,000 |
| 22 | 400,000 | 100,000 | 40,000 | 10,000 | 4,000 | 3,000 | 1,500 |
| 23 | 600,000 | 150,000 | 60,000 | 15,000 | 6,000 | 4,500 | 2,000 |
| 24 | 800,000 | 200,000 | 80,000 | 20,000 | 8,000 | 6,000 | 2,500 |
| 25 | 1,000,000 | 250,000 | 100,000 | 25,000 | 10,000 | 7,500 | 3,000 |

  Example families: Hub Crypt Ghoul tier 15, 40,000 kills, bracket 1; Golden Ghoul tier 15, 4,000 kills, bracket 3; Old Wolf 4,000 bracket 3; Island mobs (Creeper, Zombie, Spider, ...) tier 5, 200 kills, bracket 1.
- **Family level rewards**: bonus Magic Find and Strength vs that mob, extra coins, chance of extra XP orbs.
- **Milestones**: each milestone gives +1 Health; every 10 milestones +10 SkyBlock XP; Combat XP at every 5th milestone (not affected by Combat Wisdom): V 5,000; X 10,000; XV 20,000; XX 30,000; XXV 45,000; XXX 50,000; XXXV 65,000; XL 80,000; XLV 100,000; L 125,000; LV 150,000; LX 175,000; LXV 200,000; LXX 250,000; LXXV 300,000; LXXX 350,000; LXXXV 400,000; XC 500,000; XCV 750,000; from C on 1,000,000 each. Rewards are stored and claimed in the menu.
- SkyBlock XP task: +1 per family tier gained, plus +10 per 10 milestones (max 4,370).

### Museum

> **Out of date in places (organizer, 2026-12-24):** 0.24.2 (2026-02-24) moved the Museum into the Hub Village (Eleanor 33.5 73 11.5) and sorted donations by skill (Combat, Dungeoneering, Mining, Farming, Fishing, Hunting, Foraging) instead of Weapons, Armor Sets and Rarities. There are 647 donations for 3,698 SkyBlock XP. [guides/museum.md](guides/museum.md) wins where the two differ.

Heavily changed since 2022 (Museum page flagged outdated); the Curator menu and milestone pages are from 2026.

- Location: in the Mountain in the Village; the Curator and **Madame Eleanor Q. Goldsworth III** (appraisal) are the NPCs (the old "Curator" NPC alone is gone in newer pages). A Travel Scroll to Museum unlocks via milestone 5.
- Menu `Your Museum`: `Weapons` (0/128 donated), `Armor Sets` (0/117), `Rarities` (0/116), `Special Items` (not counted for progress, 48 max), `Museum Rewards`, `Museum Browser` (friends, top valued), `Museum Search`, `Museum Appraisal Service` (shows `Your Museum Value`). Overall progress line `Items Donated: 0% ... 0/500`.
- Donate by clicking the item in your inventory while the Museum menu is open (`Click on this item in your inventory to add it to your Museum!`). Armor sets must be complete. Donated items become Co-op Soulbound (not Special Items). Creation date and number are shown; first 1,000 created show their number.
- Chat messages: donate `You donated your <item> to the Museum!`; retrieve `You retrieved your <item> from the Museum! It still counts towards your Museum progress, but not towards your total item value.`; milestone `You have earned a reward for donating an item! CLICK HERE to claim it!`.
- **Milestones**: one per 100 Museum SkyBlock XP; each gives +1% Bits multiplier and +2% bank interest. Selected rewards: M3 Deluxe Bank Upgrade + Museum Appraisal Service; M5 Travel Scroll to Museum; M6 Super Deluxe Bank Upgrade; M8 The Hex; M10 Dust the Fish, Premier Bank Upgrade, Shen's Auction, Flower Minion XII recipe; M12 Collecting Top Hat emblem; M14 Luxurious Bank Upgrade; M18 Palatial Bank Upgrade; M20 Eon the Fish and Shen's Special; M24 Golden Collecting Top Hat emblem.
- SkyBlock XP from Museum progression: up to 3,522 XP.
- Not available on Stranded and Bingo profiles. Emblems: Collecting Top Hat at 100 donations, Golden at 300.

### Fairy Souls

- **267** souls in the wiki text (Fairy Souls page is flagged outdated): The Park 12, Spider's Den 19, Galatea 12, Gold Mine 12, Hub 80, Dungeon Hub 7, Deep Caverns 21, The Farming Islands 20, Crimson Isle 29, Jerry's Workshop 5, The Rift 1, Dwarven Mines 15, The End 12, Backwater Bayou 5, and `Miscellaneous` 17 (Dungeons 9, Fishing 4, Garden 2, Placeable 1, Glacite Mineshafts 1). Sum equals 267.
- Interact by right-click (left click may work). A chat line tells whether you found it or already found it; exact strings are not on the wiki `[unverified]` (commonly `SOUL! You found a Fairy Soul!` and `You have already found that Fairy Soul!`).
- Exchange in groups of 5 with **Tia the Fairy** (Wilderness): +10 SkyBlock XP each; Storage backpack slots at exchanges 1, 2, 4, 6, 8, 10, 13, 16, 19, 22, 25, 28, 31, 34, 37, 41. Permanent stat bonuses were removed in 0.15. SkyBlock XP total 530.
- Menu `Fairy Souls Guide` (from the Quest Log). Misc: fishing treasure catches 2, 9 and 24 are guaranteed souls; Fairy Grotto has 0.5% chance for two more; Garden orders from Tia and Bruuh give one each; Fairy Armor plays a sound near uncollected souls; Placeable Fairy Soul item exists.
- Existing community mods (NEU, Skyblocker) show waypoints; Skyblocker's setting is Helpers -> Fairy Souls Helper.

### Essence

- Types: Wither, Undead, Crimson, Spider, Dragon, Gold, Diamond, Ice, Forest, Sun Gecko. Cap 2 billion each. Bazaar essence purchases need Catacombs 20 (except Forest).
- Uses: star upgrades (+2% stats per star outside dungeons, +10% in the Catacombs; 5 stars, 15 with Crimson), dungeonizing, and Essence Shops.
- Sources and shop NPCs: Wither/Undead at Malik (Catacombs Entrance, Dungeon Hub); Crimson at Vulcan (Forgotten Skull, Dungeon Hub); Spider at Spider Tamer (Arachne's Sanctuary); Dragon at Tyzzo (Void Slate); Gold at Marigold (Royal Mines); Diamond at Gemma (Crystal Nucleus); Ice at Frozen Alex (Jerry Pond); Forest at Rosemary (Murkwater Outpost); Sun Gecko at Oruo the Almighty (Continuum).
- The Essence Guide (Essence Guide/UI, 41 KB) lists every essence use; it is reached from Malik's `Essence Crafting` menu.
- SkyBlock XP for buying Essence Shop perks (about 2 per early tier, up to 10 for later tiers of 10-tier perks).

### Melody's Harp

- Location: Melody's Plateau (Village/Hub area). Menu title `Melody` with song books, plus `Personal Harp` for 600,000 coins (furniture on your island). Claim item `Claim Reward`.
- Songs (difficulty, int, SkyBlock XP on mastering): Hymn to the Joy, Frere Jacques, Amazing Grace (Easy, +1 Int, +4 XP); Brahm's Lullaby, Happy Birthday to You, Greensleeves (Hard, +2, +8); Geothermy?, Minuet, Joy to the World (Expert, +3, +16); Godly Imagination, La Vie en Rose (Virtuoso, +4, +28; La Vie en Rose also gives **Melody's Hair**); Pachelbel and Through the Campfire only on the Personal Harp. Total permanent +26 Intelligence, +140 SkyBlock XP.
- SkyBlock Levels task: each song gives 1/2/4/7/12 XP at 50/70/80/90% (best score).
- Menu items per song: `Hymn to the Joy`, `Easy Song`, `Best: 100%!`, `Click to select song!`. The harp inventory is a menu where note blocks must be clicked in time.
- Chat: `[Harp] Song Completed!` / `[Harp] You scored N% on <song>!` / `[Harp] Earned +N Intelligence from mastering a new Song!`, `[Harp] <player> is already using the Harp!`, `[Harp] Song canceled!`.
- Emblems: Harp Note (all songs completed), Harp Master (all songs perfected).
- Harp macros are banned by Hypixel (rules risk).

### Stats

Stat names and base values from the Stats page (2026-04). Symbols are not shown on the wiki; the Skills UI pages quote `❤ Health`, `❈ Defense`, `❁ Strength`, `☣ Crit Chance`, `✎ Intelligence`, `☘ Hunter Fortune`, `⛃ Treasure Chance`, `♣ Pet Luck`, `๑ Ability Damage`; others `[unverified]`.

| Category | Stat | Base | Cap | Effect |
| --- | --- | --- | --- | --- |
| Combat | Health | 100 | - | Max health |
| | Defense | 0 | - | Reduces damage; effective health = Health x (Defense/100 + 1) |
| | True Defense | 0 | - | Reduces true damage |
| | Strength | 0 | - | Raises damage |
| | Crit Chance | 30% | - | At 100% always crits |
| | Crit Damage | 50% | - | Crit multiplier |
| | Bonus Attack Speed | 0 | 100 | Attack cooldown |
| | Ferocity | 0 | 500 | Each 100 = another hit |
| | Swing Range | 3 | 15 | Melee reach |
| | Intelligence | 100 | - | Mana, regen, magic damage |
| | Ability Damage | 0 | - | Multiplies magic damage |
| | Health Regen | 100 | - | Natural regen |
| | Vitality | 100 | - | Multiplies incoming healing |
| | Mending | 100 | - | Healing given to others |
| Mining | Breaking Power, Mining Speed | 0 | - | Hardness and speed |
| | Mining Spread | 0 | 10,000 | Adjacent blocks (every 100 more) |
| | Gemstone Spread, Pristine | 0 | - | Gemstones |
| | Mining Fortune (+Ore, Block, Dwarven Metal, Gemstone variants) | 0 | - | Every 100 = extra drop |
| Farming | Farming Fortune and per-crop fortune (Wheat, Carrot, Potato, Pumpkin, Sugar Cane, Melon, Cactus, Cocoa, Mushroom, Nether Wart, Sunflower, Moonflower, Wild Rose), Bonus Pest Chance | 0 | - | Every 100 = extra drop |
| Foraging | Sweep, Foraging Fortune, Fig Fortune, Mangrove Fortune | 0 | - | Logs |
| Fishing | Fishing Speed | 0 | 300 (350 Crimson Isle) | Catch speed |
| | Sea Creature Chance | 20 | - | |
| | Double Hook Chance, Trophy Fish Chance (150?), Treasure Chance (100) | 0 | - | |
| Hunting | Pull, Hunter Fortune (base 20) | 0/20 | - | Shards |
| Misc | Speed | 100 | 400 | Movement |
| | Magic Find | 0 | 900 | Rare drops |
| | Pet Luck | 0 | - | Pet drops |
| | Heat Resistance, Cold Resistance, Respiration (30), Pressure Resistance, Fear, Trophy/Elusive | 0 | - | Zone stats |
| Wisdom | Combat, Farming, Fishing, Mining, Foraging, Enchanting, Alchemy, Carpentry, Runecrafting, Taming, Social, Hunting Wisdom | 0 | - | XP multipliers per skill |
| Rift | Rift Time 480, Rift Damage 20, Mana Regen, Hearts 10 | | | |
| Other | Mana (100+Int), Absorption, True Damage, Heat (burn at 90), Cold (die at 100, -0.5% Mining Speed per point) | | | |

### Magical Power

- Accessory Bag gives Magical Power by rarity: Common 3, Uncommon 5, Rare 8, Epic 12, Legendary 16, Mythic 22, Special 3, Very Special 5. Dungeon accessories count double inside dungeons. Stat multiplier = 29.97 x ln(0.0019 x MP + 1)^1.2.
- Each Magical Power gives +1 SkyBlock XP (max 2,007). Emblems: Magical Sigma (1,000), Golden Magical Sigma (2,000).

### SkyBlock Level

- 100 SkyBlock XP per level; cap 500. The level menu shows `Your SkyBlock Level Ranking`, `Level N`, `Progress to Level Up`, `x/100 XP`, rewards. Level-ups give **+5 Health per level** and **+1 Strength per 5 levels**.
- Menu title `SkyBlock Leveling`: `Your SkyBlock Level Ranking` (Painting; ranking needs SkyBlock Level 10), `Ways to Level Up` (Redstone Torch), `SkyBlock Guide` (Map), `Leveling Rewards` (Chest), `Prefix Emblems` (Name Tag), toggle `SkyBlock Levels in Chat` (setting, default on; Gray Dye when DISABLED).
- `Level 0` pane green: `UNLOCKED`; next level panes `Level 1`... with `Next Level`, `Reward: +5 Health`.
- Level-up changelog: introduced 0.15 (2022-09-02): `You need 100 XP at any level to level up. Your Level is displayed in the tab list as well as in your chat messages.`
- **Feature rewards**: Community Shop (level 3), Garden and Wardrobe (5), Auto-pickup of block and mob drops (6), Bazaar (7), Wizard Portal (12), daily coin trading limit 1B (50) and 10B (100).
- **Prefix color** (shown as `[level]` in Tab and chat, brackets dark gray): default gray, White 40, Yellow 80, Green 120, Dark Green 160, Aqua 200, Cyan (Dark Aqua) 240, Blue 280, Pink 320, Purple 360, Gold 400, Red 440, Dark Red 480.
- **Prefix emblems from level** (symbol, level): Diamond ♦ 10, Spade ♠ 20, Heart ❤ 30, Pristine ✧ 40, Arc Reactor ⎊ 50, Marker ፠ 60, Badge ☬ 70, Star ⚝ 80, Boxes ⧉ 90, Jerry ꈔ 100, Globe ㋖ 120, Soulflow ⸎ 140, Warning ⚠ 160, Mustache ꕁ 180, Helmet 〠 200, Sideways Smiley ツ 250, Spaceship ⥈ 300, Toxic ☢ 350, Biohazard ☣ 400, Florette ✾ 450, Golden Fleur De Lis ⚜ 500.
- **Other emblem groups**: Skills (Mining ⸕ at L/LX, Farming ✿, Combat ❁, Foraging ⸙, Fishing α, Enchanting ✎, Alchemy ☕, Carpentry ☖, Taming ♣, Social ℻ at XV/XXV); Catacombs (⚔ at XL/L, class emblems at XL/L, Dungeon Runner ☠ F7 clear, Dungeon Master ☠ M7 clear, Class Master ⚛ at class avg XXX/XL/L); Slayer emblems (silver on tier clear, gold at slayer level 9; Vampire gold at 5); Achievement emblems (Harp ♪/♫, Kuudra Ӄ 2000/5000, bank ⛁/⛃, Mining Helix ᛝ HotM 5/7/10, Foraging Clover ☘, Agatha's Jewel, Gardener ꀾ, Collecting Top Hat ᱪ, Magical Sigma Σ, Trophy King ♔, Chocolate Bar ▒ 5M/50B, Jacob completion ꕪ etc.); MVP++ subscriber stars (✩ ✬ ✮ ✯ ✶ ✳ ✴ ✷ ✸ ✹ ✺); special (staff, Century raffle).
- **Bonus rewards (Book of Progression)** at 25 (book + Stacked Healing), 50 (Defensive Strongarm), 75 (Uncommon + Extra Infliction), 150 Rare, 225 Epic, 300 Legendary, 400 Mythic.
- **SkyBlock XP sources** (max per task as in the wiki, 2026-04):

| Tab | Task | XP | Max |
| --- | --- | --- | --- |
| Core | Skill Level Up | 5 (1-10), 10 (11-25), 20 (26-50), 30 (51-60) | 8,120 |
| Core | Museum Progression | see milestones | 3,522 |
| Core | Fairy Souls | 10 per 5 | 530 |
| Core | Accessory Bag | 1 per Magical Power | 2,007 |
| Core | Pet Score | 3 per point | 1,518 |
| Core | Collections | 4 per milestone | 3,024 |
| Core | Craft Minions | 1 each tier I-VI, 2/3/4/6/12/24 for VII-XII | 2,963 |
| Core | Bank Upgrades | 20/25/30/35/40/50 (Gold ... Palatial) | 200 |
| Core | Fast Travels | 15 per scroll | 300 |
| Event | Mining Fiesta | 1 per 5,000 ores (cap 1M) | 200 |
| Event | Fishing Festival | 1 per 50 sharks | 100 |
| Event | Spooky Festival | brackets 10/20/30/40/50/75 | 225 |
| Event | Hoppity | prestige 25, Mythic rabbit 10, Divine 10 | 125/110/50 |
| Event | Jacob gold medals | 10 per crop | 130 |
| Event | Perk shops (Spooky, Jerry, Fishing Festival, Mining Fiesta, Mythological Ritual) | 2/2/3/5/7 per tier | 49 each |
| Dungeon | Catacombs Level Up | 20 (1-39), 40 (40-50) | 1,220 |
| Dungeon | Class Level Up | 4 per level | 1,000 |
| Dungeon | Complete Dungeons | 20-50 per floor, 50 per Master Mode floor | 190 + 350 |
| Essence Shop | each perk tier | 2-10 | about 120-195 per shop |
| Slaying | Slayer Level Up | 15/25/35/50/70/100/125/150/150 (levels 1-9) | 3,825 |
| Slaying | Boss Collections | varies | 1,015 |
| Slaying | Bestiary Progress | 1 per tier, 10 per 10 milestones | 4,370 |
| Slaying | Mythological | 1 per 100 kills (cap 10,000) | 100 |
| Slaying | Dragons | first kill: Superior 50, others 25 | 200 |
| Slaying | Slayer bosses | 25/25/50/50/75 per tier | 150-225 each |
| Slaying | Kuudra tiers | 20/40/60/80/100 | 300 |
| Slaying | Arachne | 20 and 40 | 60 |
| Skill-related | Heart of the Mountain | tier 1-10: 35/45/60/75/90/110/130/180/210/240 | 1,175 + powder 1,942 |
| | Peak of the Mountain | 25 to 200 per tier | 1,000 |
| | Commission Milestones | 20/30/30/50/50/75 | 255 |
| | Garden tasks | level 10 each, plots 5 each, composter 1-4, chips ... | see wiki |
| | Trophy Fish | 4/8/16/32 per fish (bronze..diamond) | 60 each |
| | Heart of the Forest | 35 ... 130 | 545 + whispers 620 |
| | Center of the Forest | 25 to 75 | 255 |
| Misc | Dojo belts | 20/30/50/75/100/150 | 425 |
| | Harp songs | 1-12 per threshold | see above |
| | Abiphone contacts | 10 each | 800 |
| | Timecharms | 100 each | 800 |
| | Taming cap increases | 10 each | 100 |
| | Community Shop upgrades | 10 each | 50 per upgrade line |
| | Reputation | 5/10/20/40 per status, Mage and Barbarian | 75 each |
| | Attribute levels | 1 per level | 1,820 |
| Story | Rift Guide / Chapters | 3 per objective, 5 per objective, 140 per chapter | 360, 212, 140 |
| Consumables | Reaper Pepper 10 each, others 2-5 | | 50 max for peppers |

  Total maximum per skill level sum is large; the Guide stage task counts are Starter 58, Amateur 147, Intermediate 302, Skilled 415, Expert 348, Professional 227, Master 122.

### Profiles and game modes

- 5 profile slots: 2 default, 3rd VIP, 4th MVP+, 5th reserved for Bingo (or Gems purchase `Profile Slot #5` for 2,750 SkyBlock Gems in the menu). Profile Management menu is reached from the SkyBlock Menu (name tag item). Message on join: `You are playing on profile: <name> (<type>)`, switch: `Your profile was changed to: <name> (<type>)`. Names are random fruit/vegetable names. 90 second cooldown after starting the island.
- Modes (menu `Choose a SkyBlock Mode`): **Classic** ("default rules"), and `Special Modes`: **Ironman** (icon ♲; no Auction House except cosmetics, no Bazaar except Special Bazaar instant-buy of Booster Cookies, no trade except co-op, can only receive gifts from other Ironman players; convertible to Classic after a 35-day wait) and **Stranded** (icon ☀; only Private Island and Garden, no public islands, special NPC placing and Villagers; officially end of life on 2025-08-13, last update 2026-02-24; mob level equals Combat level with halved health/damage).
- **Co-op**: up to 5 players (more via Elizabeth/Community Shop upgrades), shared island/bank/auctions/minions/collection recipe unlocks; skills are not shared; minion skill XP is shared in part; personal bank 20% of co-op bank capacity; +3 auction slots per extra member; commands `/coop`, `/coopadd`, `/coopview`, `/coopkick`, `/coopsalvage`, `/coopchat` (`/cc`), `/togglecoopchat`; leaving keeps items salvageable for 36 hours; kicking needs a vote.
- **Bingo**: temporary profile in its own slot, first 7 real-world days of each month, needs SkyBlock Level 10. No Auction House, Bazaar, Museum, Gem Shop, Trading. 5x5 card with 20 personal and 5 community goals on the diagonal. Rank perks: +30% skill XP, +20 Magic Find, auto-pickup, Carpentry unlocked, Quick Crafting, Abiphone with Maddox, Bingo Pet by rank. Bingo Rank upgrades cost 50/100/150/200 points. Up to 10 non-soulbound items can be transferred to a Classic or Ironman profile (claimed from Jerry on the Private Island).
- Settings relevant to mods: `Skill Numerals` (Roman numerals for skill levels), `SkyBlock Levels in Chat`, `Player List Info`, `Zones in Action Bar`, `Chat Feedback`, `API Settings` (Skills/Collections/Inventory toggles for third-party APIs), `Tablist Widgets`.

### Typical progression path

1. Start on the Private Island (Classic); set up minions, farm and chop, collect Cactus/Wheat/Cobblestone for minion recipes. Fairy souls and the Guide Starter stage.
2. SkyBlock Level 3-12 unlocks the Community Shop, Garden, Wardrobe, auto-pickup, Bazaar and Wizard Portal.
3. Hub activities and early skills 15-25: Spider's Den, Mining (Gold Mine, Deep Caverns), Fishing.
4. Slayers, Dwarven Mines (Heart of the Mountain), early Catacombs, Bestiary, Museum donations.
5. Crystal Hollows, Kuudra, Catacombs 24-40, Magical Power and Accessory Bag, Garden.
6. Endgame: Catacombs 50, all skills at 50-60, Hunting, high Bestiary, Museum, 500 SkyBlock Level.

## What the game shows

| Data | Where | Details |
| --- | --- | --- |
| Skill menu | SkyBlock Menu -> Skills, title `Your Skills` | Diamond Sword item `Your Skills`, one item per skill with `Progress to Level I: 0%`, bar and `0/50`, then `Level I Rewards:`; click shows ranking (`Ranking requires skill level 15`). Each skill opens a sub menu with level panes (red pane, `Combat Level II` etc). `Dungeoneering` goes to the Catacombs menu; `Carpentry` shows `Not unlocked!` until the Carpenter quest |
| Skill XP gain | Action bar (second line) | `+X Skill (percent or cur/need)`; since 2021-05-31 it shows percentage; at max level `+1/0` (wiki) `[unverified]` exact color/format |
| Skill level up | Chat box | Contains the skill and `Level X` (wiki mentions `SKILL LEVEL UP`); exact lines not documented `[unverified]` |
| Collection tier up | Chat | Message `COLLECTION LEVEL UP` style and a clickable message that navigates to the item's menu (2024-09-11 changelog mentions the "level up messages navigating you") |
| Collections menu | `Collections` (Painting) | Category items `Farming Collections` etc. with `Collections Unlocked: N%` and `x/83`; `Collection Ranked` view |
| Bestiary | `Bestiary` menu | Area items with `Families Found`, `Families Completed` bars; `Bestiary Milestone <roman>` |
| Museum | `Your Museum`, `Weapons`/`Armor Sets`/`Rarities` pages `Weapons Wing Slot #n` | Donation items, `Items Donated: 0/128` |
| SkyBlock Level | Tab/chat `[level]` prefix, `SkyBlock Leveling` menu | Prefix colors by level, emblem after name; rankings from level 10 |
| Fairy Souls | `Fairy Souls Guide` menu | Per-area counts `Fairy Souls: n/80` |
| Harp | `Melody` menu, harp inventory | Song items `Hymn to the Joy`, `Best: 100%!`; chat `[Harp] ...` |
| Profile | `Profile Management` menu, chat `You are playing on profile: ...` | Profile mode icon ♲ ☀ next to name |
| Magical Power | Accessory Bag menu | Magical Power value |
| Stats | Tab list `Stats` widget, SkyBlock Menu `Stats`, Settings `Tablist Widgets` | per-stat values `[unverified]` format |
| Profile widget | Tab list `Profile` widget | Shows SkyBlock Level, Bank, Interest timer, Soulflow |

## Where a mod can help

1. **Skill XP tracker HUD** (XP/hour, time to next level and to max, ETA) from the action bar (`+X Skill (...)`) with the XP tables above. Safe.
2. **Skill average and skill progress overview**; embed the universal table (60 levels) and Dungeoneering/Runecrafting/Social curves; show coins and SkyBlock XP of the next level. Safe.
3. **Hunting helper**: show shard counts, Hunter Fortune, attribute progress and next syphon cost (cumulative shard table above); HUD for lasso stamina and `REEL` prompt is borderline (automating reeling would be rules risk, only display).
4. **Collection tracker and "next tier" notifier** from the Collections menus plus recipe unlock hints. Safe.
5. **Fairy soul waypoints** (bundled list, hide after chat message). Safe.
6. **SkyBlock Level and Guide helper**: show XP to next level, remaining tasks per category (the Tasks table gives max XP per task so the mod can show what is left), emblems and prefix preview. Safe.
7. **Stats HUD** from the tab list widget with Wisdoms and fortunes. Safe.
8. **Bestiary tracker**: kills to next tier using the bracket table and the family bracket from the menu lore. Safe.
9. **Museum helper**: missing items, value, milestone preview. Safe.
10. **Profile-type indicator** and profile warnings (Ironman/Stranded/Bingo). Safe.
11. **Magical Power / accessory advisor**. Safe.
12. **Bingo helper** (goal overlay, points). Safe.
13. **Harp helper**: highlighting the next note is a gray area; auto-clicking is **rules risk** (Hypixel bans harp macros).
14. **FPS optimizations that fit this mod's menus** (out of Game scope but requested): cache parsed menu lore and tab list lines; avoid rescanning inventories on every tick; throttle action bar parsing. Safe.
15. **Autoclickers, macro farming/mining, auto fishing, auto reeling**: **rules risk**. Do not build.

## Open questions

- Exact chat strings for skill level-up, collection tier-up, fairy soul pickup and action bar format in 26.x (not on the wiki).
- Whether Foraging cap is 54 and whether Farming cap above 60 exists after 2026 updates.
- The Hunting skill reward numbers conflict between the old UI page (5/10 SkyBlock XP, 25 cap) and the new rewards page (20 XP, cap 50).
- Whether the Bestiary family total is 214 or 218 (wiki text vs UI page).
- Full list of items per collection category and tier thresholds (per item pages not read).
- Stat symbols/colors for the tab list; Stats page has no icons.
- Total SkyBlock XP needed for level 500 vs summed task maxima (the wiki does not give a sum).
- Stranded content is partly outdated (end of life 2025-08-13).
