# Skills, Collections and Overall Progression

> Sources (community Fandom wiki, researched 2026-12; game updates may have changed details):
> [Skills](https://hypixel-skyblock.fandom.com/wiki/Skills), [Collections](https://hypixel-skyblock.fandom.com/wiki/Collections),
> [Stats](https://hypixel-skyblock.fandom.com/wiki/Stats), [Fairy Souls](https://hypixel-skyblock.fandom.com/wiki/Fairy_Souls),
> [Bingo](https://hypixel-skyblock.fandom.com/wiki/Bingo), [Bestiary](https://hypixel-skyblock.fandom.com/wiki/Bestiary),
> [Museum](https://hypixel-skyblock.fandom.com/wiki/Museum), [Essence](https://hypixel-skyblock.fandom.com/wiki/Essence),
> [Catacombs](https://hypixel-skyblock.fandom.com/wiki/Catacombs), [Heart of the Mountain](https://hypixel-skyblock.fandom.com/wiki/Heart_of_the_Mountain).
>
> **Coverage warning.** The fetch budget ran out after about 17 calls, and several pages failed (SkyBlock Levels, SkyBlock Levels/Tasks, Profiles, Game Modes, Melody's Harp). Facts marked **[wiki]** come from fetched pages. Facts marked **[unverified]** are background knowledge from memory and must be checked before a mod relies on them. Many wiki pages returned "stored copy" text and look partly outdated (for example the stats page still lists old max values).

## Overview

SkyBlock progression is a web of parallel number-go-up systems that all feed one meta number, the **SkyBlock Level**:

- **Skills** (levels from doing activities) give coins, stat bonuses and SkyBlock XP.
- **Collections** (cumulative item counts) unlock recipes and give SkyBlock XP.
- **Fairy Souls, Museum, Bestiary, Bingo, dungeons and other content** add one-off or milestone XP.
- **Stats** (Health, Strength and so on) come from gear, pets, skills and more, and decide how fast and safely a player can do the next activity.

New players start on the Private Island, level Farming, Mining, Combat and Foraging, and unlock collections. Mid-game players go into Dwarven Mines, Dungeons and slayers. Endgame is Catacombs 50, max skills, Kuudra, high-tier gear and large wealth. Each skill and collection feeds back into better tools, armor and minions.

## Mechanics

### Skills

All numbers are **[wiki]** unless stated otherwise.

| Skill | Icon item | Max level | XP source |
| --- | --- | --- | --- |
| Farming | Golden Hoe | 60 | Harvesting crops and farming actions |
| Mining | Stone Pickaxe | 60 | Mining blocks |
| Combat | Stone Sword | 60 | Killing mobs |
| Foraging | Jungle Sapling | 50 | Chopping logs |
| Fishing | Fishing Rod | 60 | Catching things (sea creatures give the most) |
| Enchanting | Enchantment Table | 60 | Using enchanting table, anvil, experiments |
| Alchemy | Brewing Stand | 50 | Brewing potions |
| Taming | (pet item) | 60 | Pet XP gained (pets take a quarter of any skill XP) |
| Carpentry | Crafting Table | 50 | Crafting items |
| Dungeoneering (Catacombs) | Mort's Skull | 50 | Completing dungeon runs; class XP is separate per class |
| Runecrafting | Cosmetic | 25 | Fusing runes; unranked players are stuck at level 3 (a rank is required) |
| Social | Cosmetic | 25 | Visitors on your island, visiting other players |

Notes:
- The wiki says the Hunting skill is not listed, so it may not exist or may be newer than the page [unverified].
- Minions give reduced skill XP for their resources.
- Killing mobs on the Private Island gives no XP.
- The max level of some skills can be raised past 50/60 by extra levels from other sources (for example Farming above 50 via Jacob's Contest "Farming Level Cap" upgrades) [unverified].

**Cumulative XP curve (standard table, most skills) [wiki].**

| Level | Cumulative XP |
| --- | --- |
| 10 | 9,925 |
| 20 | 522,425 |
| 30 | 8,022,425 |
| 50 | 55,172,425 |
| 60 | 111,672,425 |

Other curves: Runecrafting level 25 = 94,450; Social level 25 = 272,800; Dungeoneering (Catacombs) level 50 = 569,809,640 (level 1 needs 50, level 10 needs 1,340 for 4,385 cumulative, level 50 needs 116,250,000 for that single level).

A mod can embed the full per-level thresholds. Per-level thresholds are not in the fetched text. From memory the standard table starts 50, 125, 200, 300, 500, 750, 1,000, 1,500, 2,000, 3,500 (level 10 sum 9,925), and later levels add 25,000 to 5,000,000 per level; **[unverified]**, so confirm against the wiki table or the Hypixel API before use.

**Per-level rewards [wiki].**
- Every level gives coins (level 1 = 100, level 10 = 7,500, level 20 = 100,000, level 50 = 1,000,000 as sample points).
- Every level gives SkyBlock XP (see below) [unverified amounts].
- Each skill grants stat bonuses that scale with level. Examples are Farming: +Health and Farming Fortune, up to +240 at max; Mining: +Defense and Mining Fortune, up to +240; Combat: +Crit Chance and damage multiplier, up to +210% damage to mobs; Foraging: +Strength and Foraging Fortune, up to +200; Fishing: +Health and treasure chance, up to +10%; Enchanting: +Intelligence and ability damage; Alchemy: +Intelligence; Taming: +Pet Luck. The "+300% XP from any source", "+50% potion duration", "+50% extra pet XP" and "+465% dungeon item stats" figures from the wiki are the max-level bonuses of Enchanting, Alchemy, Taming and Catacombs.
- Catacombs levels also unlock items (level 1 Skeleton Grunt and Rotten armor, level 5 Dreadlord Sword, level 28 Death Bow and Giant Cleaver) and +4% (level 1) up to +465% (level 50) stats on dungeon items.
- Catacombs floor completion gives bonus XP based on how often the floor was beaten: up to +150% on floors 1-5, +100% on F6, +50% on F7 (not Master Mode).

**Skill average.** Shown in the SkyBlock Menu's Skills item. It excludes Social, Runecrafting and Dungeoneering (cosmetic or separate). Whether Carpentry/Taming are included is stated in some community docs but not confirmed by the fetched page. It is not a precise number in the game (the menu shows a decimal average).

**XP boosts [wiki].**
- Wisdom stat per skill, plus Skill XP Boost potions (+5, +10, +20 Wisdom for 12, 24 or 36 minutes, depending on tier).
- Skill-specific pets: Rabbit (Farming), Silverfish (Mining), Wolf (Combat), Squid (Fishing), Ocelot (Foraging), Guardian (Enchanting). There is no Alchemy pet.
- Past events with 20% and 2x skill XP existed.

**Action bar XP display.** The wiki did not describe it. Known format from the in-game behavior [unverified]: the second line of the action bar contains text like `+12.5 Farming (12,345/50,000)` in the skill color (green style "§3+X Skill (cur/need)"; percent variant such as `(25.3%)` also exists, depending on the setting). At max level the "need" side becomes `0` (the wiki notes "+1/0"). Hypixel also shows `Health`, `Defense`, `Mana` in the same bar, separated by spacing. A mod must parse with a tolerant regex, because the bar changes with ability use, defense and Dungeon secrets.

### Collections

**[wiki]** Collections are a tiered system. Collecting an item reaches tier I, II, III and so on, and each tier gives a reward: recipes, minion recipes, item trades, SkyBlock XP, or an item.

| Category | Examples |
| --- | --- |
| Farming | Wheat, Carrot, Potato, Pumpkin, Melon, Mushroom, Cactus, Sugar Cane, Cocoa, Nether Wart, Raw Chicken, and so on |
| Mining | Cobblestone, Coal, Iron, Gold, Diamond, Lapis, Emerald, Redstone, Quartz, Obsidian, Mithril, Gemstones, Hard Stone, Glacite, and so on |
| Combat | Rotten Flesh, Bone, String, Spider Eye, Gunpowder, Blaze Rod, Ghast Tear, Magma Cream, Slimeball, and so on |
| Foraging | Oak/Spruce/Birch/Dark Oak/Acacia/Jungle logs |
| Fishing | Raw Fish, Salmon, Clownfish, Pufferfish, Prismarine, Sponge, Lily Pad, Ink Sac, and so on |
| Boss | Bonzo through Necron (dungeon bosses) and Kuudra |

The page lists the group names as Farming, Mining, Combat, Foraging, Fishing and Boss/Kuudra. The item examples are from memory [unverified].

- Thresholds differ per item. Cactus tier I needs 100 and tier IX needs 50,000. Boss tiers are small: Bonzo tier I = 25 and tier VI = 1,000; Kuudra tier I = 10 and tier V = 5,000.
- Most resource tiers give +4 SkyBlock XP; boss tiers give +15 to +30.
- Items from the Bazaar, merchants or trading do **not** count. Items obtained by playing (mining, drops, minions) count.
- At 25,000 collected of an item, a global ranking can be viewed.
- Menu path: SkyBlock Menu then "Collections" (Painting item). The wiki's run-together text means the exact item name is unconfirmed. Inside a category the items show tier progress (`Cactus Collection`) and a lore progress bar with percentages [unverified].
- Chat wording for a tier-up is not on the wiki. From memory it is a multi-line box starting with `COLLECTION LEVEL UP` with the collection name and tier, followed by the rewards list (`Reward`) [unverified].
- In co-op, collections are tracked per player but items unlock for the player who personally collected [unverified].

### Fairy Souls **[wiki]**

- 247 souls in total at the time of the page (earlier game versions had fewer).
- Exchange in groups of 5 with Tia the Fairy (an NPC in the Wilderness).
- Each exchange gives +10 SkyBlock XP. Update 0.15 removed the permanent stat bonuses, so only XP and Backpack slot unlocks remain (exchanges 1, 2, 4, 6, 8, 10, 13, 16, 19, 22, 25, 28, 31, 34, 37, 41).
- Chat: interacting with a soul shows a "collected" message or an "already found" message. Exact wording unconfirmed; from memory: `SOUL! You found a Fairy Soul!` and `You have already found that Fairy Soul!` [unverified].
- Counts by area: Main map 80, Barn 7, Mushroom Desert 13, Gold Mine 12, Deep Caverns 21, Dwarven Mines 11, Spider's Den 19, Crimson Isle 29, The End 12, Jerry's Workshop 5, Dungeon Hub 7, dungeon rooms 9. Fishing, Garden and Glacite Mineshafts are tracked separately.

### Bestiary **[wiki]**

- Start by talking to Bramass Beastslayer. After that kills are tracked per mob family.
- Each family has a max tier (1 to 25), a max kill count and a bracket (1 to 7) that sets the kill curve. Example: Creeper family caps at tier 5 and 200 kills on bracket 1 (20 kills for tier 1, 40 for tier 2).
- Credit goes to the top 5 damage dealers. Dungeon and Kuudra mobs share credit inside a party or instance. Whoever fishes a sea creature gets the kill.
- Leveling a family gives bonus Magic Find and Strength against that mob, extra coins and a chance of extra XP orbs.
- Milestones: each gives +1 Health; every 10 give +10 SkyBlock XP; every 5 give Combat XP (5,000 at milestone V up to 750,000 at VC, then 1,000,000 from C).
- Menu details are not on the page. The Bestiary is reached from the SkyBlock Menu [unverified].

### Museum **[wiki]**

- Location: inside the Mountain in the Village. NPC: Curator.
- Donated items become Co-op Soulbound. Armor sets must be donated complete. Categories: Weapons, Armor Sets, Rarities, Special Items (24 slots, up to 48 by rewards; Special Items do not count toward donation rewards).
- Each donation gives SkyBlock XP. Milestones unlock items and features: NPC tag at 4 donations, Travel Scroll to Museum recipe at 20, 5x Museum Item Display at 60, +8 special slots at 80.
- Appraisal: paying Madame Eleanor Q. Goldsworth III 10M coins reveals museum total value. Ranks run from Wealthy (10M) to Palatial (2.5B).
- Not available on Stranded and Bingo profiles. Retrieving an item keeps its donation progress but removes its value.
- Item donation shows creation number and date; first 1,000 created get a marker.

### Melody's Harp

The page failed to load. From memory [unverified]: Melody (in the Dark Auction/Spooky area, later the Village) runs a menu minigame called Melody's Harp. The player clicks notes in a color-coded inventory GUI in time with a song. Songs give Melody's Hair, an item for rewards, and rewards for completion (for example the Quick Harp). Menu title starts with `Harp -` followed by a song name, for example `Harp - Hymn to the Joy`. A mod could read this menu. Automating note clicks is **rules risk**.

### Essence **[wiki]**

- Types: Wither, Undead, Crimson, Spider, Dragon, Gold, Diamond, Ice (Hunk of Ice), Forest, Sun Gecko.
- Uses: star upgrades for items (+2% stats per star outside dungeons, +10% per star in the Catacombs; 5 stars normal, 15 with Crimson Essence), and Essence Shops (Ice, Gold at Royal Mines, Diamond at Crystal Nucleus, Sun Gecko in the Rift).
- Essence Guide is in Malik Sprite's Essence Crafting menu. Bazaar essence purchase needs Catacombs 20 (except Forest). Each type caps at 2 billion.

### Heart of the Mountain **[wiki]**

- A mining skill tree with tiers 1-10. Cumulative HotM XP: tier 2 = 3,000, tier 3 = 12,000, tier 5 = 97,000, tier 10 = 1,247,000.
- XP comes from Commissions (up to 400 in Dwarven Mines/Crystal Hollows, up to 750 in Glacite Tunnels), mining events and Nucleus runs. First 4 commissions each day give +900 bonus XP while tier < 10.
- Powders: Mithril (tiers 1-5 perks), Gemstone (6-7), Glacite (8-9). Tokens of the Mountain unlock perks.

### SkyBlock Level

The SkyBlock Levels page could not be fetched. Everything here is **[unverified]** background knowledge:

- Level = total SkyBlock XP / 100. Each level costs 100 XP (an XP number shows as partial progress in the menu).
- Chat and tab prefix: `[<level>]` colored by range and shown before the player name. Level 1-39 gray, 40-79 white, 80-119 yellow, 120-159 green, 160-199 dark green, 200-239 aqua, 240-279 dark aqua, and so on up to the higher tiers (purple, gold and so on) every 40 levels. The exact color table needs checking.
- A level-up message in chat looks like `SKYBLOCK LEVEL UP` plus `Level X ➜ Y` with reward lines (unlock of perks, +stat like Health/Strength per level, a new Rewards block).
- XP sources (core): Skill level-ups, collection tiers (+4 for most), fairy soul exchanges (+10), Bestiary milestones, Museum donations, Dungeon floors/Catacombs levels, slayer levels and bosses, pet scores, events (Bingo, Jacob), misc tasks.
- Tasks are grouped in the SkyBlock Guide by difficulty (the search listing confirms task pages named Amateur, Intermediate, Skilled, Professional, Expert, Master). Core tasks are the main chain, plus categories for Dungeon, Slayer, Skill, Mining, Event and others. The SkyBlock Guide menu shows tasks as checkable items and gives XP on completion.
- SkyBlock Level also gives stats: Health and Strength per level group, and Rewards at special levels (for example Magical Power via tier tasks) [unverified].

### Stats **[wiki]**

The list below is the wiki's older stat list. The mod should treat it as a minimum, because newer stats exist.

| Stat | Effect |
| --- | --- |
| Health | Damage you can take (base 100) |
| Defense | Damage reduction; effective health = Health x (Defense / 100 + 1) |
| True Defense | Reduces even True Damage |
| Strength | Raises damage dealt |
| Speed | Movement speed (default cap 400%, raised by certain pets/armor) |
| Crit Chance | Chance of critical hit (base 30%; over 100% only matters with Overload) |
| Crit Damage | Extra damage on crit (base 50%) |
| Intelligence | Raises Mana and Mana regeneration (base mana 100) |
| Mining Speed | Faster block breaking |
| Sea Creature Chance | Chance to catch a sea creature (base 20%) |
| Magic Find | Chance for rare drops from mobs/bosses |
| Pet Luck | Pet drop chances and crafting rarity |
| Ability Damage | Extra damage on weapon abilities |
| Ferocity | Chance for additional hits |
| Mining / Farming / Foraging Fortune | Chance for extra drops; below 100 = chance of double drop; 100-200 = guaranteed double and a chance of triple |
| Absorption, True Damage, Heat, Fear | Special stats; Heat burns in the Magma Fields |
| Weapon stats | Damage, Bonus Attack Speed |

The wiki page gives no symbols or color codes. From memory [unverified], the tab list "Stats" widget uses: Health (heart, red), Defense (shield, green), Strength (power, red), Speed (boot, white), Crit Chance (skull, blue), Crit Damage (blue), Attack Speed, Intelligence (aqua), Ferocity, Mining Speed (gold), Magic Find (aqua), Pet Luck (light purple), Sea Creature Chance (dark aqua), Fortunes (gold), Pristine (purple), and Wisdom stats. The tab list stats widget (via "/stats" or the Stats item in the SkyBlock Menu) is the best data source, and the sidebar does not show them.

### Profiles and game modes

The Profiles and Game Modes pages did not load; only Bingo was fetched.

- **Normal / Co-op [unverified]:** Standard profile; a co-op profile shares island, bank, auction items and minions among invited players. Each player keeps their own skills, collections and inventory. Co-op members share the Museum (co-op soulbound).
- **Ironman [unverified]:** No Auction House, Bazaar, trading; items cannot be given away. Exclusive Ironman bonuses such as extra minion slot, different exchange rates. Shown with a special icon and in chat prefixes.
- **Stranded [unverified]:** Start on a tiny island with no hub access. Only a limited island; progress by expanding with unlocks; no Museum (confirmed on the Museum page). Also no AH/Bazaar like Ironman.
- **Bingo [wiki]:** a temporary profile in its own slot, with the Auction House, Bazaar, Museum, Gem Shop and trading disabled.

### Bingo **[wiki]**

- Runs during the first 7 days of each real-life month. Extreme and Secret modes last 14 days and double Bingo Points. Needs SkyBlock Level 10 or higher. Entry via Bingo Sprite Bingo (NPC).
- Card is 5x5 with 20 personal goals and 5 community goals on the diagonal. Each row/column holds four personal goals; a card holds at most three collector goals. Goal difficulty runs 1-5.
- Goal types: personal (Healthy, Fairy Finder, Skill Average, Minion Machine), collector (collect N of an item), community (shared across tiers I-V, such as Agricultural Revolution, Poseidon, Scarf Offensive).
- Points: 1 point per personal goal, 5 per completed row or column, extra for diagonals, community points by tier and contribution percentile. Max 160 per event. Points buy things in the Bingo Shop; Bingo Rank upgrades cost 50, 100, 150, 200 points (permanent).
- Item transfer: up to 10 non-Soulbound items can move to a regular or Ironman profile. Collect them from Villager Sprite Jerry on the Private Island; the NPC stays for three days after the event.
- Menu names: Create New Bingo Profile, Bingo Card, Item Transfer, Close, Bingo Shop, Quality Of Life Features, Go Back, Sell Item, Upgrade Bingo Rank.

### Typical progression path **[unverified, general knowledge]**

1. Island start, farm and chop trees, first minions, Foraging/Farming skill early.
2. Hub activities, coin-making (farming, mining), Fairy Souls, early collections.
3. Dwarven Mines and HotM, first slayers and dungeons (Catacombs levels 1-24).
4. Crystal Hollows, mid-game armor (Crimson, Dragons), Kuudra, Catacombs 30-40.
5. Endgame: Catacombs 50, max skills, master mode, high-end armor/talismans, Magical Power, Garden, Rift.

## What the game shows

| Data | Where | Details |
| --- | --- | --- |
| Skill XP gains | Action bar | `+X Skill (current/needed)` [unverified format]; at max level the needed value reads `0` [wiki] |
| Skill level up | Chat | Box-style message with `SKILL LEVEL UP`, skill name, level change, rewards list [unverified wording] |
| Collection tier up | Chat | `COLLECTION LEVEL UP` style message [unverified] |
| SkyBlock Level | Tab list/chat name prefix, SkyBlock Menu | `[level]` colored by range [unverified] |
| Stats | Tab list widget, `/stats` menu | Per-stat values [unverified] |
| Skills menu | SkyBlock Menu then Your Skills | Each skill item shows level, progress and rewards; skill average line [wiki, partial] |
| Collections menu | SkyBlock Menu then Collections | Category list, then item tiers with progress and rewards |
| Fairy Soul pickup | Chat (+ sound) | Collected/already found message |
| Bestiary | Menu (via Bramass or SkyBlock Menu) | Kill counts and tiers per mob family |
| Museum | Curator menu | Weapons, Armor Sets, Rarities, Special Items |
| Bingo | Bingo Card menu, Bingo Shop | Goal states, points |
| Harp | Menu title `Harp - <song>` [unverified] | Note slots as colored items |

## Where a mod can help

1. **Skill XP tracker HUD** (XP per hour, time to next level and to max, ETA). Relies on the action bar `+X Skill (a/b)` plus the skill menu totals. Safe, display only.
2. **Skill average and skill progress overview**: reading the Skills menu or the Hypixel API. Safe.
3. **Collection tracker and "next tier" notifier** with remaining counts and recipe unlocks; also bonus view of which recipes are locked behind a tier. Reads Collections menu, chat tier-up messages. Safe.
4. **Fairy soul waypoints and finder**: show unfound soul coordinates from a bundled list, hide after collection chat message. Safe (info display). Souls can be found with a highlighter of nearby armor stands/particles.
5. **SkyBlock Level progress display and task helper**: show XP to next level, remaining Guide tasks. Reads the SkyBlock Guide menu. Safe.
6. **Stats display widget** parsed from the tab list for custom HUD. Safe.
7. **Bestiary tracker**: kills to next tier of the mob you are fighting. Reads the Bestiary menu and nametags. Safe.
8. **Museum helper**: which donations are missing and their value (item list from the API). Safe.
9. **Bingo helper**: goal progress overlay, community goal summary, points, profit. Safe.
10. **Level-up and milestone notifications / reminders** (daily commissions, fairy soul exchange due). Safe.
11. **Harp helper**: highlighting the next note is arguably an unfair advantage, auto-clicking is **rules risk**. Harp macros are explicitly banned.
12. **Auto-clicking menus, auto collection grinding or macroed farming/mining** is **rules risk**. Do not build.
13. **Profile-type indicator** (Ironman/Stranded/Bingo icon in the HUD) for avoiding wasted actions, such as Bazaar on a restricted profile. Safe.

## Open questions

- SkyBlock Level: exact XP curve, color/emblem table, and XP amounts per task. The pages did not load.
- Exact chat wording for skill level-up, collection tier-up, soul pickup (not documented on the wiki).
- Exact action bar string and color codes for skill XP, and how it looks in 26.x.
- Full per-level XP and reward tables per skill; the wiki fetch returned only key points.
- Rules for co-op, Ironman, Stranded (page not loaded); co-op shared collection behavior.
- Whether a Hunting skill exists (not on the Skills page) and the current max-level cap for Farming (extra levels).
- Many wiki pages are stored copies; stat caps and the fairy soul total (247) may have changed since.
- Melody's Harp songs and exact rewards.
