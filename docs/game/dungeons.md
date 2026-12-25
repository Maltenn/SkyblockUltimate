# The Catacombs (Dungeons)

> **Brought up to date 2026-12-25 to patch 0.28.** Newer and fact-checked: [guides/dungeons.md](guides/dungeons.md) (floors, classes, bosses), [guides/dungeon-runs.md](guides/dungeon-runs.md) (rooms, puzzles, secrets, score, chests), [guides/master-mode.md](guides/master-mode.md), [guides/gear-progression.md](guides/gear-progression.md). Where they differ from this file, they win. Checked against the Minecraft Wiki (MCW) and the notes of 0.26.1, 0.27.2 and 0.27.3 (0.28 through the guides); nothing here was seen in a recorded run of ours.
>
> First written from the community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Dungeons, Catacombs, Catacombs/Floors, Catacombs/Levels, Dungeoneering, Dungeon Score, Dungeon Secrets, Dungeons/Rooms, Catacombs Puzzle Rooms, Dungeon Puzzle Rooms, Dungeon Traps, Dungeon Blessing, Dungeon Mobs, Class Milestones, Classes (Dungeons + Catacombs class tables), Ghosts, Magical Map, Mort, Mort/UI, Croesus, Dungeon Reward Chest, Kismet Feather, Dungeon Chest Key, Master Star, RNG Meter and RNG Meter/UI/Catacombs, The Catacombs - Entrance and Floor I to VII, The Watcher, Bonzo, Scarf, The Professor, Thorn, Livid, Sadan, Maxor, Storm, Goldor, Necron, The Wither King, Terminal, Dungeon Hub, Dungeon Orb, Wizard (Catacombs), Essence, Paul, Revive Stone, Spirit Leap, Architect's First Draft.
>
> Reliability notes. The wikis do **not** contain the live scoreboard, tab list or most system chat lines. The strings our readers use for them come from reference mods and are listed under "What the game shows"; the rest is tagged `[unverified]`. Boss dialogue (`[BOSS] ...`) and NPC dialogue are on the wiki and quoted exactly. The wiki marks several score formulas "Confirm" (unconfirmed by the community); they are flagged below. Health and damage were checked against MCW's boss pages on 2026-12-25; 0.26.1 (2026-07-22) cut most damage numbers.

## Overview

The Catacombs is SkyBlock's main instanced PvE mode, reached from the Dungeon Hub (or the Catacombs Entrance zone) through Mort. A party of 2-5 (1 with Saul's Recommendation, see below) picks one of five classes and clears a procedurally generated map of rooms, kills The Watcher in the Blood Room, then fights a floor boss. The run is scored (S+ = 300) and the party buys loot from post-boss reward chests with coins. Floors: Entrance (0), F1-F7 and Master Mode M1-M7 (unlocked by beating Necron on F7). Progression comes from the Catacombs level (Dungeoneering skill), one level per class, and gear dungeonized with Essence. Floors 8-10 were cancelled; the Dungeon Hub has two other doors marked "Not coming soon". Completing a new floor (also Master Mode) gives SkyBlock XP.

Key facts a mod needs up front:
- The dungeon is a separate world; it replaces the SkyBlock Menu with the **Magical Map** (right-click still opens the menu). The map is removed when you enter the boss room.
- Dead players become Ghosts, not respawn, so a death matters for score (-2).
- Everything is time-boxed: a run ends when the boss dies, when everyone is dead with no Revive Stone left or has left, or after 60 minutes (wiki: "60 minutes pass"; the wiki also notes a few extra minutes may be allowed).

## Mechanics

### Dungeon Hub, Mort and queueing

- **Dungeon Hub:** portal from the Hub island (-34, 72, 23) or Fast Travel (unlocked only after going through the portal once). Fall damage is disabled. NPCs: Mort (queue), Malik (-49.5 119 10.5; upgrade, dungeonize, reforge, salvage, Wither and Undead Essence shops), Ophelia (-49.5 119 -9.5; dungeon item shop), Dungeon Hub Selector, Guildford (Dungeon Hub races for Wither Essence and Cat/Lynx/Cheetah Talisman speed accessories), Croesus (unclaimed chests), Adventurer Saul (-54.5 119.5 -3.5). 7 Fairy Souls. Kuudra NPCs (Crag, Vulcan) stand here too but out of scope here.
- **Mort** (Dungeon Hub at -61.5,123,0.5; Catacombs Entrance at -100.5,31,-124.5 since 0.28; the way in from the Coal Mine is closed): "Gate Keeper". Opens the Catacombs Gate menu. Needs **Combat 15** to lead a dungeon (otherwise "You need Combat Level XV before leading a dungeon."). In the starter room Mort lets the party ready up and gives a Dungeon Orb on floors 0-2 if you have none ("Don't forget your Dungeon Orb!" / "You claimed Dungeon Orb!").
- **Solo:** normally a party of at least 2 is needed (Bingo profiles excepted). After beating The Professor on F3 you can claim **Saul's Recommendation** from Adventurer Saul and hand it to Mort ("I'll allow you to enter The Catacombs alone from now on."); solo difficulty is identical to a party.
- **Floor requirements and floor data:**

| Floor | Boss (title) | Catacombs level, normal | Master level | Dungeon size / map | Base XP (infobox) |
| --- | --- | --- | --- | --- | --- |
| Entrance | The Watcher (Stalker); Combat 15 | n/a | n/a | Tiny, 4x4 | 50 |
| F1 | Bonzo (New Necromancer) | 1 | 24 | Tiny, 4x5 | 80 |
| F2 | Scarf (Apprentice Necromancer) | 3 | 26 | Small, 5x5 | 160 |
| F3 | The Professor (Professor) | 5 | 28 | Small, 5x5 | 400 |
| F4 | Thorn (Shaman Necromancer) | 9 | 30 | Small, 6x5 | 2,400 |
| F5 | Livid (Master Necromancer) | 14 | 32 | Medium, 6x5 | 2,400 |
| F6 | Sadan (Necromancer Lord) | 19 | 34 | Medium, 6x6 | 5,000 |
| F7 | Maxor, Storm, Goldor, Necron (The Wither Lords); M7 adds The Wither King | 24 | 36 | Large, 6x6 (MCW gives 6x6 for M7 too) | 30,000 |

  Base XP for Master floors: M1 10k, M2 15k, M3 60k, M5 70k; M4, M6 and M7 were not found. M1 needs Catacombs **24** (MCW Catacombs 899876); an old copy of Mort's menu on Fandom says XXV.
  Each floor needs the previous floor completed once and the level above. Each floor is roughly 50% harder than the last. Parties are 2 to 5 on every floor, or 1 with Saul's letter.
- **Completion XP bonus:** floors 1-5 grant up to +150% extra Catacombs XP by completion count, floor 6 up to +100%, floor 7 and all Master floors up to +50%. The first 5 completions each day give +40% Catacombs XP (failed runs do not consume them). Reduced XP if you fail to reach Class Milestone 3.

### Catacombs level XP table (wiki Catacombs/Levels; cap 50, then cosmetic levels)

The "Stat bonus" is what dungeon items gain inside the Catacombs (each level gives +2 Health too). These are the values since 0.26.1 (MCW Dungeoneering 903301): 10% at level 0, 485% at level 50, and exactly 10% more per level from level 9 on. Older tables run from 4% to 465%.

