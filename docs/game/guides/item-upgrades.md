# How to upgrade an item in the right order: reforge, stars, books, gems, recombobulator

> **Topic:** every upgrade you can put on one weapon, armor piece or tool, which to buy first, what it costs, and what you get back when you sell · **Area file:** [items-gear.md](../items-gear.md#mechanics) (what the game shows, and the full list of reforge stones) · Related guides: [enchanting.md](enchanting.md), [accessories.md](accessories.md), [dungeons.md](dungeons.md), [crimson-isle.md](crimson-isle.md), [crystal-hollows.md](crystal-hollows.md) (where gems come from), [museum.md](museum.md) (opens the Hex)
> **Checked:** 2026-12-25 (prices 2026-12-24) · **Current as of:** patch 0.28 (2026-12-08: all reforging needs Mining V, new stones). The big change is **0.27.2** (2026-10-06): reforging costs no longer depend on the item.
> **Fact-checked:** 2026-12-24, second reader
> **Sources:**
> - Patch notes on the Minecraft Wiki, searched for upgrade words, not read whole: [0.28](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_8) (rev 902630), [2026-12-15 fixes](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/December_15) (900593, nothing on this topic), [0.27.3](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/November_17) (878636), [0.27.2](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/October_6) (864524), [0.26.1](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/July_22/Main) (822669), [0.24.3](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/March_31/Main) (803312), [0.24.2](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/February_24) (818905), [0.24.1](https://hypixelskyblock.minecraft.wiki/w/Changelog/2026/January_27) (902629).
> - Minecraft Wiki pages: [Reforging](https://hypixelskyblock.minecraft.wiki/w/Reforging) (904765, edited today), [Reforge Stones](https://hypixelskyblock.minecraft.wiki/w/Reforge_Stones) (902233), [Reforging Guide](https://hypixelskyblock.minecraft.wiki/w/Tutorials/Reforging_Guide) (841785, before 0.27.2), [Maxing Items](https://hypixelskyblock.minecraft.wiki/w/Tutorials/Maxing_Items) (885512), [Hot Potato Book](https://hypixelskyblock.minecraft.wiki/w/Hot_Potato_Book) (881848), [Fuming Potato Book](https://hypixelskyblock.minecraft.wiki/w/Fuming_Potato_Book) (881396), [Recombobulator 3000](https://hypixelskyblock.minecraft.wiki/w/Recombobulator_3000) (903128), [Star Upgrades](https://hypixelskyblock.minecraft.wiki/w/Star_Upgrades) (898927), [Master Star](https://hypixelskyblock.minecraft.wiki/w/Master_Star) (882417), [Essence](https://hypixelskyblock.minecraft.wiki/w/Essence) (881080), [Salvaging](https://hypixelskyblock.minecraft.wiki/w/Salvaging) (885244), [Crimson Armor](https://hypixelskyblock.minecraft.wiki/w/Crimson_Armor) (880517), [Gemstone Slot](https://hypixelskyblock.minecraft.wiki/w/Gemstone_Slot) (884885), [Gemstone](https://hypixelskyblock.minecraft.wiki/w/Gemstone) (900051), [Gemstone Grinder](https://hypixelskyblock.minecraft.wiki/w/Gemstone_Grinder) (884870), [Gemstone Chamber](https://hypixelskyblock.minecraft.wiki/w/Gemstone_Chamber) (888295), [The Hex](https://hypixelskyblock.minecraft.wiki/w/The_Hex) (884747), [Anvil](https://hypixelskyblock.minecraft.wiki/w/Anvil) (902030), [Wither Scrolls](https://hypixelskyblock.minecraft.wiki/w/Wither_Scrolls) (900890), [Hyperion](https://hypixelskyblock.minecraft.wiki/w/Hyperion) (900898), [Etherwarp Conduit](https://hypixelskyblock.minecraft.wiki/w/Etherwarp_Conduit) (881090), [Aspect of the Void](https://hypixelskyblock.minecraft.wiki/w/Aspect_of_the_Void) (900042), [Transmission Tuner](https://hypixelskyblock.minecraft.wiki/w/Transmission_Tuner) (892356), [Silex](https://hypixelskyblock.minecraft.wiki/w/Silex) (889191), [Endcap Upgrades](https://hypixelskyblock.minecraft.wiki/w/Endcap_Upgrades) (902962), [Polarvoid Book](https://hypixelskyblock.minecraft.wiki/w/Polarvoid_Book) (882971), [Divan's Powder Coating](https://hypixelskyblock.minecraft.wiki/w/Divan%27s_Powder_Coating) (880693), [Wood Singularity](https://hypixelskyblock.minecraft.wiki/w/Wood_Singularity) (899834), [The Art of War](https://hypixelskyblock.minecraft.wiki/w/The_Art_of_War) (893869), [The Art of Peace](https://hypixelskyblock.minecraft.wiki/w/The_Art_of_Peace) (889669), [Mana Disintegrator](https://hypixelskyblock.minecraft.wiki/w/Mana_Disintegrator) (903019), [Jalapeno Book](https://hypixelskyblock.minecraft.wiki/w/Jalapeno_Book) (882004), [Power Scrolls](https://hypixelskyblock.minecraft.wiki/w/Power_Scrolls) (901891), [Overclocker 3000](https://hypixelskyblock.minecraft.wiki/w/Overclocker_3000) (894097), [Farming for Dummies](https://hypixelskyblock.minecraft.wiki/w/Farming_for_Dummies) (881159), [Bookworm's Favorite Book](https://hypixelskyblock.minecraft.wiki/w/Bookworm%27s_Favorite_Book) (901000), [Blaze Pet](https://hypixelskyblock.minecraft.wiki/w/Blaze_Pet) (901528).
> - Fandom, all older than 0.27.2, for cross-checks: Reforging (624769), Reforge Stones (624050, not used for costs), Recombobulator 3000 (614773), Essence (619293), The Hex (618802), Necron's Blade Scrolls (613893), Etherwarp Conduit (500710), Transmission Tuner (558897), Gemstone Slot (584662), Gemstone Slot/Stats (598917).
> - Numbers per rarity, essence and slot costs: [NotEnoughUpdates-REPO](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO) (MIT, commit d4765041, 2026-12-24), `reforges.json`, `reforgestones.json`, `essencecosts.json`, `gemstones.json`, `gemstonecosts.json` and item lore.
> - Prices: [SkyCofl](https://sky.coflnet.com) Bazaar snapshots and recent auction medians, **2026-12-24, about 23:37 UTC**. "Buy" is the instant-buy price; a buy order is cheaper.
> - Video: [Weapon Progression Guide](https://www.youtube.com/watch?v=P3WQrIZftjY) (Asxent, 2026-12-07): about which weapon to own, hardly about upgrades. No video on upgrade order was read. Lines marked *(ours)* are our own sums or advice.

## The short version

An upgrade here is anything you add to one item: a reforge (a stat bonus with a name, such as Fabled), stars, books, gemstones, a recombobulator (one rarity up).
**You need** Mining V for any reforge; stars go only on dungeon and Kuudra items. **Stop** at the step where the next item is closer than the next upgrade.

1. **First choose an item you will keep.** Most upgrades never come off again. If the next weapon is a week away, stop after step 4.
2. **Basic reforge:** 500 coins a roll at any Blacksmith, from Mining V. Roll until you get the right one.
3. **First three stars** on a dungeon item. Each gives +10% of its stats inside the Catacombs, and the first three cost far less than the last two.
4. **Fine gemstones in every open slot** (about 30,000 to 42,000 coins each) and **ten Hot Potato Books** (about 0.85M).
5. **The right reforge stone.** Some of the best are nearly free: Reinforced, Giant, Necrotic, Suspicious, Precise.
6. **Normal enchantments:** see [enchanting.md](enchanting.md). Do the cheap levels before anything below.
7. **Stars four and five.**
8. **Recombobulator (10M) and five Fuming Potato Books (6.8M).** Similar value; which comes first depends on the reforge.
9. **Flawless gems** and locked gem slots.
10. **Only on your final item:** The Art of War, Master Stars (they work in Master Mode only), Perfect gems, The Art of Peace.

**Two exceptions that go first** *(ours)*: four Transmission Tuners on an Aspect of the End or Void cost about 72,000 coins and add four blocks of range.
And on a drill, Divan's Powder Coating gives far more speed per coin than Polarvoid Books.

## Where to do it

| Place | What it does | You need |
| --- | --- | --- |
| Any Anvil | Reforge stones, potato books, recombobulator, master stars, scrolls and nearly every other book | Nothing (the stone's own Mining level) |
| Blacksmith | Basic reforges, the Reforge Guide (also `/reforges`) | Mining V |
| Malik (Dungeon Hub, Catacombs Entrance), Igor or Alwin (Crimson Isle) | Turning an item into a dungeon item, stars, prestige, salvaging | Essence |
| Geo's Gemstone Grinder, Dwarven Mines (87.5 199 -115.5) | Gems in and out, unlocking slots | Access to the Dwarven Mines |
| The Hex, in the Museum's Hexatorum | All of the above in one menu, taking items from your inventory and Storage or buying from the Bazaar | [Museum milestone 8](museum.md#milestones); Carpentry 20 for books and recombobulator, 25 for stars and gems |

The Hex is convenient, not stronger. It also shows what an item can still take, so use it as a checklist.
The old Reforge Anvil block stopped working in 0.24.3. Buying most essence on the Bazaar needs Catacombs 20.

## What each step buys

A Legendary weapon, buying everything instantly. "Per point" divides the price by the stat points it adds, so it only compares, it does not measure
damage *(ours)*:

| Upgrade | Adds | Costs | Per point |
| --- | --- | --- | --- |
| Fine Jasper in an open slot | +6 Strength | 41,000 | 7,000 |
| 10 Hot Potato Books | +20 Damage, +20 Strength | 850,000 | 21,000 |
| Fabled reforge (stone 4.38M, applying 0.1M) | +60 Strength, +40 Crit Damage | 4.5M | 45,000 |
| 5 Fuming Potato Books | +10 Damage, +10 Strength | 6.8M | 340,000 |
| Recombobulator with Fabled | +15 Strength, +10 Crit Damage, stronger gems | 10.0M | 400,000 or less |
| Flawless Jasper instead of Fine | +4 Strength | 3.4M | 850,000 |
| The Art of War | +5 Strength | 23M | 4.6M |
| Perfect Jasper instead of Flawless | +3 Strength | 18.7M more | 6.2M |

On armor the picture is the same, with health and defense:

| Upgrade | Adds | Costs |
| --- | --- | --- |
| Reinforced reforge | +80 Defense | about 0.1M |
| Giant reforge | +180 Health | about 0.3M |
| Fine Ruby or Amethyst | +10 Health or Defense | about 30,000 for Ruby |
| 10 Hot Potato Books | +40 Health, +20 Defense | 0.85M |
| Recombobulator | +60 Health with Giant, +30 Defense with Reinforced, or +10 Strength, +3 Crit Chance and +5 Intelligence with Ancient | 10.0M |
| 5 Fuming Potato Books | +20 Health, +10 Defense | 6.8M |
| The Art of Peace | +40 Health | 51.5M |

So with Giant or Reinforced, recombobulate before Fuming books. With Ancient, the books are the better buy for survival *(ours)*.

## Reforges

One reforge per item; a new one replaces the old one. The stats grow with the item's rarity, and only count while you hold or wear it.
Stats below are for a **Legendary** item.

### Basic reforges (500 coins a roll)

Every reforge that fits has the same chance, and you see the result only after paying. There is no cheaper item to practise on since 0.27.2.

| Item | Damage | Tank | Mage | Crit Chance |
| --- | --- | --- | --- | --- |
| Sword | Spicy (+10 Strength, +80 Crit Damage, +10 Attack Speed) or Epic (+40, +35, +10) | | **Heroic** (+40 Strength, +100 Intelligence) | Sharp (+20, with +75 Crit Damage) |
| Bow | Rapid (+10 Strength, +75 Crit Damage) or Unreal (+25, +50, +13 Crit Chance) | | | Hasty (+50) or Deadly (+22, with +50 Crit Damage) |
| Armor | Fierce (+10 Strength, +18 Crit Damage, +6 Crit Chance) | Titanic (+35 Health and Defense) or Heavy (+80 Defense, -5 Crit Damage) | Wise (+125 Intelligence, +15 Health) | Clean or Pure (+10) |
| Equipment | Menacing (+4 Crit Damage, +2 Crit Chance) | Colossal (+10 Health and Defense) | Brilliant (+12 Intelligence, +4 Health) | Stained (+3) |

**Heroic is not a stepping stone.** It is still the reforge both wiki guides name for magic weapons, Hyperion included.
Get Crit Chance to 100% first; Crit Damage does nothing on a hit that is not critical.

### Reforge stones

The coin cost to apply depends only on the **stone's** rarity: Common 5,000 · Uncommon 25,000 · Rare 100,000 · Epic 250,000 · Legendary 500,000 · Mythic
1,000,000 · Divine 2,000,000. Because the item's rarity no longer matters, it is the same whether you recombobulate before or after.

| Item and job | Stone (reforge) | Legendary stats | Stone, buy | Apply | Mining |
| --- | --- | --- | --- | --- | --- |
| Melee, cheap | Suspicious Vial (Suspicious) | +13 Damage, +7 Crit Chance, +85 Crit Damage | 0.17M | 100k | 23 |
| Melee, general | Dragon Claw (Fabled) | +60 Strength, +40 Crit Damage, crits up to 15% more | 4.4M | 100k | 22 |
| Melee, high Catacombs | Wither Blood (Withered) | +135 Strength, +1 per Catacombs level | 1.6M | 250k | 30 |
| Melee, many hits | Full-Jaw Fanging Kit (Fanged) | +60 Strength, +8 Crit Chance, +9 Attack Speed, every 7th hit doubled | 2.2M | 100k | 13 |
| Ferocity | Bottle of Sand (Dirty) | +12 Strength, +15 Attack Speed, +12 Ferocity | 1.2M | 25k | 10 |
| Aspect of the End or Void as a weapon | Warped Stone (Warped) | +165 Damage, +165 Strength, +150 Intelligence | 4.2M | 250k | 26 |
| Bow | Optical Lens (Precise) | +25 Strength, +13 Crit Chance, +50 Crit Damage, headshots +10% | 0.16M | 100k | 22 |
| Bow | Spirit Stone (Spiritual) | +28 Strength, +12 Crit Chance, +55 Crit Damage | 0.72M | 250k | 24 |
| Armor, damage | Precursor Gear (Ancient) | +25 Strength, +12 Crit Chance, +20 Intelligence, +1 Crit Damage per Catacombs level | 0.42M | 250k | 30 |
| Armor, low Catacombs | Dragon Horn (Renowned) | +10 to most combat stats, and +1% to all of them | 1.3M | 250k | 25 |
| Armor, defense | Rare Diamond (Reinforced) | +80 Defense | about 100 coins | 100k | 8 |
| Armor, health | Giant Tooth (Giant) | +180 Health | 0.07M | 250k | 25 |
| Armor, mage | Necromancer's Brooch (Necrotic) | +150 Intelligence | 3,000 | 100k | 19 |
| Chestplate, mage | Red Scarf (Loving) | +100 Intelligence, +5% Ability Damage | 0.41M | 100k | 21 |
| Equipment | Searing Stone (Strengthened) +6 Strength, +8 Defense; Shiny Prism (Glistening) +12 Intelligence; Blaze Wax (Waxed) +6 Crit Chance; Meteor Chunk (Fortified) +25 Defense | | 0.4M; 0.4M; 1.0M; 1.8M | 100k | 24 |
| Mining armor | Jaderald (Jaded) | +45 Mining Speed, +25 Mining Fortune | 1.0M | 250k | 30 |
| Farming armor | Overgrown Grass (Mossy) | +25 Farming Fortune, +7 Speed | 2.0M | 250k | 23 |
| Farming tool | Large Walnut (Earthy) | +25 Farming Fortune, +5% Sowdust | 150 Brass at SkyMart | 25k | 12 |

- **Withered against Fabled:** the wiki's tutorial switches to Withered above Catacombs 32. That advice is older than the 0.27.2 stats.
- **Dungeon floor 4:** Precise beats Spiritual there, says the wiki guide.
- **Farming tools:** the Maxing Items page still names Blessed, but Blessed gives +16 Farming Fortune and Earthy +25 for far less. Take Blessed only for its
  Farming Wisdom (Mining XV; the stone costs 16 Trade Tokens since 0.28). Overpriced (+25 and +7 Overbloom) is the step up *(ours, from the item data)*.
- **Drills:** the wiki names Auspicious for fortune, and Heated when the extra speed reaches the next mining tick. Lustrous (+50 Speed, +50 Fortune) is stronger on paper, but the stone costs 45M.
- **Bloodshot** (belt, 78M) is a money stone: 2.5% of kills cocoon the mob so you can kill it again. Not in Dungeons, Kuudra or on bosses.
- **No Magic Find from Renowned any more.** Patch 0.27.3 limited the Dragon Horn to Combat Stats and gave the Lucky Dice other stats too. Ignore old guides that say otherwise.

## Stars and master stars

Every star adds **+2% of the item's stats everywhere**. On a **dungeon item it is +10% inside the Catacombs**, up to five stars. Most items on Crimson Essence go to 10
(Dojo belts 2 to 12 and lava rods 3 to 10, by tier), and the five Infernal Kuudra armors to 15. Prices with essence at Wither 1,985, Dragon 5,222 and Undead 542 coins:

| Item | Essence for stars 1 to 5 | Total | First three | All five, coins included |
| --- | --- | --- | --- | --- |
| Livid Dagger | 30, 60, 120, 250, 400 | 860 Wither | 0.42M | 1.7M |
| Shadow Assassin Chestplate | 35, 75, 150, 300, 500 | 1,060 Wither | 0.52M | 2.1M |
| Juju Shortbow | 30, 60, 120, 200, 300 | 710 Dragon | 1.1M | 3.7M |
| Necron's Chestplate | 100, 200, 350, 600, 1,000 | 2,250 Wither | 1.3M | 4.5M |
| Giant's Sword | 75, 150, 300, 600, 1,200 | 2,325 Wither | 1.0M | 4.7M |
| Hyperion | 150, 300, 500, 900, 1,500 | 3,350 Wither | 1.9M | 6.7M |
| Terminator | 100, 200, 300, 500, 750 | 1,850 Dragon | 3.1M | 9.7M |

On these items stars four and five also cost 10,000 and 25,000 coins. Most essence comes from your own runs, so the price in play is lower.

**Master Stars** go on after five normal stars, one after the other. Each gives +5%, and **only in Master Mode**. If you do not play it, never buy one.

| Star | Drops on | Buy | All up to here | Levels to apply |
| --- | --- | --- | --- | --- |
| First | M3 | 14.8M | 14.8M | 300 |
| Second | M4 | 19.0M | 33.7M | 350 |
| Third | M5 | 32.8M | 66.6M | 400 |
| Fourth | M6 | 52.0M | 118.6M | 450 |
| Fifth | M7 | 105.0M | 223.6M | 500 |

The first three give +15% for 67M, the last two +10% for 157M. Stop at three unless the item is final *(ours)*.

**Kuudra armor** (one chestplate, ten stars, Crimson Essence at 1,190 and Heavy Pearls at 398,000 coins):

| Tier | Essence | Coins | Heavy Pearls | About |
| --- | --- | --- | --- | --- |
| Basic | 555 | 1.94M | 9 | 6.2M |
| Hot | 3,055 | 1.94M | 12 | 10.3M |
| Burning | 16,345 | 1.94M | 12 | 26M |
| Fiery | 90,100 | 1.94M | 12 | 114M |
| Infernal, ten stars | 665,500 | 1.94M | 12 | 799M |
| Infernal, fifteen stars | 1,652,500 | 94.4M | 52, and 300 Kuudra Teeth | about 2,080M, teeth not priced |

You need ten stars to prestige to the next tier, and **prestige clears the stars**. The prestige itself costs extra, per piece:

| From | Crimson Essence | Kuudra Teeth | Coins |
| --- | --- | --- | --- |
| Basic | 150 | 10 | 2M |
| Hot | 800 | 20 | 5M |
| Burning | 4,500 | 50 | 10M |
| Fiery | 25,500 | 80 | 20M |

Compare with buying the next tier ready-made before you start *(ours)*.

## Potato books

- **Hot Potato Book:** up to 10. A weapon gets +2 Damage and +2 Strength each, armor +4 Health and +2 Defense. Craft it from Potato VIII with 3 Paper and 1 Enchanted
  Baked Potato, or buy at 85,000. A buy order was near 47,000.
- **Fuming Potato Book:** five more with the same effect. **All ten normal books must be on first** (since 2026-01-27). Only from dungeon chests, or 1.36M each.
- A **Legendary Blaze Pet** doubles both kinds while it is out.

## Recombobulator 3000

- Raises the rarity by one, **once per item**. Base stats stay; reforge stats and gemstones get stronger. So it is worth little on an item without them.
- Costs about 10.0M. From chests on F1 to F7 it costs 5.25M (F1), 5.5M (F2) or 6M coins to claim: the profit is about 4M. You also get one for 250 kills of any dungeon boss.
- Does **not** work on pets, pet items (since 0.24.1), reforge stones (since 0.27.2), rod parts (since 0.27.1) and a few materials such as Soul String.
- For accessories the gain is Accessory Power ([accessories.md](accessories.md)). Special ones give none since 0.27.3; `/reclaim` returns a recombobulator you put on a Special or Very Special one.
- An item that the Auto Recombobulator raised already counts as recombobulated.
- **Never sell a recombobulated item to the Bazaar or put it in a sack.** The rarity is lost.

## Gemstones

| Gem | Stat | Fine | Flawless | Perfect | Fine, buy | Flawless, buy | Perfect, buy |
| --- | --- | --- | --- | --- | --- | --- | --- |
| Jasper | Strength | 6 | 10 | 13 | 41k | 3.4M | 22.1M |
| Onyx | Crit Damage | 6 | 8 | 10 | 39k | 3.0M | 18.0M |
| Sapphire | Intelligence | 11 | 17 | 24 | 35k | 2.9M | 16.5M |
| Ruby | Health (Amethyst: the same as Defense) | 10 | 18 | 24 | 29k | 2.4M | 15.7M |
| Opal | True Defense | 4 | 8 | 11 | not read | not read | not read |
| Amber | Mining Speed | 36 | 58 | 80 | 34k | 2.7M | 17.4M |
| Jade | Mining Fortune | 20 | 27 | 40 | 33k | 2.8M | 17.2M |
| Topaz | Pristine | 1.2 | 1.6 | 2 | 33k | 2.6M | 16.5M |
| Peridot | Farming Fortune | 5 | 6 | 8 | 38k | 3.0M | 14.0M |
| Aquamarine | Fishing Speed | 2.5 | 3.5 | 4.5 | not read | not read | not read |

- Values are for a Legendary item. Each tier is 80 of the one below; Perfect is forged from 5 Flawless and a crystal in 20 hours.
- **Fine gives 36 to 60% of Perfect**, at less than a three-hundredth of the price *(ours)*.
- **Combat slots** take Ruby, Amethyst, Sapphire, Jasper, Onyx or Opal; **defensive slots** Ruby, Amethyst, Opal; **mining slots** Jade, Amber, Topaz; **universal slots** all.
- Jasper beats Onyx in a combat slot until your Strength is a third higher than your Crit Damage (wiki tip).
- **Locked slots** cost once. Examples: Shadow Assassin Chestplate 50,000 coins and 20 Fine Jasper (about 0.9M); a Necron's Chestplate's Jasper slot 250,000 and 2 Flawless Jasper
  (7.1M); its combat slot 250,000 and one Flawless Jasper, Sapphire, Ruby and Amethyst (about 11M). Hyperion's two slots cost about 11M and 12M. Armor of Divan needs one
  Gemstone Chamber per slot (about 7M each, five per piece).
- **Taking a gem out:** Rough 1 coin, Flawed 100, Fine 10,000, Flawless 100,000, Perfect 500,000.

## Upgrades for one kind of item

| Item | Upgrade | Effect and limit | Buy | When |
| --- | --- | --- | --- | --- |
| Aspect of the End, Aspect of the Void, Etherwarp Conduit, Sinseeker Scythe | Transmission Tuner | +1 block, 4 times | 18k | At once |
| Aspect of the End or Void | Etherwarp Conduit with Merger | Sneak and right-click: teleport to a block up to 57 away (61 with tuners), 180 Mana and 1 Soulflow. Not in the F7 boss room | 20.9M and 0.3M | When you run dungeons often. Merging needs Enderman Slayer VII, using it does not |
| Necron's Blade, Hyperion, Astraea, Scylla, Valkyrie | Implosion, Wither Shield, Shadow Warp | All three together become Wither Impact: teleport (not in the F7 boss fight), area damage and shield, 0.15 s cooldown | 184M, 173M, 174M | As one purchase of about 530M |
| Weapon | The Art of War | +5 Strength, once | 23M | Last. The Pig Shop sells it only in the Year of the Pig |
| Armor | The Art of Peace | +40 Health, once | 51.5M | Last. With Shen's Regalia the Regalia Room sells it for 50M, up to 4 a day |
| Item with a right-click ability | Power Scroll | A small buff for 5 s; one scroll. Jasper +10 Strength, Sapphire +5 Mana, Amber +30 Mining Speed | Craft: 16 Fine gems, 48 Enchanted Paper (Gemstone VII) | After the gems; Sapphire for mages |
| Wands and deployables | Mana Disintegrator | -1% Mana each, 10 times (on Power Orbs its own page says -2%, the Power Orbs page -1%) | 14k | Early |
| Power Orbs and flares | Jalapeno Book | +5 Crit Damage and +1 Crit Chance to those in range, once. Not for lanterns; no effect on a Totem of Corruption | 42M, order 24M | Craft it at Chili Pepper VII |
| Drill | Divan's Powder Coating | +500 Mining Speed, once (on Armor or Pendant of Divan: +10 Mining Fortune each) | 55M | Before the third Polarvoid Book *(ours)* |
| Drill | Polarvoid Book | +10 Mining Speed, 5 times; the first also +5 Mining Fortune | 3.2M | One for the fortune, the rest late |
| Pickaxe or drill with Efficiency V | Silex | +1 Efficiency, up to X; wasted on a Stonk | 3.2M | After reforge and gems |
| Axe | Wood Singularity | +25 Foraging Fortune, once | 6.5M | Early on your last axe |
| Farming tool or vacuum | Farming for Dummies | +1 Farming Fortune, 5 times | 235k | After Peridots |
| Farming tool at level 40 or more | Overclocker 3000 | +1 to its highest level, 10 times | 250k | When the tool is near its cap |
| Vacuum | Bookworm's Favorite Book | +20 Damage, 5 times | 15k | Early |
| Weapon, farming tool | Book of Stats | Counts kills or crops | not read | Only for fun |

- **Wither Shield alone** is weaker than old videos show. Since 0.26.1 it costs 50 Vitality, and the shield follows your Catacombs level: 984 at level 24, up to 1,400.
  Without 50 Vitality, Wither Impact still teleports and hits, but gives no shield.
- **Speed per coin on a drill** *(ours)*: the coating costs about 109,000 per point, a Polarvoid Book 324,000, a Fine Amber about 950.
- **Too many books are wasted.** The anvil takes a sixth Polarvoid Book and gives nothing.
- **Endcaps** (End Stone Idol, Severed Hand and others) lift one enchantment past its cap: [enchanting.md](enchanting.md).

## What you get back when you sell

| Upgrade | Can it come off? |
| --- | --- |
| Gemstone | Yes, at the Gemstone Grinder for the fee above. Take Flawless and Perfect gems out before you sell. The slot unlock stays with the item |
| Stars | Only by destroying the item: salvaging a starred item returns half of the resources spent on them, rounded down |
| Reforge | No, only replaced |
| Potato books, recombobulator, master stars, Art of War and Peace, scrolls, tuners, Etherwarp | No removal found on any page read |
| Enchantments | The Hex can remove all since 0.26; no page says you get a book back |
| Item donated to the Museum | Soulbound to the co-op: cannot be sold, traded or salvaged |

What buyers paid recently (medians, 2026-12-24). These groups differ in other upgrades too, so read them as a direction, not a formula:

| Item | Plain | Upgraded | Difference | The upgrade's price today |
| --- | --- | --- | --- | --- |
| Aspect of the Void, with Etherwarp | 7.1M | 29.2M | 22M | 21.2M |
| Hyperion, with a scroll or more | 534M | 1,105M | 571M | 530M for all three |
| Juju Shortbow, 5 stars, recombobulated | 20.0M | 35.0M | 15M | 10.0M |
| Necron's Chestplate, 5 stars, recombobulated | 24.0M | 40.0M | 16M | 10.0M |
| Juju Shortbow, not recombobulated, 5 stars | 12.8M | 20.0M | 7M | 3.7M |

**What this means** *(ours)*: Etherwarp, scrolls and a recombobulator hold their value well on popular items. Exact figures for books, master stars and Perfect gems were not
separated. Therefore **buying a used, upgraded item is often as cheap as upgrading a plain one**: before each big step, search the Auction House for the same item with it already done.

## Traps

- **Upgrading the wrong tier.** Check that the next crafting step keeps your upgrades: hover over the result in the crafting grid. The reforge is lost in a few merges, such as the Vampire Witch Mask.
- **Stars outside dungeons** give only +2% each. For slayers or fishing they come after books and gems.
- **Bazaar instant buy** costs up to twice a buy order on slow items (Hot Potato Book 85k against 47k). An NPC pays 100,000 for Farming for Dummies: never sell it for less.

## What changed when

| Date | Patch | Change |
| --- | --- | --- |
| 2026-01-27 | 0.24.1 | Fuming books need ten Hot Potato Books first; pet items can no longer be recombobulated |
| 2026-02-24 | 0.24.2 | The Art of War costs 5M coins, 256 Shiny Tokens and one Enchanted Cooked Porkchop |
| 2026-03-31 | 0.24.3 | Reforge Anvil blocks stop working, normal Anvils take over |
| 2026-07-08 | 0.26 | The Hex and the Enchantment Table can remove every enchantment level |
| 2026-07-22 | 0.26.1 | Wither Shield costs 50 Vitality and scales with Catacombs level |
| 2026-10-06 | 0.27.2 | **Reforge costs:** 500 coins basic, stones by their own rarity; many stones change rarity; Divine stats; `/reforges`; stones cannot be recombobulated; Polarvoid Book needs Living Metal Heart V |
| 2026-11-17 | 0.27.3 | Renowned and Lucky lose Magic Find; `/reclaim` returns recombobulators from Special accessories. NPC **sell** prices: Transmission Tuner 45,000 to 10,000, Etherwarp Merger 100,000 to 50,000. Mana Disintegrator up from 1,000 to 2,500 |
| 2026-12-08 | 0.28 | **All reforging needs Mining V**, stones at least Mining V; the first reforge no longer costs 10 Coal; new stones (Living Alloy, Slimerald, Crossguard Polish, Blade Oil, Gordian Knot, Watermen's Encyclopedia and others); the Dirt Bottle becomes the Bottle of Sand with a recipe at Sand IX. Andesite Whetstone and Blessed Fruit need Mining XV instead of XXV and cost Trade Tokens (1 and 16) instead of coins; Black Diamond moves to Thomas Pickson Jr. |

## For the mod

- **`items.upgrade_audit`** lists what is missing. This guide adds the **order**: sort by coins per stat point, and name only the next one or two steps.
- **`items.reforge`** follows this guide: 500 coins a roll, stone fees by the stone's rarity, and the Mining V gate of 0.28.
- **Skip advice:** no Master Star hint for players without a Master Mode clear, no star hint above three on items worn outside dungeons.
- **Buy or build:** beside a plain item, compare "this plus the missing upgrades" with the lowest BIN that already has them. `items.value` has the parts.
- **Sell check** is built into [Auction listing price](../../prices.md#auction-listing-price-302). At 100,000 coins or more after Bazaar tax and removal fees, both create menus show which gems pay to remove, how much you keep and where to take them.
- **Prestige check:** ten stars plus the prestige (essence, teeth, coins) against the next tier's lowest BIN.
- **Quest steps** (progression, Lucas's design): first basic reforge at Mining V, first reforge stone, first five-star item, first gem, ten Hot Potato Books.

## Open questions

None of these changes the order above.

1. **Citrine:** the wikis give 10, 12 and 16 Foraging Fortune for Fine, Flawless and Perfect on a Legendary item, the item data 5, 6 and 8. One tooltip settles it.
2. **Suspicious:** +13 Damage at Legendary in the item data, a flat +15 on the wiki.
3. **Master Star cost to apply:** both wikis say "experience levels" and write "300 Exp". Not seen in play.
4. **Salvaging dungeon items:** the wiki also lists "+2 Essence per star" beside the half refund. How both add up is not recorded.
5. **Resale of single upgrades** (books, master stars, Perfect gems) needs a comparison of otherwise equal items.
6. **Not read:** Opal, Amethyst, Aquamarine and Kuudra Teeth prices, and a video on upgrade order. Prices were not read a second time.
