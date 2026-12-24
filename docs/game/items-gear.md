# Items, gear and item upgrades

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Rarity, Recombobulator 3000, Auto Recombobulator, Reforging (+ Prices), Reforge Stones (+ Sword/Armor/Mining Tool/Equipment lists), Reforge Anvil, Blacksmith, Anvil (+UI), Enchantments, Ultimate Enchantments, Stacking Enchantments, Enchantment Table/UI, Experimentation Table (+UI), Experiments, The Hex, Hot Potato Book, Fuming Potato Book, The Art of War, The Art of Peace, Farming for Dummies, Bookworm's Favorite Book, Polarvoid Book, Jalapeno Book, Silex, Wood Singularity, Transmission Tuner, Etherwarp Conduit, Book of Stats, Book of Progression, Pets, Pet Items, Pet Upgrades, Pet Candies, Tier Boost, Kat, Autopet, Pet Luck, Accessories, Accessory Bag (+UI), Magical Power, Accessory Powers, Power Stones, Maxwell (+UI), Enrichments, Armor, Armor/Sets, Armor/Dungeon Sets, Equipment, Equipment Menu (+UI), Wardrobe (+UI), Star Upgrades, Master Star, Essence, Dungeon Items, Gear Score, Gemstone, Gemstone Slot (+Stats, Format), Hyperion, Terminator, Power Orbs, Item Status.
>
> Wiki hygiene note: the wiki is a snapshot and some pages carry old dates (for example the armor set tables are 2024 data). Treat every number below as "wiki value at snapshot", and let the mod read the live tooltip or the Hypixel API whenever a value matters. Things the wiki could not confirm are tagged `[unverified]`.

## Overview

Almost everything in SkyBlock ends up as an item with a long tooltip: a name coloured by rarity, a stat block, enchantments, abilities, a gear score line (dungeon gear) and a last line such as `LEGENDARY SWORD`. Progression is mostly "get a better base item, then stack upgrades on it". The upgrade layers, roughly in the order a player meets them:

1. Base item (crafted, dropped, bought), with a base rarity.
2. Rarity: Recombobulator 3000 (+1 rarity, once).
3. Reforge: random Blacksmith reforge, or a Reforge Stone for a specific one.
4. Enchantments: Enchantment Table (up to V), enchanted books, one Ultimate enchant, stacking enchants (Bits shop), Experimentation Table books (VI/VII).
5. Modifier books and consumables: Hot Potato / Fuming Potato Books, The Art of War/Peace, Farming for Dummies, Bookworm, Polarvoid, Jalapeno, Silex, Wood Singularity, Transmission Tuner, Wither Scrolls, Power Scrolls, Mana Disintegrator.
6. Dungeon track: Essence star upgrades (up to 5, up to 15 with Crimson Essence), Master Stars (5 more, Master Mode only), gear score.
7. Gemstones in slots (Gemstone Grinder).
8. Around the item: pets with pet items, the Accessory Bag with Magical Power and Powers, armor sets with set bonuses, equipment slots, the Wardrobe.

The Hex (Hub NPC location, needs Museum Milestone 8) is the game's own "one-stop shop" for most of layers 3-7 and shows per-item upgrade progress (see What the game shows). That is the natural data source for an "upgrade audit" feature.

## Mechanics

### Rarity

| Rarity | Colour (wiki) | Notes |
| --- | --- | --- |
| COMMON | white | Auction/BIN start price cannot exceed 5x NPC sell price by default (also Uncommon) |
| UNCOMMON | green | |
| RARE | blue | |
| EPIC | dark purple | |
| LEGENDARY | gold | |
| MYTHIC | light purple (pink) | Usually reached by recombobulating a Legendary. Base Mythic items: Divan's Drill, Cake Soul, David's Cloak, Scorched Books, Diamond Magmafish, Complete Century Cake Bundle, Plasma Bucket, some pet upgrades, dyes, Rift items |
| DIVINE | aqua | Replaced SUPREME on 2021-09-13. Only base-Divine item: Celestial Starstone. Divine reforge stats exist only for mining reforges; for other reforges Divine gives no stats, only the reforge ability |
| SPECIAL | red | Trophy/cosmetic/event items. Reforge stats equal Mythic. Special accessories give the MP of Common. Changed from pink to red 2020 |
| VERY SPECIAL | dark red | Target of recombobulating Special or Ultimate items. Reforge stats equal Mythic. VS accessories give the MP of Uncommon |
| ULTIMATE | (added 2023-12-05) | Used for skins that change appearance (example: Caduceus Mender Skin) |
| ADMIN | (added 2022-06-23) | Admin-only items |

Order on the wiki: Common, Uncommon, Rare, Epic, Legendary, Mythic, Divine, Special, Very Special, Ultimate, Admin. Removed: SUPREME. Pets only use Common to Mythic. Rarity drives reforge strength and cost, gemstone strength, accessory Magical Power and pet score.

Oddities: Jerry Barn Skin shows "LEGENJERRY" (equal to Legendary). Most Legendary weapons have a unique UUID (anti-dupe, prevents stacking).

### Recombobulator 3000

- Item: Legendary Dungeon item. Sources: Obsidian and Bedrock post-boss chests on Catacombs F1-F7 (chest cost 6,000,000 coins on every floor; it was 5M before patch 0.18.5), or collection reward for 250 boss kills.
- Drop chances from the wiki (Obsidian, normal / S+): F1 2.94 percent, F2 3.33/4.47, F3 2.4, F4 3.61, F5 1.86 (Bedrock 2.8/3.0), F6 1.3 (Bedrock 5.91/6.42), F7 0.63 (Bedrock 3.96/4.29). Master Mode is higher (up to 7.86 percent on M6 Bedrock).
- Applied at an Anvil (the Reforge Anvil was discontinued 2026-03-31, anvils took over) or at the dungeon Blacksmith (Malik). Once per item, not counted as a reforge. Reforges before or after are boosted by the new rarity.
- Chain: Common > Uncommon > Rare > Epic > Legendary > Mythic > Divine > Special > Very Special. Ultimate to Very Special only through Centauri's "Max Items" on the Rift Dimension. Pets and pet items cannot be recombobulated.
- Since 2021-12-20 non-gear items can be recombobulated again (the 2021-10-20 restriction was reverted).
- Stackable storage (sacks, Bazaar) drops the NBT, so the rarity returns to the original.
- Auto Recombobulator (Legendary dungeon accessory, F7 Bedrock chest 10M, 0.54 percent normal): 1 percent chance to recombobulate gear/accessory mob drops. Items it handled count as already recombobulated.
- Book of Progression (accessory) ignores recombs: if recombed it reverts and prints "Congratulations! Your Book of Progression has been upgraded to ..." style messages (see the page's chat line below).

### Reforging

- One reforge per item, replaceable. Applies to weapons, armor, tools (not shovels), equipment. Accessory reforges were removed 2022-04-20 (replaced by Accessory Powers).
- **Blacksmith (random).** All options for the item class have equal chance; the result is only shown after payment. First reforge on a profile costs 10 Coal, afterwards by rarity:

| Rarity | Cost (coins) |
| --- | --- |
| Common | 250 |
| Uncommon | 500 |
| Rare | 1,000 |
| Epic | 2,500 |
| Legendary | 5,000 |
| Mythic | 10,000 |
| Divine | 15,000 |
| Special | 25,000 |
| Very Special | 50,000 |

- **Reforge Stones:** apply one fixed reforge. Applied via Malik (dungeon hub and Catacombs Entrance) or the Blacksmith's advanced menu; the cost to apply depends on item rarity (range shown per stone below, lowest to highest rarity) and many stones have a Mining level requirement (that is the wiki's "Mining LVL Req." column). Reforge Stones can be sold to merchants and the Bazaar.
- **Reforge Anvil:** was a private-island block (2M coins from the Smithmonger). Discontinued in patch 0.24.3 (2026-03-31): blocks no longer work, clicking one sends "Reforge Anvils have had their functionality replaced with Anvils. You may break this block and sell it to an NPC!". Reforging now happens in a normal Anvil (the Reforge UI) or at Malik/Blacksmith.
- Reforge stats scale with rarity (table of 7 columns Common..Mythic; Divine/Special/Very Special follow the Mythic or special rules above). Reforge ability potency "scales with rarity" for some (for example Renowned gives +1 percent all stats).
- Upgrades usually keep the reforge on craft; exceptions exist (example: Vampire Mask + Witch Mask merge). The crafting output tooltip tells.
- Duplicate prefixes: pieces whose names collide with a reforge use another prefix with the same stats (for example Very = Wise for Wise Dragon Armor; Highly = Superior; Extremely/Thicc = Heavy; Absolutely = Perfect; Even More = Refined on Refined Mithril/Titanium pickaxes).