| Lvl | XP to reach | Cumulative | Stat bonus | Lvl | XP to reach | Cumulative | Stat bonus |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | 50 | 50 | 15% | 26 | 243,000 | 911,640 | 245% |
| 2 | 75 | 125 | 20% | 27 | 328,000 | 1,239,640 | 255% |
| 3 | 110 | 235 | 25% | 28 | 445,000 | 1,684,640 | 265% |
| 4 | 160 | 395 | 31% | 29 | 600,000 | 2,284,640 | 275% |
| 5 | 230 | 625 | 38% | 30 | 800,000 | 3,084,640 | 285% |
| 6 | 330 | 955 | 46% | 31 | 1,065,000 | 4,149,640 | 295% |
| 7 | 470 | 1,425 | 55% | 32 | 1,410,000 | 5,559,640 | 305% |
| 8 | 670 | 2,095 | 65% | 33 | 1,900,000 | 7,459,640 | 315% |
| 9 | 950 | 3,045 | 75% | 34 | 2,500,000 | 9,959,640 | 325% |
| 10 | 1,340 | 4,385 | 85% | 35 | 3,300,000 | 13,259,640 | 335% |
| 11 | 1,890 | 6,275 | 95% | 36 | 4,300,000 | 17,559,640 | 345% |
| 12 | 2,665 | 8,940 | 105% | 37 | 5,600,000 | 23,159,640 | 355% |
| 13 | 3,760 | 12,700 | 115% | 38 | 7,200,000 | 30,359,640 | 365% |
| 14 | 5,260 | 17,960 | 125% | 39 | 9,200,000 | 39,559,640 | 375% |
| 15 | 7,380 | 25,340 | 135% | 40 | 12,000,000 | 51,559,640 | 385% |
| 16 | 10,300 | 35,640 | 145% | 41 | 15,000,000 | 66,559,640 | 395% |
| 17 | 14,400 | 50,040 | 155% | 42 | 19,000,000 | 85,559,640 | 405% |
| 18 | 20,000 | 70,040 | 165% | 43 | 24,000,000 | 109,559,640 | 415% |
| 19 | 27,600 | 97,640 | 175% | 44 | 30,000,000 | 139,559,640 | 425% |
| 20 | 38,000 | 135,640 | 185% | 45 | 38,000,000 | 177,559,640 | 435% |
| 21 | 52,500 | 188,140 | 195% | 46 | 48,000,000 | 225,559,640 | 445% |
| 22 | 71,500 | 259,640 | 205% | 47 | 60,000,000 | 285,559,640 | 455% |
| 23 | 97,000 | 356,640 | 215% | 48 | 75,000,000 | 360,559,640 | 465% |
| 24 | 132,000 | 488,640 | 225% | 49 | 93,000,000 | 453,559,640 | 475% |
| 25 | 180,000 | 668,640 | 235% | 50 | 116,250,000 | 569,809,640 | 485% |

