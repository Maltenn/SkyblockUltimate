# Farming and the Garden

> **Brought up to date 2026-12-25 to patch 0.28** (2026-12-08, with the fixes of 2026-12-15). Three guides are newer and own the player side: [garden.md](guides/garden.md) (levels, plots, milestones, visitors, pests), [greenhouse.md](guides/greenhouse.md) (mutations, layouts, analysis, chips) and [jacobs-contests.md](guides/jacobs-contests.md) (brackets, medals, Anita's prices). This file keeps what a mod developer needs: rules, numbers, item names and game text.
>
> **Sources:**
> - Our own live recordings of 2026-12-14 (0.28), marked **live** below. They win over every wiki.
> - [Minecraft Wiki](https://hypixelskyblock.minecraft.wiki/w/Farming) (MCW), by revision: Farming 894984, Farming Fortune 895012 (its own banner calls it outdated), Farming Tools 869448, Overbloom 903022, Rare Crops 831606, Cultivating 899451, Sowdust 904286, SkyMart 896431, The Garden 893226, Visitors 895018, Pest 902200, Composter 901047, Jacob's Farming Contest 864371, Finnegan 894997, Commands 903914.
> - Item text: NotEnoughUpdates-REPO (MIT). Fuel values and Garden tables: SkyHanni-REPO (MIT).
> - Older parts still come from the Fandom wiki snapshot of 2026-12-14. Where one could not be checked, the text says so.

## Overview

Farming is the SkyBlock skill about harvesting crops. All serious farming happens in **The Garden**, a per-player island (SkyBlock Level 5, live since 2023-02-14). It has its own progression: Garden Levels (I to XV), 24 plots, visitors (NPC trades), the Composter, crop milestones, crop and visitor upgrades, pests and the SkyMart shop. The Greenhouse update (0.24, 2025-12-15) added the Greenhouse with mutations, the Sowdust currency, Garden Chips, farming tools with their own levels and three flower crops. The Overbloom stat came in 0.24.4 (2026-04-28). Jacob's Farming Contest is the recurring competitive event.

The area has three currencies beside coins: **Brass** (called Copper before 0.28; from visitors and the Crop Analyzer, spent at SkyMart and the Desk), **Sowdust** (spent on Garden Chips) and **Pests** (counted in the Vacuum Bag, spent at Pesthunter Phillip). Jacob's Tickets and medals are spent at Anita.

Important for a mod: Farming Fortune does nothing on the Private Island (disabled since May 2023), so the Garden is the only place where fortune, milestones, pests and Sowdust matter. Farming macros are bannable; display and tracking are fine.

## Mechanics

### Farming skill
- Levels 1 to 50 by default. The cap goes up to 60 with Gold medals and Jacob's Tickets from Anita, one level for each crop with a Gold bracket. Total XP: 3,022,425 for level 25, 55,172,425 for 50, 111,672,425 for 60. A "level 0" exists (50 XP to reach level 1).
- Each level gives SkyBlock XP, health, coins and one **Farmhand** level (+4 Farming Fortune each, +240 at level 60). Cumulative at 25 / 50 / 60: health 67/192/242, fortune 100/200/240, coins 1.33M/17.26M/27.26M, SkyBlock XP 200/700/1000.
- The ten cap raises cost 16 Gold medals and 1,550 tickets in all: [table](guides/jacobs-contests.md#anitas-shop).
- Farming XP is per crop **block broken**, not per item, so fortune does not change the XP rate. Per block: Wheat, Potato, Carrot, Melon, Cocoa, Nether Wart, Sunflower, Moonflower, Wild Rose 4; Pumpkin 4.5; Red and Brown Mushroom 6; Sugar Cane and Cactus 2. Pests give 1,500 Farming XP each (Field Mouse 6,000). Milestone XP is not affected by Farming Wisdom.
- Farming Wisdom sources: Booster Cookie 25, XP boost potions 5 to 20, Rabbit Pet 25 (Rare) or 30 (Epic and up) at level 100, special farming tools 1 to 3, Cultivating +1 a tier, the Blessed reforge (18 on a maxed tool in all), Sowledge Chip up to +30, the Dragonfly Shard attribute up to 5 (6.5 with echoes, live), Fruit Bowl +1, Very Moldy Bread (+1 for good, five times).
- At most 20 blocks a second can be broken (one a tick). The best speed stat depends on the farm: MCW's Farming page has a table by walking style and rows.
- Other farming areas (Hub Farm and Village, The Barn, Mushroom Desert, Crimson Isle, Rift crops) are only for collections and early game.

**Gear by Farming level.** Most armors, tools and equipment were renamed since the first version of this file. A text pattern must know the new names:

| Farming | Item (old name) | Fortune, full set | Bonus Pest Chance, full set |
| --- | --- | --- | --- |
| 3 | Farmhand Armor (Farm Suit) | 20 | |
| 10 | Haymaker Armor (Farm Armor); Peony equipment (Lotus); all Mk. I tools | 40 | |
| 15 | Sprout Armor (Rabbit Armor); Lantern Helmet; Mk. II tools | 60 | |
| 18 / 21 | Farmer Boots / Rancher's Boots | +1 a Farming level | |
| 20 | Tater Armor (Melon Armor, item ids are still `MELON_*`); Blossom equipment; Mk. III tools | 100 | 40 |
| 30 | Cropie Armor | 135 | 50 |
| 35 | Squash Armor | 170 | 60 |
| 40 | Fermento Armor | 205 | 70 |
| 50 | Helianthus Armor | 225 | 80 |

### The Garden: levels
- 15 levels. Garden XP comes from crop milestones, visitor milestones and accepted offers. The XP for each level is 70, 70, 140, 240, 600, 1,500, 2,000, 2,500, 3,000, then 10,000 five times, together 60,120. Level I is granted on the first visit.
- Each level from II gives +10 SkyBlock XP and **+10 Crop Growth** (140 of each at XV). One point is 1% faster growth on normal plots and 0.25% in the Greenhouse. The Crop Speed attribute (10) and the analysis milestones (60) bring the stat to 210.
- Menu: `/gardenlevels` or `/gardenlevelsmenu`, also at the bottom of the Farming skill menu.

Unlocks by level, from the `Garden Levels` menu (**live**; the visitors add up to 148, more than the older wiki table):

| Level | Unlocks |
| --- | --- |
| I | Wheat, 47 visitors |
| II | Carrot, crop upgrade tier I, +8 visitors |
| III | Potato, Medieval Barn Skin, +13 visitors |
| IV | Pumpkin, tier II, "Gearing Up" quest, +6 visitors |
| V | Sugar Cane; Fly, Lunar Moth, Cricket, Locust, Rat, Field Mouse, Mosquito; +8 visitors |
| VI | Melon Slice, Earthworm, tier III, Sunny Barn Skin, +6 visitors |
| VII | Cactus, Mite, +11 visitors (one is the Carpenter, who opens the Greenhouse) |
| VIII | Cocoa Beans, Moth, tier IV, +9 visitors |
| IX | Mushroom, Slug, Red Barn Skin, +8 visitors |
| X | Nether Wart, Beetle, tier V, +9 visitors |
| XI | Sunflower, Moonflower, Firefly, Dragonfly, Cabin Barn Skin, +8 visitors |
| XII | Wild Rose, Praying Mantis, tier VI, +8 visitors |
| XIII / XIV / XV | tiers VII / VIII / IX; +2, +2, +3 visitors; XV also the Mansion Heights Barn Skin |

The Red Barn Skin stands at IX in the live menu. MCW's level table has it at VIII.

Garden XP for an accepted offer: base 2 at level I, 3 at II and III, then 4, 5, 6, 8, 10, 12 at IV to IX and 15 from X, times rarity (Uncommon 1, Rare 2, Legendary and above 5).

- Growth: crops need no light, but need water. On dry soil they do not grow, even with bone meal; on half-wet soil they grow 40% slower. Pumpkin and Melon need water only for the stem. Nether Wart and Mushroom get an extra Garden speed bonus. Crops on normal plots grow only while the player is in the Garden.
- Barn skins at SkyMart: Trading Post 1,000 Brass, Autumn Hut 2,000, Bamboo 7,500, Hive 10,000, Castle 15,000; Cube, Cozy Cottage, Windmill, Tavern 250 Gems each; Melon and Lucky 950 Gems. Pesthunter's Lair costs 1,500 Pests at Phillip (not checked again). Greenhouse skins: Country 250 Gems, Moon 400 Gems, Orchard 3,000 Brass, Botanical Garden 5,000 Brass, and the Estate skin from analysis milestone V.

### The Desk and plots
- The **Desk** (in the Barn, or `/desk`, `/deskmenu`) holds (**live**): Garden Level, Configure Plots, Garden Upgrades (Crop, Visitor and Greenhouse Upgrades), SkyMart, Garden Milestones, Garden Skins, Set Speed per Crop, Garden Time and Farming Toolkit.
- Other Garden commands (only inside the Garden): `/barnskins`, `/cropmilestones`, `/cropupgrades`, `/visitormilestones` (each also with `menu` at the end), `/plotteleport <plotName>` (aliases `/tptoplot`, `/plottp`; `/tptoplot barn` goes to the Barn), `/chips`. `/farmingtoolkit` opens the Toolkit (500 Brass, holds one of each special tool).
- 24 plots in a 5x5 grid around the Barn, each 96x96. The cost depends on the plot's group and how many of that group you own, not on its number, and every locked plot of a group shows the same price. Groups: plots 1 to 4 at Garden I, 5 to 8 at III, 9 to 20 at V, 21 to 24 at VII. A Compost Bundle is 160 Compost, all 24 cost 12,103 Compost: [price table](guides/garden.md#plots-and-crop-upgrades). Each plot gives +3 Farming Fortune (max +72) and +5 SkyBlock XP.
- Cleaning a new plot: break dirt and grass above ground, stone, flowers, tall grass, wood and leaves; leaves decay once 70% is clean. Tools: Sam's Scythe (2,000 coins), Garden Scythe (20 Brass and Sam's Scythe), Plot Eraser. Then paste a preset. Crop presets use seeds, and compressed forms in the inventory work with the difference refunded. Custom presets save the blocks, not the crops, and carry the player's own name in the menu.
- Plot names matter: pest messages use `Plot - <name>`, and a player can rename a plot to anything (seen live: `Plot - CLEARED`).
- NPCs in the Garden: Sam (guide), Jacob, Anita, Carpenter (Greenhouse), Jeff (chips), Feast Chef Ted, Pesthunter Phillip and Pamela. Jacob, Anita, Phillip and Pamela stand in a hut near the Barn.
- The Garden Sack (**live**) holds Biofuel, Compost, Cropie, Squash, Fermento, Helianthus, Ethereal Vine, Fine Flour, Sunflower Oil, the bait materials (Dung, Honey Jar, Jelly, Plant Matter, Tasty Cheese) and the 13 Harvest Feast seasonings. The recorded sack held 22.2k of each, so do not hard-code 20k: capacity bonuses change it. Mutations have a sack of their own.

### Crop Upgrades (Desk, per crop, 13 crops)
+5 crop fortune and +1 SkyBlock XP a tier, 9 tiers, so +45 fortune a crop and 117 XP in all. Costs in Brass:

| Tier | I | II | III | IV | V | VI | VII | VIII | IX |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Garden level | II | IV | VI | VIII | X | XII | XIII | XIV | XV |
| Brass | 5 | 10 | 20 | 50 | 100 | 500 | 1,000 | 2,000 | 4,000 |
| Cumulative | 5 | 15 | 35 | 85 | 185 | 685 | 1,685 | 3,685 | 7,685 |

Total for 13 crops at max: 99,905 Brass.

### Crop milestones (Desk > Garden Milestones)
- 46 tiers per crop, 13 crops. Only crops broken inside the Garden count, plus pest drops and Greenhouse harvests. A tier gives Farming XP (rising to 50,000), Garden XP (10 times the tier, capped at 300 from tier 30) and +1 SkyBlock XP. One crop at tier 46: 1,854,350 Farming XP, 9,450 Garden XP, 46 SkyBlock XP.
- Cumulative counts by crop are in [garden.md](guides/garden.md#crop-milestones). The base ladder (Wheat) per tier is 30, 50, 80, 200, 350, 700, 1,500, 2,500, 3,500, 5,000, 6,500, 8,000, 10,000, 20,000, 35,000, 50,000, 75,000, 100,000, 175,000, 250,000, 325,000, 400,000, 500,000, 650,000, then 800,000 a tier (20,218,410 in all). Other crops scale it, with rounding, so use a table and not a factor.
- **Checked against the live menu** (0.28): the totals fit exactly for 12 crops at tiers 19 to 45. **Melon does not:** the menu puts tier XXI at 5,342,050 and tier XLVI at 101.1M. SkyHanni's table gives 5,267,100 and 100,967,100, so at least one Melon step up to XXI is larger than in the public tables. Read Melon from the menu.
- **Dedication** (farming tool enchantment) multiplies by the milestone tier: +0.5/0.75/1/2 crop fortune a milestone for I to IV, max +92 on a tier 46 crop.
- Visitor milestones: "Unique Visitors Served" (1, 5, 10, 20, then every 10; the list goes to 300, but only 146 visitors count today) and "Offers Accepted" (30 tiers, the last at 2,500; [all steps](guides/garden.md#visitors)). Each tier gives 30 Garden XP times the tier and +3 SkyBlock XP. Fortune from Peony and Blossom gear is full at 2,500 visitors served. Special visitors count for neither the unique milestone nor Green Thumb.

### Farming Fortune and crop fortune
- Rule: `total = Farming Fortune + crop-specific fortune`. Each full 100 gives one more guaranteed multiple; the remainder is the percent chance for one more. Example: 260 gives 3x always and a 60% chance of 4x. Expected multiplier = 1 + total/100 of the base drop.
- **Base drops per crop broken** (average) and the **crop divisor** the game uses for tool XP, visitor requests and Sowdust:

| Crop | Base drop | Tool XP divisor | Visitor request factor | Greenhouse Sowdust divisor |
| --- | --- | --- | --- | --- |
| Wheat | 1, and about 1.5 Seeds | 1 | 1 | 1 |
| Carrot | 3 | 3.5 | 3.5? | 3.5 |
| Potato | 3 | 3 | 3 | 3 |
| Pumpkin | 1 | 0.85 | 0.85 | 0.85 |
| Sugar Cane | 2 | 2 | 2 | 2 |
| Melon Slice | 5 (3 to 7) | 4 | 4 | 4 |
| Cactus | 2 | 1.5 | 1.5 | 1.5 |
| Cocoa Beans | 3 | 1.5 | 1? | 2 |
| Mushroom | 1 | 0.95 | 0.95? | 0.95 |
| Nether Wart | 2.5 | 3 | 3 | 3 |
| Sunflower, Moonflower | 2 | 2 | 2? | 2 |
| Wild Rose | 2 | 2.5 | 2? | 2 |

  A question mark means that the wiki itself asks for confirmation.
- Pests reduce Farming Fortune and each crop fortune (see Pests).
- Stats shown on items: "Farming Fortune", per crop "Wheat Fortune" and so on (13), "Farming Wisdom", "Bonus Pest Chance", "Overbloom", "Pest Cooldown", "Crop Growth". Since 0.26 the symbols are private-use glyphs (Farming Fortune U+E051, Bonus Pest Chance U+E019, Overbloom U+E02B), no longer ☘, ൠ or ✿.

| Source | Fortune |
| --- | --- |
| Farming levels (Farmhand) | +4 a level, max +240 |
| Extra Farming Fortune (Anita) | +4 a tier, 15 tiers, +60 |
| Garden Farming Fortune account upgrade (Elizabeth, Community Shop) | +4 a level, max +40 (Garden only) |
| Plots | +3 each, max +72 |
| Crop Upgrades | +5 a tier, +45 per crop |
| DNA Analysis Milestones | +5 each, max +30 |
| Personal Bests (Anita perk, Gold x2 + 64 tickets) | up to +100 per crop from the best contest score |
| Garden bestiary | up to +100 (15 pest types) |
| Rookie / Basic / Advanced Gardening Hoe or Axe | +5 / +10 / +15 |
| Special tools, 12 kinds: Euclid's Wheat Sickle, Gauss Carrot Shovel, Pythagorean Potato Shovel, Pumpkin Dicer, Turing Sugar Cane Cutter, Melon Dicer, Cactus Knife, Cocoa Chopper, Fungi Cutter, Newton Nether Wart Cutter, Eclipse Sickle (Sunflower and Moonflower), Wild Rose Cutter | +4 crop fortune a tool level, +200 at level 50; 250 Brass for Mk. I, Mk. II from level 15, Mk. III from level 30, one Overclocker 3000 for each level from 41 |
| Harvesting | +12.5 a level, max +75 (VI from the Shiny Pig). Sunder is no longer listed |
| Turbo-Crop | +5 crop fortune a tier, max +35 at VII (IV needs a Bronze medal in that crop's contest, V to VII a Silver; without a medal only III works) |
| Cultivating | +2 a tier, +20 at X, and +1 Farming Wisdom a tier; crops broken for II to X: 1,000, 5,000, 25,000, 100,000, 250,000, 1M, 2.5M, 10M, 25M |
| Dedication | up to +92 per crop |
| Crop Fever (ultimate) | 0.001% per level and crop to start 60 s of +100 fortune and +15 Overbloom |
| Reforges, tools (by rarity) | Green Thumb 1-6, Robust 2-10, Blessed 5-20, Bountiful 1-10, Earthy (Large Walnut) 5-30 and +5% Sowdust, Overpriced 5-30 and up to +7 Overbloom, Deep Fried 3-25 |
| Reforges, armor | Bustling (SkyMart Brochure) 1-10, Mossy (Overgrown Grass) 5-30, Mantid (Mantid Claw) 2-12 |
| Reforges, equipment | Rooted (Burrowing Spores) 6-21, Blooming 1-6, Squeaky 2-12, Thorny 2-12 |
| Armor | table under Farming skill |
| Equipment | Peony pieces 5-20 each (full at 2,500 visitors served), Blossom pieces 7-29.5, Zorro's Cape 10 (doubled during a contest) |
| Green Thumb (enchantment, equipment) | +0.05 a tier for each unique visitor served: 0.25 at V, so 36.5 a piece and +146 for a set at 146 visitors |
| Pesterminator (armor) | +2 a tier and piece, +48 for a set at VI |
| Peridot gemstones | 0.5 to 10 each, by quality and item rarity |
| Chips | Cropshot up to +100; Overdrive up to +140 crop fortune for the contest crops |
| Pets | Elephant 150 (Mythic 200), Rose Dragon up to 336.7, Mooshroom Cow 100 plus 0.7 per 20 Strength, Bee up to 40, Slug 100 on a sprayed plot, Hedgehog up to 257.5 on pests |
| Pet items | Yellow Bandana +30, Green Bandana +4 a Garden level (60) |
| Accessories | Farming Talisman +3; Cropie Talisman +10, Squash Ring +20, Fermento Artifact +30, Helianthus Relic +40 (the first three only for their crops); Anita's Talisman, Ring, Artifact +5, +15, +25 for one random contest crop; Atmospheric Filter +25 in Spring; Magic 8 Ball +25 for one season |
| Attributes | Fly 25, Cricket 50 on pests, Earthworm 30 on a plot with a pest, Lunar Moth 50 at night, Firefly 50 by day, Galaxy Fish 10 |
| Weather | Rain +25, Blooming +50 |
| Consumables | Pesthunter Phillip up to +200, Harvest Harbinger +50, Chocolate Century Cake +5, Farming for Dummies +1 each (to +5), Filled Rosewater Flask +1 each (to +5), Melon Juice Mixin and Celestial Mason Jar +15; Refined Dark Cacao Truffle (Cocoa +5 for good, +30 for an hour); Carrolyn's exports up to +12 on one crop each |

Theoretical maximum on MCW (marked unconfirmed): about 3,074 Farming Fortune with every temporary source, plus 637 crop fortune, or 709 for Cocoa Beans.

- **Overbloom**: `chance = base x (1 + Overbloom/100)` for Rare Crops, and since 2026-05-14 also for rare pest drops (before, Farming Fortune did that). Sources: Rose Dragon 40, Orchid Mantis 15, Rarefinder Chip up to +50, Sunset enchantment +20 on a set by day, Crop Fever +15, Feast +10, Crop Bug attribute +10, Overpriced +7, Lucky Clover 7 or 13, Freshly Baked accessories 1 to 5, Rain +2.5, Blooming +5. Sun's Grasp doubles it for farming by hand.
- **Rare Crops**: Cropie (Wheat, Carrot, Potato), Squash (Pumpkin, Melon, Cocoa), Fermento (Cactus, Cane, Mushroom, Wart), Helianthus (the three flowers) from the armor sets; Warty, Burrowing Spores, Overclocker 3000, Ethereal Vine, Rarefinder Chip; and the in-season ones of the Harvest Feast (Cornucopia, Carrot Zest, Deepfries, Aggourdian, Cane Knot, Melon Juice, Cactus Flower, Designer Coffee Beans, Feastfungus, Botroot, Salted Sunflower Seeds, Crystalized Moonlight, Floral Gelatin).

### Visitors
- **Timer.** Base 15 minutes. Better Advertising takes off 1 minute a tier (six tiers, so 9 minutes), the Visitor Speed attribute 10%. Each crop broken takes 0.1 s off the running timer (up to 50% more with a Quickdraw Chip), each pest killed 30 s. The cuts for 50 and 100 unique visitors and the faster visitors under Finnegan are gone since 2026-10-27. Details: [garden.md](guides/garden.md#visitors).
- **Queue.** 5 places, up to 10 with Max Occupancy. Visitors stay until accepted or declined and also come while the player is offline. The hidden sixth visitor was a bug and is fixed.
- **148 visitors**, of which 146 count: the two Special ones, Spaceman and Taylor, do not. Weights: Uncommon 50 (73.21%), Rare 15 (21.96%), Legendary 3 (4.39%), Mythic 0.3 (0.44%). A Special one comes only after a Bachelor's Rose. The Fancy Visit attribute and the Brass accessories raise Rare and better, Finnegan's Blooming Business by 20%.
- Under Blooming Business five more can come: Baker (after exporting 3,000 Fine Flour), Pest Wrangler, Pest Wrangler?, Vinyl Collector, Ravenous Rhino (50 unique served). It also gives 10% more Brass and Fine Flour.
- Request size: `Items = BaseItems x crop factor x rarity factor` (Uncommon 1, Rare 1.5, Legendary and above 3). BaseItems is random by Garden level: I 500-1,000; II 1,250-2,500; III 2,000-4,000; IV 5,000-10,000; V 10,000-20,000; VI 20,000-40,000; VII 30,000-60,000; VIII 40,000-80,000; IX 50,000-100,000; X 70,000-140,000; then +5,000 / +10,000 a level (XV 95,000-190,000). The game compacts them into enchanted forms and adds one when the rest is under 10%. Spaceman asks for goods worth about 1B coins to an NPC.
- Rewards: Farming XP = BaseItems x XP per crop x (0.05 Uncommon, 0.06 Rare, 0.75 Legendary and above) [unconfirmed on the wiki]; Garden XP as above; Brass = `1.3 x BaseItems x rarity / (2,000 x crop factor)`, minimum 2, with rarity Uncommon 1, Rare 2.4 and Legendary 5 (the last two unconfirmed); 5 Bits times the Bits multiplier. An accepted visitor has a 75% chance to tip 2 to 5 more Brass, collected later.
- Extras: Hypercharge and Quickdraw Chip 3% each (MCW's visitor page 895018; the chips' own pages say 2%), Flowering Bouquet 2%, Fruit Bowl 0.2%, Overgrown Grass 0.1%, Green Bandana 0.4% (Rare and up), Brass Dye 0.001% to 0.2% by rarity. The visitor attributes add up to 2.5% each for Honey Jar, Compost, Tasty Cheese, Plant Matter and Dung.
- Some visitors override rewards: Geonathan and Jotraeline Greatforge (want Compost; Biofuel, 15,000 Farming XP, 30 Brass), Spaceman (Space Helmet, 100,000 Farming XP, 100 Brass), Maeve (Mythic, wants Cropie, Squash or Fermento; Harvest Harbinger V), Librarian (Turbo-Crop I mostly; Cultivating I, Delicate V, Replenish I 1% each; Dedication IV 0.5%), Seymour (a Special Armor piece), Dusk (a level I rune), Emissaries (Mithril or Gemstone Powder), Jacob (Jacob's Ticket), Oringo (Pet Cake), Xalx (Mysterious Crop), Hoppity (Chocolate Rabbit), Tia and Bruuh (Fairy Soul).
- Visitor list sample (rarity, Garden level or condition, wants): Andrew U (talk) any; Anita U II Carrot; Banker Broadjaw U VII Cactus; Bartender R (talk) any two; Clerk Seraphine L V Sugar Cane; Dusk U VI Melon; Fear Mongerer U IV Pumpkin (candy); Fragilis R VII Cactus; Gold Forger R II 1,024 Golden Carrot (Gold Essence); Hungry Hiker U (saved) Pumpkin; Lazy Miner R VIII Cocoa; Lumina R IV Pumpkin; Madame Eleanor L II Enchanted Golden Carrot; Maeve M XII; Ludleth M XV; Old Man Garry R VIII Cocoa; Pearl Dealer U X Nether Wart; Pete R VII Sugar Cane; Rhys U IV 512 Jack o' Lantern; Royal Resident R VII Wheat and Sugar Cane (cake); Vincent L XIV Sunflower (after a dye donation); Zog R VII Melon and Cactus; Carpenter R VII Melon and Cocoa (opens the Greenhouse). Levels and rarities were checked on MCW 895018, the wanted items mostly not again. SkyHanni-REPO (`constants/Garden.json`, MIT) lists all 148 with items and places, and the Visitor's Logbook in the game shows everyone.
- On Stranded only the Garden level matters; the other requirements are off.
- Visitors talk to each other; their time-of-day dialogue is the only way to see SkyBlock time to the minute.
- Charming a visitor with a Carrot-Colored Vinyl Set makes the next visit bring a Visitors' Gratitude (Gratitude Talisman, Ring, Artifact) and triples the rare extras.

<a id="copper-and-skymart"></a>
### Brass and SkyMart
Brass comes from visitors and the Crop Analyzer. SkyMart (Desk, Emerald icon) has the categories Farming Essentials, Farming Tools, Barn Skins, Greenhouse Skins and Pests. Prices on 2026-12-09:
- Essentials: Biofuel 5,000 coins; Sam's Scythe 2,000 coins; Garden Scythe 20 Brass; Builder's Ruler 20; Basic Gardening Hoe or Axe 5, Advanced 20 more; Dedication I 250; Green Thumb I 1,500; Peony Bracelet 50, Belt 100, Necklace 200, Cloak 500; Blossom Bracelet 2,500, Belt 5,000, Necklace 7,500, Cloak 10,000 (each from its Peony piece); Yellow Bandana 300; SkyMart Brochure 100; Large Walnut 150; Brass Talisman 5,000, Ring 20,000, Artifact 50,000; Rare Farming Growth Boost 100; Sowledge Chip 200; Cropshot Chip 500; Sunflower Minion XII (XI and 32 Compacted Sunflower); Plant Diagnostics Tool 50; watering cans ([table](guides/greenhouse.md#upgrades-and-their-order)). Sunder I is gone.
- Tools: all 12 special Mk. I tools 250 Brass each, Farming Toolkit 500.
- Pests: Portable Washer 20,000 coins; SkyMart Vacuum 5,000 coins, Turbo 200 Brass, Hyper 500, InfiniVacuum 1,000, Hooverius 2,500 and a Chirping Stereo; Sprayonator 25, Juicy 1,000 and a Juicy Nozzle, Salty 10,000 and a Salty Nozzle; Pest Repellent 15, Pest Repellent MAX 25 and a Pest Repellent.
- Phillip and Pamela give the first vacuum and Sprayonator for free.
- UI note: shop confirmations toggle ("Shop Confirmations") for purchases of a million coins or more; "Sell Item" hopper slot.

### Composter
- One Compost per 10 minutes from 4,000 Organic Matter (OM) and 2,000 fuel by default. Base capacities 40k OM and 100k fuel. Items put in cannot be taken out.
- Fuel: Biofuel 3,000, Coalroot 5,000, Volta and Oil Barrel 10,000, Sunflower Oil 20,000. Goblin Eggs, Plant Matter, Poppies and Dandelions work too.
- OM for one item: Wheat, Seeds, Pumpkin, Mushroom 1; Cane, Cactus, Sunflower, Wild Rose 0.5; Cocoa 0.4; Potato, Nether Wart 0.33; Carrot 0.29; Melon Slice 0.2. Enchanted forms keep the value of the raw crops exactly (Enchanted Seeds 160, Box of Seeds, Enchanted Hay Bale and Polished Pumpkin 25,600). Fine Flour 150, Cropie 2,500, Ethereal Vine 5,000, Flowering Bouquet 6,000, Squash 10,000, Fermento 20,000, Helianthus 30,000, Condensed Fermento 180,000, Condensed Helianthus 270,000. The last two need a bigger OM cap. Hay Bale and the old enchanted hay bales do not count since November 2024. Moonflower is not in the table.
- 25 tiers per upgrade, 35,650 Brass for one upgrade and 178,250 for all five, plus crops and, from tier 8, Cropie, then Squash, Fermento and Condensed Fermento. SkyBlock XP: +1 for tiers 1-7, +2 for 8-13, +3 for 14-19, +4 for 20-25. That is 61 an upgrade and 305 in all, which the live task menu confirms (MCW's text says 244).

| Upgrade | Needs Garden | Effect per tier | Max |
| --- | --- | --- | --- |
| Composter Speed | II | +20% speed | +500% (6x) |
| Multi Drop | IV | +3% chance of extra Compost | 75% |
| Fuel Cap | VI | +30,000 fuel | 850,000 |
| Organic Matter Cap | VIII | +30,000 OM | 790,000 |
| Cost Reduction | X | -1% OM and fuel | 25% (3,000 OM, 1,500 fuel) |

- Maxed: about 63 Compost/hour, using 108,000 OM and 54,000 fuel/hour; a full one runs about 7.3 hours (790,000 OM / 108,000) and gives about 460 Compost.
- The Compost Speed attribute adds 10%. For a maxed Composter the first six Fuel Cap tiers are enough, because OM runs out first.
- Compost is used for plots, Greenhouse upgrades and extra Greenhouses, Compost Bundles (160), as bait for Mosquito and Earthworm, and in visitor requests (Greatforge).
- Learning to Compost is Sam's second quest (the first: bring 25 Wheat).

### Pests
- 15 types (**live**, Pest Handbook): 13 tied to a crop, plus Field Mouse and Lunar Moth, which come only from traps. Fly Wheat (V), Cricket Carrot (V), Locust Potato (V), Rat Pumpkin (V), Mosquito Sugar Cane (V), Earthworm Melon (VI), Mite Cactus (VII), Moth Cocoa (VIII), Slug Mushroom (IX), Beetle Nether Wart (X), Firefly Moonflower (XI), Dragonfly Sunflower (XI), Praying Mantis Wild Rose (XII). Health 600; the entity is a Silverfish, or a Bat for Fly, Mosquito and Moth.
- **Spawn:** each crop broken has a **1/500 (0.2%)** chance once the cooldown is over. A Sprayonator makes it 1.5x, 2x (Juicy) or 3x (Salty); the Atmospheric Filter adds up to 18% in Autumn with its attribute. The best case is 0.6%, or 0.636% in Autumn. A pest lands on the plot you farm or one of the four that touch it, Greenhouse plots included, never on a locked plot or the Barn. While the Garden is empty one pest an hour spawns. At most 8 live at once.
- **Cooldown:** 5 minutes by default, 20 at most. Cuts add up: Finnegan's Pest Eradicator 20%, each Pesthunter's Necklace, Cloak, Belt and Gloves 10%, Pest Vest 15% (in place of the Cloak), Squeaky reforge 2.5% each, and the Moth attribute takes 5 seconds off. The floor is **2 min 10 s, or 1 min 10 s with Finnegan**. Pest Repellent doubles the cooldown, MAX makes it four times as long (MAX wins, they do not stack).
- **Which pest:** every unlocked pest has weight 100. Bait adds 1,000 to its pests, the Hooverius' Stereo Harmony with a matching vinyl adds 1,000 (up to 1,500 with a Mosquito Pet). Bait: Fly and Beetle Dung; Cricket and Moth Honey Jar; Locust and Slug Plant Matter; Rat and Mite Tasty Cheese; Mosquito and Earthworm Compost; Firefly, Dragonfly and Mantis Jelly; Lunar Moth Moondew (traps only). Vinyls: Pretty Fly, Cricket Choir, Cicada Symphony (Locust), Rodent Revolution, Buzzin' Beats (Mosquito), Earthworm Ensemble, DynaMITES, Wings of Harmony (Moth), Slow and Groovy (Slug), Not Just a Pest (Beetle), Firefly in the Hole, Imagine Dragonflies, Pray For Me.
- **Traps:** Pest Trap (50 Pests, up to 3 placed), Mouse Trap (75) and Vermin Trap (200) catch about one pest per 15 minutes, online or offline, one bait each. Field Mouse chance: 1/36, 1/12.67, 1/9.75 (the Tracking stat raises it).
- **Fortune penalty** below 100 Bonus Pest Chance: 4 pests 5%, 5 15%, 6 30%, 7 50%, 8 75%. Each +100 shifts the table by one pest; 500 removes the loss. The live menu shows the shifted table for the player's own stat, so read it there.
- **Bonus Pest Chance sources:** Pesthunter Badge, Ring, Artifact, Relic 20, 40, 60, 80; Biohazard Armor 66; the farming armors 40 to 80 (table above); Pesthunter's equipment 5 each, Pest Vest 10; Sprayonator 25, Juicy 50, Salty 75; Pesterminator +1 a tier and piece; Vermin Vaporizer Chip up to 100; Wriggling Larva up to 10; Keeled Slug attribute 10; Mosquito and Slug Pets; Brown Bandana; Rain 5 and Blooming 10. A Pesthunter accessory can switch the stat off.
- **Killing:** only vacuums hurt pests (a Lasso also works on a Field Mouse): [reach, damage and fortune by tier](guides/garden.md#pests). Abilities: Vacuum, Pest Tracker, Stereo Harmony. Each kill gives +1 Pest, 1,500 Farming XP, 5 Bits and 10 vanilla XP. A Field Mouse gives 6,000 Farming XP. Since patch 0.27.2, every pest pays 1 coin, including a Field Mouse.
- **Crop drops** come enchanted and grow with fortune, two to four times faster since 0.27.3. One more item for each: Fly 13.5 fortune, Rat 16, Slug 18.75, the three flower pests 11, Moth 5.5, Earthworm 2.75, all others 8.25. At 2,520 fortune a kill sells for about 74,000 to 76,000 coins at an NPC.
- **Rare drops** grow with Overbloom only: `base x (1 + Overbloom/100)`. For each pest: each bait material 10% (one at a time), its vinyl 5%, a stack of a compacted crop 0.75%, Dung Dye 0.0004%. Special ones: Rat Pet 0.4%, Slug Pet 1% Epic and 0.2% Legendary, Atmospheric Filter 0.5% (Mite), Chirping Stereo 1% (Cricket), Pesterminator I 7% (Beetle), and more in [garden.md](guides/garden.md#pests). The rates doubled on 2026-05-14.
- Pesthunter Phillip: handing in the Vacuum Bag gives 5 fortune a pest, up to 40 pests (+200), for 30 minutes (60 with Pest Eradicator). His shop sells the badge line, Biohazard Armor, Pesthunter's pieces, traps, Hedgehog Pet (500), books and a barn skin. Pesthunter Pamela keeps the Pest Handbook (drop tables) and gives the first Sprayonator.
- Pests can be saved for a contest: 20 in all (8 in the Garden, 12 in Vermin Traps).
- Chat: see "What the game shows".

### Greenhouse and Mutations (Dec 2025 update, "0.24")
Everything a player does here is in [greenhouse.md](guides/greenhouse.md): unlock, base crops, all 40 mutations with needs, stages, effects and Brass, layouts, analysis, upgrades. The rules a mod needs:
- Unlock: Garden VII, the Carpenter's offer, Greenhouse Blueprint to Sam. Up to 3 Greenhouses of 10 x 10 slots; slots and the extra Greenhouses open with Ethereal Vines (new ones come with all slots open).
- **One clock for everything:** a growth stage takes 4 hours divided by (1 + speed bonuses), online or offline. Bonuses: Growth Speed upgrades up to 50%, unique base crops 2.5% each for **ten** crops (+25%, and +25% yield), Crop Growth 0.25% a point, the Timestalk Clone attribute 1%. Maxed: 1 h 45 min.
- A mutation rolls at the end of a stage on an empty slot with the right ground, when the right **fully grown** plants stand in the eight slots around it. Effects pass only to the four slots at the sides and lock when a plant is grown.
- Water runs from +100 to -100 and drops about 20 a stage. At -100 a plant stops, and since 0.27.2 it no longer dies. A plant decays only when its timer (3 days for base crops) and its mutation value (12 for base crops) have both run out.
- Base yields were reworked on 2026-08-20 (Wheat 72, Carrot 175, Potato 150 and so on): use the guide's table, not older lists.
- **Crop Analyzer:** nine columns with strings in four colours. Swap two in the same column until each colour runs from its node on the left to the one on the right. An analysis costs 2,000 coins for each normal Brass, and the first of each mutation pays a bonus. Milestones at 1, 10, 15, 20, 30 and 40 different mutations.
- **Sowdust** comes from harvesting with a special farming tool in the Garden, or from any Greenhouse harvest. Garden: `ceil(total fortune / 100) / divisor` a block, with divisor 2 for Sugar Cane and Cactus and 1 for the rest. Greenhouse: `5 x round(BaseCropAmount / (5 x crop divisor)) x (1 + fortune/100)`, summed over the drops (divisors in the table under Farming Fortune). Elephant Pet up to +20%, Earthy +5%, Blooming +10%.
- **Garden Chips** (`/chips`, or Manage Chips in the Farming skill menu): ten chips. One is Rare, 4 more make it Epic, another 16 Legendary, so 21 in all. The level cap is 10, 15, 20. A level costs 100k Sowdust at 2 up to 2.65M at 20; level 10 is 5.25M in total, 15 is 13.25M, 20 is 25M. Rarefinder ends at +50 Overbloom. [Effects and sources](guides/greenhouse.md#garden-chips-and-sowdust).

### Jacob's Farming Contest and Anita
Brackets, rewards, every price and the medal route are in [jacobs-contests.md](guides/jacobs-contests.md). For a mod:
- A contest starts every 3 SkyBlock days (1 real hour) and lasts one (20 real minutes). Three of the **13** farming crops are active, the three flowers included (**live**: Moonflower and Wild Rose were on the same day). A player takes part in one crop per contest, co-ops do not pool, minions do not count, pest drops do.
- Farming X, one talk with Jacob, and at least 100 of the crop for any reward.
- Brackets are shares of the players in that crop, each with one extra player: Bronze 60%, Silver 30%, Gold 10%, Platinum 5%, Diamond 2%. With Finnegan's GOATed: 70, 40, 20, 10, 5. (The +5 and +3 points for Platinum and Diamond in the 2023 hotfix give exactly these numbers.)
- Turbo-Crop IV only works after a Bronze in that crop, V to VII after a Silver. The medal is checked while farming.
- Anita stands in the Hub Farmhouse and in the Garden hut and answers on the Abiphone after a Gold medal. Personal Bests turn the best score into crop fortune, +0.1 for each 1,000 Wheat, Pumpkin or Mushroom; 2,000 Cactus, Cane or flowers; 3,000 Carrot, Potato, Wart or Cocoa; 5,000 Melon, up to +100.
- Scheduled restarts wait until 20 s after a contest, update restarts do not. The chat can name the wrong bracket after a close finish; Jacob's menu is right.
- Contest tricks that matter for a mod: the Overdrive Chip and Anita's accessories only apply to a contest crop; Zorro's Cape doubles its stats; pests can be saved and killed at the start; Greenhouse crops can be harvested during contests.

## What the game shows

Strings marked **live** come from our recordings of 2026-12-14 (0.28), those marked **mods** from patterns in our code that SkyHanni or Skyblocker read live. The rest comes from the wiki, with colour codes removed. Icons are private-use glyphs now, so match around them. Keys and confidence: [game-state.md](../game-state.md).

**Chat, pests**
- One pest: `GROSS! A Pest has appeared in Plot - [name]!` then `CLICK HERE to teleport to the plot!`
- Two: `EWW! 2 Pests have spawned in Plot - [name]!`; three or more: `YUCK! # Pests have spawned in Plot - [name]!`
- Fortune loss (each time pest count rises past the threshold): `ൠ ☘ Farming Fortune has been reduced by #%!` (with the pest icon in dark red and a leading indent; both symbols are glyphs since 0.26)
- Offline: `GROSS! While you were offline, Pests spawned in Plots [plot], [plot] and [plot]!`
- Vacuum errors on players: `Vacuums don't work on these creatures!`
- Loot (**mods**): `You received 7x Enchanted Potato for killing a Locust!`, `RARE DROP! Mutant Nether Wart x9 (+134)`; the number in brackets is the bonus stat
- Sprays (**mods**): `SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!`, `SPLASH! Your Garden was cleared of all active Sprayonator effects!`, `YUM! Pests will now spawn 4x less while you break crops for the next 60m!`

**Chat, visitors, contests and crops** (all **mods**)
- `Banker Broadjaw has arrived on your Garden!`, `OFFER ACCEPTED with Duke (UNCOMMON)`, `You gave some of the required items!`
- `[NPC] Jacob: You collected 1,400,694 items! PERSONAL BEST!`, `[NPC] Jacob: Your previous Personal Best was 1,176,372.`, `[NPC] Jacob: Your Personal Bests perk is now granting you +46.69 Potato Fortune!`
- `RARE CROP! <item> (+<bonus>)`, also with `VERY` in front and `(automatically donated)` behind
- `WOAH! You caught a case of the CROP FEVER for 60 seconds!`, `GONE! Your CROP FEVER has been cured!`, `RARE DROP! You dropped 48x Enchanted Melon Slice!`
- `OVERFLOW! Your <tool> has just dropped a Tool Exp Capsule!`, `Changing Barn skin to Mansion Heights!`

**NPC dialogue prefixes** (useful for tracking quests): `[NPC] Pesthunter Phillip: ...`, `[NPC] Sam: ...`, `[NPC] Anita: Hey hey hey!`. Phillip after a hand-in: `Thanks for the Pest, [player]!` / `In exchange for # Pest, I've given you +#☘ Farming Fortune for 30m!` (60m with Finnegan). Jeff: `Nice! I've added the Chip Menu to your SkyBlock Menu while you are on the Garden...`. Sam: `Hmmm, it seems we can't go to The Garden right now. Let's try again later...`.

**Menus (GUI titles and slot items)**
- `Desk` (**live**): "Garden Level XV" (Sunflower; "Progress to Level II" or "Max level reached!", and "You currently have 180 Crop Growth!"), "Configure Plots", "Garden Upgrades", "SkyMart" (Emerald), "Garden Milestones" (Block of Gold), "Garden Skins" (Beacon), "Set Speed per Crop", "Garden Time" (Clock), "Farming Toolkit". Sub menus `Garden Upgrades`, `Crop Upgrades` (each crop: "Current Tier: 5/9", "Wheat Fortune: +25"), `Visitor Upgrades` ("Better Advertising": "Current Tier: 0/6", "Cooldown: -0m"; "Max Occupancy": "Current Tier: 0/5", "Max Visitors: +0"), `Greenhouse Upgrades` (Growth Speed, Plant Yield, Plot Limit, Crop Slots grid), `Growth Speed Upgrades`.
- `Configure Plots` (**live**): "Plot - 14" with "Preset: <name>", "This plot has 2 Pests!", "Greenhouse Plot", "Left-click to modify!", "Right-click to teleport to this plot!"; a locked plot has "Requirement", "✔ Garden Level 7", "Cost:", "Compost Bundle x8", "Rewards:", "You need more Compost to unlock this!".
- `Crop Milestones` (**live**): "Wheat XXIII" with "Total: 2,246,153", "Progress to Tier XXIV: 42.7%", `277,743/650k`, "Progress to Tier XLVI: 11.1%", then the rewards. `Visitor Milestones`: "Unique Visitors Served" ("Progress to Tier XII: 90%", `9/10`), "Offers Accepted", "Visitor's Logbook".
- `Garden Levels` (Skill UI): per level "Garden Level N" with "Rewards:" lines (visitors, crop, pest, tier, skin, SkyBlock XP, crop growth) and a progress bar such as `0/70`. **Live**, a maxed Garden shows "Max level reached!" and the total Garden XP (`62,438`).
- `SkyMart` with category icons: Farming Essentials, Farming Tools, Barn Skins, Greenhouse Skins, Pests; sub menus titled `SkyMart Farming Essentials`, `SkyMart Farming Tools`, `SkyMart Barn Skins`, `SkyMart Greenhouse Skins`, `SkyMart Pests`. Items show "Cost" and "Click to trade!".
- `Composter` (title **live**, slots from the wiki): slots "Organic Matter" and "Fuel" (progress bars like `0/40k`, `0/100k`), "Collect Compost" (shows "Compost Available" and "Next Compost Progress" x/4k), "Composter Upgrades" (Hopper), "Crop Meter" (Potato), "Insert Bulk - Crops", "Insert Bulk - Fuel", "Fuel Meter" (Oil Barrel). The submenu `Composter Upgrades` lists Composter Speed, Multi Drop, Fuel Cap, Organic Matter Cap, Cost Reduction with "Next Tier:" and "Upgrade Cost:" and "+1 SkyBlock XP". (Wiki screenshots are from 2023: caps are larger now and there are 25 tiers.)
- `Pesthunter` (Phillip, **live**): "Empty Vacuum Bag" ("Vacuum Bag: 205 Pests", "You will receive +200 Farming Fortune from this exchange!"), "Pesthunter Bonus" (shows INACTIVE or active), "Pesthunter's Wares", "Garden Infestation" with the penalty table, already shifted for the player: `(0-3) 0-4 Pests SAFE`, `5 Pests -5%`, `6 Pests -15%`. `Pesthunter's Wares`: prices in Pests. `Pest Handbook` (Pamela), then per-pest "<Pest> Drops" menus showing coins per kill, farming exp and drop chances.
- `Jacob's Farming Contests` (**live**): "What is this?", "Upcoming Contests" (`Winter 19th`, then three crops: `○ Mushroom`, `○ Carrot` and one with the Farming Fortune glyph U+E051 in place of the circle; our reading is that this is the crop Anita's accessory boosts), "Claim your rewards!" ("You've participated in 77 previous contests.", "GOLD medals: 4" and so on, "You have 1 unclaimed award!").
- `Anita` (**live**): items end with "Cost", "Gold medal x2", "Jacob's Ticket x100", "Click to trade!"; the level cap shows "Your cap: Farming LIV" and "✖ Win GOLD in 5 collections! (4/5)", Extra Farming Fortune "You have: +12 Farming Fortune". "Unique Brackets Reached" has one line per crop with five dots, `●●●◌◌ Wheat`, one dot a bracket from Bronze to Diamond (three dots means Gold, which matches the Gold tasks in the same recording).
- `Garden Sack` ("Stored: 8/22.2k", "Empty sack!", "Pickup All" with "Total items: 321"), `Mutations Sack` (undiscovered ones: "Discover this mutation in the Greenhouse to unlock it here.", "LOCKED"), `Garden Chips` via /chips, `Barn Skins`. Visitor offers have the buttons "Accept Offer" and "Refuse Offer" with "Items Required:", "Rewards:", "Click to give!" or "Missing items!", and the info item "Offers Accepted: 12" (**mods**). The menu title of an offer is the visitor's name.
- Greenhouse alpha UI (Centauri test shop) showed tool tooltips like `Wheat Fortune: +4`, `Farming Wisdom: +1`, `Level 1 -> 2 (0/1k)`; real item lore in game uses that shape (useful for parsing specialised tools).

**Scoreboard** (**live**): `The Garden  x8` (pest icon and count behind the area), on a plot a line below it `Plot - 14  x1`, then `Purse: 23,056,953`, `Bits: 16,278`, `Brass: 4,432`, `Sowdust: 287,461`. In place of Bits it can show `GOLD medals: 4`, `SILVER medals: 9`, `BRONZE medals: 19`. The time goes in steps of ten minutes.

**Tab list** (**live**, values after the colon):
- `Garden Level: XV`, `Brass: 4,432`, `Sowdust: 287,461`, `Rain: in 29m`; under Stats `Farming Fortune: 297`, `Bonus Pest Chance: 118`; under Skills `Farming 54: 100%`.
- `Composter:` with `Organic Matter: 2k`, `Fuel: 220k`, `Time Left: INACTIVE`, `Stored Compost: 60`.
- `Jacob's Contest:` with `Starts In: 9m` and the three crops (`○ Mushroom`). During a contest a crop line can carry `Top 1.5%` (**mods**).
- `Pests:` with `Alive: 8`, `Plots: 3, 5, 6, 7, 13, 15, 16`, `Spray: None` or `Compost (12m)`, `Repellent: None` or `MAX (12s)`, `Bonus: INACTIVE` or `+200 29m`, `Cooldown: MAX PESTS` or a time.
- `Pest Traps: 1/3` with `Full Traps: #1` and `No Bait: #1`.
- `Visitors: (5)`, one line a visitor, then `Next Visitor: Queue Full!` or a time. Crop milestones show as `Cocoa Beans 31: 68%` (**mods**).

Each of these is a tab widget that the player can switch off.

**Entities**: visitors are NPC entities with name tags; pests have 600 health and silverfish/bat bodies; vacuum shows a bag count; plot borders are 96 blocks; mutations are special plants in the Greenhouse.

## Where a mod can help

All of these are display or tracking (safe). Many are built already: see [docs/garden.md](../garden.md) for what `features/garden` does. Items marked "rules risk" must not be automated.

1. **Visitor helper**: read waiting visitors (name tags, offer GUI lore), compute requirement totals, show Brass per request, highlight Rare+/Legendary and visitors you have not served yet (for the 146 that count, Green Thumb, Spaceman and Taylor), warn about the queue limit (5 to 10), estimate the next arrival (15 minutes less one a Better Advertising tier, 0.1 s off a crop, 30 s off a pest). Data: visitor offer GUI, tab/scoreboard visitor count, chat. Display only.
2. **Pest tracker**: pests per plot, fortune penalty countdown, cooldown estimate with the modifier table, repellent time, plot highlights and waypoint to the "CLICK HERE" plot, pest trap fill reminders. Data: pest chat lines (exact text above), entity names/health, plot names, item lore for BPC. Auto-vacuum or auto-aim = rules risk.
3. **Jacob's contest HUD**: next contests and crops (from the tab list or menu), alert when a contest crop starts, current score and bracket thresholds, per-minute rate, medals collected; Personal Best tracker (needs counts). Data: tab/scoreboard, Jacob menu, chat.
4. **Fortune and profit calculator**: parse held tool, armor, equipment, pets, chips, milestones, bestiary into total fortune, expected drops using `floor(F/100)` rule, Sowdust per hour, coins/hour using Bazaar. Pest and pest-penalty-aware. Data: item lore (stats), Crop Fortune values, composter/greenhouse tables.
5. **Composter overlay**: compost ready, OM/fuel levels, minutes to empty, cheapest OM per coin from the Bazaar. Data: composter GUI lore and hologram.
6. **Milestone/Garden level tracker**: progress to next tier (cumulative counts in guides/garden.md), ETA, Garden XP to next level, crop upgrade planner (Brass left).
7. **Greenhouse helper**: growth timers (from Plant Diagnostics Tool), watering reminders, mutation recipes and expected yields, Crop Analyzer first-time Brass list, harvest-ready notification. Data: crop block entities, UI lore. Auto-watering/auto-harvesting = rules risk.
8. **Chip and Sowdust tracker**: owned chips, rarity, level, Sowdust cost to next level, Sowdust/hour. Data: /chips menu.
9. **SkyMart/Anita value comparison**: coins per Brass of items, medals and tickets inventory, what to buy next.
10. **Plot/sprayonator overlay**: plot numbers/borders, which plot has which pests/spray, spray timer.
11. **FPS-friendly ideas for farming** (optional extras): throttle or cull pest/visitor name-tags beyond 60 blocks, cap crop/pest particle effects, skip rendering of other players' farms in the Garden, lazy-update overlays only when a menu opens, cache item-lore parsing per stack. (Nothing in the snapshot specific to FPS; these come from general reasoning [unverified].)
12. **Rules risk** (do not build): auto-harvest or lane-keeping macros, auto-accept visitor offers, auto-vacuum/spray, auto-swap tools/gear per crop, auto-water, auto-claim.

## Open questions
- Strings for a Garden level-up, a milestone level-up and the start and end of a contest: not seen in our recordings or on the wiki; capture them in the game.
- Which Melon milestone steps are larger than in the public tables (see Crop milestones).
- Visitor request factors of Carrot, Cocoa, Mushroom and the flowers, and the Brass factors of Rare and Legendary offers: unconfirmed on the wiki.
- Coins for a normal pest kill: 1 or 1,000.
- How the three contest crops are drawn. Community tools read them from the SkyBlock calendar.
- Garden levels needed for Better Advertising III to VI and Max Occupancy II to V.