**Reforge stone list (wiki, by item class).** Name (Reforge): effect, source. Apply costs given low-high by rarity.

Swords/melee weapons:

| Stone (reforge) | Notes | Apply cost | Mining req |
| --- | --- | --- | --- |
| Jerry Stone (Jerry's) | AOTJ only; crit chance, crit dmg, strength; Jerry Box | 1-3 coins | 1 |
| Dirt Bottle (Dirty) | any melee; attack speed, strength, ferocity; Smithmonger 100k | 1k-75k | 10 |
| Dragon Claw (Fabled) | strength, crit dmg; Fabled Bonus: crits can deal up to 15 percent extra (nerfed from 20 percent 2022-02-02); Ender Dragon drop | 60k-2M | 22 |
| Suspicious Vial (Suspicious) | +15 damage; F3 chest | 60k-2M | 23 |
| Midas Jewel (Gilded) | Midas Sword/Staff only; King Midas drop; kill = chance to grant coins | 5M-10M | 25 |
| Warped Stone (Warped) | AOTE/AOTV only; F5 chest | 5M | 26 |
| Wither Blood (Withered) | +1 strength per Catacombs level; F7 Necron chest or Necron I unlock | 10k-60k | 30 |
| Bulky Stone (Bulky) | health, defense; Treasure Hunter quests | 100k-1M | 25 |
| Entropy Suppressor (Coldfused) | strength/crit dmg only with Wisp equipped; fire pillar bonus | 60k-2M | 20 |
| Full-Jaw Fanging Kit (Fanged) | every 7th melee hit +100 percent damage | 10k-250k | 13 |

Armor (any armor unless noted): Candy Corn (Candied, Spooky Festival candy chance), Deep Sea Orb (Submerged, crit chance + fishing speed + SCC), Rare Diamond (Reinforced, defense), Molten Cube (Cubic, -2 percent Nether damage), End Stone Geode (Hyper, 1-6 percent speed 5s), Premium Flesh (Undead, -2 percent undead damage), Red Nose (Ridiculous, helmets, crit-chance for defense "fart" ability), Necromancer's Brooch (Necrotic, intelligence), Dragon Scale (Spiked, all stats), Jaderald (Jaded, mining speed + mining fortune), Red Scarf (Loving, chestplate, +5 percent ability damage), Diamond Atom (Perfect, +2 percent defense), Dragon Horn (Renowned, +1 percent all stats, Superior Dragon drop), Giant Tooth (Giant, health; F6 chest), Sadan's Brooch (Empowered, +10 percent healing on others in dungeons), Precursor Gear (Ancient, +1 crit dmg per Catacombs level, Necron rare), SkyMart Brochure (Bustling), Overgrown Grass (Mossy), Mangrove Gem (Groovy, Foraging Fortune).

Mining tools: Black Diamond (Fruitful), Lapis Crystal (Magnetic), Diamonite (Fleet), Pure Mithril (Mithraic), Dwarven Geode (Auspicious, +8 mining fortune), Andesite Whetstone (Refined, 0.22 percent enchanted drop), Petrified Starfall (Stellar), Scorched Topaz (Heated: per Heat), Amber Material (Ambered), Gleaming Crystal (Lustrous), Frigid Husk (Glacial, per Cold). Mostly cast at the Forge, Mining level 2 to 30.

Equipment (any rarity): Blaze Wax (Waxed), Meteor Chunk (Fortified), Searing Stone (Strengthened), Shiny Prism (Glistening), Flowering Bouquet (Blooming), Burrowing Spores (Rooted), Dwarven Treasure (Royal), Blazen Sphere (Blazing), cloak-only Presumed Gallon of Red Paint (Blood-Soaked). Other class pages exist (Pickaxe, Axe/Hoe, Bow, Fishing Rod, Vacuum) and were not expanded here. Reforge stone adds since 2025: Calcified Heart (Calcified), Moonglade Jewel (Moonglade), Shriveled Cornea (Bloodshot), Squeaky Toy (Squeaky), Blazen Sphere (Blazing, 0.20.6).

Accessory stones from before 0.13 became Power Stones (below).

### Anvil and The Hex

- Anvil menu "Anvil": left slot "Item to Upgrade", right slot "Item to Sacrifice", centre `Combine Items`. No more vanilla anvil-use counter; combining books of the same level +1 level costs XP levels as the book's apply cost. An enchanted item + same-level book levels the enchant without XP and gives no Enchanting XP. Items cannot be renamed.
- To get a V book from I books takes 16 (each step needs two of the same level).
- **The Hex** (Hexatorum, Hub): examine any item, shows what it can still take and can buy/apply it for you (using inventory/storage items or Bazaar coins). Requires Museum Milestone 8. Books tab needs Carpentry 20; star upgrades and gemstones need Carpentry 25. Handles: Enchantments, Ultimate Enchantments, HPB/FPB, Book of Stats, Art of War/Peace, Farming for Dummies, Bookworm, Polarvoid, reforge, Recombobulator, Master Stars, Wither Scrolls, Transmission Tuner, Silex, Wood Singularity, Mana Disintegrator, Jalapeno Book, Power Scrolls, Enrichments (Legendary+ accessories), dungeonizing and stars, gemstones. It can remove enchants (except stacking ones that have levelled past base).

### Enchantments

- Enchantment Table menu "Enchant Item": item on the left, list of valid enchants, XP-level cost per level, **Bookshelf Power** gate (max 20; an Enchanted Bookshelf counts as 15 bookshelves). Table only offers up to level V. Costs: usually 30-50 levels for the top table level, a few reach 75 (First Strike IV). Conflicting enchants swap (Syphon vs Life Steal; Drain vs Life Steal/Mana Steal; First Strike vs Triple Strike; Execute vs Prosecute; Giant Killer vs Titan Killer). Clicking the same level removes it for the same XP cost and still gives Enchanting XP.
- Buttons in that menu: `Enchantments Guide` (book), `Sort` (Default, Missing Enchantments First, A to Z, Z to A), `Bookshelf Power: N`.
- Level VI/VII (and Life Steal IV and similar) cannot be made at the table or by combining V books. Sources: Experimentation Table (Superpairs), Dark Auction, Darker Auction, Tomioka, collections, slayer collections (for example Critical VI from Wolf Slayer 4, Bane of Arthropods VI from Spider Slayer 4, Fire Aspect III from Blaze Slayer 5), Pearl Dealer (Ender Slayer VI, Gravity VI), Community Center Bits shop. Books crafted from collections are one level below the table max.
- Higher levels are sold on the Bazaar as `Enchanted Book` items.
- **Ultimate Enchantments**: purple bold, one per item (new overwrites old), applied at an Anvil, apply cost shown on the book (example from the wiki: The One V 266 levels, Quantum V 91 levels). Wiki list: Bank, Bobbin' Time, Chimera, Combo, Crop Fever, Duplex, Fatal Tempo, First Impression, Flash, Flowstate, Habanero Tactics, Inferno, Last Stand, Legion, Missile, No Pain No Gain, One For All, Refrigerate, Rend, Soul Eater, Swarm, The One, Ultimate Jerry, Ultimate Wise, Wisdom. Selected values:
  - Bank I-V: saves 10/20/30/40/50 percent of coins on death, +0.5 coins per kill per level; stacks additively across armor pieces (needs sum of 10 for 100 percent). Enchanting 16. Post-boss chest.
  - Chimera I-V: copies 20 percent per level of the active pet's stats (V = 100 percent). Enchanting 31. Rare Minos Inquisitor drop. Pairs with the pet system below.
  - Combo: +1 percent damage per kill (up to 2 kills x level) within 2s x level. Enchanting 24.
  - Duplex (bow): second arrow 4 percent per level; fire damage. Rare Inferno Demonlord drop. Enchanting 28.
  - Fatal Tempo, Inferno: Kuudra-sourced; Enchanting 37.
  - Last Stand: +5 percent defense per level under 40 percent health. Legion: +0.07 percent per player per level (max 20 players) within 30 blocks. Swarm: +2 percent damage per enemy within 10 blocks (max 10). Wisdom: +1 intelligence per level for each 5 exp levels, cap 20 per level. Soul Eater, One For All, Ultimate Wise, Ultimate Jerry (AOTJ base damage +1000 percent per level), The One (+0.5 health, +0.1 strength per maxed collection; the equipment example shows "+1 health and +0.2 strength per maxed out collection" at level V), Bobbin' Time (+0.2 percent Fishing Stats and +0.2 Tracking and Magic Find on Sea Creatures per level per bobber within 30 blocks, max 5, Bobbin' Time III on Silver Hunter Leggings, 2026-12-17).