After level 50 the wiki says cosmetic levels come every 200,000,000 XP (also for class levels). Reference points: level 57 is about the 32-bit int max XP; the highest player level as of April 2026 is 150. Class XP uses the same curve. Level 50 rewards: +100 Health overall (2 per level) and the item multiplier.
Level requirements of items: [guides/dungeons.md](guides/dungeons.md#before-your-first-run). Rule for a reader: gear dropped by mobs asks for the floor's level while you are inside that floor (a Zombie Knight piece from F7 needs level 14 outside, 24 inside F7). A slayer item that was converted works inside without its slayer level.

### General dungeon rules (changes inside a run)

- Hitting an enemy with a sword or bow restores 1% of max mana + 5 (not for item/class abilities); passive mana regen is otherwise reduced.
- The purse is not shown. Coins for chests come from the purse first, then the personal bank, then the co-op bank (MCW's chest page; its Catacombs page says only the bank).
- Speed above 100 counts 0.67 times. Arrows ignore invincibility frames and deal reduced knockback. Damage to bosses is capped above per-boss thresholds. Dragon Tracer disabled, Vampirism healing /10, Venomous slow reduced, auto-pickup perk disabled, End Stone Sword ability disabled.
- No warp to the private island, no mounts, no /ah /bz /et /av even with a Cookie buff. Potions from outside are paused; one potion per run (Healing, Mana, Stamina exempt; God Potions not allowed). The InfiniPot accessory (0.27.2, 5,000 Wither Essence at Malik) drinks a Dungeon Potion by itself at the start. Telekinesis works again.
- Aspect of the End, Void, Ender Pearls, Grappling Hook, Leaping/Silk-Edge Sword, Etherwarp Conduit are disabled in the F7 boss; Bonzo's Staff, the Jerry-chine Gun, Spring Boots, Spirit Leap and InfiniLeap still work.
- **Healing (0.26.1):** all healing inside scales with the stat bonus above, and healing items spend Vitality ([guides/gear-progression.md](guides/gear-progression.md#how-healing-works-now)).
- Entering a boss portal heals everyone to full and refills mana/cooldowns.
- Dungeons can be rejoined directly after leaving SkyBlock; the leader can requeue from a chat prompt after the run. Players respawn with 3 seconds of invulnerability after a revive.

### Gear: stars, Master Stars, Blessings, quality

- **Dungeonizing:** an item converted with Essence becomes a "DUNGEON" item and gets stat bonuses in the Catacombs. Bonus = Catacombs level percent + stars (additive). Each star: +2% outside, +10% inside (max 5 stars, +50%); each Master Star +5% only in Master Mode (max 5, +25%; 75% with the normal stars; items show red numbered stars ➊-➎ after ✪✪✪✪✪).
- **Master Stars:** First from M3 to Fifth from M7, Obsidian chest, from M5 also Bedrock (odds and prices: [guides/master-mode.md](guides/master-mode.md#master-stars)); apply in an anvil; XP cost 300/350/400/450/500 levels for 1st to 5th.
- **Item quality tiers** from dropped gear: up to 10 base-stat tiers by floor (F0/F1 = 1, F2 = 2 ... F7 = 7; M1 = 4 ... M7 = 10); a random bonus of up to +50%. Since 0.27.3 quality no longer raises the rarity: each item has one fixed rarity, and a star beside the Gear Score marks a maximum roll. Chest gear can roll stars (1 star 10%, 2 stars 5%, 3 stars 3%, 4 stars 2%, 5 stars 1%; doubled in Master Mode), Recombobulated 1%, Growth VI 1%, Protection VI 1%. Master Mode Wither Armor and Necron's Handle can roll a cosmetic "Shiny" prefix. The Catacombs Gobbler (0.27.3) eats mob drops by a filter during the run and puts 10% of their essence into the reward chest.
- **Essence** types: Wither, Undead (Dungeon chests, Crypt Undead), Spider, Dragon (Lost Adventurer), Gold (secrets, King Midas, Golden modifier), Diamond (secrets, Angry Archaeologist), Ice (Frozen Adventurer), Crimson/Forest/Sun Gecko outside. Malik runs the Wither/Undead shop. 2% of Obsidian chest essence is replaced by a music disc (Dungeon, Clown, Necron, Watcher, Old on Master).
- **Blessings** (team buffs for the rest of the run, stack by level): Life (Health + Health Regen, level x3%), Power (Strength + Crit Damage; +2% and +4 per level), Stone (Defense +2% and +4, Damage +6), Wisdom (Intelligence, Speed), Time (Health, Defense, Strength, Intelligence; from the Quiz on F4+, and one or two level V from the Watcher). From F3 on they are 20% stronger; Paul adds 25%, the Forbidden Blessing perk and the Faker attribute up to 10% each, all multiplied. Sources: killing the last starred mob in a room, minibosses, secret/puzzle chests, bats; Wisdom also from the Wizard's Crystal. Mobs and puzzles give level V, secrets level I-II. Master Mode blessings match their normal floor (no scaling beyond F7).

### Classes

Five classes, chosen in the Dungeon Classes menu (Nether Star, slot 6,1 of the Mort menu) or in the starter room before ready-up. Class level shown in the menu as `[Lvl n] Class`. A class used by only one player in the party gets stronger base bonuses, mostly doubled (Archer arrow damage only +150% to +200%, and Tank Health not at all, per MCW) ("All positive bonus stats are doubled if only 1 player uses this class in a dungeon"). You gain class XP for your class plus a share from teammates' classes ("team bonus"). Class abilities: **right-click the Dungeon Orb** (or Drop Stack key) for the normal ability, **Drop key (Q) / left-click** for the Ultimate; the Orb does not need to be in the inventory for abilities to work. It adapts its texture/lore to your class.

| Class | Base buff | Passives | Orb abilities | Ghost abilities |
| --- | --- | --- | --- | --- |
| Healer | +10 Vitality, +10 Mending (0.26.1) | Renew (1.5x Mending, also on yourself), Healing Aura (8 block radius, 1% max HP/s), Revive (fairy revives dead mates, vanishes 100 s after use), Orbies (15% orb drop on assisted kills, heals 30%), Soul Tether (0.5% max HP/s, 5 hits heal 1%), Overheal (absorption up to 20%) | Healing Circle (1% HP/s since 0.26.1; one table on the class page still says 2%; cd 2 s), Wish (full heal + 20% shield, cd 120 s, -10 s per player below 25%) | Healing Potion (10% + 100 HP, 10 block radius), Revive Self (after 50 s) |
| Mage | +250 Intelligence, +5 Ability Damage (0.26.1) | Mage Staff (melee attacks become ranged: damage x(0.3 + 0.0009 x Int), 10 blocks), Efficient Spells (-25% cooldowns) | Guided Sheep (cd 30 s, breaks crypts/walls like Superboom), Thunderstorm (15 s, 10 blocks, cd 500 s) | Instant Wall (5x3 for 10 s), Fireball |
| Berserk | +40% melee damage, +30 speed | Bloodlust (+20% next hit after a kill for 5 s; heals 3% HP per **hit**: 0.26.1 made it per kill, the 2026-07-23 patch took that back), Lust For Blood (+15% per hit on the same enemy, up to +250%), Indomitable (5% Strength as Defense), Weapon Master (hits up to 5 enemies in a cone, +2 range) | Throwing Axe (highest hit in the last minute, cd 10 s), Ragnarok (+100 Attack Speed, +400 Speed, +50% damage for 15 s, 3 minions, cd 60 s) | Buff Potion (+30 Strength), Ghost Axe |
| Archer | +150% arrow damage, -25% melee | Doubleshoot (50% second arrow), Bone Plating (takes 150 damage off a hit), Bouncy Arrows (0% at class level 0, +2% per level) | Explosive Shot (3 arrows, blows up crypts/walls, cd 40 s), Rapid Fire (5 arrows/s for 4 s, +1 s every 10 class levels, 75% of best bow hit, cd 100 s; the menu names it Machine Gun Bow) | Stun Bow (non-boss mobs), Healing Bow (10% max HP since 0.26.1, +50 Strength for 10 s) |
| Tank | +100 HP, +50 Defense, +10 Vitality (0.26.1) | Protective Barrier (1.2x Defense, 10% absorption below 50% HP, cd 90 s), Taunt, Diversion (diverts 80% of mates' damage within 30 blocks), Defensive Stance (no knockback) | Seismic Wave (cd 15 s, blows up walls), Castle of Stone (-70% damage 20 s, aggro in 10 blocks, cd 150 s) | Stun Potion, Absorption Potion |

Per-level class perks are listed in Dungeoneering and each class's "/Skill UI" page (menu title like `Healer Class Perks`; slot "Healer Level n" with rewards and +4 SkyBlock XP per level). Totals at class level 50 on top of the base (MCW, December 2026): Mage +250 Int, +10 Ability Damage, +25% shorter cooldowns; Berserk +40% melee damage, +5 range; Archer +80% arrow damage, -20 s Explosive Shot, +5 s Rapid Fire; Tank +51 Defense, +5.1 Vitality; Healer +10.2 Vitality, +25.5 Mending, fairy back after 50 s. A Healer in the party stops Wandering Souls from appearing and Berserk's Lust For Blood is half as effective with more than one Berserker.

**Class milestones** (Class Milestones page): each class has 9 milestones based on a run stat (Berserk/Mage total damage, Archer ranged damage, Tank damage tanked or dealt, Healer HP healed), thresholds scale by floor. You need **Milestone 2** to open a post-boss chest and **Milestone 3** to avoid reduced Catacombs and class XP. Message format: `Healer Milestone ①: You have healed 500 total damage this run!` (yellow). Disabled on the Entrance. Thresholds (normal):

| Floor | Berserk/Mage/Archer M1,M2,M3,M9 | Tank M1,M2,M3,M9 | Healer M1,M2,M3,M9 |
| --- | --- | --- | --- |
| F1 | 60K, 300K, 1.2M, 18M | 36K, 180K, 720K, 10.8M | 300, 1.2K, 4.8K, 36K |
| F2 | 100K, 500K, 2M, 30M | 60K, 300K, 1.2M, 18M | 500, 2K, 8K, 60K |
| F3 | 150K, 750K, 3M, 45M | 90K, 450K, 1.8M, 27M | 750, 3K, 12K, 90K |
| F4 | 250K, 1.25M, 5M, 75M | 150K, 750K, 3M, 45M | 1.25K, 5K, 20K, 150K |
| F5 | 350K, 1.75M, 7M, 105M | 210K, 1.05M, 4.2M, 63M | 1.75K, 7K, 28K, 210K |
| F6 | 500K, 2.5M, 10M, 150M | 300K, 1.5M, 6M, 90M | 2.5K, 10K, 40K, 300K |
| F7 | 750K, 3.75M, 15M, 225M | 450K, 2.25M, 9M, 135M | 3.75K, 15K, 60K, 450K |

Pattern: M2 = 5 x M1, M3 = 20 x M1 for the damage classes and Tank, 4 x and 16 x for the Healer (Mage F2 M3 is listed 1M, probably a typo), M4 = 50 x M1 for the damage classes, M9 = 300 x M1 (Healer 120 x); Master Mode M1 values start at 850K (Berserk/Mage/Archer) and go up by 100K per floor (M7 1.45M), ratios the same. Tank and Healer rows for Master Mode: [guides/master-mode.md](guides/master-mode.md#what-opens-each-floor).

### Run structure, rooms and the Magical Map

- **Generation:** rooms on a grid joined by doorways. The path to the Blood Room is always guarded by Wither doors then the Blood Door; the Fairy room always lies on it, at most three rooms before Blood. Special rooms are always 1x1 at the end of a chain: start (green), 2 to 5 puzzles (purple), mini-boss (yellow), fairy (pink), blood (red), trap (orange, floor 3+). Other rooms (brown) are 1x1, 1x2, 1x3, 1x4, 2x2 or L-shaped. MCW's Dungeon Secrets page (873187) lists rooms with secret, crypt and item counts, up to 10 secrets (Mines); 1x1 rooms have 0 to 4.
- **Map colors and marks:** green start; brown normal; yellow mini-boss; purple puzzle; orange trap/"Danger" room; pink fairy; red blood. Unexplored rooms show as "?"; a solid black door line usually means a Wither door (not always), a red line the blood door. White check = all starred mobs/miniboss dead (room complete); green check = all secrets found; red cross = puzzle failed. After the boss the map turns into the stats/score map. The map can glitch and freeze player markers.
- **Keys:** a **Wither Key** (several per floor; opens one Wither door, consumed) or **Blood Key** (opens the blood door) drops when the last starred mob (the ones with a yellow star in the name) of a brown room, or a mini-boss, dies. Any teammate can use the key regardless of who picked it up; since 0.27.2 it is picked up from 5 blocks further away. Guaranteed per floor: two Wither Keys and one Blood Key come from rooms (wiki wording). Other rooms drop a Blessing and/or a Superboom TNT, rarely a Revive Stone.
- **Doors:** Wither doors are opened by right-clicking with a key; the blood door likewise.
- **Mobs:** all dungeon mobs have 10% (melee), 30% (ranged), 50-80% (magic) magic resistance; random modifiers Flaming, Stormy, Speedy, Fortified, Healthy; mob HP scales with how much of the dungeon is explored. Mini-bosses: Lost Adventurer (all floors), Angry Archaeologist (all), Redstone Warrior (2+), Shadow Assassin (3+), King Midas (3+, only by blowing up his tomb in yellow rooms), Frozen Adventurer (4+). See Dungeon Mobs for the full mob list (Crypt Lurker/Undead/Dreadlord, Tank Zombie to Super Tank Zombie, Zombie Grunt/Soldier/Knight/Commander/Lord, Skeleton line to Skeleton Lord, Sniper, Withermancer, Lonely/Cellar Spider, Wither Miner/Guard on F7).
- **Crypts:** destroying crypts (with Superboom TNT, Guided Sheep, Explosive Shot, Seismic Wave) spawns Crypt Undead (no Revive Stones from them since 0.27.3); clearing them gives bonus score (up to 5).
- **Fairy room:** a big tree with Fairies (drop Revive Stones when killed, 100%), plus a healing pool. On F3+ fairies respawn at most 4 times; from F4 they no longer respawn at all.
- **Trap room** (orange): parkour with Pitfall, Flamethrower, Arrow, Tripwire, Crusher traps and Deathmite pit; 3-secret and 4-secret variants; counts complete only when the last secret is found (upper chest in the 3-secret variant, right-hand chest in the 4-secret). Traps ignore Defense; since 0.26.1 fire, arrows and tripwires take 15% of max health and crushers 30%. A Spirit Leap cannot be used inside a trap room, but you can leap to a player who is in one (MCW Spirit Leap 883847); transmission abilities are disabled there.
- **Blood Room:** see The Watcher below.
- **Wizard (F4-F7):** NPC in a book room. Quest: bring back his Crystal Ball (in a hidden lava cavern) for a Blessing of Wisdom. Dialogue `[NPC] Wizard: Mi Wizard, mi lost mi crystal ball` ... `Granted your team a Blessing of Wisdom I`.
- **Mimic (F6+):** one random secret chest per run is a Mimic (a trapped chest) and wakes when clicked; killing it counts as that secret, adds +2 score and drops a Mimic Fragment.
- **Dungeonbreaker** (500 Wither Essence at Ophelia after F3; since 0.23.5): breaks up to 20 blocks, 2 charges back per second, blocks return after 10 s. Not in puzzle rooms, on doors or into another room. The old wall trick (stonking) is gone.

### Death, ghosts and revival

- When HP reaches 0 you become a ghost (invisible except a ghost icon, can fly, cannot attack or use most menus, cannot leave via warp). Dead players use the Spirit Sword/Spirit Shortbow if they had them, plus the class ghost ability and **Haunt** (teleport to a chosen teammate). Leaving and rejoining also makes you a ghost.
- Revival: Revive Stone (**Epic**, stackable and usable solo since 0.27.2; from fairies, rarely from starred rooms, 100,000 coins at Winona, or one free per run with an Undead Essence perk; used by itself when you die, right-click revives a mate, which takes 5 s; vanishes at the end; both wikis and NEU still say Legendary), Fairy kill, Healer's Revive fairy, Wandering Soul kill in the Watcher fight, entering the boss (everyone is revived), auto-revive on early floors: Entrance and F1 about 50 s, F2 about 95 s (floor pages; the Ghosts page says 15, 45 and 100 s). Never from F3. Read the real value in the game.
- Healer self-revive 50 s.
- Death costs 2 skill score (1 for the first death with a Legendary Spirit Pet, see Dungeon Score). The run fails only when everyone is dead or has left.

### Dungeon Score (S+ = 300)

Total = Skill + Exploration + Speed + Bonus (at most 100 + 100 + 100 + 20; the most without Paul is 307 on F6 and up, before the rare Prince and Bat points).

| Rank | Score |
| --- | --- |
| D | 0-99 |
| C | 100-159 |
| B | 160-229 |
| A | 230-269 |
| S | 270-299 (269.5 is rounded up) |
| S+ | 300+ |

- **Skill**, likely right: `20 + 80 x cleared rooms / total rooms - 10 x failed puzzles - 2 x deaths`, never below 20.
  Older (our code until 2026-12-25): `100 - 14 x failed puzzles - 2 x deaths`. The first death costs 1 if that player owns a Legendary Spirit pet.
  Evidence for both is [below](#two-score-formulas-and-what-speaks-for-each).
- Deaths that still allow an S+ with nothing else lost: 2 on F1 to F5 and M1 to M5, 3 on F6, F7, M6 and M7 (with the Mimic), 5 more with Paul's EZPZ.
- **Exploration** = floor(60 x cleared rooms / total rooms) + floor(40 x secrets found / (secret requirement x total secrets)), capped at 40 for secrets. A room is complete when all starred mobs are dead (trap rooms: when the last secret is found). Secret requirement by floor: F1 30%, F2 40%, F3 50%, F4 60%, F5 70%, F6 85%, F7 and Master 100%. (Wiki marks this formula "Confirm".)
- **Speed**, MCW's version (time penalty starts after a floor-specific allowance; T = total seconds minus allowance 120 s on F1/2/3/5, 240 s on F4/F6, 360 s on F7; Master: M1-M5 0, M6 120 s, M7 360 s). Speed = 100 if T < 480; ceil(140 - T/12) for 480-600; ceil(115 - T/24) for 600-840; ceil(108 - T/30) for 840-1140; ceil(98.5 - T/40) for 1140-3940; 0 beyond. In text: full speed points up to 10 min (F1-3, F5), 12 min (F4, F6), 14 min (F7); Master 8 min (M1-M5), 10 min (M6), 14 min (M7). If the boss is not killed, speed = percent of rooms cleared. ("Confirm" on the wiki; Skyblocker uses another curve, see below.)
- **Bonus** = min(crypts cleared, 5) + 2 for killing the Mimic (F6+) + 10 with Paul's EZPZ active + 1 for a Prince (Reborn attribute) and + 1 for a Bat (Rekindle attribute), each with a 10% to 100% chance by attribute level. Killing fairies does not reduce the score (myth).
- Leaving without killing the boss: -30% of the score. The score is also shown on the scoreboard to the right of "Cleared:" (a live running estimate, added in a past update).

#### Two score formulas, and what speaks for each

Neither has been checked in a recorded run of ours. One finished run with an open room and a failed puzzle would settle the first question.

| Skill | A: rooms count, 10 per puzzle | B: 100 minus 14 per puzzle |
| --- | --- | --- |
| Formula | `20 + 80 x rooms - 10 x puzzles - 2 x deaths` | `100 - 14 x puzzles - 2 x deaths` |
| Who has it | MCW Dungeon Score (873087); Skyblocker's score code (master, read 2026-12-25), which reads the live tab list | Fandom's older text; the puzzle pages of both wikis; our `DungeonScore.java` until 2026-12-25, now A |
| Table of real runs linked by MCW | fits 11 of 15 usable runs within a point | fits 4 of 15 |
| Example from it: 84% cleared, 22 deaths, 1 failure, real skill 33 | 20 + 67.2 - 10 - 44 = **33** | 100 - 14 - 44 = 42 |

- **Why B looked right:** a failed puzzle room is also not cleared. In A it costs `10 + 80 / rooms` of skill, which is exactly 14 with 20 rooms. With 18 rooms it is 14.4, with 30 rooms 12.7. Exploration loses `60 / rooms` more in both.
- **What it means for a live score:** B shows 100 skill from the first second, A starts at 20 and grows. A prediction for the end must count rooms that will still be cleared; Skyblocker adds Blood and the boss, and treats open puzzles as failed.
- **Limits of the evidence:** the fit was counted by the author of [guides/dungeon-runs.md](guides/dungeon-runs.md#the-score). The table has no dates and gaps in the failure counts, so both formulas could take the best count. Skyblocker and MCW may share one origin.

| Speed | MCW | Skyblocker |
| --- | --- | --- |
| Idea | fixed seconds per point after the limit: 12 s to 90, 24 s to 80, 30 s to 70, then 40 s | per cent of the floor's own limit that you are late: 2% per point up to 20% late, 4% up to 40%, then 5%, 6% and 7% |
| One minute late, F1 (10 min) | 95 | 95 |
| One minute late, F7 (14 min) | 95 | 97 |
| One minute late, M1 (8 min) | 95 | 94 |
| Status | marked "Confirm" | in use, no source named |

They agree on 10-minute floors at first and differ on the others. Our code uses MCW's. The time limits themselves are not disputed.

### Secrets

Secrets sit at fixed spots in brown rooms, orange rooms and some puzzle rooms. Types: **Bat** (must be killed by a player), **Chest** (opened; double chests count both), **Item drop** (picked up), **Wither Essence** (right-click the item on the ground). Journal entries and NPC dialogue do not count. Each gives 40 / (secret requirement x total secrets) exploration score, up to 40 in all. The secret count in the current room is on the action bar above the hotbar (added in the July 2020 update: "secret counter on the action bar"); the share of the whole floor shows in the tab list and turns green at the floor's limit. Since 0.27.2 a secret is picked up after 5 ticks instead of 11. A green check on the map marks "all secrets found" in a room.
Rewards: Blessing, Decoy, Trap, Training Weights, Spirit Leap (stacks of 5, 5 s cooldown, consumed per jump, not usable inside trap rooms but you can leap to someone in one), Inflatable Jerry (20% fail), Healing VIII splash, Wither Essence (1 for the team), Dungeon Chest Key (F4+, 0.6%), Treasure Talisman (F4+, +1% chest loot; upgrades Ring/Artifact), Defuse Kit, Architect's First Draft (chest only), Candycomb, Secret Dye (1 in 250,000 since 0.27.3, from every kind of secret). Hints: cracked bricks (Superboom TNT), tombs/crypts, vines, paintings you can walk through, lava/water streams, levers, bats.

### Puzzles (2 to 5 per run, never two of the same, Tier V blessing on solve)

Status of every puzzle appears in the tab list (name, state, and who failed it). Failing costs 10 skill points plus the uncleared room, about 15 to 18 in all; the **Architect's First Draft** (Epic, from secret chests) resets a failed puzzle in the current room (`You used the Architect's First Draft to reset <puzzle>!`, or `There are no failed puzzles to reset... for now ;)`). Every puzzle is solvable by a mod as an overlay (info display).

| Puzzle | Floors | Failable | Secrets | How it works / answer |
| --- | --- | --- | --- | --- |
| Tic Tac Toe | all | yes | 1 (chest behind lever in leaves) | Tie the AI, which moves first; F0-3 it starts in the middle, later maybe in a corner. AI in middle: take a corner; AI in corner: take the middle; then block lines. |
| Three Weirdos | all | yes | 0 | Three NPCs with chests make statements, exactly one chest has the reward and exact truth patterns decide. Six known cases; the winning sentence of each is in [guides/dungeon-runs.md](guides/dungeon-runs.md#three-weirdos). |
| Creeper Beams | all | no | 0 | Shoot Sea Lantern pairs with a bow so 4 beams cross the creeper; a Blessing chest appears. |
| Water Board | all | no | 0 | Open 5 doors: water flowing into a coloured hole toggles its door; 6 levers retract coloured blocks of the water maze, 1 lever toggles the flow. Beware closing a door and locking someone in (Spirit Leap out). |
| Teleport Maze | all (1+) | no | 0 | 7 rooms x 4 pads; after teleporting you face the pad that leads toward the centre; running diagonally works. |
| Higher or Lower (Blaze) | 3+ (since 0.20.5) | yes | 1 | 10 blazes with different HP in a column; kill in order. Chest at the bottom: lowest HP first; chest on top: highest first. Out-of-order kill = fail. Multi-arrow bows (Runaan, Hurricane) and Archer Bouncy Arrows can break it. |
| Boulder | 3+ | yes | 0 | 3x3x3 boxes with buttons; pressing pushes the box away from the button; make a path to the chest; can be made unsolvable. |
| Ice Path | 3+ | yes | 0 | Hit a silverfish carrying TNT so it slides to the gate; placing traps to cheese fails the puzzle. |
| Quiz (Ouro/Oruo the Omniscient) | 4+ | yes | 0 | Three trivia questions answered by clicking chat options; reward Blessing of Time plus +1 h on Bottle of Jyrre/Dark Cacao Truffle (2 h in Time Pocket) and maxed Training Weights. Answers: Watcher = Stalker; Bonzo = New Necromancer; Scarf = Apprentice Necromancer; Professor = Professor; Thorn = Shaman Necromancer; Livid = Master Necromancer; Sadan = Necromancer Lord; Maxor/Goldor/Storm/Necron (or all four) = The Wither Lords; Spider's Den brother = Rick, his brother = Pat; vendor of stained glass = Wool Weaver; pet upgrader = Kat; Nether lady = Elle; Rogue Sword villager = Jamie; unique minions = **69** since 0.28 (was 61); total Fairy Souls = 273; Hub 80 (the game has 295 and 81 since 0.28, Deep Caverns 22, Gold Mine/Golemforge 15: not confirmed whether the Quiz follows); Spider's Den 19, The End 12, Farming Islands 20, Crimson Isle 29, The Park 12, Jerry's Workshop 5, Deep Caverns 21, Gold Mine 12, Dungeon Hub 7. Multiple-choice: not in Spider's Den = Wither Skeleton; only spawns at night = Zombie Villager; not an End dragon = Professor Dragon (list shown; numbers may be stale after later updates). |
| Ice Fill | 7 (F7 only) | no | 0 | Walk three ice layers once each, no diagonals/jumping/re-stepping; moving too fast may register as diagonal. A mistake resets that field. Barriers at the sides since 2026-12-02. |
| Bomb Defuse | removed (0.20.5) | n/a | n/a | Former 2-player puzzle, 2 minute timer. |

The Entrance can generate Creeper Beams, Teleport Maze, Three Weirdos, Water Board and Tic Tac Toe.

### The Watcher and the Blood Room (every floor)

The Watcher (title Stalker) is the Entrance boss and the Blood Room mini-boss on F1-F7. He cannot be damaged (attacking him makes him zap you with a laser and say lines like "That tickles."); players kill the Undead he reanimates from the wall display cases, then the door opens. If you die during the fight your skin returns as a **Wandering Soul** that revives you when killed (not spawned when a Healer is alive). At the end come one or two Blessings of Time V and a Blessing of Power V, and rarely an Optical Lens (1.23%). He brings 9 mobs on the Entrance and one more per floor. Since 0.27.2 he spawns them faster and talks less, mostly when everybody has cleared the floor before. Summon lines include "You'll do.", "This guy looks like a fighter.", "Let's see how you can handle this.", "Go, fight!", "Hmmm... This one!", "Go and live again!"; he stops with "That will be enough for now."; end lines "You have proven yourself. You may pass." / "You have failed to prove yourself, and have paid with your lives. You will make an excellent addition to my collection."

Floor additions: F2+ Undead have perks (Flamer, Freak, Leech, Mute, Ooze, Parasite, Psycho...), Undead types target classes (Cannibal Berserk, Frost Mage, Putrid Healer, Reaper Archer, Vader Tank). F3: reanimated Bonzo (Fireworks below 50%). F4+: Watchful Eyes take 25% health as true damage every second from players who stand high up ("We're always watching. Come down from there!"); Scarf may be reanimated and uses Wither Barrage. F5: all Undead get a modifier announced before the fight: Speedy ("be quick and agile!"), Stormy ("strike thunder from the sky!"), Healthy ("be healthier than any summon I've ever created!"), Boomer ("be stubborn and unwilling to change!", drops primed TNT that does 100% true damage), Stealthy ("be kinda hard to see ngl."), Golden ("be adorned in the finest gold!"); Spirit Bear can be reanimated. F6: modifiers no longer announced, Livid can be reanimated; fragment drops. F7: one of Sadan's four giants (Diamond Giant, Jolly Pink Giant, Bigfoot, L.A.S.R.) is reanimated, the pillars are removed; each giant can drop its Precursor Relic (used for Wither Armor upgrades; basis of "frag running"). Health by MCW: Undead 14k (Entrance) to 6M (M7); giants 15M on F7, 400M on M7. Floor welcome speeches (Floor 1 to 7) are quoted on the wiki, e.g. F7 "Things feel a little more roomy now, eh?".

### Floor bosses

How to win each fight: [guides/dungeons.md](guides/dungeons.md#the-bosses) and [guides/master-mode.md](guides/master-mode.md). Below is what a mod can recognise or time. Since 0.27.2 most dialogue and cutscenes are shorter when **everyone** in the party has cleared the floor once, so never time a phase from the first line of a speech without checking.

**F1 Bonzo** (250k, M1 200M). Phase 1: summons Undead (45k, M 15M), fires Wither Skulls (1,598 damage; 22,500 in M since 0.26.1), says "Gratz for making it this far, but I'm basically unbeatable.". On death (`Oh I'm dead!` then `Sike!`) he revives with full HP in phase 2: melee, Bonzo's Balloons (same damage as the skulls) and the Balloon Barrage from the arena centre (he yells "SHOWTIME!"). Drops Bonzo's Mask/Staff/Red Nose.

**F2 Scarf** (1M, M2 375M). Phase 1: barrier; kill the four Undead: Priest (600k, heals, kill first), Mage (Tsunami, Magma Pit), Warrior (Warrior's Charge), Archer (Arrow Barrage, teleport); each can "Help". M: two of each type. Phase 2: barrier gone, undead revive stronger; Scarf uses Skull Barrage and Soul Sand Blizzard (slowness, narrower FOV; no longer true damage since 0.26.1). M: Scarf is immune until at least 4 undead die. Quote: "ARISE, MY CREATIONS!".

**F3 The Professor** (3M, M3 600M). Phase 1: barrier; all **four** Guardians must be dead at the same time. A dead one revives after 10 s with 80% health (M 7 s, 90%): Healthy (Giga Heal: 10 s warning, 8 s in M, then +10M for all living guardians, M +210M; again after 60 s, M 45 s; each hit takes 5% off, so 20 hits stop it by MCW, 10 by older player guides), Chaos (anger 1 to 6, lightning every 2 s, at 6 it overcharges for 17,280, M 453,600), Laser (Focus Beam: 15 s charge, M 10 s; fires 60 s, M 45 s; then 10 s cooldown), Reinforced (TNT for 10 s about every 40 s, M 30 s, running on even while it is dead; summons Rogue Guardians, which turn Elder after a while). Coming too close triggers Body Slam. Phase 2: Professor himself, Prismarine Blizzard. Phase 3 at 25% HP: absorbs the guardians, TNT Rain, Giga Heal, laser, arena floods with boats. After death Necron strikes him: "That is enough, fool!".

**F4 Thorn** (4 Spirit Bow hits, M 6). Thorn flies as a ghast and only the **Spirit Bow** hurts him; the bow drops from the Spirit Bear (5M HP, M 180M), summoned after 25 spirit animals die (M 30; MCW 899907). Kills while the bear is coming or alive do not count. Whoever picks up the bow has one shot; a hit stuns Thorn for 5 s, then he is safe for 1 s. Spirit animals (base health, more with each wave): Bull 1.35M, Wolf 450k (3.5x damage to Tanks), Bat 50k (attacks players in the air), Rabbit 260k (knockback), Chicken 120k (becomes a mine on landing), Sheep 400k (explodes). A ring of Sea Lanterns near the audience counts kills (at least 100 overall, 180 in M, if no shot misses). Coloured arena circles heal (green) or burn (orange) animals. Crowd at the edge punishes with bat swarms. Intro: "Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!".

**F5 Livid** (7M per clone, M5 600M). Livid plus 8 Endermen; after a short blinding they become Livid clones; the real one's name colour matches the coloured terracotta on the ceiling, valid only after the 1 s blinding (dialogue takes 16 s). In M clones can change look and the ceiling its colour during the fight. A killed clone comes back full and heals nearby ones by 25% (the floor page says fully); in M all then hit harder. The boss bar does not show his health. Clone attacks: thrown sword (teleports to target), bow, dash, Wither Explosion, damage potion (true), blindness potion, teleport. Chat uses a clone name as speaker (`[BOSS] <name>: Impossible! How did you figure out which one I was?!`, `Wrong one!`, `Keep looking!`); intro `[BOSS] Livid: Oh my shadows! Perfect in every way!`. Bedrock chest unlocks at S+ from this floor.

**F6 Sadan** (40M, M 800M). Map includes 6 Sleeping Golems (hit one and it becomes a Woke Golem, 20M HP, M 300M, drops Ancient Rose; Sadan announces who woke it). Phase 1 Terracotta: 16 terracottas (20 by another page; 12M HP, M 250M) attack; killing one drops "Sadan's Interest Meter" by 1 s from 120 s; they revive after 10 s. Phase 2 Giants: Diamond Giant (Sword of 10,000 Truths), L.A.S.R. (eye beam), Bigfoot (stomp), Jolly Pink Giant (boulder toss); in Master four Mutant Giants (600M each) with two random abilities each (the floor page says all). Phase 3: The Giant One (all abilities, takes knockback); a hole appears to lift it, falling in kills you and Tanks (Diversion). Sadan: "ENOUGH!" "My giants! Unleashed!".

**F7 (Wither Lords)** four phases, five in Master. Maxor 100M (M 800M), Storm 400M (M 1B), Goldor 750M (M 1.2B), Necron 1B (M 1.4B). Lava launches you, higher when you look up (pitch -40 or less, since 2026-08-11); it deals 8,000 damage on F7 and 60,000 on M7 by the 0.26.1 notes, while the boss pages still say 20% of max health. Base damage of Maxor, Storm and Goldor is 7,200, M 720,000; Necron 7,200, M 300,000. Teleports/pearls/grapples disabled. Every phase's dialogue (below). Chests unlock by phase.
- **P1 Maxor** (factory): Wither Miners/Guards spawn; Maxor is shielded ("YOUR WEAPONS CAN'T PIERCE THROUGH MY SHIELD!"). Get two **Energy Crystals** from high ledges (parkour) and place them on the side podiums to power a laser at the back; lure Maxor into the beam. The laser hurts players too (150,000 per half second, M 800,000). First beam: vulnerable until he loses 75% HP, then enraged and invulnerable; repeat with no damage cap afterward. Attacks: 3 Wither Skulls, Rapid Fire Skulls, Detonate (TNT), Rage explosions. Maxor lines: "WELL WELL WELL LOOK WHO'S HERE!", "THAT BEAM! IT HURTS! IT HURTS!!".
- **P2 Storm**: hall with a main platform, 4 diorite crushers (purple, green, yellow plus a broken red), pressure pads in the corners guarded by 20M Shadow Assassins, lava ring between. Lure Storm under a pillar while another player stands on its pad: he is crushed, stunned/vulnerable 10 s, then enraged. At least two (of three working) crushes plus enough damage advance. Giga Lightning charge (10 s, 5 s in M) kills everyone not under an intact pillar (F7: two bursts of 75% max HP true damage; M7: certain death except for Bonzo's Mask, Spirit Mask or Phoenix). Pillars get destroyed by Storm ("THAT WAS ONLY IN MY WAY!"); no pillars left = softlock. Luring him onto the red pad softlocks too. Lines: "Pathetic Maxor, just like expected.", "THUNDER LET ME BE YOUR CATALYST!", "ENERGY HEED MY CALL!", "Bahahaha! Not a single intact pillar remains!", "Fool, I'd hide under something next time if I were you!", "Oof", "Ouch, that hurt!".
- **P3 Goldor**: a beam breaks the red pad; players drop to a third layer with four sections separated by 3 gates. Sections have 4, 5, 4 and 4 terminals, each with 2 levers and 1 device. After all are done there is a 5 s delay before the gate opens (skipped if the gate is destroyed with Superboom TNT/Guided Sheep). Goldor walks forward and cannot be damaged during this stage; damaging him slows him; sections he passes explode; players behind him or through an unopened gate die ("What do you think you are doing there!"). After the last gate: core entrance; Goldor surrounded by swords, fires skulls, now vulnerable ("YOU ARE FACE TO FACE WITH GOLDOR!"). Terminals and devices below. Other lines: "Who dares trespass into my domain?", "Stop touching those terminals!", "Slowing me down only prolongs your pain!", "Punishment served, nothing survives my reach.", death: "..." / "Necron, forgive me.".
- **P4 Necron**: circular arena, lava moat, platform. Welcome: "Finally, I heard so much about you. The Eye likes you very much." / "You went further than any human before, congratulations." / "I'm afraid, your journey ends now." / "Goodbye." (the platform under you is destroyed). Attacks: 3-head Wither Skulls, rage skull volley, fireballs, Static Field lightning, Empowered Greatswords (4 swords), Laser Wall (four groups of rotating beams, 25% max HP true damage, 15 s), Nuclear Frenzy at 80% and again near 5% (moves to centre, blinds players, explosion radius grows when not damaged; since 0.27.2 the rings start at half size; 10 s of wall destruction after). Lines: "WITNESS MY RAW NUCLEAR POWER!", "IF YOU WANT TO STAY COOL, DON'T LOOK!", "BOOOOOOOOOOOOOOOOOOOOOOOOOM", "HASTA LA VISTA, BABY!". Death: "All this, for nothing..." / "I understand your words now, my master." / "The Catacombs... are no more.".
- **P5 The Wither King (Master only)**: throne room with 5 dragon statues and 5 cauldrons with coloured clay; pick up the five coloured **relics** (Wither Relics on the wiki's wording: "Corrupted Relics" on Floor VII page) and place them in the cauldron of the same colour (wrong colour = fail). The King spawns on his throne and cannot be hurt (attacking: "You are wasting your time."); two Withered Dragons come first, then one every 30 s, or at once when none is alive (0.27.2): Apex (swoops), Soul (teleports, every 3 teleports jumps to a random statue), Flame (fireballs, fire trails), Ice (ice trail/cubes), Power (Mega TNT in the centre; prevent with damage). Each dragon (1B HP, 720,000 damage, 2,500 Defense) must die near its own coloured statue to destroy that statue. If all five dragons are alive at any moment, a giant hand grabs everyone and the run fails. King attacks: Reel In (instant death when close), Atomizing Ray (rotating beam), Dimensional Slash (lightning). Also Wither Husks (500M) and Apostles (800M). Intro "Ohh? Awakening me from my slumber, what a strange choice.", victory "Incredible. You did what I couldn't do myself.". All five statues destroyed ends the run, without a wait since 0.27.2. Power is the red dragon by the patch notes.

**Terminals and devices (F7 P3, wiki Terminal page):**
- Terminals: Color (27 items in a chest GUI, click all of the named colour), Order (10 stacks numbered 1-10 clicked in order, 14 before 0.27.2), Name (27 items; click all starting with the named letter), Melody (green pane slides between two purple panes; lock in 3 times, 4 before 0.27.2; wrong timing waits about 2 s), Panes (15 panes; turn all red to green), Match (9 panes in the middle; left and right clicks cycle five colours until all are the same). A wrong click in Color or Name closes the menu. Completion is announced to the team with the player's name; a failed task resets the terminal. Message text from reference mods: `<name> activated a terminal! (3/7)`, `<name> completed a device! (1/7)`, `The gate has been destroyed!`.
- Devices: Simon Says (gate 1; 4x4 obsidian grid, 4 stages since 0.27.2, adding one sea lantern each, press buttons in order), Lights (gate 2; 5x4 lamps, a lever toggles a lamp and its 4 neighbours, light all 20), Arrow Path (gate 3; rotate item frame arrows into a path from green to red wool), Sharpshooter (gate 4; 3x3 purple glass, stand on the gold plate, shoot each emerald block that appears, 9 times).

### Loot chests, RNG Meter, Croesus, Kismet, keys

- **Chests** appear at the end of a run (none on the Entrance). Wood, Gold and Diamond always; Emerald needs A (230+) or an F7 completion; Obsidian S (270+) or F7 completion; Bedrock S+ and floors V-VII, or a finished M7. You need **Class Milestone 2** to open any. You can open one chest (a second with a **Dungeon Chest Key**, F4+ secret, 0.6%; while holding a key you can see the contents of other chests). Chest costs (coins):

| Chest | F1 | F2 | F3-F4 | F5-F7 |
| --- | --- | --- | --- | --- |
| Wood | free | free | free | free |
| Gold | 25,000 | 50,000 | 100,000 | 100,000 |
| Diamond | 50,000 | 100,000 | 250,000 | 250,000 |
| Emerald | 100,000 | 250,000 | 500,000 | 500,000 |
| Obsidian | 250,000 | 500,000 | 1,000,000 | 1,000,000 |
| Bedrock | n/a | n/a | n/a | 2,000,000 |

  Item prices inside chests vary (e.g. F1 Bonzo's Staff 2.1M in Emerald, Recombobulator 3000 6M; Master Star 5M-9M). The table is the base cost; good items add to it. The chest title in game is `<Wood|Gold|Diamond|Emerald|Obsidian|Bedrock> Chest` (seen by SkyHanni). Drop tables per floor and chest, with default and S+ chance columns, are on the floor pages (e.g. F7 Gold: Precursor Gear 3.7% for 500k, Wither Boots 1.06%, Wither Catalyst 2.65% for 1M). F7: reaching the boss unlocks Wood, beating Maxor Gold, Storm Diamond, Goldor Emerald, Necron Obsidian, The Wither King Bedrock.
- **Kismet Feather** (Bits shop, 1,350 bits from Elizabeth, Rare): click it in the chest UI to reroll one unopened chest once per run; the loot keeps the same tier odds; the feather is consumed even if you then decline to buy; no undo. It also works on Kuudra chests (0.20.9).
- **RNG Meter** (Mort Skull "Catacombs RNG Meters" in the RNG Meter menu): item frame title `Catacombs RNG Meters`; sub menus per floor (`Catacombs (F1)` ... `(F7)`, `(M1)` ... `(M7)`). XP = Dungeon Score from S+ runs, S runs give 70% of the score. Selecting a drop shows `Odds: Rare (x%)`, `Dungeon Score: current / needed`, `Click to select!`; the meter bar shows `Progress: 25.9%` and `72,694/281.1k`. Final drop rate = base x (1 + 2 x min(stored,required)/required); a full meter guarantees the drop. If you get the selected drop before the meter is full, it goes to 0; if it was over, the needed amount is taken off and the rest stays. Needed score = 300 x total weight / item weight of the floor's best chest. The Pity attribute (Daemon Shard) boosts XP up to 1.1x. Example required totals: F7 Necron's Handle 281,120 (MCW) or 274,119 (NEU), M7 231,566, F5 Shadow Fury 114.3k, F6 Giant's Sword 160k, F1 Recombobulator 10.6k, F4 Spirit pet 24.9k. MCW marks this table as partly unverified after recent changes.
- **Croesus** (Dungeon Hub, -27.5,119,35.5): stores Dungeon and Kuudra reward chests you did not open, up to 60 runs, each expiring after 72 hours; chest costs still apply. Menu title `Croesus`; empty state item `No Treasures!` ("Chests from dungeon runs where you didn't open the end treasure will accumulate here."). Dialogue: "After completed a dungeon run, you get a selection of treasure chests." / "If you don't open any, I collect and hoard them for you!".
- **Dungeon Sack** exists for dungeon items (Dungeon Sack/UI).

### Mort menus (what the game shows in menus; Mort/UI)

All menus are chest GUIs; the slots below are (row, column).
- **Catacombs Gate** (Mort; the title is confirmed by our recording of 2026-12-14, the items were not recorded): floor items at rows 2-3 (Entrance at 2,3; F1 2,4; F2 2,5; F3 2,6; F4 2,7; F5 3,4; F6 3,5; F7 3,6). Item text: `The Catacombs - Floor VII`, `Dungeon Size: Large`, `Party size: 2-5`, `Boss: Maxor, Storm, Goldor and Necron`, `Requires: Catacombs Level XXIV`, `Click to queue for dungeon!` or `Catacombs level too low!`. Slot 5,5 Redstone Key `Master Mode` ("Like normal Dungeons... but more hardcore." "Click to toggle!") switches to the Master Mode floors (titles prefixed `MASTER MODE Catacombs - Floor I`, `Boss: MASTER Bonzo`, the Fandom copy lists XXV for M1, the real requirement is 24). Slot 6,1 Nether Star `Dungeon Classes` ("Currently Selected: <class>"); 6,4 Block of Redstone `Find a Party`; 6,6 Red Stained Glass `Toggle Auto Ready Up` (Currently: Disabled); 6,8 Sign `Catacombs Profile`; 6,9 Redstone Torch `Dungeon Rules and Tips`.
- **Dungeon Classes:** Healer 2,3 (Splash Potion of Healing), Mage 2,4 (Blaze Rod), Berserk 2,5 (Iron Sword), Archer 2,6 (Bow), Tank 2,7 (Leather Tunic); each shows `[Lvl n] Class`, passives, orb abilities, ghost abilities, "Click to select!".
- **Catacombs Profile:** per floor `The Catacombs - Floor I` with stats once played ("Play this floor once to unlock stats for it!" / `LOCKED`); Master Mode profile uses gray dye for locked floors.
- **Party Finder** (title `Party Finder`): entries `<Player>'s Party` with `Dungeon: The Catacombs`, `Floor: <floor>`, `Members:` and `<name>: <class> (<level>)`, "Click to join!"; buttons: 6,1 `Start a new queue`, 6,2 `Refresh`, 6,6 `Search Settings` (Select Floor, Select Dungeon Type, Select Class Level 0-50, Select Dungeon Level 0-50, Enter Search, Sort Groups = Recently Created). **Group Builder:** floor, type, `Set Group Note`, `Set Class Level Required`, `Set Dungeon Level Required`, `Confirm Group`.
- **Dungeon Rules and Tips** summarises the changes above.

## What the game shows

Exact wording below is from wiki templates/dialogue unless another source is named. "Reference mods" means the string is read live by SkyHanni, Skyblocker or Odin and is `OBSERVED` in our pattern catalogue ([game-state.md](../game-state.md), and `DungeonText` in `features/dungeons`).

**Scoreboard (reference mods):** ` ⏣ The Catacombs (F7)` (`E`, `F1` to `F7`, `M1` to `M7`; the ⏣ can be a private-use icon), `Time Elapsed: 01m 17s`, `Cleared: 90% (275)` (rooms cleared, and the game's own running score in brackets), teammates such as `[T] Dusk DEAD`, on F3 the guardians (`- Reinforced`). How the game counts unfinished parts in its own running score is not known.

**Tab list (reference mods):** `Secrets Found: 12.5%` (share of the floor) and `Secrets Found: 0` (count) are two lines, `Crypts: 0`, `Team Deaths: 2`, `Completed Rooms: 0`, `Puzzles: (3)`, one line per puzzle such as `Water Board: [✔] (Alex)`, `Ice Path: [✖]` or `???: [✦]` (solved, failed, open; `???` is a puzzle nobody has found yet), `Party (3)`, `[88] Player4 (Archer)`, `Your Milestone: ?`, `Ult Cooldown: READY`, `Revives: 1`, `Team Damage Dealt: 1,234,567❤`, `Dungeon Buffs` with `Blessing of Time V`.

**Action bar:** secret counter for the current room (MCW: `Secrets 5/9`; [unverified in our recordings]); class ability cooldown/ultimate messages.

**Chat:**
- Mort: `[NPC] Mort: Here, I found this map when I first entered the dungeon.` / `You should find it useful if you get lost.` / `Good luck.`; `[NPC] Mort: Don't forget your Dungeon Orb!`, `You claimed Dungeon Orb!`.
- Watcher: `[BOSS] The Watcher: <line>` (lines above), `Welcome back to the realm of the living, <player>`.
- Boss intros/quotes: `[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.`, `[BOSS] Bonzo: Oh I'm dead!`, `[BOSS] Scarf: ARISE, MY CREATIONS!`, `[BOSS] The Professor: I was burdened with terrible news recently...`, `[BOSS] Thorn: Welcome Adventurers! I am Thorn, the Spirit! And host of the Vegan Trials!`, `[BOSS] Livid: Oh my shadows! Perfect in every way!`, `[BOSS] Sadan: So you made it all the way here... Now you wish to defy me? Sadan?!`, `[BOSS] Sadan: ENOUGH!`, `[BOSS] Maxor: WELL WELL WELL LOOK WHO'S HERE!`, `[BOSS] Storm: Pathetic Maxor, just like expected.`, `[BOSS] Goldor: Who dares trespass into my domain?`, `[BOSS] Necron: Finally, I heard so much about you. The Eye likes you very much.`, `[BOSS] The Wither King: Ohh?` The speaker prefix is the formatted `[BOSS] Name:`; end-of-boss lines for all wither lords share `FINALLY! This took way too long.` and `Now that you're a Ghost, can you help me clean up?`.
- Phase cues for a mod: Maxor start `YOUR WEAPONS CAN'T PIERCE THROUGH MY SHIELD!`; Maxor beam `THAT BEAM! IT HURTS! IT HURTS!!`; Maxor dead `I'M TOO YOUNG TO DIE AGAIN!`; Storm start `Pathetic Maxor...`; pillar destroyed `THAT WAS ONLY IN MY WAY!`/`This factory is too small for me!`; last pillar `Bahahaha! Not a single intact pillar remains!`; Storm death `I should have known that I stood no chance.` / `At least my son died by your hands.`; Goldor gate `Punishment served, nothing survives my reach.`; core `You have done it, you destroyed the factory…` / `But you have nowhere to hide anymore!` / `YOU ARE FACE TO FACE WITH GOLDOR!`; Goldor death `Necron, forgive me.`; Necron end `The Catacombs... are no more.`; Wither King defeat/victory as above.
- Class milestones: `Healer Milestone ①: You have healed 500 total damage this run!` style.
- Puzzle, key, door, terminal and score messages are not on the wikis. From reference mods:
  - Start: `[MVP+] Player1 entered MM The Catacombs, Floor I!`, `[MVP+] Player1 has started the dungeon countdown. The dungeon will begin in 1 minute.`, `[VIP] Player2 is now ready!`.
  - Keys and doors: `Player2 has obtained Blood Key!`, `A Blood Key was picked up!`, `Player2 opened a WITHER door!`. `The BLOOD DOOR has been opened!` is still unverified.
  - Puzzles: `PUZZLE FAIL! Player1 lost Tic Tac Toe! Yikes!`, `PUZZLE SOLVED! Player1 tied Tic Tac Toe! Good job!`, `[STATUE] Oruo the Omniscient: Player1 chose the wrong answer! ...` (a lost Quiz has no `PUZZLE FAIL!` line here).
  - Blessings: `DUNGEON BUFF! You found a Blessing of Life II!`, `A Blessing of Power V was picked up!`.
  - Chests and levers: `That chest is locked!`, `This chest has already been searched!`, `This lever has already been used.`, `You hear the sound of something opening...`.
  - Death: ` ☠ Player1 was killed by Crypt Lurker and became a ghost.`
  - Score: `A Prince falls. +1 Bonus Score`, `A Bat has been slain. +1 Bonus Score`. No server line for a killed Mimic is known; mods share it in party chat.
  - End: ` ☠ Defeated Necron in 6m 23s` (with `(NEW RECORD!)` at times), `Team Score: 300 (S+)`, `Secrets Found: 14`, `+0 Experience (No Class Milestone Reached)`, `RARE REWARD! Player1 found a Recombobulator 3000 in their Obsidian Chest!`.
- Wizard: `[NPC] Wizard: Mi Wizard, mi lost mi crystal ball`; `[NPC] Wizard: Granted your team a Blessing of Wisdom I`.
- Architect's First Draft: `You used the Architect's First Draft to reset <puzzle>!`.
- Croesus lines, Paul: `[NPC] Mayor Paul: I yearn for the dungeons, <player>`.

**Boss bars / names:** star mobs have a star next to the nametag; starred mobs read `✯ Lost Adventurer 1.2M❤`, bosses `﴾ The Professor 600M❤ ﴿` (reference mods; a Mort tip calls ﴾ ﴿ the star marker); Livid clones are named `Livid` with a coloured name tag per clone; terminals are in-world blocks with chest GUIs (titles from reference mods: `Select all the SILVER items!`, `Click in order!`, `Correct all the panes!`, `Change all to same color!`, `Click the button on time!`); Spirit Bear counter is a ring of Sea Lanterns in the arena; "Sadan's Interest Meter" is a timer shown during Sadan's phase 1.

**Menus:** see the Mort menu list above; also `Croesus`, class menus `Dungeon Classes`, `Healer Class Perks`, `Catacombs Rewards` (levels 1-25 and "Levels 26-50", items `Catacombs Mastery n`), the reward chest screens and the RNG Meter menus.

## Where a mod can help

Ordered by value. Everything marked info-only draws overlays/text and sends nothing; "rules risk" means automation or macro territory.

1. **Dungeon HUD core** (floor, time, score): live score estimate from scoreboard (Cleared %), tab (deaths, secrets, puzzles, crypts), skill formula A and the speed formula above, secret-requirement table, S/S+ warnings, per-floor speed limits and countdown. Data: scoreboard + tab + chat. Info-only.
2. **Secrets/room tracker:** current room name and secrets remaining, map room scan to colour-code unvisited rooms, "all secrets found" notification, crypt counter (stop at 5), total secrets vs requirement per floor. Needs a room database with secret counts (Dungeons/Rooms has partial counts); build our own scan data. Info-only.
3. **Puzzle solver overlays** (highest everyday value): Tic Tac Toe best move, Three Weirdos (six cases), Water Board, Creeper Beams, Teleport Maze, Blaze order (read chest position + blaze HP in name tags), Boulder (state solver), Ice Path, Ice Fill, Quiz (answers table above, highlight the clickable chat answer). Info-only; auto-clicking or auto-hitting is rules risk.
4. **Boss helpers (info-only):**
   - F7 P1: crystal pickup/placement reminders, Maxor beam state timer from the chat cues above.
   - P2: pillar status, Giga Lightning countdown (10 s, 5 s M) with a "get under a pillar" warning, safe-spot display.
   - P3: terminal tracker per section (4/5/4/4 terminals + 2 levers + device), who did what, gate countdown (5 s), which terminal GUI the player has open (Color/Order/Name/Melody/Panes/Match) with highlighting of the correct slots (solver overlays; auto-clicking is rules risk), Simon Says/Lights/Arrow Path/Sharpshooter helpers.
   - P4: Necron laser wall/Nuclear Frenzy timers.
   - P5 (Master): dragon statue/relic colour map, dragon spawn timers (30 s, or at once when none is alive), alive-dragon count warning ("5 alive = fail").
   - F5 Livid finder (match the name/ceiling colour), F4 Thorn kill counter, F3 guardian revive timers, F2 Scarf priest first, F6 interest meter and giant order.
5. **Key and door helpers:** show Wither/Blood Key pickups, which door the key opens, blood room readiness, who holds a key. Info-only.
6. **Chest profit calculator:** read reward chest menus, price drops (Bazaar/AH) minus cost, indicate best chest, Kismet reroll advice, RNG meter completion, chest-key logic, Croesus 72 h expiry reminders (store the end time from chests viewed). Needs a price API.
7. **Class and party tools:** class-level readouts, "only one of each class" warning (doubles bonuses), Party Finder filters by class level/Catacombs level, queue notes, auto-requeue prompt (clicking the existing chat prompt only).
8. **Milestone tracker:** per-class milestone progress vs thresholds from the tables, warn when Milestone 2 (chest) and 3 (XP) are not reached before the boss ends.
9. **Run statistics:** per-floor times, S+ rate, secrets per run, damage splits, XP/hour using the XP table, Catacombs level progress and class averages, personal-best splits per phase (use the boss chat cues).
10. **Death/ghost utilities:** who is dead, Revive Stone holders, healer cooldowns (Wish, Revive), Wandering Soul reminders in the Watcher fight.
11. **Rules risk (avoid):** auto-secret clicking/pathing, auto terminals or auto terminal solvers that click for you, auto Spirit Leap, auto blood-skip, auto-Kismet/auto-buy chests, macros for puzzles, "pre-enter portals", anything that sends input without a physical key press. Note "Certain mod features may interfere with the ability to complete terminals" on the wiki.

## Open questions

A recorded run would answer all of these.

- Score: skill formula A or B, which speed curve, and what the running score beside "Cleared:" counts (see the two tables above).
- Action bar text of the secret counter, the Blood door message, and what a killed Mimic prints.
- Revive times on the Entrance, F1 and F2 (floor pages 50, 50 and 95 s; Ghosts page 15, 45 and 100 s).
- Whether the Quiz uses the Fairy Soul counts of 0.28; how many hits stop Giga Heal (20 or 10); 16 or 20 Terracottas.
- Base Catacombs XP of M4, M6 and M7.
- Whether the run time limit is 60 minutes or a few more (both wikis: 60).
- Our own room database (names, secret counts) and the layouts of the Melody, Panes, Order and Match menus.
- Drop tables per chest are not copied here: they are on MCW's floor and boss pages, the main ones in [guides/master-mode.md](guides/master-mode.md#drops-and-their-odds).
