# Items, gear and item upgrades

> Sources: community Fandom wiki (hypixel-skyblock.fandom.com), full-text snapshot 2026-12-14. Main pages: Rarity, Recombobulator 3000, Auto Recombobulator, Reforging (+ Prices), Reforge Stones (+ Sword/Armor/Mining Tool/Equipment lists), Reforge Anvil, Blacksmith, Anvil (+UI), Enchantments, Ultimate Enchantments, Stacking Enchantments, Enchantment Table/UI, Experimentation Table (+UI), Experiments, The Hex, Hot Potato Book, Fuming Potato Book, The Art of War, The Art of Peace, Farming for Dummies, Bookworm's Favorite Book, Polarvoid Book, Jalapeno Book, Silex, Wood Singularity, Transmission Tuner, Etherwarp Conduit, Book of Stats, Book of Progression, Pets, Pet Items, Pet Upgrades, Pet Candies, Tier Boost, Kat, Autopet, Pet Luck, Accessories, Accessory Bag (+UI), Magical Power, Accessory Powers, Power Stones, Maxwell (+UI), Enrichments, Armor, Armor/Sets, Armor/Dungeon Sets, Equipment, Equipment Menu (+UI), Wardrobe (+UI), Star Upgrades, Master Star, Essence, Dungeon Items, Gear Score, Gemstone, Gemstone Slot (+Stats, Format), Hyperion, Terminator, Power Orbs, Item Status.
>
> **Brought up to date 2026-12-25 to patch 0.28** (2026-12-08). The guides are newer and own the full tables: [item-upgrades](guides/item-upgrades.md), [enchanting](guides/enchanting.md), [gear-progression](guides/gear-progression.md), [accessories](guides/accessories.md), [pets](guides/pets.md). The rest was checked against the Minecraft Wiki (MCW), the patch notes, item data (NotEnoughUpdates-REPO, MIT) and our recordings of 2026-12-14 on 0.28, marked **[rec]**. Lines marked *(Fandom)* are older and were not checked again.
>
> Let the mod read the live tooltip or the Hypixel API whenever a value matters. What no source confirms is tagged `[unverified]`.

## Overview

Almost everything in SkyBlock ends up as an item with a long tooltip: a name coloured by rarity, a stat block, enchantments, abilities, a gear score line (dungeon gear) and a last line such as `LEGENDARY SWORD`. Progression is mostly "get a better base item, then stack upgrades on it". The upgrade layers, roughly in the order a player meets them:

1. Base item (crafted, dropped, bought), with a base rarity.
2. Rarity: Recombobulator 3000 (+1 rarity, once).
3. Reforge: a random basic one, or a Reforge Stone for a specific one. All reforging needs Mining V since 0.28.
4. Enchantments: Enchantment Table (up to V), enchanted books, one Ultimate enchant, stacking enchants (Bits shop), Experimentation Table books (VI/VII), endcap items that lift one enchant past its cap.
5. Modifier books and consumables: Hot Potato / Fuming Potato Books, The Art of War/Peace, Farming for Dummies, Bookworm, Polarvoid, Jalapeno, Silex, Divan's Powder Coating, Overclocker 3000, Wood Singularity, Transmission Tuner, Wither Scrolls, Power Scrolls, Mana Disintegrator.
6. Dungeon track: Essence star upgrades (5 on dungeon items, 10 on most items that use Crimson Essence, 15 on Infernal Kuudra armor), Master Stars (5 more, Master Mode only), gear score.
7. Gemstones in slots (Gemstone Grinder).
8. Around the item: pets with pet items, the Accessory Bag with Accessory Power (called Magical Power until 0.26.1) and Powers, armor sets with set bonuses, equipment slots, the Wardrobe, and Loadouts that switch all of it at once.

The Hex (in the Hexatorum in the Hub, needs Museum Milestone 8) is the game's own "one-stop shop" for most of layers 3-7 and shows per-item upgrade progress (see What the game shows). That is the natural data source for an "upgrade audit" feature.

## Mechanics

### Rarity

| Rarity | Colour (wiki) | Notes |
| --- | --- | --- |
| COMMON | white | Auction/BIN start price cannot exceed 5x NPC sell price by default (also Uncommon) |
| UNCOMMON | green | |
| RARE | blue | |
| EPIC | dark purple | |
| LEGENDARY | gold | |
| MYTHIC | light purple (pink) | Usually reached by recombobulating a Legendary. Base Mythic items: Divan's Drill, Cake Soul, David's Cloak, Rift Necklace and Safari Belt at their top tier, Scorched Books, Diamond Magmafish, Complete Century Cake Bundle, Plasma Bucket, some pet upgrades, skins and dyes |
| DIVINE | aqua | Replaced SUPREME on 2021-09-13. Only base-Divine item: Celestial Starstone; otherwise a recombobulated Mythic. **Most reforges have their own Divine stats since 0.27.2**; before, only mining reforges did |
| SPECIAL | red | Trophy, cosmetic and event items. Reforge stats equal Mythic *(Fandom)*. Special accessories give **no** Accessory Power and Special pets no Pet Score. Changed from pink to red 2020 |
| VERY SPECIAL | red text, dark red tooltip border | Target of recombobulating a Special item. Reforge stats equal Mythic *(Fandom)*. No Accessory Power since 0.27.3 |
| ULTIMATE | dark red border (added 2023-12-05) | Cosmetics with several variants and a special feature (example: Blazing Crimson Helmet Skin) |
| ADMIN | (added 2022-06-23) | Admin-only items |

Order on the wiki: Common, Uncommon, Rare, Epic, Legendary, Mythic, Divine, Special, Very Special, Ultimate, Admin. Removed: SUPREME. Pets use Common to Mythic, a few are Special or Very Special. Rarity drives reforge stats, gemstone strength, Accessory Power and Pet Score. It no longer changes what a reforge costs.

Oddities: Jerry Barn Skin shows "LEGENJERRY" (equal to Legendary). Most Legendary weapons have a unique UUID (anti-dupe, prevents stacking).

### Recombobulator 3000