- **Stacking enchantments** (cannot be combined at the Anvil; level up by doing the task; sold in the Community Center Bits shop for 4,000 Bits each, Hecatomb 6,000 Bits):

| Enchant | Item | Progress is counted in | Milestones to level II..X |
| --- | --- | --- | --- |
| Absorb | axes | logs broken (+1 Foraging Wisdom, +2 Foraging Fortune per level) | 1k, 5k, 25k, 100k, 300k, 1.5m, 5m, 25m, 50m |
| Champion | swords | Combat XP (+Combat Wisdom; coins and 7+ exp orbs on 2nd hit) | 50k, 100k, 250k, 500k, 1m, 1.5m, 2m, 2.5m, 3m |
| Compact | pickaxes, drills | blocks mined (+1 Mining Wisdom per level, 0.1-0.6 percent enchanted-drop chance) | 100, 500, 1.5k, 5k, 15k, 50k, 150k, 500k, 1m |
| Cultivating | hoes, axes | crops broken (+1 Farming Wisdom, +2 Farming Fortune per level) | 1k, 5k, 25k, 100k, 300k, 1.5m, 5m, 20m, 100m |
| Expertise | fishing rods | sea creature kills with that rod (+2 Fishing Wisdom, +0.6 SCC) | 50, 100, 250, 500, 1k, 2.5k, 5.5k, 10k, 15k |
| Hecatomb | helmets | S runs (+0.28 to 1 percent Cata XP, +0.56 to 2 percent class XP, + health per 10 cata levels) | 2, 5, 10, 20, 30, 40, 60, 80, 100 S runs |
| Toxophilite | bows | Combat XP (extra combat XP, crit chance) | 50k to 3m like Champion |

- Other sample enchant values (wiki): Giant Killer actual max damage increase is 2.5 to 17.5 percent (I-VII), the 25 percent in its text is the HP-ratio cap; Dragon Hunter V costs 16M coins to make; Fire Aspect deals 3 percent of damage per level per second; Cleave up to 5 percent per level in 3.5+0.5 per level blocks; First Strike 25 percent per level on first hit; Divine Gift +2 MF per level from the Regalia Room (25M for level I).
- `Experience`, `Chance`, `Blessing`, `Charm` etc. exist; the full alphabetic list sits on Enchantments/TOC (about 100 enchants). Admin-only absurd levels (Protection 50, Growth 1000) exist on admin items, they matter only as "do not trust a level cap" when parsing.

### Experimentation Table and Experiments

- Table furniture (Rare), recipe unlocked at Enchanting 10: 8 Oak Log + 1 Experience Bottle. Placed on the private island, one at a time. Experiments reset every day at 12:00 AM GMT (7 PM EST). Three charges per day (one per Main Experiment); extra resets cost 50 levels + 150 Bits, 100 levels + 300 Bits, 200 levels + 500 Bits (halved XP costs in 0.20.1).
- Two **add-on** experiments must be played before the **main** experiment Superpairs; add-ons grant extra Superpairs clicks.

| Add-on | Tiers and requirement | XP per note/number (cap) | Extra Superpairs clicks |
| --- | --- | --- | --- |
| Chronomatron (repeat the colour/note sequence; rewards stop after chain 15, game ends at 49) | High (3 colours, Enchanting 20) 1,500 (22,500); Grand (5, 25) 2,500 (37,500); Supreme (7, 30) 3,500 (52,500); Transcendent (8, 35) 4,500 (67,500); Metaphysical (10, 40) 6,000 (90,000) | | chain 5: +1, 9: +2, Metaphysical also chain 12: +3 |
| Ultrasequencer (numbers shown 2s, click in order; max after 20 numbers; colours cycle white, light blue, blue, purple, magenta, pink, red, orange, yellow, lime, green, cyan, repeat every 12) | Supreme 7x3 (Enchanting 25) 3,500 (70,000); Transcendent 7x4 (30) 5,000 (100,000); Metaphysical 9x4 (40) 7,000 (140,000) | | series 5: +1, 7: +2, Metaphysical 9: +3 |

| Superpairs tier | Grid | Completion XP | Pair XP | Bottles | Book levels | Clicks | Enchanting req | Start cost (levels) |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Beginner | 7x2 | 75k | 3.5k-20k | Experience Bottle 10-30 | IV-V | 10 | 10 | 25 |
| High | 5x4 | 200k | 10k-60k | Grand 5-20, Titanic 1 | IV-VI | 12 | 20 | 50 |
| Grand | 5x4 | 300k | 15k-90k | same | V-VI | 12 | 25 | 75 |
| Supreme | 7x4 | 400k | 60k-130k | Grand 5-20, Titanic 1-2 | V-VI (tiny chance VII) | 14 | 30 | 100 |
| Transcendent | 7x4 | 500k | 80k-155k | same | V-VI (very rare VII) | 16 | 40 | 200 |
| Metaphysical | 7x4 | 600k | 100k-200k | same | V-VI (rare VII) | 12, add-on clicks doubled | 50 | 350 |

