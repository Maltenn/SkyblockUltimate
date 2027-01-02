# Pets: leveling, Kat upgrades and the best pet for each job

> **Topic:** how pet XP works after 0.28, the cheapest ways to level, every Kat price group, Pet Score, and which pet to use where · **Area file:** [items-gear.md](../items-gear.md#pets) · Related guides: [magic-find-pet-growth.md](magic-find-pet-growth.md#pet-growth-028) (how Pet Growth stacks), [skills.md](skills.md), [trading.md](trading.md#kat-flips), [events-calendar.md](events-calendar.md), [garden.md](garden.md), [fishing.md](fishing.md), [foraging.md](foraging.md)
> **Checked:** 2026-12-30 · **Current as of:** patch **0.28** (2026-12-08): Pet Luck became **Pet Growth**, and most pets that mobs drop now drop only as Common.
> **Fact-checked:** 2026-12-25, second reader. The prices and the sums of 2026-12-30 have one reader only.
> **Sources:**
> - Patch notes on the Minecraft Wiki: [0.28](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_8) (rev 902630, its pet table read again whole), [2026-12-15](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_15) (900593), [0.27.3](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/November_17) (878636), [0.27.2](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/October_6) (864524), [0.27](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/August_4) (807306), [0.25](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/May_26) (758463), [0.24.1](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/January_27) (902629).
> - Minecraft Wiki, whole pages (revision): [Pets](https://hypixelskyblock.minecraft.wiki/w/Pets) (906283; its leveling part still waits for 0.28), [Kat](https://hypixelskyblock.minecraft.wiki/w/Kat) (901455), [Pet Items](https://hypixelskyblock.minecraft.wiki/w/Pet_Items) (900584), [Fann](https://hypixelskyblock.minecraft.wiki/w/Fann) (893631), Zog (898865), Bea (891436), Oringo (895490), Old Man Duke (897920), Golemsmith Gertrude (898529), Autopet (838190), Exp Share (881109), Super Scrubber (892900), Rainbow Feather (883176), Taming (900591), Pet Growth (906535), Pet Candies (896629), Kat/Costs (901393), Frog Pet (901637), Squid Pet (902163), Dolphin Charms (902088), Module:Pet/Data (905265), Kiwi Shard (882103), Thomas Pickson Jr. (903758), Duncan (898824), SkyBlock Levels/Tasks (906084).
> - Minecraft Wiki, parts of the pages for Chicken (901530), Zombie (902166), Squid (902163), Frog (901637), Sloth (902126), Dolphin (902078), Hermit Crab (901674), Guardian (901673), Armadillo (901494), Baby Yeti (901507), Hedgehog (898363), Iron Golem (902062), Copper Golem (901546), Rock (902105), Reindeer (902843), Owl (904578), Golden Dragon (898349), Ender Dragon (904357).
> - Fandom, from before 0.27: [Pets](https://hypixel-skyblock.fandom.com/wiki/Pets) (rev 624575, 2026-04-21), [Kat/Costs](https://hypixel-skyblock.fandom.com/wiki/Kat/Costs) (623351), [Fann](https://hypixel-skyblock.fandom.com/wiki/Fann) (619875), [George](https://hypixel-skyblock.fandom.com/wiki/George) (623304).
> - XP table, recipes and perk values: [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT), commit `d4765041`, 2026-12-24.
> - Prices of **2026-12-30, 16:21 UTC** from Hypixel's own data: the Bazaar (instant buy, unless a line says buy order) and all 47 pages of the Auction House. An auction price here is the **third-cheapest** Buy It Now offer, so that one lucky or mistaken listing does not count.
>   They are asking prices, not sales. Kat's materials from the item data (commit `ac01500e`, 2026-12-29) and the wiki. Older: [SkyBlock Progress, pets](https://skyblockprogress.com/pets) (snapshot 2026-12-10). Lines marked *(ours)* are our own sums or advice.

## The short version

1. **Always have a pet out**, of the type of the skill you are doing. Another type earns only a third.
2. **Craft the cheap ones and take them to Kat,** the Hub NPC who raises a pet's rarity for coins, materials and waiting time. Thirteen pets go from Common to Legendary for 25,000 to 450,000 coins each, materials included,
   in an hour or less each. For Pet Score alone, **stop most of them at Rare or Epic**: 75 points cost about 1.4M that way ([route](#pet-score)) *(ours)*.
3. **Taming 20 first.** Kat needs Taming 1, 5, 10, 20 and 25 for the five steps.
4. **Give the pet a growth item** while it levels: a boost from Zog for 1,000 coins, later a Cretan or Hephaestus Urn. Swap to a stat item at level 100; the old item comes back for a fee.
5. **Fill the Exp Share slot.** A second pet levels for free.
6. **Leave a pet with Fann,** the Hub trainer who levels pets while you are offline. The Light session is the cheapest per XP; the free one costs nothing.
7. **Then buy the pet for your main activity** from the table below. **Look at the level 100 offers first:** for about half of the pets the 25M XP cost less there than any other way you pay for ([sums](#leveling-cheapest-first)).
8. **Before you give Kat an expensive pet, add the materials.** For Blaze, Scatha, Megalodon and a few others they cost far more than her coins ([table](#where-the-materials-are-the-price)).

## How pet XP works

Pet XP = skill XP × type factor × skill factor × (1 + Pet Growth / 100). All Pet Growth points are added up first ([why](magic-find-pet-growth.md#pet-growth-028)).

| Piece | Value |
| --- | --- |
| Pet type matches the skill | ×1 |
| Pet type does not match | a third (Bingo Pet and Precursor Drone match every skill; the Owl never matches) |
| Fishing XP | ×1.5 on top. **Mining lost its ×1.5 in 0.27** (2026-08-04) |
| Alchemy and Enchanting XP on a pet of another type | a twelfth |
| Carpentry, Taming, Dungeoneering, Runecrafting, Social XP | nothing |
| Wisdom | Raises the skill XP, so the pet gains too |
| Wisps | Level only from Gabagool |
| Kuudra Pet | Gains XP only on the Crimson Isle |

**Pet Growth** (0.28): each point is +1% pet XP for every pet. How the points stack is in [magic-find-pet-growth.md](magic-find-pet-growth.md#pet-growth-028).

| Source | Pet Growth |
| --- | --- |
| Taming | +1 per level, up to +60 |
| Reindeer Pet (60 North Stars, Einary at Jerry's Workshop) | +1 per pet level, up to +100, only while it is out |
| Dolphin Pet | +0.25 per pet level, up to +25, only while it is out |
| Pet items | +10 to +60 ([list](#which-pet-item)) |
| Diana as mayor or minister | +25 |
| Pet Growth Potion | +2.5 to +10 |
| Falcon Shard (Battle Experience) | +1 to +10, Combat only |
| Beastmaster Crest | +0.1 to +5 |
| Jacobus Register, Streamer's Century Cake | +1 each |

**Example** *(ours)*: 1,000,000 Mining XP with a mining pet, Taming 50 and a Hephaestus Urn gives 1,000,000 × 2.1 = 2.1M pet XP.
The same with a combat pet: 0.7M. A million Fishing XP on a fishing pet: 3.15M.

### XP needed

Total XP from level 1. A Mythic pet uses the Legendary table.

| Level | Common | Uncommon | Rare | Epic | Legendary, Mythic |
| --- | --- | --- | --- | --- | --- |
| 50 | 89,285 | 157,720 | 254,665 | 403,000 | 573,730 |
| 80 | 1,308,285 | 2,055,220 | 2,957,665 | 4,234,500 | 5,619,230 |
| 90 | 2,752,785 | 4,237,220 | 6,034,665 | 8,641,500 | 11,686,230 |
| **100** | **5,624,785** | **8,644,220** | **12,626,665** | **18,608,500** | **25,353,230** |

- **Levels 1 to 90 are less than half.** A Legendary pet at 90 has 11.7M of 25.4M.
- **Golden, Jade and Rose Dragon go to 200.** Level 100 only hatches the egg. Level 200 needs about 210.3M in all, or 8.3 normal Legendary pets.
- **XP survives a rarity upgrade.** The level drops because each level costs more: a Common at 100 has the XP of a Legendary at 80, an Epic at 100 that of a Legendary at 96 *(ours)*.
- **XP past level 100 is kept too.** An Epic that stays out at level 100 banks the extra XP, and the Legendary gets it. So you can hold the full Kat discount and lose nothing.
- **A dragon egg cannot hold a pet item** before level 100. Taming, Diana and the potion still count.

## Leveling, cheapest first

**1. Play with the right pet out.** Free, and it is what gives Taming XP, also with a pet that is already level 100. Change the pet when you change activity.

**2. Exp Share.** One extra pet earns a share of what your active pet earns. Two more slots open while Diana's Sharing is Caring is on.

| Adds | Share |
| --- | --- |
| Taming | 0.2% per level, up to 12% |
| Exp Share item on the pet in the slot | 15% |
| Toucan Shard (Why Not More) | 1% to 10% |
| Diana, Sharing is Caring | 10% |
| All of it | 47% |

The active pet loses nothing. No pet out means no shared XP, and the type and skill factors still count. The item is 1 Exp Share Core plus 72 Enchanted Gold Ingots, and getting it back later costs 250,000 coins.

**3. Fann** (9.5 73 -62.5 in Pet Care) trains pets while you are offline. Slot 2 opens after feeding Hootie 5 Great Carrot Candies, slot 3 after 1 Ultimate.

| Session | Taming | Cost per day | Pet XP per day | Coins per XP *(ours)* | Level 1 to 100 Legendary *(ours)* |
| --- | --- | --- | --- | --- | --- |
| Free | 10 | none | 20,000 to 50,000 | 0 | over 500 days |
| **Light** | 20 | 200,000 | 250,000 | **0.80** | 101 days, 20.3M |
| Moderate | 30 | 1,000,000 | 500,000 | 2.00 | 51 days, 50.7M |
| Expert | 40 | 2,000,000 | 750,000 | 2.67 | 34 days, 67.6M |
| Ultra | 50 | 2,750,000 | 1,500,000 | 1.83 | 17 days, 46.5M |
| Turbo | 60 | 3,000,000 + 500 Bits | 2,500,000 | 1.20 + Bits | 10 days, 30.4M + 5,100 Bits |

- An Owl Pet (2.2M from Fann) gives up to +10% XP and up to 5% off. Boreal Owl Shards give up to +20% XP.
  With both at their best, Light gives 325,000 a day and Turbo 3.25M. The Owl's nearly 5 Taming Wisdom also counts while it sits in the menu.
- **Skip Moderate and Expert** *(ours)*: they cost more per XP than both Light and Ultra.
- Cancelling refunds only half of the time left. An Enchanted Clock skips 1 hour, every 48 hours.

**4. Food.** At most 10 candies per pet for life, whatever their size.

| Food | Pet XP | Counts toward the 10 |
| --- | --- | --- |
| Simple / Great / Superb Carrot Candy | 20,000 / 200,000 / 750,000 | yes |
| Ultimate Carrot Candy | 1,500,000 | yes |
| Ultimate through a Caducous Feeder | 1,650,000, two per 20 hours | no |
| Pet Cake / Chyme | 10,000 / 90,000 | no |
| Fish Food, for losing a Loudmouth Bass duel | varies | no |
| Rainbow Feather, from a Sparkling critter in the Safari | one whole level, also above 100 on a dragon | not stated |

Ten Ultimates are 15M, or 59% of a Legendary pet *(ours)*. Use only big candies on a pet you will keep. A level 100 pet cannot eat.
A Rainbow Feather is worth most on a dragon: every level above 100 costs 1.89M XP *(ours)*.

Pet Growth does not raise what candy gives, says the wiki's candy page; only Gabagool for Wisps gets it. The 0.28 notes say "all sources", so this is not certain (open question 1).

**What candy costs** *(ours, prices of 2026-12-30)*: an Ultimate is 1.97M, or 1.3 coins per XP, and 1.2 through the Feeder. A Superb is 1.7, a Great 1.7 (0.5 with a buy order that fills), a Chyme 11.
Ten Ultimates are 19.7M for 59% of the way. **Most pets are cheaper bought at level 100 than fed.**

**5. Buy it leveled.** A level 100 pet costs more than a level 1 one, and that difference is the price of 25.35M XP. Divide it, and every way can be compared *(ours, Legendary pets, 57 kinds with at least three offers each)*:

| Way | Coins per XP | A whole Legendary pet |
| --- | --- | --- |
| Playing with it, Exp Share | 0 | 0 |
| Bought at 100: Rabbit, Baby Yeti, Sheep, Elephant, Silverfish | 0.15 to 0.28 | 3.8M to 7.2M more than level 1 |
| Bought at 100: Frog, Penguin, Ocelot, Blue Whale, Parrot, Megalodon, Giraffe, Wither Skeleton, Dolphin, Chicken | 0.35 to 0.49 | 9M to 12.3M more |
| Fann, Light, with the best Owl and shards | 0.58 | 14.8M, 78 days |
| Bought at 100: Hound, Hermit Crab, Slug, Lion, Flying Fish, Tiger, Squid, Monkey | 0.53 to 0.77 | 13.5M to 19.5M more |
| **The middle of all 57 pets** | **0.79** | 20.0M more |
| Fann, Light | 0.80 | 20.3M, 101 days |
| Bought at 100: Horse, Skeleton, Mole, Blaze, Black Cat, Owl, Spider, Scatha, Spirit | 1.0 to 1.3 | 26M to 34M more |
| Ultimate Carrot Candy | 1.3 | 19.7M for the ten you may feed |
| Fann, Ultra | 1.83 | 46.5M, 17 days |

- **So:** buy a Rabbit, Sheep, Elephant or Baby Yeti at level 100. Level a Spider, Skeleton, Snail (1.7) or Reindeer (2.9) yourself, or with Fann's Light session.
- **Fann's Ultra pays for hardly any pet.** It is for a pet nobody sells at level 100, or for one you will not wait for.
- **It works backwards too:** a pet you leveled by playing sells for 4M to 34M more than you paid. Pets of your own skill level for free while you play *(ours)*.

### Which pet item

| Situation | Item |
| --- | --- |
| Leveling, no money | the Common growth boost for that skill (+15), or the All Skills Exp Boost (+10): 1,000 coins each at Zog |
| Leveling on Farming | Rare boost (+45), 100 Brass at SkyMart; Epic (+60), 1.5M coins at Duncan (a random Catacombs room) |
| Leveling on Mining | Uncommon boost (+30), 10,000 coins at Thomas Pickson Jr. (Golemforge, -3.5 68 -265); Rare (+45), 20% chance from Mining Events. There is no Epic one |
| Leveling on Combat | Uncommon boost (+30), 250,000 coins at Zog; Epic (+60), 0.1% from Pyroclastic Worms |
| Leveling on Foraging, Fishing | Uncommon to Epic (+30 to +60) are rare drops, such as Manta Ray 0.1% or Helix Tree Gifts 1 in 4,000 |
| Leveling, several skills | Cretan Urn (+30, 0.5% to 1.5% from Cretan Bulls, [diana.md](diana.md)), then Hephaestus Urn (+60) |
| In the Exp Share slot | Exp Share (+15%) |
| Finished, combat | Minos Relic (+33.3% of the pet's stats, not its perks), Hephaestus Relic (+50%); Antique Remedies (+80% Strength); Textbook (doubles Intelligence, Lapis X) |
| Finished, farming | Green Bandana (+4 Farming Fortune per Garden level), Yellow Bandana (+30, 300 Brass) or Lucky Clover (+7 Overbloom); Brown Bandana while spawning pests |
| Finished, mining | Quick Claw (+1 Mining Speed and Fortune per 2 levels) |
| Finished, fishing | Washed-up Souvenir (+5 Sea Creature Chance), Edible Seaweed (+10 Fishing Speed) |
| Finished, foraging | Winding Ivy (+10 Sweep, 250 of Miria's Coupons at Milestone IV) |

**What the growth items cost** at auction on 2026-12-30: Cretan Urn 250,000 · Hephaestus Urn 65M · Rare Foraging boost 20,000, Epic 250,000 · Epic Farming 1.6M · Rare Combat 560,000, Epic 4.0M · Epic Fishing 6.0M · Rare Mining 250,000 · Exp Share 2.7M.

- **The Cretan Urn is the one to buy** *(ours)*: +30 in every skill for a quarter of a million. An Epic boost only adds something for one skill.
- **The Hephaestus Urn is a luxury** *(ours)*. Its 30 points more are worth about 0.24 coins per skill XP, at 0.8 coins for a pet XP. It has paid for itself after some 270M skill XP on the right pet.
- Do not wait for the rare drops: the Epic Foraging boost is a 1 in 4,000 drop and costs as much as a Cretan Urn.

**Swapping.** A pet holds one item. Since 0.24.1 the old item comes back to you when you put on a new one. The fee follows the rarity of the item you take off:
25,000 coins for Common, 50,000 Uncommon, 100,000 Rare, 250,000 Epic, 500,000 Legendary. A Super Scrubber (25,000 at Plumber Joe) takes an item off without a new one; the fee still applies.

## Kat: raising the rarity

Kat stands in Pet Care at **10.5 72 -53.5**. One pet at a time, in real time, and you can be offline.

**Taming needed:** 1 for Uncommon, 5 for Rare, 10 for Epic, 20 for Legendary, 25 for Mythic.

- **Discount:** 0.3% off the coins per pet level, so 30% at level 100. It does not touch the materials.
- **Time:** a Kat Flower (500 Bits) skips 1 day, a Kat Bouquet (2,500 Bits) 5 days. Kiwi Shards cut up to 10%.
- **Before you walk there:** take off a Tier Boost (Kat refuses the pet), bring the coins and the materials, and pick a pet you can miss for days.
- **Level first or upgrade first?** *(ours)* Both end at the same XP. For cheap pets, upgrade at once: the perks are worth more. For the zoo pets
  (14M to 17M last step), level first and save 4.2M to 5.1M.

### Price groups, Common to Legendary

Full **coin** price and time for all four steps, at pet level 1, materials extra *(sums are ours)*. What the materials add is in the [next table](#where-the-materials-are-the-price).

| Coins | Time | Pets | Material |
| --- | --- | --- | --- |
| **18,000** | under 2 min | Chicken, Horse, Silverfish, Zombie, Jerry | their own drop or Cobblestone; Jerry needs Move Jerry items |
| **90,000** | 1 h | Bat, Endermite, Mithril Golem, Ocelot, Rabbit, Sheep, Skeleton, Spider, Wolf | about 60 enchanted items of one collection |
| 0 | 1 h | Iron Golem, Copper Golem | four engines: 30 Reassembled Golemhearts in all, plus ingots ([mining-chapters.md](mining-chapters.md)) |
| 61,100 | 9 min | Dolphin | four Dolphin Charms ([fishing-outpost-chapters.md](fishing-outpost-chapters.md)) |
| 0 (dippers 555,500) | 4 d 1 h | Bee | Honey Dippers, all sold by Bea |
| 1.26M | 10 h | Frog | Frog Treats, 180 of Agatha's Coupons in all. Fandom and the item data still have 360,000 coins; the Minecraft Wiki's cost list was renewed on 2026-12-18 with the higher price |
| 425,000 | 22 h | Mooshroom Cow, Pigman, Snail, Wither Skeleton | enchanted collection items |
| 760,100 | 4 d 1 h | Griffin, Pig, Seal, Witch | one upgrade item per step |
| 900,000 | 8 d 7 h | Bal, Enderman, Flying Fish, Ghoul, Hound, Magma Cube, Megalodon, Scatha, Slug, Squid, Tarantula | from the pet's own area. The Squid too: the wiki lists only its materials, but the 0.28 notes put 50,000, 100,000, 250,000 and 500,000 coins over that whole table |
| 900,000 | 10 d | Baby Yeti | Ice Hunks |
| 1.26M | 2 d 9 h | Hermit Crab | Bayou junk |
| 1.29M | 7 d 13 h | Armadillo | none |
| 1.38M | 1 d 17 h | Sloth | Sloth Claws |
| 3.62M | 7 d 7 h | Guardian | 64 Enchanted Prismarine Shards at the end |
| 4.25M | 11 d | Blaze, Glacite Golem, Mosquito, Orchid Mantis | enchanted materials |
| 0 (chunks 5,555,000) | 10 d | Rock | Andesite Chunks from Old Man Duke, Deep Caverns, -15.5 40 -424.5 |
| 9.99M | 22 d | Blue Whale, Giraffe | cooked cod / acacia |
| 14.99M | 22 d (Elephant 16 d) | Elephant, Lion, Tiger | Lion and Tiger: 1,024 enchanted beef or chicken |
| 16.25M | 11 d | Crow | Moonflower and Galatea shrooms |
| 17.99M | 22 d | Monkey | none |

### Where the materials are the price

All four steps with materials bought on the Bazaar on 2026-12-30, against a finished low-level Legendary at auction *(ours)*. The Common starter comes on top. Pets that are not listed need less than 1M of materials, except the Blue Whale and Giraffe (1.3M) and the Ender Dragon's eyes (10M).

| Pet | Kat's coins | Materials | Together | Legendary at auction | |
| --- | --- | --- | --- | --- | --- |
| Baby Yeti | 0.9M | 1.8M | 2.7M | 11.7M | Kat |
| Squid | 0.9M | 1.2M | 2.1M | 14.0M | Kat |
| Hound | 0.9M | 1.3M | 2.2M | 11.4M | Kat |
| Enderman | 0.9M | 3.3M | 4.2M | 13.3M | Kat |
| Frog | 1.26M | 3.2M | 4.4M | 8.5M | Kat, with treats from your own coupons |
| Sloth | 1.38M | 4.3M | 5.7M | 20.3M | Kat, with claws from your own coupons |
| Slug | 0.9M | 6.5M | 7.4M | 9.4M | about even: 8 days of Kat for 2M |
| Iron Golem, Copper Golem | 0 | 6.5M, 8.7M | 6.5M, 8.7M | 13.4M, 13.5M | Kat, with Golemhearts you mined |
| Blaze | 4.25M | 15.3M | 19.6M | 32.5M | Kat, 11 days |
| Glacite Golem | 4.25M | 16.9M | 21.2M | 34.0M | Kat, 11 days |
| Crow | 16.25M | 3.5M | 19.8M | 37.3M | Kat, 11 days |
| Mosquito | 4.25M | 24.1M | 28.3M, and a starter of 27M to 35M | 80.0M | few offers |
| Orchid Mantis | 4.25M | 30.5M | 34.8M | 52.5M | Kat, 11 days |
| **Megalodon** | 0.9M | **45.4M** | **46.3M** | **17.0M** | **never the last step: buy it.** Eight Great White Shark Teeth at 5.5M each |
| Griffin | 0.76M | 57.3M | 58.1M | 51.0M | buy the Legendary |
| Scatha | 0.9M | 122.0M | 122.9M, and a starter of 110M | 258.9M | small gain: 60 Gemstone Mixtures at 2.03M |
| Pig, Seal, Witch | 0.76M | 16M, 34M, 612M | 17M, 35M, 613M | 13M, 53.5M, 265M | their upgrade items have few offers and jump around; with buy orders 3M, 19M and 95M |

- **With buy orders** the materials cost a tenth to a half less. Golemhearts, Slug, Frog and Sloth items have wide gaps between buying and ordering.
- **The nine one-hour pets** come to 0.13M (Bat) up to 0.45M (Skeleton) with materials, the four quick ones to 25,000 (Zombie) up to 130,000 (Horse).

**Only the last step exists:** Spirit 5M, 10 days. Parrot, Jellyfish and Turtle 15M, 10 days. Ender Dragon 400M, 20 days, 8 Summoning Eyes.
**Phoenix,** Special to Very Special: 100M, 20 days, 1,024 Enchanted Blaze Powder. It gives no Pet Score.

**Legendary to Mythic:** 1 hour and 1M for most, plus one special item. Cheaper in coins: Jerry 25,000; Bat, Dolphin, Endermite, Mithril Golem, Rabbit
and Spider 100,000. Dearer: Bee 10M, Elephant 14M. The item is the real price. Kat does it for 21 pets: the ones above and Armadillo, Baby Yeti, Black Cat,
Enderman, Flying Fish, Frog, Griffin, Guardian, Hermit Crab, Rat, Snowman and Tarantula. Dolphin takes 10 minutes and Jerry one.

**Not at Kat:** Bingo, Eerie, Grandma Wolf (Bestiary milestones), Kuudra (Kuudra Chunks), Montezuma (Enigma Souls), Rift Ferret and the Wisps (Upgrade Stones).

**Upgrading to sell.** After 0.28 most drops are Common, so more upgrading goes through one slot per player.
**The one-hour pets look best per hour of Kat** *(ours)*: a crafted Wolf, Rabbit, Sheep, Ocelot, Skeleton, Spider or Mithril Golem costs 0.2M to 0.5M up to Legendary, and the offers stand at 3.7M to 5.9M.
There were 17 to 86 offers of each, and nobody has told us how fast they sell, so try one before you craft five. Sums after fees, and a warning about flip lists, are in [trading.md](trading.md#kat-flips).

## Pet Score

Your best copy of each pet counts: Common 1, Uncommon 2, Rare 3, Epic 4, Legendary 5, Mythic 6, and **+1 at max level**. Special and Very Special
(Phoenix, Gold Golem) give nothing. Each point gives **3 SkyBlock XP**.

| Score | 10 | 25 | 50 | 75 | 100 | 130 | 175 | 225 | 275 | 325 | 375 | 450 | 500 |
| --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- | --- |
| Magic Find | +1 | +2 | +3 | +4 | +5 | +6 | +7 | +8 | +9 | +10 | +11 | +12 | +13 |

A second pet of the same kind adds nothing. **The highest score is 536** (1,608 SkyBlock XP), 543 with the Bingo Pet on a Bingo profile *(ours)*: a count over the wiki's pet data of 2026-12-25 and our own over the item data agree.
The wiki's task list says 1,575 XP, which is 525 points. The last Magic Find step needs only 500.

**Cheapest route** *(ours, prices of 2026-12-30, materials included)*. The last step at Kat is the dear one: Epic to Legendary costs 70,000 to 240,000 coins for one point, the steps before it 15,000 to 50,000.
So take many pets to Rare or Epic before you finish any but the cheapest.

| Pet Score | Magic Find | Cheapest mix, no Kat step over an hour | Hours of Kat | The same from auctions alone |
| --- | --- | --- | --- | --- |
| 50 | +3 | 0.5M, 19 pets | 2 | 5.8M |
| **75** | +4 | **1.4M, 27 pets** | 5 | 12M |
| **100** | +5 | **3.5M, 31 pets** (3.1M if you wait six days) | 16 | 22M |
| 130 | +6 | 9.3M (7.3M in ten days) | 21 | 40M |
| 175 | +7 | 29M (20M in eighteen days) | 23 | 76M |

1. **To Legendary at once:** Zombie (25,000 all in), Silverfish (38,000), Chicken (57,000), Dolphin (66,000 with the charms from Angler Marvin's [challenge](fishing-outpost-chapters.md)) and Horse (136,000).
   The first two, Chicken and Horse are crafted from 64 of their material and an Egg. **25 points for 0.3M, in a quarter of an hour.**
2. **Buy at the auctions:** Legendary Rat 78,000, Rare Armadillo 15,000, Rare Guardian 40,000 (Epic 100,000), Common Enderman, Ghoul and Hound 25,000 each, Common Tarantula 50,000. **15 points for 0.3M.**
3. **Craft and stop at Rare:** Endermite, Spider, Mithril Golem, Ocelot, Rabbit and Wolf, 36,000 to 113,000 each, 15 minutes of Kat. The Bat goes to Epic (64,000). **22 points for 0.5M.**
4. **Ones and twos:** Bee to Rare (6,000 coins, one hour), Skeleton, Pigman and Wither Skeleton to Uncommon, and a Common Crow, Rock (500 coins), Sheep and Mooshroom Cow. **That makes 75.**
5. **For 100,** take the pets of step 3, the Skeleton and the Sheep to Epic, finish Bat and Spider, buy the Epic Guardian, and give Kat the drops (Enderman, Ghoul, Hound, Tarantula) for one step.
   Add a Bal, Snail and Mooshroom Cow at Uncommon and a Common Elephant and Griffin.
6. **Fill the nights.** A long step costs only a slot you do not use: Bee to Epic (25 hours), Rock to Rare (3 days, 55,000 coins), Elephant to Rare from a Common one of 99,000.
7. **Copper and Iron Golem** cost no coins if you mine the Golemhearts: 10 more points.

- **Every recipe needs its collection,** tier III for the 13 pets with short steps. Without it, buy the Common pet: 0.1M to 0.8M.
- **Use the pets you play with first.** One point is the same whichever pet gives it, so finish the ones from [the next table](#best-pet-for-each-job).
- Sell pets only after you know your score: selling the best copy lowers it.
- Single offers move every day. Check a price before you follow the list.

The Pets menu holds 112. Two upgrades of 28 slots cost 5,000 Bits each.

## Best pet for each job

Values are for level 100, Legendary unless noted, from the item data of 2026-12-22. "Start" is what we would get first *(ours)*.

| Job | Start | Then | Why |
| --- | --- | --- | --- |
| Skill XP: Farming | Rabbit | Rabbit | +30 Farming Wisdom |
| Skill XP: Mining | Silverfish | Silverfish | +30 Mining Wisdom, +150 Mining Speed, Haste III |
| Skill XP: Foraging | Ocelot, Epic | the same | +30 Foraging Wisdom at level 100. Legendary gives no more Wisdom, only needs more pet XP |
| Skill XP: Fishing | Squid | Squid | +30 Fishing Wisdom |
| Skill XP: Combat | Wolf | Ghoul, Hound, Tarantula or Mythic Enderman against their own mob type (+50); Iron Golem on mining islands (+40) | Wolf gives +30 Combat Wisdom everywhere |
| Skill XP: Enchanting | Guardian | Mythic Guardian | +30 Enchanting Wisdom; Mythic adds +7% ultra-rare books |
| **Farming, coins** | Mooshroom Cow | Rose Dragon 200 | +100 Farming Fortune, more with Strength, and bonus Mushrooms |
| Farming, collection | Chicken (+100 Farming Fortune, public islands only) | Elephant (Mythic: +200 Farming Fortune, +20% Sowdust) | Elephant wins below about 1,429 Strength, Mythic below about 2,858 |
| Farming, sprayed plot | Slug (+100 Farming Fortune) | | only while the plot is sprayed |
| Spawning pests | Slug (+40 Bonus Pest Chance) | Mosquito (+50, faster traps) | |
| Killing pests | Hedgehog (500 pests at Phillip) | Rose Dragon 200 | |
| **Mining Mithril** | Mithril Golem | Mythic Mithril Golem | +200 speed on Mithril, +20% Mithril Powder |
| Mining gemstones | Armadillo (breaks blocks as you ride; Legendary 1M) | Scatha (+125 Fortune, +100 Gemstone Fortune with drills, +20% powder) | Scatha: Common 110M, Legendary 259M |
| Magma Fields | Bal | Bal | +3 Pristine, +150 Heat Resistance |
| Mineshafts | Glacite Golem | Glacite Golem | +100 Mining Fortune, Pristine per looted corpse, +20% Glacite Powder |
| Copper, iron, gold; commissions | Copper Golem | Copper Golem | +100 Fortune on those ores, 10% double commission progress |
| **Fishing sea creatures** | Dolphin | Ammonite (up to +16 with HotM 10), Megalodon for sharks | Dolphin: +6.5 Sea Creature Chance, +10.5 in the Hub. Megalodon: +10 anywhere |
| Fishing speed, lava | Flying Fish | Mythic Flying Fish | +80 Fishing Speed |
| Treasure, hotspots | Hermit Crab | Mythic Hermit Crab | better treasure tiers; Mythic adds 20 points to the 15% chance of a hotspot creature |
| Jerry's Workshop | Reindeer for gifts, treasure and pet leveling | Baby Yeti for sea creatures | |
| **Foraging logs** | Monkey (+60 Foraging Fortune) | Sloth (+65 Sweep on throws, Starlyn points), Mythic Frog, Jade Dragon 200 | Monkey's Sweep works only in The Park |
| **Combat, general** | Lion or Tiger | Golden Dragon 200, Ender Dragon in The End | Tiger +100% damage to a lone target. The Lion levels with Foraging XP, not Combat |
| Combat, bow | Skeleton | | +75% arrow damage, doubled in dungeons |
| Combat, mage | Sheep (-20% mana cost) | Crow (+20% Ability Damage, 15% shorter cooldowns) | |
| Zombie / Spider / Blaze-area fights | Zombie / Spider / Blaze | | +150% damage to Undead, +150% to Arthropods, +10% combat stats on the Isle |
| Zealots | Enderman | Mythic Enderman | +25% special Zealot chance |
| Tanking | Turtle | | +40% Defense standing still, no knockback |
| Dungeons, in the menu | Spirit | | first death costs 1 score; works without being summoned |
| Dying with coins | Phoenix | | keeps your coins; worth less since 0.28, when a death costs 10% instead of 50% |
| Diana | Griffin | Mythic Griffin | needed for the ritual; higher rarity, more creature types |
| Island minions | Rabbit (farming), Ocelot (logs), Spider, Magma Cube, Pigman or Snail (Red Sand) | | 30% faster at level 100 while you are home. The Chicken has no minion perk any more |

**First five to own** *(ours)*: Silverfish, Rabbit, Wolf, Ocelot and Mithril Golem. All are crafted (the Lazy Miner also gives a Common Silverfish), all reach Legendary for 40,000 to 400,000 coins with materials, and they cover
four skills. Add the Dolphin for fishing.

**Autopet** swaps for you: 21,000 Bits per two rules, at most 28 rules, each with up to 5 exceptions. Several "not in this island" exceptions on one rule cancel each other out. Good first rules are Guardian on clicking the Experimentation Table, a Combat pet on entering
combat, and the matching pet on gaining a skill's XP. The Wardrobe trigger was removed in 0.26.

## Where pets come from

| Source | Pets |
| --- | --- |
| Crafting, 64 of a material and an Egg | Chicken, Horse, Silverfish, Zombie (Jerry: 8 Move Jerry) |
| Crafting with an Enchanted Egg | Bat, Crow, Endermite, Mithril Golem, Ocelot, Orchid Mantis, Rabbit, Sheep, Skeleton, Spider, Wolf |
| Crafting with a Super Egg | Blaze, Glacite Golem, Mooshroom Cow, Mosquito, Pigman, Snail, Wither Skeleton |
| Shops for coins | Bee 50 (Bea), Rock 500 (Old Man Limestone, Golemforge), Owl 2.2M (Fann), Golden Dragon Egg 500M, 50 Enchanted Gold Blocks and 5 Perfect Gemstones (Crystal Hollows) |
| Shops for other things | Copper and Iron Golem 1 Reassembled Golemheart and 64 ingots (Gertrude), Frog 20 of Agatha's Coupons, Sloth 20 of Miria's Coupons, Hermit Crab 32 Rusty Coins (Junker Joel), Hedgehog 500 pests (Phillip), Reindeer 60 North Stars (Einary) |
| Quests | Silverfish from the Lazy Miner, Chicken from the Farmhand (show a Wheat Minion I), Dolphin from Angler Marvin (then 5,000 coins for another) |
| Other | Guardian from Superpairs; Armadillo from a Prehistoric Egg, half of them still Common after 4,000 steps, Legendary only after 100,000 |
| Traveling Zoo (Oringo, -34.5 69 5.5) | Elephant, Giraffe, Lion, Monkey, Tiger, Blue Whale: Common 10,000, Uncommon 25,000, Rare 100,000, Epic 1M, one Legendary per event for 10M to 18M, plus items ([dates and items](events-calendar.md#traveling-zoo-early-summer-1-to-3-early-winter-1-to-3)) |
| Forge, from fossils | Ammonite, Mole (3 days); Ankylosaurus, Goblin, Mammoth, Penguin, Spinosaurus, T-Rex (7 days) |
| Yearly event shops | Pig, Seal, Witch |

**Drops after 0.28, all Common:**

| Pet | From | Chance | George pays, Common to Legendary |
| --- | --- | --- | --- |
| Flying Fish | Loch Emperor | 5% | 50k, 100k, 250k, 500k, 1M (Mythic 10M) |
| Tarantula | Arachne, weak / strong | 2.5% / 5% | 50k, 100k, 250k, 500k, 1M |
| Magma Cube | Magma Boss | 2.5% | 25k, 50k, 100k, 250k, 500k |
| Megalodon | Great White Shark | 2.5% | 100k, 250k, 500k, 1M, 2.5M |
| Slug | Slug (pest) | 2% | 250k, 500k, 1M, 2.5M, 5M |
| Scatha | Scatha | 0.75% | 250k, 500k, 1M, 2.5M, 5M |
| Squid | Inkling | 0.5% | 50k, 100k, 250k, 500k, 1M |
| Enderman | Endermen, by type | 0.05% to 0.1% | 25k, 50k, 100k, 250k, 500k (Mythic 1M) |
| Hound | Wolves, by type | 0.01% to 0.05% | 25k, 50k, 100k, 250k, 500k |
| Ghoul | Crypt / Golden Ghoul | 0.025% / 0.1% | 25k, 50k, 100k, 250k, 500k |
| Bal | Bal | 0.015% per hit | 50k, 100k, 250k, 500k, 1M |

**Baby Yeti** drops as Common too, 3.5% from Yetis. **Ender Dragon** still drops as Epic (0.125% per Summoning Eye you placed) or Legendary (0.025%), with enough damage dealt
([dragons-and-the-end.md](dragons-and-the-end.md)).

George (21.5 74 -59.5) is the floor price. He also raises the Taming cap from 50 to 60 for ten pets ([skills.md](skills.md)).

## Traps

- **"Pet Luck" in old guides is dead.** Its items now give Pet Growth or something else. Pet drops use Magic Find (the Slug: Overbloom).
- **Old drop tables promise Epic and Legendary drops.** Since 0.28 they are Common, and you pay Kat.
- **Reindeer no longer doubles XP.** It has +100 Pet Growth, which adds to the rest instead of multiplying it.
- **Diana too:** ×1.35 became +25 Pet Growth. With Taming 50 that is about 17% more XP, not 25% *(ours)*.
- **Guides from before August 2026 rank mining pets as fast to level.** The Mining bonus of ×1.5 is gone.
- **"Changing a pet item destroys the old one"** was true until January 2026. Now you pay a fee and keep it.
- **Skill boosts work for one skill only.** A Combat boost does nothing while you farm.
- **Kat is blocked for days** by a 22-day zoo pet. Do the short upgrades first, or save Kat Flowers.
- **Tier Boost is not an upgrade.** The rarity goes when the item does, and Kat refuses the pet while it holds one.
- **Kat's coins are not the price.** The last Megalodon step takes teeth worth 44M for a pet that sells at 17M. Add the materials first.
- **Do not feed small candies.** Ten Simple ones use up the lifetime limit for 200,000 XP.
- **A Bee from Bea used to cost 4,999 coins** and materials, and upgraded Bees were sold outright. Guides from before July 2026 miss the 50-coin price and the dippers.

## What changed when

| Date | Patch | Change |
| --- | --- | --- |
| 2020-02-21 | 0.7.6 | Pets menu and the first 28 pets, Bea, Oringo |
| 2020-05-05 | 0.7.8 | Taming, Pet Luck, pet items, candy; Zog, Kat and George |
| 2023-12-12 | 0.19.9 | Fann and Hootie; made cheaper on 12-13 and in 0.19.10 |
| 2024-07-02 | 0.20.3 | Exp Share slots and the Taming share |
| 2026-01-27 | 0.24.1 | Pet items come back when replaced, for a fee; Super Scrubber |
| 2026-02-24 | 0.24.2 | Pet Care moves with the Hub; Pig, Seal and Witch pets from yearly shops |
| 2026-05-26 | 0.25 | Mythic Frog; hotspot creatures get a fixed chance, Mythic Hermit Crab adds 20 points; Spinosaurus reworked for trophies; Mythic Bat +40 Fishing Speed |
| 2026-07-08 | 0.26 | Wardrobe rule removed from Autopet; Golden Dragon boosts Greed instead of golden weapons |
| 2026-07-22 | 0.26.1 | Common Bee 50 coins; Bea sells Honey Dippers instead of upgraded Bees; Orchid Mantis |
| **2026-08-04** | **0.27** | **Mining loses its ×1.5 pet XP**; Sloth; Rainbow Feathers from Sparkling critters |
| 2026-10-06 | 0.27.2 | Precursor Drone gets Drone Mods; Eagle from the Critter Safari; Phoenix becomes Special and leaves Pet Score; slayer-type pets give +50 Combat Wisdom instead of 1.5x XP |
| 2026-11-17 | 0.27.3 | Golden Dragon loses Magic Find, +15 Strength per Gold digit; Uncommon Combat boost at Zog; many drop chances listed as Epic and Legendary (replaced three weeks later) |
| **2026-12-08** | **0.28** | **Pet Growth replaces Pet Luck; drops become Common; Zog's shop much cheaper; Slug's last step 10M to 500,000; Dolphin reworked with a Mythic tier; Rock Pet sold in the Golemforge; Winter Spirit removed from Reindeer** |

## For the mod

- **`items.pet_leveling` and `items.pet_xp`:** use Pet Growth, adding the sources, once a recording confirms it. Any stored ×1.35 for Diana, ×2 for Reindeer or ×1.5 for Mining is out of date.
- **Fann panel:** "Light is the cheapest per XP" and "skip Moderate and Expert" fall out of the return we already compute. Say it in one line.
- **Kat planner** (new idea): the next upgrade by Pet Score per hour of Kat, with owned materials, Taming gate, level discount and "level drops to 80" before you hand it over.
- **Wrong pet hint:** one small line when a skill's XP flows for minutes with a pet of another type. Quiet when it is there for its perk.
- **Kat's real price** on a pet's tooltip or in the planner: coins, materials at today's Bazaar, and the finished pet at auction beside them, with "buy it" when that is cheaper.
- **Cheapest next Pet Score point:** the sum behind the table above, from the pets the player has. **Price per pet XP** of the level 100 offer, beside Fann's Light session.
- **Growth item left on:** a maxed pet still holding a growth boost or urn is a wasted item slot. The reverse too: no growth item on a leveling pet. Show the swap fee beside it.
- **`george-prices.csv`:** the table above fills eleven pets from the 0.28 notes. Check against his menu before it ships. NEU's `george.json` is copied from the wiki under CC BY-NC-SA, so do not adapt that file.

## Open questions

None of these changes what to do next.

1. **Do Exp Share, Fann and candy get Pet Growth?** The 0.28 notes say "all sources". The wiki's candy page says that of all pet food only Gabagool is boosted, but that line may be older than 0.28, and its Fann table lists only the Owl Pet and the Owl shard.
   Record a pet's XP before and after one candy.
2. **Frog at Kat:** 1.26M coins by the wiki, 360,000 by Fandom and the item data. One look at her menu settles it.
3. **How fast crafted Legendary pets sell.** We only see the offers.
4. **Pet XP per hour** after 0.28: nobody has published a measurement, so this guide ranks by coins and time.