- Item: Legendary Dungeon item. Sources: Obsidian and Bedrock post-boss chests on Catacombs F1 to F7 (the chest then costs 5.25M coins on F1, 5.5M on F2, 6M from F3 on), or the collection reward for 250 kills of a dungeon boss.
- Chance per run without bonuses (MCW): 2.9% on F1, 3.2% F2, 4.7% F3, 3.7% F4, then Bedrock 2.6% F5, 6.8% F6 and 4.4% F7. Best in Master Mode: 8.6% from Bedrock on M6.
- Applied at an Anvil or in The Hex. Once per item, not counted as a reforge. Reforges before or after are boosted by the new rarity, and the order makes no difference in cost since 0.27.2.
- Chain: Common > Uncommon > Rare > Epic > Legendary > Mythic > Divine, and Special > Very Special. Divine to Special and Ultimate to Very Special exist only through a staff tool on the alpha server.
- **Cannot be recombobulated:** pets, pet items (since 0.24.1), reforge stones (since 0.27.2), rod parts (since 0.27.1), and five accessory families that rise by playing ([list](guides/accessories.md#five-families-that-never-take-a-recombobulator)).
- Stackable storage (sacks, Bazaar) drops the item data, so the rarity returns to the original.
- Auto Recombobulator 3000 (Legendary dungeon accessory, F7 Bedrock chest, 10M coins, 0.57% per run): 1% chance to recombobulate weapons, armor, tools and accessories that mobs drop. Those items count as already recombobulated. It also works on Summoning Eyes from Special Zealots, Voidling Fanatics and Extremists and the Draconic Altar (a developer, quoted by the Minecraft Wiki).
- Book of Progression takes no recombobulator: it rises with the SkyBlock Level (below).

### Reforging

- One reforge per item, replaceable. Applies to weapons, armor, tools, equipment, fishing nets and vacuums. Accessory reforges were removed 2022-04-20 (replaced by Accessory Powers).
- **Basic reforge (random):** at a Blacksmith, **500 coins a roll whatever the item's rarity** (since 0.27.2), from Mining V (since 0.28, which also dropped the 10 Coal of the first reforge). All options for the item class have equal chance; the result is only shown after payment.
- **Reforge Stones:** apply one fixed reforge in an Anvil or The Hex. The cost depends on the **stone's** rarity, not the item's (since 0.27.2):

| Stone rarity | Cost to apply (coins) |
| --- | --- |
| Common | 5,000 |
| Uncommon | 25,000 |
| Rare | 100,000 |
| Epic | 250,000 |
| Legendary | 500,000 |
| Mythic | 1,000,000 |
| Divine | 2,000,000 |

- Every stone needs at least Mining V since 0.28, many need more. Stones are sold on the Bazaar.
- **Reforge Guide:** `/reforges`, also in the Blacksmith's menu and The Hex. Right-clicking a stone opens its stats at every rarity.

- **Reforge Anvil:** was a private-island block (2M coins from the Smithmonger). Discontinued in patch 0.24.3 (2026-03-31): blocks no longer work, clicking one sends "Reforge Anvils have had their functionality replaced with Anvils. You may break this block and sell it to an NPC!". Stones now go on in a normal Anvil or The Hex, basic reforges at a Blacksmith.
- Reforge stats scale with the item's rarity (Common to Divine since 0.27.2). The reforge **bonus** no longer scales with rarity (0.27.2). No reforge stone gives a Magic Find bonus to armor any more: Renowned was cut to combat stats in 0.27.3.
- Upgrades usually keep the reforge on craft; exceptions exist (example: Vampire Mask + Witch Mask merge). The crafting output tooltip tells.
- Duplicate prefixes: pieces whose names collide with a reforge use another prefix with the same stats (for example Very = Wise for Wise Dragon Armor; Highly = Superior; Extremely/Thicc = Heavy; Absolutely = Perfect; Even More = Refined on Refined Mithril/Titanium pickaxes).

**Reforge stones (MCW 902233, 2026-12-20, and item data).** What to put on which item is in [guides/item-upgrades.md](guides/item-upgrades.md#reforge-stones). Here is what a mod needs: the class, the effect and the source.

Swords and melee weapons:

| Stone (reforge) | Notes | Apply cost | Mining |
| --- | --- | --- | --- |
| Jerry Stone (Jerry's) | Aspect of the Jerry only; Jerry Boxes | 25k | 5 (was 1 before 0.28) |
| Bottle of Sand (Dirty) | any melee weapon or rod; attack speed, strength, ferocity. Was the Dirt Bottle from the Smithmonger; since 0.28 crafted at Sand IX | 25k | 10 |
| Blade Oil (Slippery) | new in 0.28; Combat Wisdom, speed; Smithmonger, 64 Trade Tokens | 100k | 15 |
| Crossguard Polish (Polished) | new in 0.28; defense, true defense; Diamond VI | 100k | 20 |
| Dragon Claw (Fabled) | strength, crit damage; crits can deal up to 15% extra; Ender Dragons | 100k | 22 |
| Suspicious Vial (Suspicious) | crit stats, +15 damage; F3 chest | 100k | 23 |
| Midas Jewel (Gilded) | Midas' Sword and Staff only; King Midas; kills may grant coins to a player nearby | 250k | 25 |
| Warped Stone (Warped) | Aspect of the End and Void only; F5 chest | 250k | 26 |
| Wither Blood (Withered) | strength, +1 per Catacombs level; F7 chest or Necron I | 250k | 30 |
| Bulky Stone (Bulky) | health, defense; Treasure Hunter quests | 100k | 25 |
| Entropy Suppressor (Coldfused) | Blaze Slayer daggers only; more strength and crit damage while a Wisp is out, bonus for fire pillars | 250k | 20 |
| Full-Jaw Fanging Kit (Fanged) | every 7th melee hit +100% damage | 100k | 13 |

Bows: Kaleidoscopic Mineral (Headstrong, headshots +8%), Gordian Knot (Tangled, new in 0.28, Combat Wisdom), Optical Lens (Precise, headshots +10%, The Watcher), Spirit Stone (Spiritual, F4).

Armor: Candy Corn (Candied, +1% candy chance in the Spooky Festival), Slimerald (Slimy, new in 0.28, mining fortune for mining speed, Emerald IV), Deep Sea Orb (Submerged, crit chance, fishing speed, sea creature chance), Rare Diamond (Reinforced, defense), Molten Cube (Cubic, -2% damage from Infernal mobs), End Stone Geode (Hyper, +5 speed for 5s after a teleport), Premium Flesh (Undead, -2% damage from undead), Necromancer's Brooch (Necrotic, intelligence), Dragon Scale (Spiked, all combat stats), Jaderald (Jaded, mining speed and fortune), Titanium Tesseract (Dimensional, mining speed and wisdom), Diamond Atom (Perfect, +2% defense), Dragon Horn (Renowned, +1% all combat stats, no Magic Find), Giant Tooth (Giant, health, F6), Sadan's Brooch (Empowered, +10 Mending in dungeons), Precursor Gear (Ancient, +1 crit damage per Catacombs level, F7), Calcified Heart (Calcified, +25 defense against sea creatures), Frozen Bauble (Festive, fishing), SkyMart Brochure (Bustling), Overgrown Grass (Mossy), Mantid Claw (Mantid) and Sunstone (Sunny) for farming, Mangrove Gem (Groovy, foraging fortune). Helmet only: Red Nose (Ridiculous). Chestplate only: Red Scarf (Loving, +5% ability damage). Only for one set: Boo Stone (Greater Spook) and Geometric Oddity (Geometric, Froggles).

Mining tools: Black Diamond (Fruitful), Living Alloy (Lively, new in 0.28, ore fortune, Gold Ingot VI), Lapis Crystal (Magnetic), Diamonite (Fleet), Pure Mithril (Mithraic), Dwarven Geode (Auspicious), Andesite Whetstone (Refined, mining wisdom; since 0.28 Mining XV instead of XXV and one Trade Token instead of coins), Pocket Iceberg (Scraped, +1 breaking power), Petrified Starfall (Stellar), Scorched Topaz (Heated, per Heat), Amber Material (Ambered), Gleaming Crystal (Lustrous), Frigid Husk (Glacial, per Cold). Many are made in the Forge.

Axes: Moil Log, Rotting Branch (Toil; since 0.28 Mining XV and 16 Trade Tokens at the Smithmonger instead of Mining XXV and 1M coins), Moonglade Jewel. Farming tools: Blessed Fruit (since 0.28 Mining XV instead of XXV and 16 Trade Tokens instead of 1M coins), Golden Ball (Bountiful), Hashbrown (Deep Fried), Large Walnut (Earthy), Overpriced Drink. Rods: Hardened Wood (Stiff), Lucky Dice, Pitchin' Koi, Rusty Anchor (Treacherous), Salt Cube (Salty), Overflowing Trash Can (Trashy), Kuudra Mandible (Chomp), Watermen's Encyclopedia (Knowledgeable, new in 0.28). Vacuums: Beady Eyes, Clipped Wings (Buzzing). Fishing nets: Extremely Mild Adhesive (Sticky). Diana's spades: Daedalus Notes (Erudite).

Equipment: Blaze Wax (Waxed), Meteor Chunk (Fortified), Searing Stone (Strengthened), Shiny Prism (Glistening), Flowering Bouquet (Blooming), Burrowing Spores (Rooted), Blooming Thorns (Thorny), Dwarven Treasure (Royal), Oxidizing Substance (Oxidizing, new in 0.28), Blazen Sphere (Blazing), Marshroom (Marshy), Moonstone (Lunar), Terry's Snowglobe (Snowy), Squeaky Toy (Squeaky). Cloak only: Presumed Gallon of Red Paint (Blood-Soaked). Belt only: Shriveled Cornea (Bloodshot). Safari Belt only: Morning Dew (Majestic).

Accessory stones from before 0.13 became Power Stones (below).

### Anvil and The Hex

- Anvil menu "Anvil": left slot "Item to Upgrade", right slot "Item to Sacrifice", centre `Combine Items`. No more vanilla anvil-use counter; Combining two equal books gives the next level and costs no XP levels; putting a new book on an item costs the "Apply Cost" of its tooltip. An enchanted item + same-level book levels the enchant without XP and gives no Enchanting XP. Items cannot be renamed.
- A V book takes 16 books of level I (each step needs two of the same level). V does not combine into VI when VI has its own source, and since 0.27.2 the anvil refuses to waste a book (a VII with a VI).
- **The Hex** (Hexatorum, Hub): examine any item, shows what it can still take and can buy/apply it for you (using inventory/storage items or Bazaar coins). Requires Museum Milestone 8. Potato books and the recombobulator need Carpentry 20; turning an item into a dungeon item, stars and gemstones need Carpentry 25. Handles: Enchantments, Ultimate Enchantments, HPB/FPB, Book of Stats, Art of War/Peace, Farming for Dummies, Bookworm, Polarvoid, reforge, Recombobulator, Master Stars, Wither Scrolls, Transmission Tuner, Silex, Wood Singularity, Mana Disintegrator, Jalapeno Book, Power Scrolls, Enrichments (Legendary+ accessories), dungeonizing and stars, gemstones. Since 0.26 it can remove every enchant, also stacking ones, endcaps and VI/VII levels, and so can the Enchantment Table. No book comes back.

### Enchantments

The full tables (which enchant, every source above V, conflicts, prices) are in [guides/enchanting.md](guides/enchanting.md).

- Enchantment Table menu "Enchant Item": item on the left, list of valid enchants, XP-level cost per level. **Bookshelf Power is gone since 0.26.1**: every table offers every table enchant, up to level V. Costs: usually 30 to 50 levels for the top table level, 75 for First Strike IV and Triple-Strike IV. Conflicting enchants swap (First Strike and Triple-Strike; Execute and Prosecute; Giant Killer and Titan Killer; Thunderlord and Thunderbolt; Mana Steal with Life Steal or Drain; Life Steal and Drain fit together since 2026-12-14, one source). Clicking the same level removes it for the same XP cost and still gives Enchanting XP.
- Buttons in that menu: `Enchantments Guide` (book), `Sort` (Default, Missing Enchantments First, A to Z, Z to A). The old `Bookshelf Power: N` button belongs to the time before 0.26.1. `/et` opens the table with a Booster Cookie, `/enchantments` the guide.
- Level VI/VII (and Life Steal IV and similar) cannot be made at the table or by combining V books. Sources: Experimentation Table (Superpairs), Dark Auction, Tomioka, slayer bosses and collections, Pearl Dealer (Ender Slayer VI, Gravity VI), Einary, dungeon and Kuudra chests. **Darker Auctions ended 2026-12-07**; their books moved to bosses, Master Mode and the Superior Dragon. The last level of several enchants is an **endcap item**, not a book (Pointy Eye for Critical VII, End Stone Idol for Ender Slayer VII, Severed Hand for Smite VII). Books crafted from collections are one level below the table max.
- Higher levels are sold on the Bazaar under `Oddities ➜ Enchantments`, split into `Normal Enchantments` and `Ultimate Enchantments` [rec]. Looting, Luck and Chance became one Looting in 0.27.3, and the Divine Gift enchant became a food item, so old books of these can still turn up.
- **Ultimate Enchantments**: light purple and bold, one per item (new overwrites old), applied at an Anvil, apply cost shown on the book (usually 50, 100, 150, 200, 250 levels for I to V). Full list on the live Bazaar [rec]: Bank, Bobbin' Time, Chimera, Combo, Crop Fever, Duplex, Fatal Tempo, First Impression, Flash, Flowstate, Habanero Tactics, Inferno, Last Stand, Legion, Missile, No Pain No Gain, One For All, Refrigerate, Rend, Soul Eater, Sunset, Swarm, The One, Ultimate Jerry, Ultimate Wise, Wisdom. Selected values:
  - Bank I-V: saves 10/20/30/40/50 percent of coins on death, +0.5 coins per kill per level; stacks additively across armor pieces (levels that sum to 10 save everything). A death costs 10% of the purse since 0.28, 50% before. Enchanting 16. Post-boss chest.
  - Chimera I-V: copies 20 percent per level of the active pet's stats (V = 100 percent). Enchanting 31. Rare Minos Inquisitor drop. Pairs with the pet system below.
  - Combo: +1% damage per level for each kill, up to 2 kills per level, within 2s per level (V: +5%, 10 kills, 10s). Enchanting 24.
  - Duplex (bow): second arrow 4 percent per level; fire damage. Rare Inferno Demonlord drop. Enchanting 28.
  - Fatal Tempo (up to 200% Ferocity), Inferno (every 10th hit traps the mob): Kuudra; Enchanting 37.
  - Last Stand: +5% defense and 2 Vitality per level under 40% health, every 30s (the item data says 12.5% at V, MCW 25%).
  - Legion: V gives +0.5% to all combat stats per player within 30 blocks (max 20 players) since 0.27.3, and no Magic Find; the wiki list still shows 0.35%.
  - Swarm: +2% damage per level for each enemy within 10 blocks (max 10). Wisdom: +1 intelligence per level for each 5 exp levels, cap 20 per level. Ultimate Wise: -10% mana cost per level. One For All: +500% damage, removes all other enchants. Ultimate Jerry: Aspect of the Jerry base damage +1000% per level. Soul Eater: 2 times the last mob's damage per level.
  - The One IV and V (necklaces): +0.5 health and +0.1 strength, or +1 and +0.2, per maxed collection.
  - Bobbin' Time III to V (armor): per bobber within 30 blocks (max 5), +0.2% fishing stats and +0.2 Tracking and Magic Find on sea creatures per level.
- **Stacking enchantments** (the counter belongs to the item; cannot be combined at the Anvil; level up by doing the task; sold in the Community Center Bits shop for 4,000 Bits each, Hecatomb 6,000 Bits):

| Enchant | Item | Progress is counted in | Milestones to level II..X |
| --- | --- | --- | --- |
| Absorb | axes | logs broken (+1 Foraging Wisdom, +2 Foraging Fortune per level) | 1k, 5k, 25k, 100k, 250k, 1m, 2.5m, 10m, 25m (since 0.27.1; X was 50m) |
| Champion | swords | Combat XP (up to +10 Combat Wisdom at X; coins and 7+ exp orbs on 2nd hit) | 50k, 100k, 250k, 500k, 1m, 1.5m, 2m, 2.5m, 3m |
| Compact | pickaxes, drills | blocks mined, Pure Copper included since 2026-12-15 (+1 Mining Wisdom per level) | 100, 500, 1.5k, 5k, 15k, 50k, 150k, 500k, 1m |
| Cultivating | farming tools | crops broken (+1 Farming Wisdom, +2 Farming Fortune per level) | 1k, 5k, 25k, 100k, 250k, 1m, 2.5m, 10m, 25m (since spring 2026; X was 100m) |
| Expertise | fishing rods | sea creature kills with that rod (+2 Fishing Wisdom, +0.6 SCC) | 50, 100, 250, 500, 1k, 2.5k, 5.5k, 10k, 15k |
| Hecatomb | helmets | S runs (+0.28 to 1% Catacombs XP, +0.56 to 2% class XP, both doubled on S+, and health per 10 Catacombs levels) | 2, 5, 10, 20, 30, 40, 60, 80, 100 S runs |
| Toxophilite | bows | Combat XP (extra combat XP, crit chance) | 50k to 3m like Champion |

- Other sample enchant values (item data): Giant Killer VII adds 1.2% damage for each percent of extra health the target has, up to 65%; the caps run from 5% at I to 65% at VII, with 30% at V and 45% at VI. Gravity (id `dragon_hunter`) V adds 30% against airborne mobs. Fire Aspect deals 3% of your damage per level per second. Cleave deals 5% per level within 3 + 0.3 per level blocks (VI: 30%, 4.8 blocks). First Strike +25% per level on the first hit.
- `Experience`, `Blessing`, `Charm` etc. exist; the full alphabetic list sits on Enchantments/TOC (about 100 enchants). Admin-only absurd levels (Protection 50, Growth 1000) exist on admin items, they matter only as "do not trust a level cap" when parsing.

### Experimentation Table and Experiments

- Table furniture, recipe at Enchanting 10: 8 Oak Log + 1 Experience Bottle, placed on the private island.
- **Two clocks.** Three charges, one per Superpairs game; they come back **24 hours after the last one was used**, not at midnight. Up to three bonus charges a day (50 levels + 150 Bits, 100 + 300, 200 + 500); only that counter resets at 00:00 GMT.
- Two **add-on** experiments are played before the **main** experiment Superpairs; they pay XP and grant extra Superpairs clicks.
- XP per tier, start costs, rewards and strategy: [guides/enchanting.md](guides/enchanting.md#the-experimentation-table). What an overlay needs:

| Game | Stakes and Enchanting level | XP stops at | Extra clicks |
| --- | --- | --- | --- |
| Chronomatron (repeat the notes) | High 20, Grand 25, Supreme 30, Transcendent 35, Metaphysical 40 | chain 15 | chain 5: +1, 9: +2, Metaphysical also 12: +3 |
| Ultrasequencer (click the numbers in order) | Supreme 25, Transcendent 30, Metaphysical 40 | 20 numbers | 5: +1, 7: +2, Metaphysical also 9: +3 |
| Superpairs | Beginner 10, High 20, Grand 25, Supreme 30, Transcendent 40, Metaphysical 50 | finishing XP 50k, 75k, 100k, 200k, 300k, 400k | base clicks 10, 12, 12, 14, 16, 12 (Metaphysical doubles add-on clicks) |

- Superpairs grids: 7x2, 5x4, 5x4, 7x4, 7x4, 7x4. Ultrasequencer grids: 7x3, 7x4, 9x4. Its colours repeat every 12 numbers: white, light blue, blue, purple, magenta, pink, red, orange, yellow, lime, green, cyan.
- A Metaphysical Serum (up to three) lowers each chain needed for clicks by one.
- Power-ups in Superpairs: "+1 Click, +(XP)", "+3 Clicks", "Instant Find", "+1 Click, Powerup for next click". Same enchant may appear at two levels in one game. Guardian Pet Mythic perk "Lucky Seven" raises the ultra-rare book chance by 7% of itself [rec: "Gain +7% chance to find ultra rare books in Superpairs"]. RNG Meter (added 0.21.1): pick a target reward, every 1,000 Enchanting XP from Superpairs gives 1 point.
- An add-on in progress is lost if the server reboots.
- Experience Bottle GUI "Bottles of Enchanting": base orbs are 1,500 for a Grand, 250,000 for a Titanic and 500,000 for a Colossal bottle, plus 5% per Enchanting level. The menu shows your own values, so read them there.

### Potato books and other modifier books

| Item | Targets | Effect | Limit | Source |
| --- | --- | --- | --- | --- |
| Hot Potato Book (Potato VIII collection, recipe 3 Paper + 1 Enchanted Baked Potato; also dungeon chests) | armor | +4 health, +2 defense per book | 10 | no XP needed; Blaze pet "Fusion-Style Potato" doubles |
| Hot Potato Book | weapons/axes | +2 damage, +2 strength per book | 10 | |
| Fuming Potato Book (dungeon chests only; **since 2026-01-27 requires 10 HPB applied first**) | same | same per book (maxes at +60 health +30 defense or +30 damage +30 strength with all 15) | 5 | Blaze perk doubles it too |
| The Art of War | weapons/axes | +5 strength | once | Piggy shop in Year of the Pig: 5M coins, 256 Shiny Tokens, 1 Enchanted Cooked Porkchop (since 0.24.2) |
| The Art of Peace | armor | +40 health | once | Regalia Room, 50M coins, Gilded Museum rank + Shen's Regalia |
| Farming for Dummies | hoes, axes, vacuums | +1 Farming Fortune, shown as dark green `(+N)` | 5 (extras consumed with no effect) | 4.83% from the Shiny Pig |
| Bookworm's Favorite Book | vacuums | +20 damage (since 0.27) | 5 | 2 percent Earthworm |
| Polarvoid Book | drills | +10 mining speed per book, first one also +5 mining fortune | 5 | craft, Living Metal Heart V |
| Jalapeno Book | deployables (Power Orbs, flares) | +5 crit damage and +1 crit chance to buffed players | once | Chili Pepper VII craft |
| Mana Disintegrator | wands, deployables | -1% mana cost (for Power Orbs its own page says -2%, the Power Orbs page -1%) | 10 | |
| Silex | pickaxes, drills (not Stonk) | +1 Efficiency each, from V up to X | 5 | Hard Stone VII |
| Wood Singularity | axes | +25 Foraging Fortune | once | Master Tactician Funk |
| Transmission Tuner | AOTE, AOTV, Etherwarp Conduit, Sinseeker Scythe | +1 block teleport range per tuner (the bug that gave +2 was fixed 2022-08-01) | 4 | rare Voidgloom Seraph T3+ drop (about 2.2 percent), Enderman Slayer 3 |
| Etherwarp Conduit + Merger | AOTE/AOTV | right-click-sneak Etherwarp, 57 blocks (61 with 4 tuners), 180 mana, 1 soulflow | | merging needs Enderman Slayer 7 |
| Book of Stats | weapons, farming tools | counts kills or crops, cosmetic | | Bingo shop 5 points |
| Divan's Powder Coating | drills, Armor and Pendant of Divan | +500 mining speed on a drill, +10 mining fortune on the others | once | see [item-upgrades](guides/item-upgrades.md#upgrades-for-one-kind-of-item) |
| Overclocker 3000 | farming tools from level 40 | +1 to the tool's highest level | 10 | |

**How the parts show on a stat line [rec]:** base value in the stat's colour, then potato books `(+60)` in yellow, the reforge `(+7)` in blue and gemstones `(+12)` in light purple, each in its own brackets: `Strength: +104.6 (+35) (+12)`. Farming for Dummies uses dark green *(Fandom)*, the dungeon preview dark gray. Same-looking brackets differ only by colour, so parse the formatted text.

### Dungeon items, stars, master stars, gear score

- **Dungeonizing/Star Upgrades** happen at Malik (dungeon hub or Catacombs Entrance), Igor (Dragontail Blacksmith) or Alwin (Scarleton) through the `Essence Guide`/essence crafting menu. Costs are Essence plus coins and sometimes fragments or items; the conversion cannot be undone.
- Stars: gold `✪` default. Every star gives +2% of the item's stats everywhere; a **dungeon item gets +10% per star inside the Catacombs** (5 stars at most). The preview is in dark gray parentheses after the stat, for example `Strength: +26.5 (+46.75)`. Most items on Crimson Essence go to 10 stars, only the five Infernal Kuudra armors to 15; stars 6-10 show as pink `✪`, stars 11-15 as aqua `✪` *(Fandom)*. Some items cap differently (Dojo belts 2/4/6/8/10/12, Magma/Inferno/Hellfire rods 3/7/10). Prestiging Kuudra armor clears the stars.
- **Master Stars** (Epic, from M3 to M7 reward chests, the star is two below the floor: M3 gives First): applied at an Anvil to a 5-star dungeon item; shown as red `➊ ➋ ➌ ➍ ➎` after the gold stars. +5 percent of stats per star, only in Master Mode. Apply XP: 300, 350, 400, 450, 500 levels. Chance per run without bonuses (MCW): First 2.6%, Second 2.8%, Third 0.9% (Bedrock), Fourth 0.7%, Fifth 0.3% (Bedrock). Chest costs 5M to 9M.
- Mob-dropped dungeon items get quality stat rolls: `Stat = Base x (1 + r/100)` with r from (1 + essence looting) up to 50; a 50% roll is a perfect item. **Since 0.27.3 quality no longer raises the rarity**: each item has one fixed rarity. Floor tier: Entrance 0, F1 1 ... F7 7, Master Mode adds 3 (M1 = 4 ... M7 = 10).
- **Gear Score**: arbitrary estimate for dungeon armor and weapons; includes reforge, enchants, stars, all modifiers (Recomb, HPB, FPB, master stars). No effect on stats; capped at 5000 *(Fandom)*. Since 0.27.3 a star beside it marks an item with the maximum roll (text not recorded yet). Tooltip examples: `Gear Score: 530` unstarred, `Gear Score: 560 (969)` for a 5-star item (second number is the dungeon-boosted score).
- Dungeon armor (item data): the wither armors (Necron's, Storm's, Goldor's, Maxor's, plain Wither) share the "Witherborn" full set bonus (a wither minion every 30s, up to 1) and each piece takes 10% less damage from withers. Shadow Assassin (F5): +1 strength per kill in the Catacombs with the full set, and each piece +10 strength for 10s after a teleport. Adaptive (F3): each piece +2% stats per 5 Catacombs levels and a class bonus. Necromancer Lord (F6): Soul Whisper, stronger summons. Which to wear: [guides/gear-progression.md](guides/gear-progression.md#stage-3-and-4-dungeon-gear).
- Hyperion (Legendary sword, crafted from Necron's Blade + 8 L.A.S.R.'s Eye, needs F7): damage 260, strength 150, intelligence 350, ferocity 30, +1 damage and +2 intelligence per Catacombs level, +50% vs Wither mobs; two gemstone slots (Sapphire and Combat); stars cost 150/300/500/900/1,500 Wither Essence. Scylla, Astraea and Valkyrie are siblings via 8 of Jolly Pink Rock/Diamante's Handle/Bigfoot's Bola. The three Wither Scrolls together become Wither Impact; since 0.26.1 its shield costs 50 Vitality and does not heal. The usual reforge is Heroic.
- Terminator (Legendary bow, Enderman Slayer 7, Catacombs 27 for the dungeon version): damage 310, strength 50, crit damage 250, attack speed 40; shortbow, 3 arrows per shot, 0.5s shot cooldown, crit chance divided by 4, `Salvation` left-click beam after 3 hits (1 Soulflow, up to 5 enemies, always crits).

### Gemstones in gear

- 12 gemstone types: Ruby (health), Amethyst (defense), Jade (mining fortune), Sapphire (intelligence), Amber (mining speed), Topaz (pristine), Jasper (strength), Opal (true defense), Onyx (crit damage), Aquamarine (fishing speed since 0.22; was sea creature chance), Citrine (foraging fortune), Peridot (farming fortune).
- Tiers: Rough (white), Flawed (green), Fine (blue), Flawless (dark purple), Perfect (gold). Each tier is 80 of the one below up to Flawless (Flawed needs Gemstone collection 2, Fine 5, Flawless 9, Perfect 10 plus Heart of the Mountain 5 and is forged from 5 Flawless plus crystal in 20h).
- Slot types: the 12 single-gem slots plus Combat (Ruby, Amethyst, Sapphire, Jasper, Onyx, Opal), Defensive (Ruby, Amethyst, Opal), Mining (Jade, Amber, Topaz), Universal (any), and Chisel (Aquamarine, Citrine, Onyx, Peridot, perks for the Fossil Excavator). Stats depend on gem type, tier and **item rarity** (for example Ruby on a Legendary item: 5, 8, 10, 18, 24 health from Rough to Perfect); values per gem in [item-upgrades](guides/item-upgrades.md#gemstones). The Talisman of Power line and the Shimmersparkle Chestplate get half.
- Applied at the Gemstone Grinder near Geo; locked slots may need coins/items to unlock (shown as `Cost to Unlock`). Removal cost: Rough 1, Flawed 100, Fine 10,000, Flawless 100,000, Perfect 500,000 coins.
- Tooltip: locked slot is all dark gray `[X]`; unlocked empty slot gray icon with dark gray brackets; applied slot shows the slot icon coloured by gem type (Ruby red, Amethyst dark purple, Jade green, Sapphire cyan, Amber gold, Topaz yellow, Jasper light purple, Opal white, Onyx dark gray, Aquamarine dark aqua, Citrine dark red, Peridot dark green) with brackets coloured by tier (white, green, blue, dark purple, gold). Line text [rec]: `Gemstones: [⚔] [⚔]`. The plain text is the same for locked, empty and filled slots, only the colours tell. Category slots use ⚔ combat, ☤ defensive, ✦ mining, ❂ universal, ❥ chisel; single-gem slots use Hypixel's private-use stat glyphs. A filled Onyx icon is dark gray like a locked one, so look at the bracket colour.
- Items made before 2021-09-13 have all slots unlocked.

### Pets

Full tables (XP per level, Kat prices, drop chances, best pet per job) are in [guides/pets.md](guides/pets.md).

| Fact | Value |
| --- | --- |
| Rarities | Common to Mythic, plus a few Special and Very Special ones. Kat brings 21 pets to Mythic with an upgrade item |
| Max level | 100; Golden Dragon, Jade Dragon, Rose Dragon go to 200 |
| Skills | Combat, Mining, Fishing, Foraging, Farming, Enchanting, Alchemy, Taming; Bingo Pet and Precursor Drone match all skills; Wisps level from Gabagool only |
| Drops | Most pets that mobs drop now drop only as Common (0.28); the rarity comes from Kat |
| Pet Score | Common 1, Uncommon 2, Rare 3, Epic 4, Legendary 5, Mythic 6, +1 more for max level; only the best copy of each pet counts; Special and Very Special give nothing; each point is 3 SkyBlock XP |
| MF from score | 10: +1, 25: +2, 50: +3, 75: +4, 100: +5, 130: +6, 175: +7, 225: +8, 275: +9, 325: +10, 375: +11, 450: +12, 500: +13 [rec] |
| Menu size | 112 pets, and two upgrades of 28 slots for 5,000 Bits each |
| Pet stat display | tooltip numbers round **down**, the SkyBlock profile rounds properly *(Fandom)* |
| Commands | `/pets`, `/petsmenu`, `/petmenu`, `/viewpetsmenu`; SkyBlock Menu button |
| NPC house | Pet Care in the Hub: Bea (Bee pets), Zog (pet items), Kat (rarity), George (buys pets, raises the Taming cap), Fann (training) |

**XP gain** (summoned pet): skill XP x type factor x skill factor x (1 + Pet Growth / 100). All Pet Growth points are added up first:

| Source | Effect |
| --- | --- |
| Taming level | +1 to +60 Pet Growth |
| Diana pet XP perk | +25 Pet Growth |
| Pet items | +10 to +60 Pet Growth (mostly for one skill) |
| Beastmaster Crest | +0.1 to +5 Pet Growth |
| Reindeer Pet; Dolphin Pet | +1 per pet level, up to +100; +0.25 per level, up to +25; only while out |
| Fishing XP | x1.5 (Mining lost its x1.5 in 0.27, 2026-08-04) |
| Battle Experience attribute | +1 to +10 Pet Growth (combat) |
| Different skill than the pet's | x0.33 (Owl always, Bingo Pet and Precursor Drone never) |
| Alchemy/Enchanting XP when pet is not that skill | x0.08333 |

Carpentry, Taming, Dungeoneering, Runecrafting and Social XP never give pet XP. Pet Growth came with 0.28 (2026-12-08) in place of Pet Luck; before, these sources were multipliers (Diana x1.35, Reindeer x2, items x1.1 to x1.5), so stored factors and old totals are wrong. Wisdom raises the skill XP and so the pet XP too.

**Exp Share:** 1 slot by default, 2 more while Diana's "Sharing is Caring" perk is active. Share percent: 0.2 percent per Taming level (up to 12 percent), Exp Share item +15 percent, +10 percent from Sharing is Caring and +10 percent from the Why Not More attribute, total 47 percent. The shared XP still applies the 0.33 wrong-skill factor and the 1.5 fishing factor; only works while a pet is summoned.

**Pet food / candy:** feed with right-click on the pet in hand. Max 10 candies per pet. The live tooltip shows `(7/10) Pet Candy Used`, also on Legendary pets and on pets at max level [rec]; `candyUsed` is in the item data too.

| Food | Pet XP |
| --- | --- |
| Simple Carrot Candy | 20,000 |
| Great Carrot Candy | 200,000 |
| Superb Carrot Candy | 750,000 |
| Ultimate Carrot Candy (8 Superb + Ultimate Carrot Candy Upgrade, 8,000 Bits) | 1,500,000 (1,650,000 via Caducous Feeder, which does not count against the 10 and has 2 charges per 20h) |
| Pet Cake (Oringo, Garden) | 10,000, unlimited |
| Chyme (Aranya) | 90,000, unlimited |
| Gabagool tiers (Wisp only) | Crude 100, Fuel 3,200, Very Crude 19,200, Heavy 102,400, Hypergolic 3,276,800 |
| Rainbow Feather (Sparkling critters in the Safari) | one whole level, also above 100 on a dragon |

**Fann (training):** sessions in real time, one line each: Free 20,000 to 50,000 XP a day (Taming 10), Light 250,000 (Taming 20, 200k coins), Moderate 500,000 (30, 1M), Expert 750,000 (40, 2M), Ultra 1.5M (50, 2.75M), Turbo 2.5M (60, 3M + 500 Bits). A level 100 Owl adds 10%.

**Level thresholds:** level 100 takes 5,624,785 XP at Common, 8,644,220 Uncommon, 12,626,665 Rare, 18,608,500 Epic and 25,353,230 Legendary and Mythic; level 200 of a dragon about 210.3M. The table per level is in the item data (`constants/pets.json`, MIT). XP past the maximum is kept: the menu shows it as `▸ 34,127,626 XP` under `MAX LEVEL` [rec].

**Rarity upgrades:**
- Kat (Pet Care, "Pet Sitter" menu with a pet slot): cost = base price x (1 - 0.003 x pet level), a 0.3% discount per pet level on the coins only; takes real time (not SkyBlock time); level is recalculated from cumulative XP after (example: Rare L86 becomes Epic L81). Taming requirements to reach: Uncommon 1, Rare 5, Epic 10, Legendary 20, Mythic 25. Kat will refuse a pet holding Tier Boost (0.19.3). Kat does not upgrade Bingo, Eerie, Grandma Wolf, Kuudra, Montezuma, Rift Ferret and Wisp pets. Griffins need an upgrade stone for each step ([guides/pets.md](guides/pets.md)).
- Kat Flower (500 Bits) skips 1 day, Kat Bouquet (2,500 Bits) skips 5 days; Enchanted Clock skips 1 hour (48h cooldown).
- Kat NPC chat lines: `[NPC] Kat: I'll get your <pet> upgraded to <rarity> in no time!` / `Come back in <time> to pick it up!`, `I'm currently taking care of your <pet>!`, `You can pick it up in <time>.`, `I was able to upgrade your pet <pet> to <rarity>.`
- Tier Boost (Legendary pet item, 10 Enchanted Iron Block + Tier Boost Core): +1 rarity while held, up to Legendary only (Mythic only on Bingo). Swapping the item reverts it.
- Mythic upgrade items (Legendary to Mythic; Bee, Elephant and Frog go to Mythic at Kat too): Armadillo (Frozen Scute), Baby Yeti (Pocket-sized Igloo), Bat (Vampire Fang from Grim Reaper), Black Cat (Black Woolen Yarn), Enderman (Enderman Cortex Rewriter from Voidling Extremist), Endermite (Mixed Mite Gel), Flying Fish (Radioactive Vial, Lord Jawbus), Guardian (Guardian Lucky Block), Griffin (Mythic Griffin Upgrade Stone), Hermit Crab (Scuttler Shell), Jerry (Jerry 3D Glasses), Mithril Golem (Pure Mithril Gem), Dolphin (Massive Dolphin Charm, new in 0.28), Rabbit (Chocolate Syringe), Rat (Rat Jetpack, 50M in Regalia Room), Snowman (Magic Top Hat), Spider/Tarantula (Fake Neuroscience Degree). Eerie pet is the only one upgraded with pet items (Eerie Treat, Eerie Toy).

**Pet items** (one per pet, swapping gives the old item back since 0.24.1 for a fee of 25,000 to 500,000 coins by its rarity; a Super Scrubber from Plumber Joe takes it off without a new one). Selected:

| Group | Items |
| --- | --- |
| XP boosts | since 0.28 as Pet Growth, item names such as `Rare Mining Growth Boost` [rec]: All Skills Exp Boost +10, Super-Boost +20; one-skill boosts +15/+30/+45/+60 from Common to Epic (Mining ends at Rare); Cretan Urn +30, Hephaestus Urn +60 |
| Stats | Big Teeth +5 crit chance, Bigger Teeth +10; Iron Claws/Gold Claws +40/+50 percent crit stats; Sharpened Claws +15 crit damage, Serrated Claws +25; Hardened Scales +25 defense, Reinforced Scales +40; Spooky Cupcake +30 strength +20 speed; Lucky Clover +7 Overbloom (no Magic Find any more); Yellow Bandana +30 Farming Fortune; Quick Claw (Legendary) +1 mining speed and fortune per 2 pet levels; Dwarf Turtle Shelmet +10 true defense and knockback immunity (Hephaestus +20); Crochet Tiger Plushie +35 attack speed (Hephaestus Plushie +50); Washed-up Souvenir +5 SCC (Hephaestus Souvenir +10); Edible Seaweed +10 fishing speed; Burnt Texts +5 double hook chance with a drawback |
| Others | Tier Boost, Exp Share, Textbook, Minos Relic, Antique Remedies, Reaper Gem, Bubblegum etc. exist on the page (not all values read) |

Pet Luck is gone since 0.28; pet drops use Magic Find alone (the Slug: Overbloom).

**Autopet:** needs at least one Autopet Rules 2-Pack (21,000 Bits each), max 28 rules. The menu lists rules as `On Enter Glacite Tunnels` with `Autopet Rule #2`, `When:`, `Equip: [Lvl 100] Scatha ✦` and `RULE IS DISABLED!` [rec]. Rules (triggers): On login; On gain [Skill] XP; On enter [Island]; On enter combat (any damage dealt or taken); On gain [Collection]; On kill a [Mob] (vanilla form, Mythological Mob, Sea Creature); On select dungeon [class]; On [event] start; On [boss] spawn; On starting a slayer quest; On clicking the experimentation table; On going AFK; On digging a griffin burrow; On opening a winter gift; On throw fishing hook; When you enter Catacombs Floor [floor]. Up to 5 exceptions per rule (except if in/not in island, already has pet, during event, active slayer quest, day of week, slayer boss spawned). The rule "On equip wardrobe slot" was removed in 0.26 (2026-07-08). A 2-tick swap cooldown blocks pet stacking.

Pet skins: cosmetic (texture + particle trail), permanent once applied, fire-sale items; list by year pages 2020-2026.

**Pet-related stats a mod would care about:** the Chimera enchant copies active pet stats, a Legendary Blaze pet doubles HPB/FPB, the Golden Dragon scales with the bank and the Gold collection.

### Accessories, Accessory Power and Powers

Magical Power is called **Accessory Power** (AP) since 0.26.1, but some live menus still say `Magical Power`: read both names. Slots, prices and the cheapest order are in [guides/accessories.md](guides/accessories.md).

- An accessory works in the inventory or the Accessory Bag, but gives AP **only in the bag**. Ender Chest, backpacks, vaults and island chests do not count. A hat accessory on the head gives no AP.
- **Accessory lines:** only the highest tier of a line counts for stats and AP. The bag has one place per family since 0.27.3 (163 families, six pages) [rec], so a higher tier replaces the lower one in its slot. The Rift has its own bag without a slot limit.
- **Slots:** 18 from the start, Redstone Dust collection +48, Elizabeth +12 (free and permanent, 60 days of waiting), Redstone Miner +4 (since 0.28 for a Personal Mining Compactor in the bag), Accessory Size attribute +10, Jacobus +198 (2 per purchase, 875M coins in all). Maximum 290.
- **AP per rarity:** Common 3, Uncommon 5, Rare 8, Epic 12, Legendary 16, Mythic 22, **Special and Very Special 0** (since 0.27.3). Hegemony Artifact counts double, Abicases add 1 per 2 Abiphone contacts, dungeon accessories count double inside Dungeons. The Rift Prism is an ordinary Rare since 0.27.3 (8 AP; the +11 at Erihann is gone). Each AP is 1 SkyBlock XP. The most you can reach is about 2,260 plus up to 42 from contacts *(our sum)*.
- **Power stat multiplier formula:** `multiplier = 29.97 x (ln(0.0019 x AP + 1))^1.2`. A power's stats = base (per power) x multiplier; at 1,290 AP the recorded menus give 38.75, which fits. Base of Fortuitous: 3.36 health, 1.2 defense, 4.8 strength, 4.32 crit chance, 4.8 crit damage. Pretty: 10.8 intelligence and others. Power Stone powers also have a `Unique Power Bonus:` that does NOT scale with AP.
- **Starter/default powers:** Fortuitous, Pretty, Protected, Simple, Warrior (unlocked by default); Intermediate Commando, Disciplined, Inspired, Ominous, Prepared (Combat 15).
- **Power Stones:** 9 identical stones given to Maxwell unlock a power permanently (also gives SkyBlock XP). Required Combat level in brackets:
  - Starter: Sanguisuge (Displaced Leech, Hemovibe V; Combat 10).
  - Intermediate: Sighted (Ender Monocle, Watcher drop, 15), Silky (Luxurious Spool, Arachne/Broodmother, 15), Sweet (Rock Candy, Spooky Festival, 15).
  - Advanced (Combat 20): Adept (End Stone Shulker, rare End node), Bloody (Beating Heart, Blood Room), Crumbly (Fang-tastic Chocolate Chip, Bloodfiend), Forceful (Acacia Birdhouse, Acacia collection IX), Frozen (Glacite Chunk, Mineshafts), Itchy (Furball, Sven T3+), Mythical (Obsidian Tablet, Obsidian IX), Shaded (Dark Orb, F5 chests), Buttery (Sunflower Butter, since 0.24.4), Labgrown (Diamond Flesh, Diamond VIII, since 0.28: defense, +10 true defense).
  - Master (Combat 25): Bizarre (Eccentric Painting, Dark Auction), Bubba (Bubba Blister, Bloodfiend), Demonic (Horns of Torment, Mutton IX), Hurtful (Magma Urchin, Crimson Isle minibosses), Pleasant (Precious Pearl, Nucleus).
  - Grandiose (Combat 30): Healthy (Vitamin Death, Catacombs Healthy mobs), Slender (Hazmat Enderman, Voidgloom T3+), Strong (Mandraa, Kuudra Burning+).
  - Marvelous (Combat 35): Scorching (Scorched Books, Inferno Demonlord T2+).
- **Stats Tuning:** 1 Tuning Point per 10 AP, 1 per enriched accessory, up to 8 from Liquid Tuning (0.28). One point gives health +5, defense +1, speed +1.5, strength +1, crit damage +1, crit chance +0.2, attack speed +0.3 or intelligence +2. Right-click adds a point, sneak adds 10. The first Tuning Template is free, each further one 10,000 Bits.
- **Accessory Enrichment:** 5,000 Bits at Elizabeth, applied in an Anvil, one per Legendary or Mythic accessory. Since 0.27.3 there is only one kind and it gives +1 Tuning Point; the old per-stat ones (Magic Find among them) are gone.
- **Gemstones on accessories:** only the Talisman of Power line (half stats), Pendant of Divan.
- Book of Progression: rises at SkyBlock Level 25, 100, 200, 300, 400 and 500 for Common to Mythic (since 0.27.3). Its choice of healing, defense or damage was removed in the same patch.

### Armor sets and set bonuses

What to wear at each stage is in [guides/gear-progression.md](guides/gear-progression.md). Mechanics: a `Full Set Bonus: <name> (n/4)` applies when all pieces are worn; a `Tiered Bonus: <name> (n/4)` scales with the pieces worn; a `Piece Bonus` belongs to one piece. The counter is part of the line and can run to 5 or 8 when equipment counts too. Middle-click an armor piece in the inventory while wearing it to turn the full-set bonus off until you change armor *(Fandom)*. Hot Potato, reforge and enchants apply per piece. Examples from the item data of 2026-12-24 (base stats):

| Set | Rarity | Bonus (short) |
| --- | --- | --- |
| Farmhand (was Farm Suit), Haymaker (was Farm Armor) | Common | +5 and +10 farming fortune on the helmet; no set bonus any more |
| Mushroom Armor | Common | permanent night vision with the full set |
| Prospector (was Prospecting, id `MINER_OUTFIT_*`) | Common | +5 mining speed and fortune a piece; lost its set bonus in 0.28 |
| Lapis Armor | Uncommon | +20 mining speed, +10 mining fortune and +50% XP orbs from mining per piece; Mining V |
| Golem / Fairy / Goblin / Arachne's | Rare | immunity to knockback (new in 0.28); +1 health per fairy soul; 15 intelligence turn into 1 mining speed; +5 health and defense per piece up to 8 |
| Salmon | Epic | burst forward when sneaking in water |
| Perfect Armor I-XII | up to Legendary | defense only (helmet XII: 330), three gemstone slots |
| Mastiff Armor | Epic | +1% health per 20 crit damage (max 40%), +1 crit damage per 2 defense, defense capped at 300; its old huge defense penalty is gone since 2026-08-06; Wolf Slayer 5 |
| Tarantula, Revenant, Reaper | Epic/Legendary | anti-spider and anti-zombie sets with bulwark counters |
| Armor of Magma, Emerald, Ember, Crystal | Epic | up to +200 health and intelligence from magma cube kills; no coins lost on death (new in 0.28); immunity to lava and fire; stats 0 to 200% by light level |
| Glacite, Mineral, Sorrow | Epic/Legendary | +2 mining speed per Mining level; mining spread; +10% damage and +5 Magic Find on ghosts |
| Dragon armors (Young, Old, Protector, Wise, Strong, Unstable, Holy at Combat 16, Superior at 20) | Legendary | Superior: all **combat** stats +5% and Aspect of the Dragons ability +50% damage; Wise: ability mana cost 2/3; Young: +70 speed above half health and +100 speed cap; Strong: Aspect of the End +75 damage and +2 blocks; Unstable: lightning |
| Final Destination | Legendary | Vivacious Darkness: 2 Soulflow per 5s in combat **while sneaking** for +30 strength, +20 attack speed, +10 speed, intelligence x1.25, +200 ferocity and +100% damage vs Endermen |
| Armor of Divan | Legendary | helmet: 100 health, 130 defense, 80 mining speed, 30 mining fortune; five gemstone slots a piece, each opened with a Gemstone Chamber |
| Crimson sets (Basic, Hot, Burning, Fiery, Infernal) | Legendary | Dominus: melee attacks grant stacks; each gives 0.05 swing range on Basic, 0.1 from Hot, also 1 Ferocity from Burning, 2 from Fiery, and 10% damage on Infernal (MCW 880517); at 10 stacks a swipe; more pieces build stacks faster and keep them longer (one stack per 0.5s, lost after 10s, with four pieces [rec]). Needs Combat 22/27/32/37/42 and a clear of that Kuudra tier |
| Magma Lord / Thunder / Shark Scale / Diver | Epic/Legendary | sea creature chance, less damage from and more damage to sea creatures; Diver: breathe underwater |
| Trophy Hunter armors (Bronze to Diamond) | Uncommon-Legendary | Peace Treaty: immune to sea creatures but cannot catch them; more Trophy Chance per piece |
| Tuxedos | Epic-Legendary | Dashing (3 pieces): max health set to 75/150/250 for +50% to +150% damage |

### Equipment and Wardrobe

- **Equipment:** 4 categories (Necklaces, Cloaks, Belts, Gloves/Bracelets). Equipped from the "Your Equipment and Stats" menu (right-click item in hand, or click it in the inventory while the menu is open). Same upgrade stack as armor (reforge, enchants, Ultimate enchants, Recomb, gemstones, essence, Master Stars).
- Menu titles: the live menu is `Stats & Equipment` [rec] (SkyBlock Menu player head, `/stats`, `/equipment`); `Your Equipment` and `(1/2) Equipment Sets` exist too. Older text from the wiki: `Your Equipment and Stats`, empty slot names `Empty Equipment Slot` with lore `> Necklace`, `> Cloak`, `> Belt`, `> Gloves / > Bracelet`, plus `Empty Helmet Slot`, `Empty Chestplate Slot`, `Empty Leggings Slot`, `Empty Boots Slot`, `Empty Pet Slot`, `Empty Hand Slot`. Stat buttons on 0.28 [rec]: `Combat Stats`, `Mining Stats`, `Farming Stats`, `Foraging Stats`, `Fishing Stats`, `Hunting Stats`, `Wisdom Stats`, `Miscellaneous Stats`; also `Active Effects` and `SkyBlock Achievements`. Clicking a category opens `Your Stats Breakdown`, then pages such as `Stats ➜ Defense` and `Strength ➜ Flat Bonuses`. Unlocked at Combat 5 (wiki page of July 2026).
- **Wardrobe:** `/wardrobe` or `/wd` (optional page arg since 2023-06), unlocked at SkyBlock level 5. Live title `(1/3) Armor Sets` (the old `Wardrobe (1/2)` is gone); each slot is a column of four slot items (helmet, chestplate, leggings, boots) over a selector row that reads `Slot 10: Ready` or `Slot 3: Equipped`. Locked panes read `Slot N: Locked` with `Requires VIP`, `VIP+` etc. *(Fandom)*. Slots by Hypixel rank since 0.26: none 4, VIP 6, VIP+ 10, MVP 14, MVP+ 18; the Community Center sells up to 9 more for Gems. First time a full set is worn the date is stored in its slot. You cannot modify the currently worn set.
- **Equipment Wardrobe:** `/eq`, since 0.26, starts with 2 slots.
- **Loadouts:** `/loadouts`, `/loadout` or `/ld`, since 0.26: armor, equipment, pet, power, tuning template, Heart of the Mountain, Heart of the Forest and favored bait in one click. Title `(1/3) Loadouts`; icons `Loadout 1` with `Helmet:`, `Necklace:`, `Pet:`, `HOTM:`, `HOTF:`, `Power Stone:`, `Tuning Template Slot:`, `Favored Bait:`, then `Left-click to equip!` and `Right-click to edit` [rec]. Swapping a Heart tree has a 10 minute cooldown. Slots by rank as in the Wardrobe.

### Other relevant mechanics

- **Item status:** *(Fandom, page of 2022)* items are Safe, Neutral or Blacklisted (removed on a timer, about every 2 minutes). Same-ID items with the same UUID get blacklisted; that is the dupe check.
- **Power Orbs/deployables:** each lasts 60s, costs 50% of max mana and 50 Vitality, and buffs up to 5 players within 18 blocks (Plasmaflux 20); only one deployable buff applies. Healing is flat since 0.26.1, others get half:

| Orb | Wolf Slayer (0.28) | Heals a second | Also |
| --- | --- | --- | --- |
| Radiant | 2 | 30 | +25 Health Regen |
| Mana Flux | 4 (was 6) | 40 | +50 Health Regen, +50% mana regen, +10 strength |
| Overflux | 6 (was 7) | 50 | +100, +100%, +25 |
| Plasmaflux | 7 | 60 | +125, +125%, +35 |

- **Salvage:** salvaging a starred item returns half of what its stars cost. Attributes are no upgrade of the item: they belong to the player and come from shards ([guides/hunting.md](guides/hunting.md)). Runes are cosmetic.

## What the game shows

Strings below are quoted from the wiki's captured tooltips and dialogues (colour codes `&` as written by the wiki; the game uses `§`) unless they are marked [rec]. Hypixel now draws stat symbols as private-use glyphs in tooltips, so the old symbols in wiki text do not match.

**Rarity line (last tooltip line):** `EPIC DUNGEON CHESTPLATE`, `LEGENDARY DUNGEON CHESTPLATE` etc. A recombobulated item has one obfuscated letter on both sides: `§d§k§la §d§lMYTHIC HELMET §d§k§la` [rec]. The letter is `a` (older text has `L`), so the plain text is `a MYTHIC HELMET a`. The line above it may be `* Soulbound *` or `* Co-op Soulbound *`. Other seen type words: `RARE NECKLACE`, `RARE SWORD`-style. Reforgeable items end with `This item can be reforged!` above the requirement line; a requirement line reads `❣ Requires Catacombs Floor V Completion.` or `❣ Requires Foraging Skill 12.` or `❣ Requires Heart of the Mountain 10.`

**Name suffixes:** stars `✪✪✪✪✪` gold after name; Master Stars `✪✪✪✪✪➊` with red `➊➋➌➍➎`; stars 6-10 pink, 11-15 aqua.

**Stat lines (example, 5-star Shadow Assassin Chestplate):** `Gear Score: 560 (969)`, `Strength: +26.5 (+46.75)`, `Health: +254.4 (+448.8)`, and with HPB `Health: +244 (+4)` (yellow), reforge `(+7)` in blue, gemstones `(+12)` in light purple [rec]. Full set bonus block: `Full Set Bonus: Shadow Assassin` then lore. Enchant lines are blue; Ultimate is bold light purple `Bank V` with lore and `You can only have 1 Ultimate Enchantment on an item!`. Enchanted Book tooltips include `Apply Cost: 91 Exp Levels` and `Use this on an item in an Anvil to apply it!`.

**Gem slots:** `Gemstones: [⚔] [⚔]` (see Gemstones). **Accessory Power:** on the item (`Accessory Power: +19`), the `Accessory Bag` icon in Your Bags (`Accessory Power: 1,290`, `Selected Power: Hurtful`) [rec], and Maxwell's menu.

**Menus:**
- `Anvil` (slots `Item to Upgrade`, `Item to Sacrifice`, `Combine Items`). Reforge flow: `Reforge Item` (Blacksmith). `Enchant Item` (`Enchantments Guide`, `Sort`). `Bottles of Enchanting` (Experience Bottle, Grand, Titanic, Colossal; `Level When Applied`).
- `Experimentation Table`: `Superpairs` ("Main Experiment ... Play add-ons first!"), `Chronomatron` and `Ultrasequencer` ("Add-on Experiment"), `Pending experiment...` panes, `Experience Bottles` button; add-on lore: Ultrasequencer `1. Number(s) appear for 2 seconds. 2. They all disappear! 3. Click them in order from memory.`
- `(1/6) Accessory Bag` [rec] (sorts `Rarity`, `Game Stage`, `Alphabetical`, `Upgrades First`, `Missing First`, `Configurable First`; `Current Accessory Bag Slots: 129/142`), `Accessory Bag Thaumaturgy` (Maxwell main menu): power icons (Stick Commando, Iron Sword Disciplined, Lapis Inspired, Prismarine Ominous, Bread Prepared, Gold Ingot Fortuitous, Oxeye Daisy Pretty, Iron Chestplate Protected, Stone Simple, Diamond Warrior) with lore `Starter Power` / `Intermediate Power`, `Stats:`, `You have: 1,290 Magical Power` (still that name on 0.28 [rec]), `Click to select power!`. Shortcuts: `Accessory Bag Shortcut`, `Accessories Breakdown` (`22 MP x 0 Accs. = 0 MP` per rarity, `Total: 0 Magical Power`), `Learn Power From Stones` (9 identical stones), `Stats Tuning` (`Every 10 MP grants 1 Tuning Point.`, `Magical Power: 0 / Tuning Points: 0 / Unassigned Points: 0`), `Power Stones Guide` (each power: stone, source, `Combat level required: XXV`, `Learned: Not Yet`), `Tuning Template` (wiki text `Cost: 30,000 Bits`; the price is 10,000 now).
- `Select Power Stone` (from a loadout) [rec]: `Grandiose Stone Power`, `Master Stone Power`, `Advanced Stone Power`, `Intermediate Power`, `Starter Power`, then `Stats:`, `Unique Power Bonus:`, `Click to select reforge!` (Hypixel's wording) or `Power is selected!`. `Stat Tuning Template`: `Tuning Template #2`, `SELECTED`, `Locked Slot`.
- `(1/3) Armor Sets`, `(1/3) Loadouts`, `Stats & Equipment`, `Your Stats Breakdown`, `Pet Sitter` (Kat), `The Hex` (purple panes with obfuscated text: "Give your life to The Hex!" when empty, "mind" for weapons and armor, "time" for accessories; items list `Enchantments 0/26`, `Ultimate Enchantments 0/1`, `Hot Potato Book 0/10`, `Fuming Potato Book 0/5`, `Book of Stats`, `The Art of War`, `Recombobulator 3000`, `Reforge`), `The Hex -> Modifiers`.
- `(1/3) Pets` [rec]: items `[Lvl 98] Mole`, a favourite starts with `⭐ `, a skin adds ` ✦`, a dragon past its cap `[Lvl 200] [132✦] Jade Dragon`. Lore: `Mining Pet, Mecha Skin` or `Mining Mount`, `Held Item: Exp Share`, `(7/10) Pet Candy Used`, `Progress to Level 99: 23.3%` with `406,151.4/1.7M` below, or `MAX LEVEL` with `▸ 34,127,626 XP`, `Can be upgraded at Kat in The Hub!`, `Left-click to summon!` or `Click to despawn!`. Buttons: `Exp Sharing`, `Autopet` (`Rules used: 4/4`), `Pet Score Rewards` (`Your Pet Score: 330`), `Search`, `Sort` (Rarity, A to Z, Z to A, Pet Exp, Skill), `Pet visibility`, `+28 Pet Slots`.

**Chat messages:**
- Kat: see lines above. Maxwell: `[NPC] Maxwell: <name>, that's an excellent power!`, `I'm not so sure about this power, it's used by some dark wizards.`, `A wise choice, <name>!`.
- Hex shortcut: `Trying to pull a fast one, eh?!`
- Reforge Anvil block click: `Reforge Anvils have had their functionality replaced with Anvils. You may break this block and sell it to an NPC!`
- Book of Progression: `Congratulations! Your Book of Progression has been upgraded to Common!` *(Fandom)*
- Accessory bag: `Woah! You didn't select an Accessory Bag power! Visit Maxwell the Thaumaturgist in the Hub to fix that ASAP!`, `You had # blacklisted items in your Accessory Bag, they have been deleted! Sorry!` *(Fandom)*; `You selected the Bloody power for your Accessory Bag!`, `Your selected power was set to Bloody!`.
- Pets (read live by other mods, keys in [game-state.md](../game-state.md)): `You summoned your Rabbit ✦!`, `You despawned your Rabbit!`, `Autopet equipped your [Lvl 42] Rabbit! VIEW RULE`. The level-up line `Your <pet> leveled up to level N!` is still `[unverified]`.

**Item data model:** SkyBlock keeps item data in the `minecraft:custom_data` component (`ExtraAttributes` in older versions). The SkyBlock item id is the key most references use (`HYPERION`, `RECOMBOBULATOR_3000`, `HOT_POTATO_BOOK`, `PET_ITEM_TIER_BOOST`, `AUTO_RECOMBOBULATOR`, `THE_ART_OF_WAR`, `BOOKWORM_BOOK`, `SIL_EX`, `ROUGH_RUBY_GEM`...). Our `ItemReader` (`domain/item`) reads `id`, `uuid`, `modifier`, `enchantments`, `rarity_upgrades`, `upgrade_level` (older items `dungeon_item_level`), `hot_potato_count`, `art_of_war_count`, `gems` (with `unlocked_slots`) and `petInfo` (`type`, `tier`, `exp`, `heldItem`, `skin`, `candyUsed`, `uniqueId`). Items without a UUID stack; sacks and the Bazaar drop the data. Gemstone ids follow `<TIER>_<GEM>_GEM`. Ids keep old names after a rename: `DIRT_BOTTLE` is the Bottle of Sand, `MINER_OUTFIT_HELMET` the Prospector Helmet, `dragon_hunter` the Gravity enchant.

## Where a mod can help

All of these are display/analysis from read-only data unless marked. Many are built by now; [parity.md](../parity.md) has the state.

1. **Item upgrade audit / "The Hex view" overlay (high value, safe).** For the held or hovered item show what is missing: recombobulator, reforge vs best reforge, HPB 0-10 / FPB 0-5, Art of War/Peace, stars and Master Stars, gem slots empty or low tier, Silex/Wood Singularity/Transmission Tuner counts, Ultimate enchant, missing enchants. Data: tooltip lines and item NBT plus the static tables above (limits, caps). Mirrors the `The Hex` menu counters (Enchantments x/26, HPB x/10, FPB x/5).
2. **Accessory bag and Accessory Power tool (high value, safe).** Total AP and per-rarity breakdown (the `Accessories Breakdown` item gives it), missing accessories, upgrade-line duplicates, cost per AP, recomb candidates (AP +step), missing enrichments, whether the bag selected a power (the "Woah!" message), tuning point balance. Data: Accessory Bag GUI, Thaumaturgy menus, AP formula above, power stat formula `29.97 x ln(0.0019 AP + 1)^1.2`. Also compute the actual stat value of each power at the current AP and compare to the selected one.
3. **Tooltip price/value overlay (safe).** Craft cost, lowest BIN, Bazaar for modifier books, enchant books, Reforge Stones, gemstones; total "upgrade value". Data: item id + Bazaar/auction API.
4. **Pet HUD and advisor (safe).** Active pet, level, progress to next level, estimated XP per hour, candy used (10 max), Kat timer, "wrong pet for this skill" warning (x0.33 penalty), Exp Share overview, a growth item left on a pet at max level, Chimera value, Pet Score and MF thresholds. Data: tab list pet widget, Pets menu tooltips, pet NBT.
5. **Reforge advisor (safe).** For item class and rarity list best reforge and where to get the stone, cost to apply (by the stone's rarity) and Mining level requirement (at least V).
6. **Enchant/Experimentation Table helpers.** (a) Profit overlay for Superpairs rewards and book values, XP-per-reset math (safe). (b) Solvers for Chronomatron/Ultrasequencer/Superpairs that only highlight the answer (gray area, display only; **rules risk**: auto-click versions are macros and must not be built).
7. **Stacking enchant tracker (safe).** Progress bar to next milestone for Champion, Compact, Cultivating, Expertise, Hecatomb, Toxophilite, Absorb using the milestone table above.
8. **Dungeon gear planner (safe).** Star/Master Star cost progress, gear score display, Master Star drop chance and chest cost reminders, Hyperion/Terminator style rules (Catacombs 27 for Terminator).
9. **Armor/equipment/wardrobe helper.** Show set bonus status, Wardrobe layout and "slot X is Y" labels, quick-equip keybind (one click per key press only; **rules risk** if it loops or macros swaps in combat), equipment-slot gaps.
10. **Item protection (safe).** Block accidental drops/sales of valuable items (stars, Master Stars, Recombobulated gear, HPB-heavy), or items with gem slots filled.
11. **Autopet rule viewer (safe).** Show which rule would trigger next and conflicts; cannot add rules automatically.
12. **Performance angle (new, requested):** mod-level FPS work relevant to item/GUI code: cache parsed tooltips and NBT per item stack (hash by uuid+timestamp) instead of re-parsing every frame; avoid per-frame string splits in the Accessory Bag overlay; defer price lookups off the render thread. Not covered by the wiki.

## Open questions

- The chat line for a pet's level-up, and the live text of the star beside `Gear Score` (0.27.3).
- Colours of stars 6 to 15 and of Farming for Dummies, and whether a middle click still turns a full set bonus off: Fandom only.
- Apply cost when a book raises an enchant the item already has: MCW says free, the tooltip shows a cost.
- Last Stand V: +25% defense (MCW) or +12.5% (item data).
- Citrine: 10/12/16 Foraging Fortune for Fine/Flawless/Perfect on a Legendary item (wikis) or 5/6/8 (item data).
- The highest Pet Score and the exact maximum Accessory Power after 0.28 ([pets](guides/pets.md#open-questions), [accessories](guides/accessories.md#open-questions)).
- Special and Very Special items: whether their reforge stats still equal Mythic after 0.27.2.
