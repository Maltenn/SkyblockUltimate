# Skills, Collections and Overall Progression

> **Brought up to date 2026-12-25 to patch 0.28** (2026-12-08). The how-to guides are newer and win where the two differ: [skills](guides/skills.md), [collections](guides/collections.md), [skyblock-level](guides/skyblock-level.md), [bestiary](guides/bestiary.md), [museum](guides/museum.md), [fairy-souls](guides/fairy-souls.md), [hunting](guides/hunting.md), [accessories](guides/accessories.md), [magic-find-pet-growth](guides/magic-find-pet-growth.md), [skill-tests](guides/skill-tests.md), [profile-types](guides/profile-types.md), [bingo](guides/bingo.md). They own the player tables; this file keeps what a mod can read.

> Sources:
> - **[rec]** = our live recordings of 2026-12-14 (after 0.28), `testkit/src/test/resources/recordings/live`. They beat every wiki.
> - Minecraft Wiki (page, revision): Skills 901947, Stats 904620, Combat 885883, Mining 897198, Essence 881080, SkyBlock Guide 900760, SkyBlock Levels 889516 (also reached as Emblems), Settings 843999, Profile 868111, Harp 730722, Dungeoneering 903301, Personal Bank 899279, and the 0.28 notes 902630.
> - Older text comes from the Fandom snapshot of 2026-12-14 (Skills/UI, Melody/UI, Curator/UI, Profile/UI, Co-op). Chat and action bar strings not marked [rec] must be checked in [game-state.md](../game-state.md) before a mod depends on them; `[unverified]` marks the unsure ones.

## Overview

SkyBlock progression is a set of parallel number-go-up systems, and nearly all of them feed one meta number, the **SkyBlock Level** (1 level per 100 SkyBlock XP; the rewards menu ends at 500, although more XP than that exists).

- **Skills** (11 real skills, counting Dungeoneering, plus 2 cosmetic ones) give coins, stats, unlocks and SkyBlock XP per level. Dungeoneering has its own SkyBlock XP task.
- **Collections** (cumulative item counts) give recipes and 4 SkyBlock XP per tier.
- **Fairy Souls, Museum, Bestiary, Accessory Power, Pet Score, Minions, Harp, Dojo, Garden, Heart of the Mountain/Forest, Attributes** and dozens more pay SkyBlock XP once (see the task table).
- **Stats** (Health, Strength, Fortunes, Wisdoms ...) come from gear, skills, pets and accessories and decide how fast the next activity goes.
- **Profile types** (Classic, Ironman, Stranded, Bingo; the first three alone or as a co-op) change what is allowed (trading, Auction House, Bazaar, Museum, travel).

The in-game guide for all of this is the **SkyBlock XP Guide** (7 stages, each unlocks at 50% completion of the previous one, `/skyblockxp`) and the **SkyBlock Leveling** menu (`/levels`).

## Mechanics

### Skills overview

The wiki counts thirteen skills with the two cosmetic ones. How to level each: [guides/skills.md](guides/skills.md).

| Skill | Max level | Main XP source | Per-level rewards (besides coins and SkyBlock XP) |
| --- | --- | --- | --- |
| Combat | 60 | Killing mobs, combat minions, Bestiary milestones. Slayer bosses pay only 5 since 0.27.2 | Warrior: +4% damage to mobs (+1% from 51), +0.5% Crit Chance, Magic Find (0.1 to 0.5 a level, +20 at 60) |
| Farming | 60 (base cap 50, +10 from Anita) | Harvesting natural crops, pests, visitors, shearing sheep, farming minions | Farmhand: +4 Farming Fortune, Health |
| Fishing | 50 | Fishing up loot, killing sea creatures, fishing minions | Fast Fisher: +1 Fishing Speed; Trawler: +4% damage to sea creatures (0.28); Health; unlocks sea creatures |
| Mining | 60 | Mining ores and stone, chapters, Commissions and their milestones, minions | Spelunker: +4 Mining Fortune, Defense, unlocks reforge stones |
| Foraging | 57 (base cap 50, +7 from three log collections, Agatha and Miria) | Chopping trees, picking flowers, Starlyn Contests, foraging minions | Logger: +4 Foraging Fortune, Strength |
| Enchanting | 60 | Enchanting table, anvil with books (book+book gives none), Experimentation Table | Conjurer: +5% XP orbs, Intelligence, +0.5% Ability Damage, unlocks enchantments |
| Alchemy | 50 | Brewing potions, Nether Wart minions | Brewer: +1% potion duration, Intelligence |
| Carpentry | 50 | Crafting items (3% of NPC sell value of ingredients) | +1 Health, `Furniture Recipe (COMING SOON)` [rec] |
| Taming | 60 (base cap 50, +10 from George) | XP your pets gain | +1 Pet Growth, +0.2% Exp Share rate |
| Hunting | 50 (25 before 0.27) | Hunting, charming and fusing shards, Critter Safari, Trap and Salt milestones | Charming: +0.04 Charm Chance, +1 Hunting Fortune |
| Dungeoneering (Catacombs + 5 classes) | 50 (class levels separate) | Dungeon runs | Health inside the Catacombs, +% stats of dungeon items |
| Runecrafting (cosmetic) | 25 | Runic mobs and bosses (Ender Dragons), fusing runes | Higher level runes |
| Social (cosmetic) | 25 | Unique visitors on your island, hosting, visiting others | Amelia's Shop items and coins |

Facts:
- Hunting was added on 2025-06-05 (alpha) / 2025-06-23 (live, v0.23). It uses the universal XP table and gives the same SkyBlock XP as the other skills.
- **Skill average** (`51.2 Skill Avg. (non-cosmetic)` in the Skills menu [rec]) is the mean over all skills except Social, Runecrafting and Dungeoneering, so over ten skills. Carpentry became non-cosmetic and counts for Health since 2022-08-18.
- **A capped skill keeps counting XP.** Under a cap that can still be raised, the menu shows more than 100%: `Progress to Level LII: 6,428.9%`, `295,729,633/4.6M` [rec]. At the real end it shows `Max Skill level reached!` and only the total. Do not clamp or reject such lines.
- Runecrafting XP scales by rank: Default x1.0, VIP x1.1, VIP+ x1.25, MVP x1.5, MVP+ x2, MVP++ x3 (unranked players are stuck at Runecrafting level 3). Carpentry lost its rank bonus in 0.14 (2022-08-18).
- Players get no combat XP for mobs killed on the Private Island (since 2020-05-21).
- There is a "level 0" (50 XP is needed for level I); the profile menu then says `Fishing: No level` [rec].

### Skill XP formulas

