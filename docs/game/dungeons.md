# The Catacombs (Dungeons)

> Sources (community Fandom wiki, researched 2026-12; game updates may have changed details):
> [Dungeons](https://hypixel-skyblock.fandom.com/wiki/Dungeons),
> [Dungeon Score](https://hypixel-skyblock.fandom.com/wiki/Dungeon_Score),
> [Catacombs](https://hypixel-skyblock.fandom.com/wiki/Catacombs),
> [Classes](https://hypixel-skyblock.fandom.com/wiki/Classes),
> [The Catacombs - Floor VII](https://hypixel-skyblock.fandom.com/wiki/The_Catacombs_-_Floor_VII).
>
> **Reliability warning.** The fetch budget for the session ran out after about 7 page fetches (the proxy allows 100 per hour, shared across agents). The puzzle pages, per-boss pages (Goldor, Maxor, Storm, Necron), Dungeon Secrets, Mort, party finder and loot pages could not be read.
> Every claim is tagged **[wiki]** (read on the fandom pages above) or **[recall]** (general knowledge of the game, NOT verified from the wiki in this pass; treat chat wording and numbers as unconfirmed until checked in game or against a mod's source in `sources/`).
> This file should be extended in a second pass once the budget refills.

## Overview

The Catacombs is SkyBlock's main instanced PvE mode, reached from the Dungeon Hub. Groups of up to 5 players pick one of 5 classes and clear a procedurally generated map of rooms (7 normal floors, plus a 0th "Entrance" floor), then fight a floor boss. The run is scored (S+ needs 300 points) and ends with reward chests whose loot is bought with a cost. Each floor also has a harder Master Mode version. Progression is driven by the Catacombs level (dungeoneering skill) and a separate level for each class. [wiki]

Entry: Combat level 15 for the Entrance. Each floor requires the previous floor to have been cleared at least once. [wiki]

## Mechanics

### Floor requirements and sizes [wiki]

| Floor | Boss | Catacombs level needed (normal) | Master Mode level needed | Map size (wiki) |
| --- | --- | --- | --- | --- |
| Entrance | The Watcher | Combat 15 | n/a | Tiny 4x4 |
| F1 | Bonzo | 1 | 24 | 4x5 |
| F2 | Scarf | 3 | 26 | 5x5 |
| F3 | The Professor | 5 | 28 | 5x5 |
| F4 | Thorn | 9 | 30 | 6x5 |
| F5 | Livid | 14 | 32 | 6x5 |
| F6 | Sadan | 19 | 34 | 6x6 |
| F7 | Maxor, Storm, Goldor, Necron (4 phases; Wither King as phase 5 in Master Mode) | 24 | 36 | 6x6 (Large) |

Master Mode is unlocked after clearing F7 once. [wiki] Room footprints: Tiny 4x4, Small 5x5, Medium 5x6 or 6x6 (as the wiki words the room-size classes; they describe map dimensions). Runs hard-end after 70 minutes. [wiki]

### Catacombs level XP curve [wiki, partial]

Cumulative XP to reach a level. Only these points were on the pages read; the full table (levels 1 to 50 and beyond to 100 with the bonus stat percent) is a gap. Each level gives a stat bonus on dungeon gear/stats, rising from about 4% at level 1 to 465% at level 50 (wiki wording).

| Level | Cumulative XP |
| --- | --- |
| 1 | 50 |
| 5 | 625 |
| 10 | 4,385 |
| 20 | 135,640 |
| 30 | 3,084,640 |
| 40 | 51,559,640 |
| 50 | 569,809,640 |

[recall] Levels above 50 are possible (the cap is 100) with a flat 200,000,000 XP per level after 50. Classes use the same curve and reach level 50 as the normal cap; class level shows in the class menu. Run XP is a function of floor, score and class.

### The five classes [wiki, shallow]

| Class | Role (wiki) |
| --- | --- |
| Healer | Healing and support, can revive teammates (self-revive after 60 s of death as Healer) |
| Mage | High Magic stat, area-of-effect damage, clears waves, weaker on tanky mini-bosses |
| Berserk | Single-target melee, heals by attacking, top late-game melee DPS |
| Archer | Ranged bow damage, very fragile, relies on Crit Damage and Strength |
| Tank | Effective health, absorbs damage, keeps mobs off teammates |

Each class has class passives, Dungeon Stone abilities and Ghost abilities. Several players can share a class; a class chosen by only one player gets double (+100%) base buffs. [wiki] Specific ability names and cooldowns could not be read.

[recall] Examples (unverified): Healer has "Healing Circle", "Wish" (ultimate) and "Healing Aura"; Mage has "Guided Sheep", "Thunderstorm" (ultimate) and "Mage Beam/Cooldown reduction"; Berserk has "Throwing Axe" and "Ragnarok" (ultimate); Archer has "Explosive Shot" and "Rapid Fire" (ultimate); Tank has "Castle of Stone" (ultimate) and "Seismic Wave". The ultimate is used with the drop key (Q) after a class-specific delay and costs a cooldown.

### Run structure [wiki unless marked]

- **Room colors on the map:** Green = start (entrance). Brown = normal (mobs, secrets). Yellow = mini-boss. Purple = puzzle. Orange = trap room (floor 3 and up). Pink = fairy room (always before the blood room). Red = blood room (The Watcher; must be cleared for the boss).
- Every run has at least 2 puzzle rooms, a mini-boss room, a fairy room and a blood room.
- **Doors:** an unexplored room behind a solid black door line is a Wither door or the fairy room; a red line marks the Blood room. Wither and Blood doors need keys.
- **Keys:** the Wither Key and the Blood Key drop from star-marked mobs in brown rooms. They are shown on the scoreboard rather than as inventory items. A Wither key opens one Wither door.
- **Secrets:** each room has fixed secret locations (chests, item drops, bat drops, essence, redstone skulls, levers). Finding one gives loot or a team buff and counts toward the secret bonus (up to 40 exploration points; the % required per floor was not found).
- **Crypts:** blowing up crypts and killing the Crypt Undead inside yields up to 5 bonus points.
- **Mimic** (floor 6 and above): one chest is a Mimic; killing it gives 2 bonus points. [wiki]
- **Mini-boss** and **fairy** rooms: fairies hide in the pink room; killing a fairy revives a dead player. [wiki]
- **Death:** dead players are revived automatically up to floor 3; later by a Healer, by self-revive (Healer after 60 s), a Revive Stone, killing a fairy or killing their Wandering Soul. The run fails only if everybody is dead. Each death costs 2 score points (1 for the first death with a Legendary Spirit pet). [wiki]
- Leaving without killing the boss reduces the score by 30%. [wiki]
- Boss fight movement: Aspect of the End and Ender Pearls are disabled in the F7 boss; Spirit Leap, Bonzo's Staff and the Jerry-chine Gun still work. [wiki]

### Score [wiki, partial]

Total target 300 = skill + exploration + speed + bonus.

| Rank | Score |
| --- | --- |
| D | 0-99 |
| C | 100-159 |
| B | 160-229 |
| A | 230-269 |
| S | 270-299 (269.5 per wiki) |
| S+ | 300 or more |

- Skill (max 100): starts at 100 and drops with unfinished rooms; each death -2 (first death -1 with Legendary Spirit pet), each failed puzzle -14. The wiki states "base 60 x cleared-room percent" for room completion.
- Exploration (max 100): 60 x room-completion + up to 40 from secrets (secrets found / secrets required on the floor).
- Speed (max 100): time limit at which no points are lost: F1, F2, F3, F5 10 min; F4 and F6 12 min; F7 14 min. Master Mode: M1-M5 8 min; M6 10 min; M7 14 min. After that points decay (schedule marked "[Confirm]" on the wiki).
- Bonus (max 20): up to 5 for Crypts, 2 for Mimic (F6+), 10 if Paul is mayor with EZPZ active.
- [recall] The "Cleared: x%" shown on the scoreboard feeds the room component; a mod can approximate the score live from tab data (see below).

### Chests and loot [wiki, partial]

After the boss: Wood, Gold, Diamond, Emerald, Obsidian, Bedrock reward chests (up to six offered; each costs coins to open). The Bedrock chest needs an S+ rank starting on F5. In F7 each completed phase unlocks a chest (Wood, Gold, Diamond, Emerald, Obsidian; Bedrock after the Master Mode phase 5). Chest loot depends on floor, score tier and RNG meter. Master Mode Wither Armor can be Shiny. [wiki] Essence (Undead, Wither, Ice) upgrades dungeon items up to 5 stars at +10% stats per star. [wiki]

[recall] Kismet Feather rerolls a chest; Dungeon Chest Key opens an extra chest; Croesus (in the Dungeon Hub) lets you claim missed chests for 24 hours; the Dungeon RNG meter lets you choose the target drop to bias rolls. Values need to be fetched from the Bazaar/Auction API, not from the wiki.

### Floor bosses

Only F7 was readable. [wiki, F7] Phases: Maxor (1), Storm (2), Goldor (3), Necron (4); Master Mode adds the Wither King (5). In the Blood Room the Watcher spawns one of Sadan's four giants, 50% to drop its Precursor Relic. In M7 phase 5 players pick up five orbs and place them in cauldrons near the Wither King to summon five dragons; each dragon must be killed near its statue. If all five dragons are alive for at least 10 seconds together, the Wither King starts a ritual that fails the run. Known bug: a soft lock if Storm is lured onto a red pad.

[recall] Outlines (all unverified): F1 Bonzo (two phases, summons adds); F2 Scarf (adds, then a boss with a damage-reducing mechanic); F3 Professor (guardians, then a mage that throws flasks and uses a mob-carrying orb); F4 Thorn (spirit bear, spirit animals; party shoot a bow); F5 Livid (many Livid clones, the real one has a specific color per run and is found by the matching wool/glass or health bar; killing the wrong one is wasted work); F6 Sadan (giants and terracottas, then 3 giants with a sequence); F7 Necron with Maxor (crystals, stand on the crystals' spawners), Storm (pads), Goldor (4 stages of terminals/levers/devices under a damage tick), Necron (laser phases) before the Wither King in M7.

### Puzzles [not retrieved]

Puzzle page fetches failed. [recall] Puzzle rooms: Three Weirdos (chests with riddles; answer is the right chest), Tic Tac Toe (beat the golem), Water Board (open water gates in a given order to fill the sections), Teleport Maze (find the right pad), Ice Fill (fill an ice grid in one path), Ice Path (guide silverfish to the end), Boulder (move boulders to open the room), Creeper Beams (hit lanterns in matching pairs), Quiz (3 answers each at fixed locations; ask after the run), Higher or Lower (kill blazes by health order; the Blaze room), Bomb Defuse (bomb pattern). Each failure prints a "PUZZLE FAIL" chat message and costs 14 score.

## What the game shows

All of this section is [recall] unless otherwise noted; the wiki pages read had no scoreboard or chat data.

- **Scoreboard sidebar:** Title "SKYBLOCK". Lines include `The Catacombs (F7)` or `The Catacombs (M7)`, `Time Elapsed: 04m 12s`, `Cleared: 87% (123)` (the number in brackets is a current score estimate in many versions), `Keys: ` (Wither/Blood key indicators), and the party member lines. Master Mode shows `M` rather than `F`.
- **Tab list (dungeon widgets):** Team members with class and level (for example `[Lv 25] Name (Archer XXV)`), plus sections for `Team Deaths:`, `Puzzles: (3)` followed by one line per puzzle with a colored state, `Crypts: 4`, `Secrets Found: 30%` (or an absolute count), `Opened Rooms:`, `Completed Rooms:`, `Milestone`. Names of class and secrets let a mod display team health and ready states.
- **Chat messages:** Boss intro lines in the form `[BOSS] Bonzo: Gratz for making it this far, but I'm basically unbeatable.`; The Watcher: `[BOSS] The Watcher: Let's see how you can handle this.` and `[BOSS] The Watcher: You have proven yourself. You may pass.`; puzzle: `PUZZLE SOLVED! <name> tied <puzzle>! Good job!` and `PUZZLE FAIL! <name> was killed by ... Yikes!`; key pickup `<name> has obtained Wither Key!`; door: `A Wither Door was opened!`, `The BLOOD DOOR has been opened!`; end: `Team Score: 305 (S+)`, `Defeated <boss> in 04m 12s`, `Deaths: n`, `Secrets Found: n`, `Total XP`. F7 boss uses `[BOSS] Storm: ...` and terminal messages in the form `<name> activated a terminal! (3/7)`, `<name> completed a device! (1/2)`, `<name> pulled a lever!`. These wordings need verification.
- **Boss bar:** boss health bar during the boss fight.
- **Entity names:** star mobs have a `✯` in the name tag (the wiki says "star-marked"); mini-boss names (Lost Adventurer, Frozen Adventurer, Angry Archaeologist); Livid clones named `Livid` with the real one showing a particular color; terminals are armor-stand named `Inactive Terminal`.
- **GUI:** the party finder menu (`Party Finder`), the Dungeon Hub class menu, the reward chest screen (`<Wood/Gold/...> Chest`, with a cost line and contents list), Croesus menu `Croesus`, and the Dungeon map item in the hotbar (a filled map whose marker colors show players; a green marker is you; room check marks indicate cleared, white = cleared, green = secrets complete, red = failed puzzle).

## Where a mod can help

Prioritized ideas (all rely on dungeon-region data from the scoreboard/tab/chat unless noted).

1. **Score tracker HUD** (shows live S/S+ estimate): reads scoreboard `Cleared`, tab `Team Deaths`, secrets, puzzles failed, crypts, mimic. Warns at 270/300, shows time-left for speed points.
2. **Secrets counter and room info:** tab secrets found vs. floor requirement; overlay with room name and remaining secrets for the current room. Needs a room database (keep it in `data/`, not copied from other mods without license check).
3. **Puzzle solver overlays:** Three Weirdos, Tic Tac Toe, Water Board, Ice Fill, Creeper Beams, Boulder, Teleport Maze, Quiz. These are info-display only (highlighting the answer), which is allowed; keep it to display and avoid auto-clicking (rules risk: any automation).
4. **Boss helpers:** F7 terminal progress (3/7 counts), device and lever timers, Goldor/Storm/Maxor phase timers, M7 dragon timer (10-second ritual warning), Livid finder highlight, Sadan giants and Precursor Relic reminder. Info only.
5. **Key/door reminders:** notify when a Wither/Blood key is obtained, chat ping to the team on request.
6. **Chest profit calculator:** reads the reward chest menu, values items from Bazaar/Auction data minus chest cost, shows best chest and the Kismet advice. Needs the price API.
7. **Run summary and statistics:** per-floor time, score, secrets, personal best splits, XP per hour.
8. **Class and party tools:** party finder filter (class, level), class level display; Spirit Leap target list.
9. **Auto-clear or auto-secret clicking, auto terminals** are **rules risk** (macro/automation). Avoid.
10. **Mimic and crypt reminders:** show crypts remaining (5 needed for max bonus) and warn when the mimic chest has been found (the team often announces it in chat: `Mimic Killed!` unverified).

## Open questions

- Full Catacombs XP table to level 100 and the stat-bonus-per-level table.
- Class ability names, cooldowns, ultimates and numeric buffs (Classes page lacked them).
- Secrets percent required per floor and the room-count formula for the exploration score; the speed decay schedule is still marked "[Confirm]".
- All puzzle mechanics and chat messages (page fetch failed).
- Every floor boss (F1-F7, M1-M7) mechanics except the F7 outline; Goldor terminals/devices per stage and Maxor/Storm/Necron specifics.
- Reward chest costs, drop tables, RNG meter, Croesus, Kismet and key rules, Mort and party-finder requirements.
- Exact scoreboard/tab/chat wording; check against SkyHanni/Skyblocker sources in `sources/` which already parse these.
- Mimic, Prince and trap-room details for floors 3-7.