- Power-ups in Superpairs: "+1 Click, +(XP)", "+3 Clicks", "Instant Find", "+1 Click, Powerup for next click". Same enchant may appear at two levels in one game. Guardian Pet Mythic perk "Lucky Seven" raises ultra-rare book chance up to 7 percent. RNG Meter (added 0.21.1): pick a target reward, every 1,000 Enchanting XP from Superpairs gives 1 point.
- Progress is lost if the server reboots mid add-on. Wiki says solver mods (Danker's, NEU, ChatTriggers) exist and the Ultrasequencer colour pattern allows manual solving.
- Experience Bottle GUI "Bottles of Enchanting": Experience Bottle 35 orbs, Grand 6,600, Titanic 1,100,000, Colossal 2,200,000 (values shown on the Experimentation Table UI; the Hex UI shows earlier values, 19/3,540/590,000/1,180,000, so these change over time).

### Potato books and other modifier books

| Item | Targets | Effect | Limit | Source |
| --- | --- | --- | --- | --- |
| Hot Potato Book (Potato VIII collection, recipe 3 Paper + 1 Enchanted Baked Potato; also dungeon chests) | armor | +4 health, +2 defense per book | 10 | no XP needed; Blaze pet "Fusion-Style Potato" doubles |
| Hot Potato Book | weapons/axes | +2 damage, +2 strength per book | 10 | |
| Fuming Potato Book (dungeon chests only; **since 2026-01-27 requires 10 HPB applied first**) | same | same per book (maxes at +60 health +30 defense or +30 damage +30 strength with all 15) | 5 | Blaze perk doubles it too |
| The Art of War | weapons/axes | +5 strength | once | Piggy shop in Year of the Pig: 5M coins + 256 Shiny Shard + 1 Enchanted Grilled Pork (price cut 2026-02-18) |
| The Art of Peace | armor | +40 health | once | Regalia Room, 50M coins, Gilded Museum rank + Shen's Regalia |
| Farming for Dummies | hoes, axes, vacuums | +1 Farming Fortune, shown as dark green `(+N)` | 5 (extras consumed with no effect) | 3.14 percent from Shiny Pig |
| Bookworm's Favorite Book | vacuums | +10 damage | 5 | 2 percent Earthworm |
| Polarvoid Book | drills | +10 mining speed per book, first one also +5 mining fortune | 5 | Living Metal Heart V craft |
| Jalapeno Book | deployables (Power Orbs, flares) | +5 crit damage and +1 crit chance to buffed players | once | Chili Pepper VII craft |
| Mana Disintegrator | wands, deployables | -1 percent mana cost | 10 | |
| Silex | pickaxes, drills (not Stonk) | +5 Efficiency levels | 5 | Hard Stone VII |
| Wood Singularity | axes | +25 Foraging Fortune (formerly +100 strength on wooden swords, removed) | once | Master Tactician Funk |
| Transmission Tuner | AOTE, AOTV, Etherwarp Conduit, Sinseeker Scythe | +1 block teleport range per tuner (a bug makes it +2) | 4 | rare Voidgloom Seraph T3+ drop (about 2.2 percent), Enderman Slayer 3 |
| Etherwarp Conduit + Merger | AOTE/AOTV | right-click-sneak Etherwarp, 57 blocks (61 with 4 tuners), 180 mana, 1 soulflow | | Enderman Slayer 7 craft |
| Book of Stats | weapons | kill counter, cosmetic | | Bingo shop 5 points |

Hot Potato lore: item-name suffix unknown; the stat lines show `(+N)` in yellow after the base stat (see Armor example lines `Health: +244 (+4)` in yellow). Farming for Dummies uses dark green `(+N)`. Reforge parentheses are blue, gemstones listed separately, dungeon star bonus in dark gray.

### Dungeon items, stars, master stars, gear score

- **Dungeonizing/Star Upgrades** happen at Malik (dungeon hub or Catacombs Entrance), Igor (Dragontail Blacksmith) or Alwin (Scarleton) through the `Essence Guide`/essence crafting menu. Costs are Essence plus sometimes fragments or items.
- Stars: gold `✪` default. Dungeon items: +10 percent of their base stats per star while in Dungeons (5 stars max). The star bonus is displayed in dark gray parentheses after the stat, for example `Strength: +26.5 (+46.75)` for a 5-star item. Outside Dungeons each star gives +2 percent. Crimson Isle items: +2 percent per star, up to 15 stars with Crimson Essence; stars 6-10 show as pink `✪`, stars 11-15 as aqua `✪`. Some items cap differently (Dojo belts 2/4/6/8/10/12, Magma/Inferno/Hellfire rods 3/7/10).
- **Master Stars** (Epic, from Master Mode F3-F7 reward chests, item tier is two floors lower than the floor: F3 gives First): applied at an Anvil to a 5-star dungeon item; shown as red `➊ ➋ ➌ ➍ ➎` after the gold stars. +5 percent of stats per star, only in Master Mode. Apply XP: 300, 350, 400, 450, 500 levels. Drop chances (Obsidian chest): First M3 2.6 percent, Second M4 2.78, Third M5 0.3 (Bedrock 0.69), Fourth M6 0.64 (Bedrock 0.59), Fifth M7 0.32. Chest costs 5M to 9M.
- Mob-dropped dungeon items get quality stat rolls: `Stat = Base x (1 + r/100)` with r from (1 + essence looting) up to 50; a 50 percent roll upgrades rarity. Floor tier: Entrance 0, F1 1 ... F7 7, Master Mode adds 3 (M1 = 4 ... M7 = 10).
- **Gear Score**: arbitrary estimate for dungeon armor and weapons; includes reforge, enchants, stars, all modifiers (Recomb, HPB, FPB, master stars). No effect on stats; capped at 5000. Tooltip examples: `Gear Score: 530` unstarred, `Gear Score: 560 (969)` for a 5-star item (second number is the dungeon-boosted score).
- Dungeon armor wiki table (stats listed as in the wiki 2024 snapshot): Wither Armor lines (Necron's, Storm's, Goldor's, Maxor's, plain Wither) all grant the "Witherborn" set bonus (a wither minion every 30s, up to 1, -10 percent wither damage per piece). Shadow Assassin (F5): +1 strength per kill, +10 strength for 10s after teleport. Adaptive: +2 percent stats per 5 Catacombs levels. Necromancer Lord (F6): Soul Whisper. Dungeon "Lord" sets give per-minute stacks. Skeleton/Zombie class sets are lower tier.
- Hyperion (Legendary sword, crafted from Necron's Blade + 8 L.A.S.R.'s Eye): damage 260 (310 max), strength 150, intelligence 350 (450 max), ferocity 30, +1 damage and +2 intelligence per Catacombs level, +50 percent vs Wither mobs; 5 gemstone slots (1 Sapphire, 1 Combat with unlock costs); essence upgrade costs 150/300/500/900/1,500 Wither Essence; Scylla, Astraea, Valkyrie are siblings via 8 of Jolly Pink Rock/Diamante's Handle/Bigfoot's Bola. Wither Scrolls (Implosion etc.) add right-click abilities. Reforges Heroic/Suspicious pair well.
- Terminator (Legendary bow, Enderman Slayer 7 recipe, Catacombs 27 as dungeon item): damage 310, strength 50, crit damage 250, attack speed 40; shortbow, 3 arrows per shot, crit chance divided by 4, `Salvation` left-click beam after 3 hits (1 soulflow, 0.25s cooldown, up to 5 enemies, always crits).

### Gemstones in gear

- 12 gemstone types: Ruby (health), Amethyst (defense), Jade (mining fortune), Sapphire (intelligence), Amber (mining speed), Topaz (pristine), Jasper (strength), Opal (true defense), Onyx (crit damage), Aquamarine (fishing speed since 0.22; was sea creature chance), Citrine (foraging fortune), Peridot (farming fortune).
- Tiers: Rough (white), Flawed (green), Fine (blue), Flawless (dark purple), Perfect (gold). Craft 5 grid-style: 80 of the previous tier each (Flawed needs Gemstone collection 2, Fine 5, Flawless 9, Perfect 10 plus Heart of the Mountain 5 and is forged from 5 Flawless plus crystal in 20h).
- Slot types: the 12 single-gem slots plus Combat (Ruby, Amethyst, Sapphire, Jasper, Onyx, Opal), Defensive (Ruby, Amethyst, Opal), Mining (Jade, Amber, Topaz), Universal (any). Stats depend on gem type, tier and **item rarity** (Common..Divine; wiki table: Ruby Rough Common +1 up to Mythic/Divine +7; Perfect much higher). Talisman of Power line gets half.
- Applied at the Gemstone Grinder near Geo; locked slots may need coins/items to unlock (shown as `Cost to Unlock`). Removal cost: Rough 1, Flawed 100, Fine 10,000, Flawless 100,000, Perfect 500,000 coins.
- Tooltip: locked slot is all dark gray `[X]`; unlocked empty slot gray icon with dark gray brackets; applied slot shows the slot icon coloured by gem type (Ruby red, Amethyst dark purple, Jade green, Sapphire cyan, Amber gold, Topaz yellow, Jasper light purple, Opal white, Onyx dark gray, Aquamarine dark aqua, Citrine dark red, Peridot dark green) with brackets coloured by tier (white, green, blue, dark purple, gold). Example line in tooltips: `[❁]` slots; the Armor example shows `[❁]` turn to `[❁]` in gold/light purple when filled.
- Items made before 2021-09-13 have all slots unlocked.

### Pets

| Fact | Value (wiki) |
| --- | --- |
| Rarities | Common to Mythic (Mythic only 15 pets, via a pet upgrade item; Bingo pet only via Tier Boost) |
| Max level | 100; Golden Dragon, Jade Dragon, Rose Dragon go to 200 |
| Perks | Legendary pets usually have 3 perks, some have 4 or 5 |
| Skills | 8 skill families: Combat, Mining, Fishing, Foraging, Farming, Enchanting, Alchemy, Taming; Bingo Pet is All Skills; Wisp is Gabagool; Montezuma Fractured Soul |
| Count | 81 pets on main profiles (80 on non-Bingo) as of the 2026-04 page |
| Pet Score | Common 1, Uncommon 2, Rare 3, Epic 4, Legendary 5, Mythic 6, +1 more for max level; only the best copy of each pet counts; each score point is 3 SkyBlock XP |
| MF from score | 10: +1, 25: +2, 50: +3, 75: +4, 100: +5, 130: +6, 175: +7, 225: +8, 275: +9, 325: +10, 375: +11, 450: +12, 500: +13 |
| Pet stat display | tooltip numbers round **down**, the SkyBlock profile rounds properly |
| Commands | `/pets`, `/petsmenu`, `/petmenu`, `/viewpetsmenu`; SkyBlock Menu button |
| NPC house | Pet Care in the Hub village: Bea (Bee pets), Zog (pet items), Kat (rarity), George (sell pets, raises Taming cap), Fann (training) |

**XP gain** (summoned pet, per skill XP gained; the x factors multiply):

| Source | Effect |
| --- | --- |
| Taming level | +1 to +60 Pet Growth |
| Diana pet XP perk | +25 Pet Growth (x1.35 before 0.28) |
| Pet items | +10 to +60 Pet Growth (x1.1 to x1.5 before 0.28; mostly for one skill) |
| Beastmaster Crest | +0.1 to +5 Pet Growth |
| Reindeer Pet | +1 to +100 Pet Growth by level (x2 before 0.28) |
| Fishing and Mining XP | x1.5 |
| Battle Experience attribute | +1 to +10 Pet Growth (combat) |
| Different skill than the pet's | x0.33 (Owl always, Bingo never) |
| Alchemy/Enchanting XP when pet is not that skill | x0.08333 |

Carpentry, Taming, Dungeoneering, Runecrafting and Social XP never give pet XP. Since patch 0.28 (2026-12-08) each point of Pet Growth is +1% pet XP; how the sources add up is not confirmed (see [guides/pets.md](guides/pets.md), open question 1), so the old "10.206x" total no longer holds. Wisdom stats boost pet XP gain from that skill.

**Exp Share:** 1 slot by default, 2 more while Diana's "Sharing is Caring" perk is active. Share percent: 0.2 percent per Taming level (up to 12 percent), Exp Share item +15 percent, +10 percent from Sharing is Caring and +10 percent from the Why Not More attribute, total 47 percent. The shared XP still applies the 0.33 wrong-skill factor and the 1.5 fishing/mining factor; only works while a pet is summoned.

**Pet food / candy:** feed with right-click on the pet in hand. Max 10 candies per pet (hidden from the tooltip for Legendary and above since 0.19.3, still in NBT).

| Food | Pet XP |
| --- | --- |
| Simple Carrot Candy | 20,000 |
| Great Carrot Candy | 200,000 |
| Superb Carrot Candy | 750,000 |
| Ultimate Carrot Candy (8 Superb + Ultimate Carrot Candy Upgrade, 8,000 Bits) | 1,500,000 (1,650,000 via Caducous Feeder, which does not count against the 10 and has 2 charges per 20h) |
| Pet Cake (Oringo, Garden) | 10,000, unlimited |
| Chyme (Aranya) | 90,000, unlimited |
| Gabagool tiers (Wisp only) | Crude 100, Fuel 3,200, Very Crude 19,200, Heavy 102,400, Hypergolic 3,276,800 |

The first-pass candy values (Great 100k, Superb 500k, Ultimate 1M) were wrong.

**Fann (training):** Free 20,000-50,000 XP per day (scales with Taming); Light 250,000 (200k coins); Moderate 500,000 (1M); Expert 750,000 (2M); Ultra 1.5M (2.75M); Turbo 2.5M (3M + 500 Bits). A level 100 Owl adds 10 percent.

**Level thresholds `[unverified]`:** the XP-per-level table is produced by an on-wiki calculator module and is not in the text snapshot. The pets menu shows progress on the item, so a mod can read `Progress to Level N: x%` and `XP: cur/needed` from the tooltip instead of embedding the table. Known: level 100 needs on the order of 5.6M XP at Common to 25.35M at Legendary (cumulative), Mythic uses the Legendary table; Golden Dragon 200 adds hundreds of millions `[unverified]`.

**Rarity upgrades:**
- Kat (Pet Care, "Pet Sitter" menu with a pet slot): cost = base price x (1 - 0.003 x pet level), a 0.3 percent discount per pet level; takes real time (not SkyBlock time); level is recalculated from cumulative XP after (example: Rare L86 becomes Epic L81). Taming requirements to reach: Uncommon 1, Rare 5, Epic 10, Legendary 20, Mythic 25. Kat will refuse a pet holding Tier Boost (0.19.3). Kat cannot upgrade Bingo, Grandma Wolf, Kuudra, Montezuma and Wisp pets. Griffins need an upgrade stone for each step ([guides/pets.md](guides/pets.md)).
- Kat Flower (500 Bits) skips 1 day, Kat Bouquet (2,500 Bits) skips 5 days; Enchanted Clock skips 1 hour (48h cooldown).
- Kat NPC chat lines: `[NPC] Kat: I'll get your <pet> upgraded to <rarity> in no time!` / `Come back in <time> to pick it up!`, `I'm currently taking care of your <pet>!`, `You can pick it up in <time>.`, `I was able to upgrade your pet <pet> to <rarity>.`
- Tier Boost (Legendary pet item, 10 Enchanted Iron Block + Tier Boost Core): +1 rarity while held, up to Legendary only (Mythic only on Bingo). Swapping the item reverts it.
- Mythic upgrade items (Legendary to Mythic): Armadillo (Frozen Scute), Baby Yeti (Pocket-sized Igloo), Bat (Vampire Fang from Grim Reaper), Black Cat (Black Woolen Yarn), Enderman (Enderman Cortex Rewriter from Voidling Extremist), Endermite (Mixed Mite Gel), Flying Fish (Radioactive Vial, Lord Jawbus), Guardian (Guardian Lucky Block), Griffin (Mythic Griffin Upgrade Stone), Hermit Crab (Scuttler Shell), Jerry (Jerry 3D Glasses), Mithril Golem (Pure Mithril Gem), Rabbit (Chocolate Syringe), Rat (Rat Jetpack, 50M in Regalia Room), Snowman (Magic Top Hat), Spider/Tarantula (Fake Neuroscience Degree). Eerie pet is the only one upgraded with pet items (Eerie Treat, Eerie Toy).

**Pet items** (one per pet, consumed on use; swapping costs a fee, Super Scrubber from Plumber Joe removes). Selected:

| Group | Items |
| --- | --- |
| XP boosts | since 0.28 as Pet Growth: All Skills Exp Boost +10 / Super-Boost +20; Combat/Farming/Foraging/Mining boosts +15/+30/+45/+60 by rarity, for that skill only; Cretan Urn +30, Hephaestus Urn +60 |
| Stats | Big Teeth +5 crit chance, Bigger Teeth +10; Iron Claws/Gold Claws +40/+50 percent crit stats; Sharpened Claws +15 crit damage, Serrated Claws +25; Hardened Scales +25 defense, Reinforced Scales +40; Spooky Cupcake +30 strength +20 speed; Lucky Clover +7 MF; Yellow Bandana +30 Farming Fortune; Quick Claw (Legendary) +1 mining speed and fortune per 2 pet levels; Dwarf Turtle Shelmet +10 true defense and knockback immunity (Hephaestus +20); Crochet Tiger Plushie +35 attack speed (Hephaestus Plushie +50); Washed-up Souvenir +5 SCC (Hephaestus Souvenir +10); Edible Seaweed +10 fishing speed; Burnt Texts (see wiki) |
| Others | Tier Boost, Exp Share, Textbook, Minos Relic, Antique Remedies, Reaper Gem, Bubblegum etc. exist on the page (not all values read) |

Pet Luck is gone since 0.28 (2026-12-08); Pet Growth, which raises pet XP, took its place (see [guides/pets.md](guides/pets.md)). Before, it boosted pet drop chance: `Chance = BaseChance x (1 + (MagicFind + PetLuck)/100)`. Pets with Pet Luck were Black Cat Omen (0 to +15), Endermite (0 to +10).

**Autopet:** needs at least one Autopet Rules 2-Pack (21,000 Bits each), max 28 rules. Rules (triggers): On login; On gain [Skill] XP; On enter [Island]; On enter combat (any damage dealt or taken); On gain [Collection]; On kill a [Mob] (vanilla form, Mythological Mob, Sea Creature); On select dungeon [class]; On [event] start; On [boss] spawn; On starting a slayer quest; On clicking the experimentation table; On going AFK; On digging a griffin burrow; On opening a winter gift; On throw fishing hook; When you enter Catacombs Floor [floor]. Up to 5 exceptions per rule (except if in/not in island, already has pet, during event, active slayer quest, day of week, slayer boss spawned). The rule "On equip wardrobe slot" was removed in 0.26 (2026-07-08). A 2-tick swap cooldown blocks pet stacking.

Pet skins: cosmetic (texture + particle trail), permanent once applied, fire-sale items; list by year pages 2020-2026.

**Pet-related stats a mod would care about:** Chimera enchant copies active pet stats, Blaze pet doubles HPB/FPB, Golden Dragon is the dungeon pet.

### Accessories, Magical Power and Powers

> **Out of date in places (organizer, 2026-12-24):** Magical Power is called Accessory Power since 0.26.1, and 0.27.3 (2026-11-17) rebuilt the bag: 18 free slots, Redstone +48 instead of 57, Jacobus about 875M instead of 1.76B, Elizabeth's slots only temporary, enrichments +1 Tuning Point. [guides/accessories.md](guides/accessories.md) wins where the two differ.

- Effects and MP only in the inventory or the Accessory Bag; Ender Chest, backpacks, vaults and island chests do not count. A head-worn accessory (player head texture) gives stats but no MP; hatcessories in both head and bag count stats twice.
- **Accessory lines:** only the highest tier of a line counts for stats and MP (Talisman, Ring, Artifact, Relic; Rift line goes on through Crux Talisman, Relic, Heirloom, Chronomicon, Celestial Starstone). Exceptions: Personal Compactors/Deletors act separately, but only one of each grants MP.
- **Accessory Bag** unlock at Redstone collection II; max slots from: Redstone collection up to 57, Redstone Miner 4, Community Center account upgrades 12, Jacobus up to 198 (2 per purchase, total about 1.76 billion coins), Accessory Size attribute 10. Menu title for the bag is `Accessory Bag`, with `To Your Bags` back button. Chat: `Woah! You didn't select an Accessory Bag power! Visit Maxwell the Thaumaturgist in the Hub to fix that ASAP!` and `You had # blacklisted items in your Accessory Bag, they have been deleted! Sorry!`.
- **Magical Power per rarity:** Common 3, Uncommon 5, Rare 8, Epic 12, Legendary 16, Mythic 22, Special 3, Very Special 5. Specials: Hegemony Artifact counts double, Rift Prism +11 (give to Erihann), Abicases +1 per 2 Abiphone contacts, Dungeon accessories double inside Dungeons. Recombobulating bumps MP one step. Each MP is 1 SkyBlock XP. "Max MP" (wiki template) is quoted per patch (0.20.5: 1,709 plus 138 dungeon).
- **Power stat multiplier formula:** `multiplier = 29.97 x (ln(0.0019 x MP + 1))^1.2`. A normal power's stats = base (per power) x multiplier. Example base lines: Fortuitous (default): +3.35 health, +1.2 defense, +4.8 strength, +4.35 crit chance, +4.8 crit damage. Pretty: +10.8 intelligence etc. Power Stone powers also have a "unique power bonus" that does NOT scale with MP.
- **Starter/default powers:** Fortuitous, Pretty, Protected, Simple, Warrior (unlocked by default); Intermediate Commando, Disciplined, Inspired, Ominous, Prepared (Combat 15).
- **Power Stones:** 9 identical stones given to Maxwell unlock a power permanently (also gives SkyBlock XP). Required Combat level in brackets:
  - Starter: Sanguisuge (Displaced Leech, Hemovibe collection V; Combat 10).
  - Intermediate: Sighted (Ender Monocle, Watcher drop, 15), Silky (Luxurious Spool, Arachne/Broodmother, 15), Sweet (Rock Candy, Spooky Festival, 15).
  - Advanced (Combat 20): Adept (End Stone Shulker, rare End node), Bloody (Beating Heart, Blood Room), Crumbly (Fang-tastic Chocolate Chip, Bloodfiend), Forceful (Acacia Birdhouse, Acacia collection IX), Frozen (Glacite Chunk, Mineshafts), Itchy (Furball, Sven T3+), Mythical (Obsidian Tablet, Obsidian IX), Shaded (Dark Orb, F5 chests).
  - Master (Combat 25): Bizarre (Eccentric Painting, Dark Auction), Bubba (Bubba Blister, Bloodfiend), Demonic (Horns of Torment, Mutton IX), Hurtful (Magma Urchin, Crimson Isle minibosses), Pleasant (Precious Pearl, Nucleus).
  - Grandiose (Combat 30): Healthy (Vitamin Death, Catacombs Healthy mobs), Slender (Hazmat Enderman, Voidgloom T3+), Strong (Mandraa, Kuudra Burning+).
  - Marvelous (Combat 35): Scorching (Scorched Books, Inferno Demonlord T2+).
- **Stats Tuning:** every 10 MP gives 1 Tuning Point. Tunable stats: health (+5 per point), defense (+1), speed (+1.5), strength, crit damage, crit chance, attack speed, intelligence. Right-click adds a point, sneak adds 10. Tuning Templates cost 30,000 Bits each.
- **Enrichments:** sold by Elizabeth for 5,000 Bits each: +1 speed, +2 intelligence, +1 crit damage, +1 crit chance, +1 strength, +1 defense, +3 health, +0.5 magic find, +0.3 ferocity, +0.3 sea creature chance, +0.5 attack speed. Only one per accessory, Legendary or higher (also Special/Very Special). Accessory Enrichment Swapper changes all at once. Max 51 enriched accessories as of 0.20.5. Recombobulated Hocus-Pocus Cipher cannot be enriched.
- **Gemstones on accessories:** only the Talisman of Power line (half stats), Pendant of Divan.
- Book of Progression (accessory): upgrades through the SkyBlock levels (25, 75, 150, 225, 300, 400 for Common..Mythic), picks Stacked Healing / Defensive Strongman / Extra Infliction, bonus 0.01 percent per level up to 5 percent at level 500, switching costs 500 coins x level.

### Armor sets and set bonuses

Mechanics: full set bonus applies when all 4 (or more) pieces are worn; "Tiered Bonus" scales with pieces worn. Middle-click an armor piece in the inventory while wearing it to turn the full-set bonus off until you change armor. Sets with more than 4 pieces show progress beside the bonus (0.19.2). Hot Potato, reforge and enchants apply per piece. Sample from the wiki sets pages (stats are base):

| Set | Rarity | Bonus (short) |
| --- | --- | --- |
| Farm Suit / Farm Armor | Common/Rare | speed near farming minions and farming islands; extra crop regrowth |
| Mushroom Armor | Common | night vision, stats tripled at night in the Garden |
| Lapis Armor | Uncommon | +60 health set bonus, +50 percent mining XP per piece |
| Miner Armor | Rare | huge defense in mines, regen 5 percent after 8s out of combat |
| Golem / Fairy / Salmon / Goblin / Arachne's | Rare | absorption, +1 health per fairy soul, water burst, int to mining speed |
| Perfect Armor I-XII | Rare-Legendary | defense only, upgradable (XII 1,060-1,380 defense) |
| Mastiff Armor | Epic | +2,000 health, -4,000,000 defense, +50 health per 1 percent crit damage; crit damage 50 percent less effective |
| Tarantula, Revenant, Reaper | Epic/Legendary | anti-spider/anti-zombie sets with bulwark stacks |
| Armor of Magma, Emerald, Ember, Crystal | Epic | collection or kill stacking, nether lord, light-based stats |
| Glacite, Mineral, Sorrow | Epic/Legendary | mining stats, set bonus per mining level |
| Dragon armors (Young, Old, Wise, Protector, Strong, Unstable, Superior, Holy) | Legendary | blood bonuses; Superior: most stats +5 percent and AOTD ability +50 percent damage; Wise: ability mana cost 2/3; Young: +70 percent speed above 50 percent HP; Strong improves AOTE |
| Final Destination | Legendary | Vivacious Darkness: costs 2 soulflow per 5s in combat for +50 strength, +30 attack speed, +10 speed, intelligence x1.2, +200 ferocity vs Endermen |
| Divan Armor | Legendary | 510 health, 540 defense, 320 mining speed, 120 mining fortune; gemstone slots |
| Crimson sets (Crimson, Hot, Burning, Fiery, Infernal) | Legendary | Dominus: melee kills stack, +0.1 melee range per stack, at 10 stacks a swipe, loses 1 stack per 4s; stat tiers rise by tier (Infernal 1,828 health, 530 defense, 304 strength, 200 crit damage) |
| Magma Lord / Thunder / Diver / Shark Scale | fishing | sea creature related defenses |
| Hunter armors | Uncommon-Legendary | Peace Treaty: immune to sea creatures but cannot catch them; trophy fish chance 5 to 15 percent |
| Tuxedos | Epic-Legendary | Dashing: sets max health (75/150/250) for large damage bonuses |

### Equipment and Wardrobe

- **Equipment:** 4 categories (Necklaces, Cloaks, Belts, Gloves/Bracelets). Equipped from the "Your Equipment and Stats" menu (right-click item in hand, or click it in the inventory while the menu is open). Same upgrade stack as armor (reforge, enchants, Ultimate enchants, Recomb, gemstones, essence, Master Stars).
- Menu `Your Equipment and Stats` (SkyBlock Menu player head, `/equipment`): empty slot names `Empty Equipment Slot` with lore `> Necklace`, `> Cloak`, `> Belt`, `> Gloves / > Bracelet`, plus `Empty Helmet Slot`, `Empty Chestplate Slot`, `Empty Leggings Slot`, `Empty Boots Slot`, `Empty Pet Slot`, `Empty Hand Slot`. Stat category buttons: `Combat Stats`, `Gathering Stats`, `Wisdom Stats`, `Misc Stats`, `Fishing Stats`; also `Active Effects` and `SkyBlock Achievements`. Click a category opens `Your Stats Breakdown`. Unlocked at Combat 5.
- **Wardrobe:** `/wardrobe` or `/wd` (optional page arg since 2023-06), unlocked at SkyBlock level 5. Title `Wardrobe (1/2)` and `Wardrobe (2/2)`; each slot is a column of four slot items (helmet, chestplate, leggings, boots) over a selector row. Locked panes read `Slot N: Locked` with `Requires VIP`, `VIP+` etc. Slots by Hypixel rank: non-rank 2, VIP 5, VIP+ 9, MVP 13, MVP+ 18; Community Center gem upgrades added 9 extra slots 2025-11-21 (slot 2 costs 250 gems, slots 3-9 cost 500 gems each). First time a full set is worn the date is stored in its slot. You cannot modify the currently worn set.

### Other relevant mechanics

- **Item status:** items are Safe, Neutral or Blacklisted (removed on a timer, about every 2 minutes). Same-ID items with the same UUID get blacklisted; that is the dupe check.
- **Power Orbs/deployables:** Radiant (Wolf Slayer 2): heal 1 percent max HP per second, 5 players within 18 blocks, costs 50 percent max mana; Mana Flux (Wolf Slayer 6): +50 percent mana regen, 2 percent heal, +10 strength; Overflux and Plasmaflux above; every orb lasts 60s (lore of patch 0.28 and live tags; the wiki still says 30s for the first two); one deployable buff at a time.
- **Salvage and attributes:** armor pieces can also take Attribute shards (levels 1-10) and runes (cosmetic); only noted by the wiki as upgrade types, details live in the Attributes pages (not read).

## What the game shows

Strings below are quoted from the wiki's captured tooltips/dialogues (colour codes `&` as written by the wiki; the game uses the same `§` colours).

**Rarity line (last tooltip line):** `EPIC DUNGEON CHESTPLATE`, `LEGENDARY DUNGEON CHESTPLATE` etc. A recombobulated item renders `&6&l&kL &6&lLEGENDARY DUNGEON CHESTPLATE &kL` (obfuscated `L` on both sides; the obfuscated glyph is a single character that scrambles). Other seen type words: `RARE NECKLACE`, `RARE SWORD`-style. Reforgeable items end with `This item can be reforged!` above the requirement line; a requirement line reads `❣ Requires Catacombs Floor V Completion.` or `❣ Requires Foraging Skill 12.` or `❣ Requires Heart of the Mountain 10.`

**Name suffixes:** stars `✪✪✪✪✪` gold after name; Master Stars `✪✪✪✪✪➊` with red `➊➋➌➍➎`; stars 6-10 pink, 11-15 aqua.

**Stat lines (example, 5-star Shadow Assassin Chestplate):** `Gear Score: 560 (969)`, `Strength: +26.5 (+46.75)`, `Health: +254.4 (+448.8)`, and with HPB `Health: +244 (+4)` (yellow), reforge `+15` in blue, gem bonuses extra. Full set bonus block: `Full Set Bonus: Shadow Assassin` then lore. Enchant lines are blue; Ultimate is bold light purple `Bank V` with lore and `You can only have 1 Ultimate Enchantment on an item!`. Enchanted Book tooltips include `Apply Cost: 91 Exp Levels` and `Use this on an item in an Anvil to apply it!`.

**Gem slots:** `[❁]`-style brackets (see Gemstones). **Magical Power:** Accessory Bag menu and Maxwell menu.

**Menus:**
- `Anvil` (slots `Item to Upgrade`, `Item to Sacrifice`, `Combine Items`). Reforge flow: `Reforge Item` (Blacksmith). `Enchant Item` (`Bookshelf Power: N`, `Enchantments Guide`, `Sort`). `Bottles of Enchanting` (Experience Bottle, Grand, Titanic, Colossal; `Level When Applied`).
- `Experimentation Table`: `Superpairs` ("Main Experiment ... Play add-ons first!"), `Chronomatron` and `Ultrasequencer` ("Add-on Experiment"), `Pending experiment...` panes, `Experience Bottles` button; add-on lore: Ultrasequencer `1. Number(s) appear for 2 seconds. 2. They all disappear! 3. Click them in order from memory.`
- `Accessory Bag`, `Accessory Bag Thaumaturgy` (Maxwell main menu): power icons (Stick Commando, Iron Sword Disciplined, Lapis Inspired, Prismarine Ominous, Bread Prepared, Gold Ingot Fortuitous, Oxeye Daisy Pretty, Iron Chestplate Protected, Stone Simple, Diamond Warrior) with lore `Starter Power` / `Intermediate Power`, `Stats:`, `You have: 0 Magical Power`, `Click to select power!`. Shortcuts: `Accessory Bag Shortcut`, `Accessories Breakdown` (`22 MP x 0 Accs. = 0 MP` per rarity, `Total: 0 Magical Power`), `Learn Power From Stones` (9 identical stones), `Stats Tuning` (`Every 10 MP grants 1 Tuning Point.`, `Magical Power: 0 / Tuning Points: 0 / Unassigned Points: 0`), `Power Stones Guide` (each power: stone, source, `Combat level required: XXV`, `Learned: Not Yet`), `Tuning Template` (`Cost: 30,000 Bits`).
- `Wardrobe (1/2)`, `Your Equipment and Stats`, `Your Stats Breakdown`, `Pet Sitter` (Kat), `The Hex` (purple panes with obfuscated "Give your mind to The Hex!"; items list `Enchantments 0/26`, `Ultimate Enchantments 0/1`, `Hot Potato Book 0/10`, `Fuming Potato Book 0/5`, `Book of Stats`, `The Art of War`, `Recombobulator 3000`, `Reforge`), `The Hex -> Modifiers`.
- `Pets` menu (title not on the text snapshot; produced by a module): shows pets sorted by rarity then level then name, Pet Score, Autopet rules, Exp Share slots, favourite flag.

**Chat messages:**
- Kat: see lines above. Maxwell: `[NPC] Maxwell: <name>, that's an excellent power!`, `I'm not so sure about this power, it's used by some dark wizards.`, `A wise choice, <name>!`.
- Hex shortcut: `Trying to pull a fast one, eh?!`
- Reforge Anvil block click: `Reforge Anvils have had their functionality replaced with Anvils. You may break this block and sell it to an NPC!`
- Book of Progression: `Congratulations! Your Book of Progression has been upgraded to Common!`
- Accessory bag messages above. Pet autopet, summon and level-up chat strings are not in the wiki snapshot (a text search for several phrasings found nothing), so treat `[unverified]` the commonly seen forms: "You summoned your <pet>!", "You despawned your <pet>!", "Autopet equipped your [Lvl N] <pet>! VIEW RULE", "Your <pet> leveled up to level N!".

**Item data model (for the mod, `[unverified]` on exact Minecraft 26.x component path):** SkyBlock keeps item data in the item's custom data compound (`ExtraAttributes` in older versions, `minecraft:custom_data` in current ones). The SkyBlock item id is the key most references use (`HYPERION`, `RECOMBOBULATOR_3000`, `HOT_POTATO_BOOK`, `PET_ITEM_TIER_BOOST`, `AUTO_RECOMBOBULATOR`, `THE_ART_OF_WAR`, `BOOKWORM_BOOK`, `SIL_EX`, `ROUGH_RUBY_GEM`...), shown on the wiki as bazaar/id field. The wiki confirms: UUID per non-stackable item (dupe check), Recomb is stored in the item NBT (sacks drop it), pet candy used stays in NBT even when the tooltip hides it, Gemstone ids follow `<TIER>_<GEM>_GEM`. Field names beyond that (`modifier`, `enchantments`, `rarity_upgrades`, `hot_potato_count`, `upgrade_level`, `gems`, `petInfo`, `art_of_war_count`...) come from outside the wiki and must be verified against live data.

## Where a mod can help

All of these are display/analysis from read-only data unless marked.

1. **Item upgrade audit / "The Hex view" overlay (high value, safe).** For the held or hovered item show what is missing: recombobulator, reforge vs best reforge, HPB 0-10 / FPB 0-5, Art of War/Peace, stars and Master Stars, gem slots empty or low tier, Silex/Wood Singularity/Transmission Tuner counts, Ultimate enchant, missing enchants. Data: tooltip lines and item NBT plus the static tables above (limits, caps). Mirrors the `The Hex` menu counters (Enchantments x/26, HPB x/10, FPB x/5).
2. **Accessory bag and Magical Power tool (high value, safe).** Total MP and per-rarity breakdown (the `Accessories Breakdown` item gives it), missing accessories, upgrade-line duplicates, cost per MP, recomb candidates (MP +step), missing enrichments, whether the bag selected a power (the "Woah!" message), tuning point balance. Data: Accessory Bag GUI, Thaumaturgy menus, MP formula above, power stat formula `29.97 x ln(0.0019 MP + 1)^1.2`. Also compute the actual stat value of each power at the current MP and compare to the selected one.
3. **Tooltip price/value overlay (safe).** Craft cost, lowest BIN, Bazaar for modifier books, enchant books, Reforge Stones, gemstones; total "upgrade value". Data: item id + Bazaar/auction API.
4. **Pet HUD and advisor (safe).** Active pet, level, progress to next level, estimated XP per hour, candy used (10 max), Kat timer, "wrong pet for this skill" warning (x0.33 penalty), Exp Share overview, Chimera value, Pet Score and MF thresholds. Data: tab list pet widget, Pets menu tooltips, pet NBT.
5. **Reforge advisor (safe).** For item class and rarity list best reforge and where to get the stone, cost to apply (rarity table) and Mining level requirement. Warn on reforge-eligible Divine/Special item rules.
6. **Enchant/Experimentation Table helpers.** (a) Profit overlay for Superpairs rewards and book values, XP-per-reset math (safe). (b) Solvers for Chronomatron/Ultrasequencer/Superpairs that only highlight the answer (gray area, display only; **rules risk**: auto-click versions are macros and must not be built).
7. **Stacking enchant tracker (safe).** Progress bar to next milestone for Champion, Compact, Cultivating, Expertise, Hecatomb, Toxophilite, Absorb using the milestone table above.
8. **Dungeon gear planner (safe).** Star/Master Star cost progress, gear score display, Master Star drop chance and chest cost reminders, Hyperion/Terminator style rules (Catacombs 27 for Terminator).
9. **Armor/equipment/wardrobe helper.** Show set bonus status, Wardrobe layout and "slot X is Y" labels, quick-equip keybind (one click per key press only; **rules risk** if it loops or macros swaps in combat), equipment-slot gaps.
10. **Item protection (safe).** Block accidental drops/sales of valuable items (stars, Master Stars, Recombobulated gear, HPB-heavy), or items with gem slots filled.
11. **Autopet rule viewer (safe).** Show which rule would trigger next and conflicts; cannot add rules automatically.
12. **Performance angle (new, requested):** mod-level FPS work relevant to item/GUI code: cache parsed tooltips and NBT per item stack (hash by uuid+timestamp) instead of re-parsing every frame; avoid per-frame string splits in the Accessory Bag overlay; defer price lookups off the render thread. Not covered by the wiki.

## Open questions

- Pet XP-per-level table and exact Legendary 100 / Golden Dragon 200 thresholds (calculator module not in snapshot).
- Exact `Pets` menu title and the summon/despawn/level-up/autopet chat strings (not found by text search).
- Exact MP/enrichment items on Special/Divine accessories beyond the table; whether Divine accessories can exist outside the Rift.
- Exact Hot Potato / Fuming lore marker colours and whether the unobfuscated rarity glyph on recombobulated items is still a single `L` in the current client.
- Item NBT field names and data-component layout in Minecraft 26.x (not on the wiki).
- Reforge stat tables for each class (the Reforging subpages for Sword, Armor, Bow, Tool, Equipment were found but not read in this pass), and the reforge stats on the "Hunter"/others.
- Enchantment level cost table per enchant (Enchantments/Sword, /Armor, /Bow, /Tool, /Fishing Rod, /Equipment subpages exist and were only sampled).
- Hyperion-style key weapon list by stage beyond the pages read (Swords page 35 KB, Bows, Drills, Fishing Rods pages not read). Early/mid/late progression order would need those.
- Abiphone contacts effect on Abicase MP and the Rift Prism exact rules were only summarised.
- Whether Gemstone Gauntlet, drill parts, and rod parts counters belong to this file or the mining/fishing files (not read).