`Skill XP = base XP x (1 + Wisdom / 100)`. All Wisdom points for a skill are added together first; cookie, potion, pet and reforge no longer multiply each other. Sources per skill: [guides/skills.md](guides/skills.md#wisdom-the-multiplier).

- Booster Cookie: **+25 Wisdom** for every skill (since 2022-08-27; the old x1.2 factor is gone).
- Skill XP Boost potions: +5/+10/+20 Wisdom (tiers I to III, 12/24/36 minutes, from gifts); a God Potion holds +20. For Farming, Mining, Combat, Foraging, Fishing, Enchanting and Alchemy.
- Pets: Rabbit (Farming), Silverfish (Mining), Wolf (Combat, others against one mob type), Squid (Fishing), Ocelot (Foraging), Guardian (Enchanting), Witch (Alchemy, only +5), Owl (Taming).
- Wisdom stats exist for every skill: Combat, Farming, Fishing, Mining, Foraging, Enchanting, Alchemy, Carpentry, Runecrafting, Taming, Social, Hunting. Global Wisdom adds to all of them.
- Mayor Derpy's +50% skill XP multiplies on top of Wisdom.
- **Mob XP since 0.27.2:** mob level = (log10(health x damage) - 2)^2.6, XP = level x 1.5, both rounded down. Some mobs have hand-set values.
- Milestone XP (Bestiary, commissions, crops, visitors) and Starlyn Contests ignore Wisdom.
- Example: a block of Wheat gives 4 Farming XP. Farming Fortune gives more items, not more XP.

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

The coins add up to 17,259,100 per skill through level 50 and 27,259,100 through 60 (raised a lot in 0.19.3).

Other skills with their own curves:

**Runecrafting (cap 25)**: per level 50, 100, 125, 160, 200, 250, 315, 400, 500, 625 (lvl 1-10, cum 2,725 at 10), 785, 1000, 1250, 1600, 2000, 2465, 3125, 4000, 5000, 6200 (lvl 11-20, cum 30,150 at 20), 7800, 9800, 12200, 15300, 19050 (lvl 21-25, cum 94,300). The totals are our own sums; the wiki prints 30,200 and 94,450, which do not match its own steps.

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

(Since 0.26.1 dungeon items get +10% at level 0, +15% at 1, +225% at 24 and +485% at 50; levels past 50 are cosmetic, 200M XP each. Combat 15 is needed to enter: `Requires Combat Level 15 to enter a Dungeon.` [rec]. The menu line is `Your Dungeon Items' stats are increased by 225% while in The Catacombs.` [rec].)

### Per-skill rewards seen in the Skills menu

Lore of the level panes, useful for parsing. Each pane is named `Combat Level XXXVII`, starts with `Rewards:` (or `Reward:` when there is one), and ends with `UNLOCKED`, with `Progress: 14.2%` and `106.7/750` for the level in work, or with nothing for later ones [rec].

| Skill | Lines of a pane (level from the recording) |
| --- | --- |
| Combat | `Warrior LX`, `Deal 209➜210% more damage to mobs.`, `+0.5% Crit Chance`, `+0.5 Magic Find` |
| Farming | `Farmhand XXXV`, `Grants +136➜140 Farming Fortune, which increases your chance for multiple crops.`, `+5 Health` |
| Fishing | `Magma Slug Sea Creature` (or `??? Sea Creature` when not reached), `Fast Fisher XXVII`, `Grants +26➜27 Fishing Speed.`, `Trawler XXVII`, `Deal 104➜108% more damage to Sea Creatures.`, `+5 Health` |
| Mining | `Spelunker XXXVII`, `Grants +144➜148 Mining Fortune, ...`, `+2 Defense`; some levels name reforge stones |
| Foraging | `Logger XXXVII`, `Grants +144➜148 Foraging Fortune, ...`, `+2 Strength` |
| Enchanting | `Conjurer XXXVII`, `Earn 180➜+185% XP Orbs from all sources.` (plus sign only on the second number), `+0.5% Ability Damage`, `+2 Intelligence`, `Inferno Enchantment` |
| Alchemy | `Brewer XXVII`, `Potions that you brew have a 26➜27% longer duration.`, `+2 Intelligence` |
| Carpentry | `+1 Health`, `Furniture Recipe (COMING SOON)`. Locked until you bring the Carpenter 64 Wool (`Not unlocked!`, older UI page) |
| Taming | `+Gain 6.8➜7% Exp Share rate.`, `+1 Pet Growth` |
| Hunting | `Charming XXVII`, `Grants +1.04➜1.08 ❣ Charm Chance.`, `+1 Hunting Fortune` |
| Social | `Ability to purchase Parkour Blocks from Amelia` (level I) |
| Runecrafting | `Access to Level 5 Runes` |

Every pane except Social and Runecrafting also has a SkyBlock XP line (`+20 SkyBlock XP`, amount by level); all except Runecrafting have a coin line (`+550,000 Coins`, amount by level). Lines wrap at about 40 characters, so join them before matching. The quotes in this file leave out the private-use stat icon, which stands before the stat name in the raw text (between `148` and `Mining Fortune`). Early Combat levels open places (I Spider's Den, XII The End, XXII Crimson Isle). Mining levels no longer open the Deep Caverns or Dwarven Mines (0.28, chapters do), although the wiki's level table still says so. Quick Crafting comes at Carpentry 3 (VIP; VIP+ on Stranded; free on Bingo).

Level I lines from the older UI page (Fandom), for the first pane of each skill; the early panes were not recorded after 0.28, so treat them as `[unverified]`: `Access to Spider's Den` (Combat), `Access to The Barn` (Farming), `Access to Gold Mine` and the Jerry Stone reforge (Mining; the island is Golemforge now), `Access to The Park` (Foraging), Scavenger enchantment (Enchanting), `Access to Level 1 Runes` (Runecrafting). Each also gave 100 coins and +5 SkyBlock XP. The Dungeoneering item is a Mort Skull.

Max-level totals (MCW Skills, checked against the caps above):
- 8,710 SkyBlock XP from the ten skills [rec]; the wiki's 8,120 is older. Dungeoneering is a separate task.
- Health +534 (242 Farming, 192 Fishing, 100 Catacombs, the last only inside) plus about 50 from Carpentry, Defense +106 (Mining), Crit Chance +30% (Combat), Strength +100 (Foraging), Intelligence +192 (106 Enchanting, 86 Alchemy), Ability Damage +30 (Enchanting), Pet Growth +60 (Taming), Magic Find +20 (Combat), Farming Fortune +240, Mining Fortune +240, Foraging Fortune +228, Hunting Fortune +50, Fishing Speed +50.
- +210% damage to mobs (Combat), +200% damage to sea creatures (Fishing), +300% XP orbs (Enchanting), +50% potion duration (Alchemy), +12% Exp Share (Taming), +485% dungeon item stats (Catacombs 50), 2% Charm Chance (Hunting).

### Hunting, shards and attributes

How to hunt, all tools and shards: [guides/hunting.md](guides/hunting.md).

- **Hunting menu**: title `Hunting Skill`. Slots: `Hunting Box` ("This is where all your Shards are stored!", `Shards: 68`), `Attribute Menu` ("View a complete list of all Attributes!"), and a pane per level [rec].
- **Hunting Box** (`(1/3) Hunting Box`, `/huntingbox`) [rec]: item name is the shard's creature (`Phanpyre`), lore has the family, a line `Nocturnal Animal X (Foraging)` with attribute, level and skill, the effect, `Owned: 81 Shards` and `Attribute Maxed!`. Buttons `Search`, `Sort`, `Mass Syphon`, `Hunting Toolkit`. Numbers raised by an Echo attribute appear twice: `Grants +40 +52 Defense`.
- **Attribute Menu** (`(1/12) Attribute Menu`) [rec]: name `Cold Resistance X`, lore with the skill, effect, `Source: Wumpa Shard (L60)`, `Rarity: LEGENDARY`, `Enabled: Yes`, `Attribute Level: 10 (MAX!)`, or `Syphon 2 shards to level up!` and `Syphon 17 shards to max!`, or `Syphon 1 shard to unlock!`. Attributes can be switched off one by one.
- **Hunting XP from a shard**: Common 75, Uncommon 150, Rare 300, Epic 500, Legendary 1,000 when hunted; ten times that when **charmed**; a quarter when **fused** (since 2026-08-19). In the Critter Safari 5,000 per different critter. Also from Trap Hunt and Salt Hunt milestones and the collections Lushlilac IV, Tender Wood VIII, Vinesap VIII.
- **Methods**: Lasso (forest creatures: keep looking and right-click when `REEL` appears), Fishing Net (water creatures, damage by the Pull stat, on Galatea and the Lotus Atoll), Huntaxe and Pocket Black Hole (combat creatures under 10% health), charming (any kill, chance from the Charm Chance stat and salts), Huntraps (up to five, hours), Critter Capsules (only in the Safari), fusion.
- **Attributes** (1 to X): shards for level X in total: Common 96, Uncommon 64, Rare 48, Epic 32, Legendary 24; level I always costs one. Hunting level to syphon: Common 0, Uncommon 5, Rare 10, Epic 15, Legendary 20, with older attributes as exceptions. There are 326 shards; 325 can be syphoned, 1 SkyBlock XP per level, 3,250 in all.
- **Stats**: Hunting Fortune (named Hunter Fortune before 0.27; 100 gives one extra shard), Charm Chance, Pull, Hunting Wisdom.

### Collections

Every tier, unlock and threshold: [guides/collections.md](guides/collections.md). 0.28 changed most mining tiers and added Copper Ingot, so take numbers from Hypixel's collections resource, not from an old table.

- Menu path: SkyBlock Menu, `Collections` (Painting), or `/collection` (searchable since 2023-12-12). Header `Collections Unlocked: 90.1%`, `82/91`. The categories [rec]: `Farming Collections` (20), `Mining Collections` (26), `Combat Collections` (11), `Foraging Collections` (15), `Fishing Collections` (12), `Rift Collections` (7), together **91**, and separately `Boss Collections` (8). Also `Crafted Minions` (`Crafted minions: 668/798`, `Minion limit: 31/33`) and `Show Collection Rankings`.
- A category shows `Collections Unlocked: 96.2%`, or **`Collections Maxed Out: 91.7%`** once all in it are unlocked [rec].
- Not maxed item: `Progress to Cactus I: 0%`, a bar, `0/100`, `Cactus I Reward:` and the rewards. Boss collections use the same shape: `Progress to Bonzo I: 88%`, `22/25` [rec].
- **Collection page** (`Carrot Collection`) [rec]: slot 4 `Carrot IX` with `Total Collected: 6,097,579` and `Co-op Contributions:` with one line per member (`[MVP+] Name: 6.1M`, shortened). Tier panes `Carrot IV` with `Progress: 100%`, `6,097,579/1.8k` (**the target is rounded**: 1.8k means 1,750), `Rewards:`, recipe lines that may wrap, `+4 SkyBlock XP`, `Click to view rewards!`.
- Each item tier gives +4 SkyBlock XP: 792 tiers, 3,168 XP [rec]. Boss tiers pay 10 to 30, 1,015 in all.
- What counts: items gathered by hand or by minions you empty. Bazaar, shop and trade items and items a hopper sold do not count. Ranking shows from 25,000 items (5,000 for Fishing, 250 for Rift).
- Thresholds vary per item: Cactus I = 100, Carrot I = 100, Cocoa Beans I = 75, Feather I = 50, Melon Slice I = 250, Mushroom I = 50.
- **Farming (20):** Cactus, Carrot, Cocoa Beans, Feather, Leather, Melon Slice, Moonflower, Mushroom, Nether Wart, Potato, Pumpkin, Raw Chicken, Raw Mutton, Raw Porkchop, Raw Rabbit, Seeds, Sugar Cane, Sunflower, Wheat, Wild Rose.
- **Mining (26):** Coal, Cobblestone, Copper Ingot, Diamond, Emerald, End Stone, Gemstone, Glacite, Glowstone Dust, Gold Ingot, Gravel, Hard Stone, Ice, Iron Ingot, Lapis Lazuli, Mithril, Mycelium, Nether Quartz, Netherrack, Obsidian, Red Sand, Redstone Dust, Sand, Sulphur, Tungsten, Umber.
- **Combat (11):** Blaze Rod, Bone, Chili Pepper, Ender Pearl, Ghast Tear, Gunpowder, Magma Cream, Rotten Flesh, Slimeball, Spider Eye, String.
- **Foraging (15):** Acacia, Birch, Dark Oak, Fig, Helix, Jungle, Mangrove, Oak and Spruce Log, Honeycomb, Lushlilac, Ruby Veilshroom, Sea Lumies, Tender Wood, Vinesap.
- **Fishing (12):** Clay Ball, Ink Sac, Lily Pad, Lotus, Magmafish, Prismarine Crystals, Prismarine Shard, Pufferfish, Raw Cod, Raw Salmon, Sponge, Tropical Fish.
- **Rift (7):** Agaricus Cap, Caducous Stem, Half-Eaten Carrot, Hemovibe, Living Metal Heart, Timite, Wilted Berberis. **Bosses (8):** Bonzo, Scarf, The Professor, Thorn, Livid, Sadan, Necron, Kuudra. Their rewards are claimed in the menu.
- Collections added over time: Gemstone and Hard Stone (0.12), Mycelium/Red Sand/Sulphur/Magmafish (0.13), Chili Pepper (2022-08), Kuudra (0.17.1), Rift (2023-05), Glacite/Umber/Tungsten (0.20), Galatea's (0.23), Sunflower/Moonflower/Wild Rose (0.24), Lotus (0.25), Helix Log and Honeycomb (0.27), Copper Ingot (0.28).
- Co-op: members share the counts and the recipes, also on Ironman.

### Bestiary

Kill thresholds for every tier, where each family ends, and a route: [guides/bestiary.md](guides/bestiary.md). Machine-readable: `constants/bestiary.json` in NotEnoughUpdates-REPO (MIT), behind on five families that the guide names.

- NPC: **Bramass Beastslayer** (Spider's Den). Command `/bestiary` or `/be`. **360 families** [rec].
- Menu `Bestiary`: header lines `Families Found: 87.8%`, `316/360`, `Families Completed: 26.7%`, `96/360`, and the same two per area [rec]. Areas and family counts [rec]: Your Island 8, Hub 7, The Farming Islands 6, The Garden 17 (also `Garden Bonus`, `+57.6 Farming Fortune`), Spider's Den 12, The End 9, Crimson Isle 20, Deep Caverns 6, Dwarven Mines 14, Crystal Hollows 10, The Park 2, Moonglade Marsh 35, Torrhus Canyon 30, Critter Safari 37, Spooky Festival 7, The Catacombs 35, Fishing 65, Mythological Creatures 12, Jerry 4, Kuudra 13, Lotus Atoll 11. Buttons `Search Bestiary` and `Toggle Families Completed Display` (when hidden, `Overall Progress` lines are missing).
- **Family item** (menu `Bestiary ➜ Your Island`) [rec]: name `Creeper II` (no numeral at tier 0), `Mob Type: ...`, `Kills: 14`, `Deaths: 0`, `Creeper Bonuses`, `+6 Strength`, `+6 Magic Find`, `+4% coin gain`, `Progress to Tier III: 80%`, **`4/5`** (kills since the last tier, not the total), `Overall Progress: 28%`, `14/50`, `Capped at Tier V`. Finished: `Overall Progress: 100% (MAX!)`. Unknown: `You haven't unlocked this Family yet!`.
- Credit: help is enough, limited to the top 5 damage dealers. Many dungeon mobs and all Kuudra mobs count for the whole party; a fisher always gets the own sea creature.
- **Brackets:** eight kill tables for mobs, five for critters. A family ends at tier 5, 10, 15, 20 or 25. The largest number anybody needs is 25,000 kills.
- **Per tier** (since 0.27.3): +3 Magic Find and +3 Strength against that family, +2% coins, XP orbs, 1 SkyBlock XP. Garden pests give +0.4 Farming Fortune instead of the stats, critters +1 Hunting Fortune and +10% Hunting XP. Not for slayer bosses.
- **Milestones:** one per 10 tiers. Item `Bestiary Milestone CCXCIII` with `Total Tiers Unlocked: 2,937`, `Progress to Milestone CCXCIV: 70%`, `7/10` [rec]. Each gives **+1 Health** (`+293 Health` at milestone 293 [rec]), every 5th Combat XP (5,000 at V up to 1,000,000 from C on, not affected by Wisdom), every 10th 10 SkyBlock XP. Rewards wait in the menu until claimed.
- SkyBlock XP task: at most 5,665 [rec].

### Museum

Milestones, chains, cheapest order: [guides/museum.md](guides/museum.md).

- Place: in the Hub Village since 0.24.2 (2026-02-24). **Madame Eleanor Q. Goldsworth III** at 33.5 73 11.5 takes donations and appraises.
- Donations are sorted by skill: Combat, Dungeoneering, Mining, Farming, Fishing, Hunting, Foraging, plus Special Items (48 at most, no XP). The old wings Weapons, Armor Sets and Rarities are gone, but reference mods still match their titles. 647 donations are worth 3,698 SkyBlock XP.
- Menu `Your Museum` with `Museum Rewards` (`Milestone: 20/40`, an example from SkyHanni), a browser, search and the appraisal service. Progress is `Items Donated:` with a percentage, or `Items Donated: 12/647` and `Special Items Donated: 1` on another player's profile [rec]. Verified titles and lines: `menu.items.museum_*` in [game-state.md](../game-state.md).
- Donate by clicking the item in your inventory while the Museum menu is open (`Click on this item in your inventory to add it to your Museum!`, older UI page). Armor and equipment sets must be complete. Donated items become Co-op Soulbound (not Special Items). An upgraded item can also tick off the ones below it.
- Chat messages (older UI page, `[unverified]`): donate `You donated your <item> to the Museum!`; retrieve `You retrieved your <item> from the Museum! It still counts towards your Museum progress, but not towards your total item value.`; milestone `You have earned a reward for donating an item! CLICK HERE to claim it!`.
- **Milestones**: one per 100 Museum SkyBlock XP, each +1% Bits multiplier and +2% bank interest. The useful ones: 3 Deluxe Bank and appraisal, 5 travel scroll, 6 Super Deluxe Bank, 8 The Hex, 10 Premier Bank, Shen's Auction and the Flower Minion XII recipe, 12 Collecting Top Hat emblem, 14 Luxurious Bank, 18 Palatial Bank, 20 Shen's Special, 24 Golden Collecting Top Hat. The table runs to 40; 36 is the last one reachable today.
- Not available on Stranded and Bingo profiles.

### Fairy Souls

Every soul with coordinates: [guides/fairy-souls.md](guides/fairy-souls.md).

- **295** souls [rec]. The menu `Fairy Souls Guide` (from the Quest Log) lists [rec]: Hub 81, Crimson Isle 29, Deep Caverns 22, The Farming Islands 20, Spider's Den 19, Golemforge 15, Dwarven Mines 15, Moonglade Marsh 13, The End 12, The Park 12, Torrhus Canyon 12, Dungeon Hub 7, Lotus Atoll 6, Backwater Bayou 5, Jerry's Workshop 5, Safari 4, The Rift 1, and `Miscellaneous` 17 (Dungeons 8, Fishing 5, Garden 2, Placeable 1, Glacite Mineshafts 1; no found count per kind).
- Line per island `Fairy Souls: 80/81`. The Quest Log itself says `Find all Fairy Souls` and `Found: 274/295` [rec]. The tab list shows **only the current island**: `Fairy Souls: 29/29` on the Crimson Isle [rec].
- Interact by right-click. Chat: `SOUL! You found a Fairy Soul!` and `You have already found that Fairy Soul!` (SkyHanni and Skyblocker; not in our recordings yet).
- Exchange in groups of 5 with **Tia the Fairy** (Hub Wilderness, 119.5 65 147.5): +10 SkyBlock XP each, 590 in all. A Storage backpack slot at exchanges 1, 2, 4, 6, 8, 10, 13, 16, 19, 22, 25, 28, 31, 34, 37, 40 and 44. Permanent stat bonuses were removed in 0.15.
- Misc: fishing treasure catches 2, 9 and 24 are guaranteed souls; a Fairy Grotto has a 0.5% chance for two more; Garden orders from Tia and Bruuh give one each; Fairy Armor alerts you near uncollected souls.
- Ours: `world.fairy_souls`. Other mods with waypoints: NEU, SkyHanni, Skyblocker (Helpers, Fairy Souls Helper).

### Essence

- Types: Wither, Undead, Crimson, Spider, Dragon, Gold, Diamond, Ice, Forest, Fossil (Fossil Dust until 0.24.4), Safari (0.27), Sun Gecko. Cap 2 billion each. Buying essence on the Bazaar needs Catacombs 20, except Forest and Fossil. Sun Gecko is not on the Bazaar.
- Uses: star upgrades (+2% stats per star everywhere, +10% on dungeon items in the Catacombs; 5 stars there, up to 15 on some other items), dungeonizing, and Essence Shops. Costs: [guides/item-upgrades.md](guides/item-upgrades.md).
- Shop NPCs: Wither/Undead at Malik (Catacombs Entrance, Dungeon Hub); Crimson at Vulcan (Forgotten Skull, Dungeon Hub); Spider at Spider Tamer (Arachne's Sanctuary); Dragon at Tyzzo (Void Slate); Gold at Marigold (Royal Mines); Diamond at Gemma (Crystal Nucleus); Ice at Frozen Alex (Jerry Pond); Forest at Rosemary (Murkwater Outpost); Fossil at Researcher Beryl (Dwarven Base Camp); Safari at Archie (Critter Safari and its entrance); Sun Gecko at Oruo the Almighty (Continuum).
- The Essence Guide lists every essence use; it is reached from Malik's `Essence Crafting` menu.
- SkyBlock XP for Essence Shop perks: 2, 2, 3, 5, 7, 8, 8, 8, 9, 10 for perk tiers I to X; eleven shops count, 2,140 XP in all.

### Melody's Harp

Songs, scoring and practice: [guides/skill-tests.md](guides/skill-tests.md#melodys-harp).

- Place: Melody in the Savanna Woodland of The Park (-411.5 109 71.5), after The Rebuild quest. The `Personal Harp` costs 600,000 coins once Greensleeves is at 90%.
- Menu title `Melody ♫` [rec]; while playing `Harp - Hymn to the Joy` [rec]. `Claim Reward` item for Melody's Hair.
- 11 songs, plus Pachelbel and Through the Campfire only on the Personal Harp. SkyBlock XP comes in four equal steps at 50/70/80/90% (1, 2, 4, 7 or 12 each): 236 in all [rec], 140 without the Personal Harp. **90% is full marks** since 2025-08-05: the 11 songs then give +26 Intelligence and Melody's Hair.
- Menu items per song: `Hymn to the Joy`, `Easy Song`, `Best: 100%!`, `Click to select song!`. The harp inventory is a menu where note blocks must be clicked in time.
- Chat: `[Harp] Song Completed!` / `[Harp] You scored N% on <song>!` / `[Harp] Earned +N Intelligence from mastering a new Song!` (an icon may stand before the stat), `[Harp] <player> is already using the Harp!`, `[Harp] Song canceled!`. From wikis, not recorded.
- Emblems: Harp Note (all songs completed), Harp Master (all songs perfected).
- Harp macros are banned by Hypixel (rules risk).

### Stats

Names, bases and caps from the MCW Stats page (revision 904620). Most stat symbols are now private-use glyphs of Hypixel's resource pack: the table with codes and where each appears is [audits/2026-12-21/glyphs.md](../audits/2026-12-21/glyphs.md). `❣ Charm Chance` and `☯` (Wisdom) are still ordinary characters.

How bonuses combine: (sum of flat bonuses with the base) x (1 + sum of additive buffs) x product of multiplicative buffs. Bonuses against one mob or block type do not appear in `/stats` and get no buffs.

| Category | Stat | Base | Cap | Effect |
| --- | --- | --- | --- | --- |
| Combat | Health | 100 | - | Max health |
| | Defense | 0 | - | Reduces damage; effective health = Health x (Defense/100 + 1) |
| | True Defense | 0 | - | Reduces true damage |
| | Strength | 0 | - | Raises damage |
| | Crit Chance | 30% | - | At 100% always crits |
| | Crit Damage | 50% | - | Crit multiplier |
| | Attack Speed (menu name; also Bonus Attack Speed) | 0 | 100 | Attack cooldown |
| | Ferocity | 0 | 500 | Each 100 = another hit |
| | Swing Range | 3 | 15 | Melee reach |
| | Intelligence | 0 | - | Mana (100 + Intelligence), magic damage |
| | Ability Damage | 0 | - | Multiplies magic damage |
| | Health Regen | 100 | - | Natural regen |
| | Vitality | 100 | - | Size of the Vitality pool, a resource for healing abilities |
| | Mending | 100 | - | Healing given to others |
| Mining | Breaking Power, Mining Speed | 0 | - | Hardness and speed |
| | Mining Spread | 0 | 10,000 | Adjacent blocks (every 100 more) |
| | Gemstone Spread, Pristine | 0 | - | Gemstones |
| | Mining Fortune (+Ore, Block, Dwarven Metal, Gemstone variants) | 0 | - | Every 100 = extra drop |
| Farming | Farming Fortune and per-crop fortune (Wheat, Carrot, Potato, Pumpkin, Sugar Cane, Melon Slice, Cactus, Cocoa Beans, Mushroom, Nether Wart, Sunflower, Moonflower, Wild Rose) | 0 | - | Every 100 = extra drop |
| | Bonus Pest Chance, Overbloom (rare crops) | 0 | - | Garden |
| Foraging | Sweep, Foraging Fortune, Fig, Mangrove and Helix Fortune | 0 | - | Logs |
| | Timber | 0 | 100 | Chance to fell the whole tree at once |
| Fishing | Fishing Speed | 0 | Hub 100, Bayou 200, Atoll 250, Crimson Isle 350, elsewhere 300 | Catch speed |
| | Sea Creature Chance | 20 | - | |
| | Double Hook Chance (100), Trophy Chance (150), Treasure Chance (100) | 0 | in brackets | |
| Hunting | Pull, Hunting Fortune | 0 | - | Shards |
| | Charm Chance | 0 | 100 | Shard from a kill |
| Misc | Speed | 100 | 400 | Movement |
| | Magic Find | 0 | 500 (900 before 0.27.3) | +1% of the base chance per point on nearly every mob drop, over 100% gives extra copies ([guide](guides/magic-find-pet-growth.md)) |
| | Pet Growth (Pet Luck before 0.28) | 0 | - | +1% pet XP per point, no effect on drops |
| | Heat Resistance, Cold Resistance, Respiration (base 30), Pressure Resistance, Fear, Tracking (Elusive mobs) | 0 | - | Zone stats |
| Wisdom | Combat, Farming, Fishing, Mining, Foraging, Enchanting, Alchemy, Carpentry, Runecrafting, Taming, Social, Hunting Wisdom | 0 | - | +1% skill XP per point |
| Rift | Rift Time 480, Rift Damage 20, Rift Speed 100, Rift Intelligence, Mana Regen, Hearts 10 | | | |
| Other | Mana, Overflow Mana and Soulflow (cap 4,999,999), Absorption, True Damage, Crux Fortune, Heat (burn at 90), Cold (die at 100, -0.5% Mining Speed per point) | | | |

### Magical Power

Renamed **Accessory Power** in 0.26.1 (2026-07-22); Maxwell's menu still said `Magical Power` on 2026-12-14, so read both. All details: [guides/accessories.md](guides/accessories.md).

- By rarity: Common 3, Uncommon 5, Rare 8, Epic 12, Legendary 16, Mythic 22; Special and Very Special **0** since 0.27.3. Only accessories in the bag count. Dungeon accessories count double inside dungeons, the Hegemony Artifact always. Stat multiplier of the chosen Power = 29.97 x ln(0.0019 x AP + 1)^1.2.
- Each point gives +1 SkyBlock XP (the menu names no maximum; 2,184 on the wiki for 0.27.2). Emblems: Magical Sigma (1,000), Golden Magical Sigma (2,000).
- Menu [rec]: `Accessory Power: 1,290`, `Selected Power: Hurtful`, `Tuning:`, on each accessory `Accessory Power: +19`, `Current Accessory Bag Slots: 129/142`.

### SkyBlock Level

What to do first, all tasks with their XP: [guides/skyblock-level.md](guides/skyblock-level.md).

- 100 SkyBlock XP per level. Each level gives **+5 Health**, every fifth **+1 Strength**. The rewards menu ends at 500; the tasks add up to at least 62,450 XP, level 624 *(ours)*.
- Menu `SkyBlock Leveling` (`/levels`) [rec]: `Your SkyBlock Level Ranking` (`Your level: 399`, `You have: 39,920 XP`, `You have completed 68.4% of the total SkyBlock XP Tasks.`, `Global Ranking: #30,935`), `Ways to Level Up`, `SkyBlock XP Guide`, `Leveling Rewards` (`Progress to Max: 84.3%`, `43/51`), `Prefix Emblems`, toggle `SkyBlock Levels in Chat`. The ranking needs level 10.
- The old icons, useful as a fallback: ranking Painting, Ways to Level Up Redstone Torch, guide Map, Leveling Rewards Chest, Prefix Emblems Name Tag, chat toggle Gray Dye while DISABLED `[unverified]` for 0.28.
- Level panes [rec]: `Level 399` with `Your Level` and `UNLOCKED`, `Level 400` with `Next Level`, `Progress to Level Up:` and `20/100 XP`; a second `Level 400` item says `Next Milestone Level` and `XP Left to Gain: 80 XP (1 Level)`.
- **Ways to Level Up** [rec]: nine category items (`Core Tasks`, `9 Tasks`), each task as `▶ Skill Level Up` with `7,580/8,710 XP` on the next line, then `Progress to Complete Category: 35.7%`. Inside (`Tasks ➜ Core`): `Total Progress: 87%`, `7,580/8,710 XP`, `This task is worth 19% of your Total SkyBlock XP!`. Accessory Bag, Pet Score and Unlocking Powers have no maximum, only `XP Gained from Task: 1,294 XP`. Read maximums from the menu, never from a fixed table.
- **SkyBlock XP Guide** (`/skyblockxp`, title `(1/3) Guide ➜ Professional`) [rec]: stages Starter 146 tasks, Amateur 291, Intermediate 514, Skilled 570, Expert 537, Professional 335; Master was still locked (153 on MCW, whose other counts are older). Entries `✖ Skills`, `10 tasks`, `Total Worth: ... XP`, `Total Progress: 0%`, single lines `✔`/`✖`.
- **Gains** show in the action bar: `+5 SkyBlock XP (Fairy Souls) (45/100)` (verified).
- **Feature rewards**: Community Shop (level 3), Garden and Wardrobe (5), Auto-pickup of block and mob drops (6), Bazaar (7), Wizard Portal (12), daily coin trading limit 1B (50) and 10B (100).
- **Prefix color** (shown as `[level]` in Tab and chat, brackets dark gray): default gray, White 40, Yellow 80, Green 120, Dark Green 160, Aqua 200, Cyan (Dark Aqua) 240, Blue 280, Pink 320, Purple 360, Gold 400, Red 440, Dark Red 480.
- **Prefix emblems from level** (symbol, level): Diamond ♦ 10, Spade ♠ 20, Heart ❤ 30, Pristine ✧ 40, Arc Reactor ⎊ 50, Marker ፠ 60, Badge ☬ 70, Star ⚝ 80, Boxes ⧉ 90, Jerry ꈔ 100, Globe ㋖ 120, Soulflow ⸎ 140, Warning ⚠ 160, Mustache ꕁ 180, Helmet 〠 200, Sideways Smiley ツ 250, Spaceship ⥈ 300, Toxic ☢ 350, Biohazard ☣ 400, Florette ✾ 450, Golden Fleur De Lis ⚜ 500.
- **Other emblem groups** (menu `Emblems`, `/emblems` since 0.27.2): Skills (Mining ⸕, Farming ✿, Combat ❁, Enchanting ✎, Taming ♣ at L and LX; Foraging ⸙, Fishing α, Alchemy ☕, Carpentry ☖ at L; Social ℻ at XV and XXV); Catacombs (⚔ at XL/L; Archer ➶, Mage ⚡, Berserk ☄, Healer ⚚, Tank ⚓ at XL/L; Dungeon Runner ☠ F7 clear, Dungeon Master ☠ M7 clear, Class Master ⚛ at class average XXX/XL/L); Slayer (Zombie ௐ and Vampire ჶ on a Tier V clear, Spider ੭, Wolf ❂, Enderman ᛃ, Blaze 〣 on Tier IV; gold at slayer level 9, Vampire 5); Achievement (Rift Time ф, Harp ♪/♫, Kuudra Ӄ 2000/5000, bank ⛁ Luxurious/⛃ Palatial, Mining Helix ᛝ from HotM 5, Foraging Clover ☘, Agatha's Jewel, Gardener ꀾ, Collecting Top Hat ᱪ, Magical Sigma Σ, Trophy King ♔, Chocolate Bar ▒ 5M/50B, Jacob completion ꕪ etc.); MVP++ subscriber stars (✩ ✬ ✮ ✯ ✶ ✳ ✴ ✷ ✸ ✹ ✺); Discord ⌬; special (staff ዞ, Century Raffle ⛃).
- **Bonus rewards (Book of Progression)**: Common at 25, then Uncommon 100, Rare 200, Epic 300, Legendary 400, Mythic 500 (every 75 levels before 0.27.3).
- **Task categories** (maximums [rec]; every single task is in the guide):

| Menu category | Max XP | Largest tasks |
| --- | --- | --- |
| Core | 20,214 and two without a maximum | Skill Level Up 8,710 (5 per level to 10, 10 to 25, 20 to 50, 30 to 60), Museum Donations 3,698, Craft Minions 3,443, Collections 3,168, Fairy Souls 590, Fast Travels 405, Bank Upgrades 200, Accessory Bag, Pet Score (3 per point) |
| Event | 1,439 | Hoppity's Hunt 285, Spooky Festival 225, Mining Fiesta 200, Jacob's Contest 130, six perk shops 49 each |
| Dungeon | 2,760 | Catacombs 1,220, classes 1,000, floors 540 |
| Essence Shop | 2,140 | Safari 414, Diamond and Fossil 226 each |
| Slaying | 12,400 | Bestiary 5,665, Slayer Level Up 3,825 (level 5 pays 75, the wikis say 70), Defeat Slayers 1,200, Boss Collections 1,015, Kuudra 300, Dragons 200 |
| Skill Related | 11,560 | Heart of the Mountain 3,117, Heart of the Forest 1,965, Trophy Fish 1,080, Core of the Mountain 1,000 |
| Miscellaneous | 6,316 and one without a maximum | Attribute Levels 3,250, Abiphone Contacts 850, Timecharms 800, Dojo 425, Harp Songs 236 |
| Story | 1,232 | Chapters 670, Rift Guide 360, Complete Objectives 202 |
| Consumables | 327 | Reaper Peppers 50 |

### Profiles and game modes

Rules per mode, Ironman order, co-op details: [guides/profile-types.md](guides/profile-types.md) and [guides/bingo.md](guides/bingo.md).

- Profile slots: 2 for everybody, the 3rd with VIP, the 4th with MVP+, the 5th for 2,750 SkyBlock Gems (`Profile Slot #5`), and a separate Bingo slot during the event. Names are random fruits or vegetables and never change. 90 seconds between two profile actions.
- Menu `Profile Management` (`/profiles`) [rec]: items `Profile: Peach` with `Slot in use` or `Selected slot`, `Co-op with 2 players:` and names, `+ 4 ex-members`, skill levels in Roman numerals, `Collection Unlocked: 60.4%` with `55/91`, `Recipe Book Unlocked`, `Purse Coins:`, `Age: 7 years, 6 months`.
- Join message `You are playing on profile: Blueberry (Co-op)` [rec] (a solo Classic profile has no brackets: `You are playing on profile: Banana`), then `Profile ID: <uuid>`. Switch: `Your profile was changed to: <name> (<type>)`.
- Modes (menu `Choose a SkyBlock Mode`): **Classic** ("default rules"), and `Special Modes`:
  - **Ironman** (icon ♲, also in the sidebar title `SKYBLOCK ♲`): Auction House only to buy most cosmetics, Bazaar only to instant-buy Booster Cookies, trades and dropped items only within the co-op, gifts only from Ironman and Bingo players, an own Shen's Auction. Convertible to Classic, never back; the wait is 0 days below SkyBlock Level 25, then 2, 7 (from 50) and 35 (from 100).
  - **Stranded** (icon ☀): only Private Island and Garden, NPCs come through `Island NPCs`, Villagers are the market. Hypixel ended its support on 2025-08-13, last update 2026-02-24. Mob level equals Combat level, with half health and damage.
- **Co-op**: up to 5 players, 8 with three more slots from Elizabeth (600 Gems each). Shared: island, minions, co-op bank, auctions, Bazaar orders, Garden, collections and recipes. Own: skills, SkyBlock Level, purse, pets, accessories, a personal bank account with 20% of the limit and interest. +3 auction slots per extra member. Commands `/coop`, `/coopmode`, `/coopadd`, `/coopview`, `/coopcheck`, `/coopmanage`, `/coopkick` (vote), `/coopsalvage`, `/cc` (co-op chat), `/togglecoopchat`, `/coopparty`. After somebody leaves, the others have 36 hours for `/coopsalvage`. A solo profile can become a co-op, not the other way round.
- **Bingo** (icon Ⓑ): temporary profile, first 7 real-world days of each month (Extreme and Secret events 14), needs SkyBlock Level 10. No Auction House, Bazaar, Museum, Gem Shop or trading. 5x5 card with 20 personal goals and 5 community goals on the diagonal. Every profile starts with +30% skill XP, +20 Magic Find, auto-pickup, Carpentry, Quick Crafting, all travel scrolls, Maddox on an Abiphone and a Bingo Pet whose rarity follows the Bingo Rank. Ranks cost 50/100/150/200 points. Up to 10 slots of non-soulbound items can move to a Classic or Ironman profile.
- Settings relevant to mods (`/viewsettings`): `Skill Numerals` (Roman or Arabic skill levels: **accept both**), `SkyBlock Levels in Chat`, `Player List Info`, `Dynamic Slayer Sidebar`, `Zones in Action Bar`, `Chat Feedback` (ability, Pristine, Compact and sack messages can be off), `API Settings` (Skills, Collections, Inventory, Personal Vault, Museum; Banking under Island Settings), `Tablist Widgets`.

### Typical progression path

1. Start on the Private Island (Classic); minions, farm and chop, first skills to 10, Hub quests, Fairy Souls and the Guide's Starter stage ([first-day.md](guides/first-day.md)).
2. SkyBlock Level 3 to 12 unlocks the Community Shop, Garden, Wardrobe, auto-pickup, Bazaar and Wizard Portal.
3. Golemforge and Deep Caverns chapters open the Dwarven Mines (0.28); Spider's Den, Fishing Outpost chapters, early skills 15 to 25.
4. The End (Combat 12), Galatea (Foraging 12), Catacombs (Combat 15), Slayers, Lotus Atoll (Fishing 10), Bestiary, Museum donations.
5. Crystal Hollows, Glacite Tunnels, Crimson Isle and Kuudra (Combat 22), Critter Safari (Hunting 15), Accessory Power, Garden.
6. Endgame: Catacombs 50, skills at their caps, attributes, high Bestiary, Museum, SkyBlock Level 500.

## What the game shows

| Data | Where | Details |
| --- | --- | --- |
| Skill menu | SkyBlock Menu, Skills (`/skills`), title `Your Skills` [rec] | Item `Your Skills` with `51.2 Skill Avg. (non-cosmetic)`; one item per skill (`Combat LVIII`) with `Progress to Level LIX: 61%`, bar, `4,084,866.8/6.7M` (target shortened), `Level LIX Rewards:`; or `Max Skill level reached!` and the total. `Show Skill Rankings` toggles rankings (need skill level 15, older page). Each skill opens a sub menu `Combat Skill` with level panes. `Dungeoneering` goes to the Catacombs menu |
| Skill XP gain | Action bar (second line) | Verified (`actionbar.skill_xp`): `+14.9 Combat (720,909,385/0)` at the maximum (target 0), `+12.5 Farming (1,234.5/50,000)`, `+3 Mining (45.2%)` |
| Skill level up | Chat box | Contains the skill and `Level X` (wiki mentions `SKILL LEVEL UP`); exact lines not documented `[unverified]` |
| Collection tier up | Chat | Message `COLLECTION LEVEL UP` style and a clickable message that navigates to the item's menu (2024-09-11 changelog). 0.28 reworded the "collection unlocked" message and its hover, so it needs a new recording `[unverified]`. Boss collections have a chat message since 0.24.2 |
| Collections menu | `Collections` (Painting) | Category items `Farming Collections` etc. with `Collections Unlocked: N%` or `Collections Maxed Out: N%` and `x/91`; `Show Collection Rankings` |
| Bestiary | `Bestiary` menu | Area items with `Families Found`, `Families Completed` bars; family pages `Bestiary ➜ <area>`, long ones `(1/2) Bestiary ➜ Critter Safari`; `Bestiary Milestone <roman>`. The tab list can show ` Ghost 21: 29,614/40,000` or `MAX` |
| Museum | `Your Museum`, pages such as `(2/5) Museum ➜ Armor Sets` (titles after 0.24.2 need a recording) | Donation items, `Items Donated: 12/647` |
| SkyBlock Level | Tab/chat `[level]` prefix, `SkyBlock Leveling` menu | Prefix colors by level, emblem after name; rankings from level 10 |
| Fairy Souls | `Fairy Souls Guide` menu, Quest Log, tab list | Per-area counts `Fairy Souls: n/81`; the tab list shows the current island |
| Harp | `Melody ♫` menu, `Harp - <song>` inventory | Song items `Hymn to the Joy`, `Best: 100%!`; chat `[Harp] ...` |
| Profile | `Profile Management` menu, chat `You are playing on profile: ...`, `Profile ID: ...` | Profile mode icon ♲ ☀ next to name |
| Accessory Power | `Your Bags`, `(1/6) Accessory Bag`; Maxwell's menu says Magical Power | `Accessory Power: 1,290` |
| Stats | `/stats`: `Stats & Equipment`, then `Your Stats Breakdown`, then one page per stat (`Stats ➜ Strength`, `Strength ➜ Flat Bonuses`) [rec]; tab list `Stats` widget | `Strength 1,099.55`, `Crit Damage 1,205.89%`; breakdown items `Flat:`, `Stat Cap:`, `Chance for triple drops: 38%`. The tab widget's lines are in game-state.md |
| Profile widget | Tab list `Profile` widget [rec] | `Profile: Blueberry`, `SB Level: [399] 20/100 XP`, `Bank: 100.5M / 20.3M` (co-op / personal), `Interest: 14 Hours (600.1k)`; Soulflow if switched on |
| Players | Tab list | `[399] Name ☘` with emblem, faction and mode icons after the name [rec] |

## Where a mod can help

1. **Skill XP tracker HUD** (XP/hour, time to next level and to max, ETA) from the action bar (`+X Skill (...)`) with the XP tables above. Safe.
2. **Skill average and skill progress overview**; embed the universal table (60 levels) and Dungeoneering/Runecrafting/Social curves; show coins and SkyBlock XP of the next level. Safe.
3. **Hunting helper**: show shard counts, Hunting Fortune, attribute progress and next syphon cost (cumulative shard table above); HUD for lasso stamina and `REEL` prompt is borderline (automating reeling would be rules risk, only display).
4. **Collection tracker and "next tier" notifier** from the Collections menus plus recipe unlock hints. Safe.
5. **Fairy soul waypoints** (bundled list, hide after chat message). Safe.
6. **SkyBlock Level and Guide helper**: show XP to next level, remaining tasks per category (the Ways to Level Up menu gives have and max per task, so the mod can show what is left), emblems and prefix preview. Safe.
7. **Stats HUD** from the tab list widget with Wisdoms and fortunes. Safe.
8. **Bestiary tracker**: kills to next tier from the menu lore, and the bracket data for families not met yet. Safe.
9. **Museum helper**: missing items, value, milestone preview. Safe.
10. **Profile-type indicator** and profile warnings (Ironman/Stranded/Bingo). Safe.
11. **Accessory Power / accessory advisor**. Safe.
12. **Bingo helper** (goal overlay, points). Safe.
13. **Harp helper**: highlighting the next note is a gray area; auto-clicking is **rules risk** (Hypixel bans harp macros).
14. **FPS optimizations that fit this mod's menus** (out of Game scope but requested): cache parsed menu lore and tab list lines; avoid rescanning inventories on every tick; throttle action bar parsing. Safe.
15. **Autoclickers, macro farming/mining, auto fishing, auto reeling**: **rules risk**. Do not build.

## Open questions

- Exact chat strings for skill level-up, collection tier-up (reworded in 0.28), Bestiary tier-up and fairy soul pickup: not in our recordings yet.
- Titles and lines of the Museum's category pages after 0.24.2. The 2026-12-14 recording opened `Your Museum`, but holds no contents of it.
- The Harp chat lines and the `Best:` line come from wikis only.
- How much Taming XP a point of skill XP gives (MCW disagrees with itself, see [guides/skills.md](guides/skills.md#open-questions)).
- Whether Health and Strength go on above SkyBlock Level 500.
- Early skill panes (levels I to XXV) were not recorded, so which reforge stones and sea creatures they name after 0.28 is open.
