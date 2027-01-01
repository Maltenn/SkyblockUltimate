# What an upgrade is worth

Written 2026-12-30 for #1649. Marc: the list of the best upgrades should follow "the biggest upgrade in stats to coin ratio, not just the
cheapest upgrade as a lot of upgrades are useless". This page says how [Missing upgrades](../prices.md#missing-upgrades-itemsupgrade_audit)
judges, what players with nearly everything say, and what order comes out.

## How it is worked out

1. **What the piece is for** decides what counts: damage, mage, tank, farming, mining, foraging, fishing or utility (what teleports). The reforge
   advice already reads that from a piece (`reforge_jobs.tsv`), the rest follows its type and its own stats. Accessories have no job and are not judged.
2. **What one more point does.** Stats of one kind add up before they multiply, so a point is worth `100 / total` percent of the outcome: 5 Strength on
   top of 1,000 is +0.5% damage, and 5 damage on a weapon of 355 is +1.4%. The totals are those of a player who has nearly everything
   (`upgrade_jobs.tsv`). On weapons and armor for fighting **only damage and defense count,
   both the same** (Marc, 2026-12-30): no drops, XP or mana. Melee damage on a mage weapon counts a tenth, because abilities take nothing from it.
3. **What a book does** is its own text for every level (`enchant_worth.tsv`) times a share: how often the effect counts. Smite counts for half of
   the hits, Cubism for a tenth. Books that only heal, save coins or add comfort have a `-` and are never recommended.
   **What goes past a cap is no gain** (#1728, `StatCaps`): Fishing Speed stops at the cap of the island where you last fished (100 to 350; the highest one until
   you fished), Sea Creature Chance and Crit Chance at 100, Trophy Chance at 150, Magic Find at 500, Attack Speed at 100 and Ferocity at 500. A loss of what was wasted costs nothing either.
   This needs your own numbers, from Stats & Equipment (`/equipment`). They hold for an hour and for the same armor, equipment and pet; rods and weapons may
   be swapped. Without them every point counts as before, and a fishing piece says so. What a hotspot or the weather may have added is not held against you.
   Crit Chance is only capped on the weapon itself, and not on a Terminator (it divides it) or with Overload (it uses the rest).
4. **Gain divided by coins** is the order. What gives less than 0.01% for 1M coins, or nothing at all, is left out and only counted.
5. What must come first comes first: ten Hot Potato Books before Fuming ones, the first stars before the last. A reforge at the Blacksmith
   costs 500 coins and stands on top. What nobody can judge follows by price. What nobody sells comes last.

The totals and shares are **our own estimate**, not measured. They are for the order, not for a damage calculator: halving a total
doubles what its steps are worth, while the steps of one piece often lie a hundred times apart.

## What players with nearly everything say

| Source | What it says | Our order |
| --- | --- | --- |
| DPS-Bot (AscentSB on GitHub, read only as a search summary) | Sorts upgrades by damage increase for a million coins | The same measure |
| Hypixel forum thread 6148288, two players of dungeon gear | Attributes, reforge, accessories and pets first, then tier VI books and gems, weapon stars before armor stars; Fuming books, recombobulators and tier VII late | The same for what is on a piece. Attributes, pets and accessories are no part of this list |
| Minecraft Wiki, Maxing Items (revision 885512) | Tier VI books right after the regular ones, tier VII only on a weapon you keep; Giant Killer, Prosecute, First Strike and Thunderlord over their rivals; Sharpness does nothing for abilities | The same. On a mage weapon, melee stats count a tenth |
| Minecraft Wiki, Berserk guide (revision 868538) | Ancient is far better value than Renowned | Ancient is what the list names |
| foragingstats.com guide | The axe before the armor | Not compared: we only judged an axe |

**One difference:** those players buy the last percent for its own sake. We name it, but after everything that gives more for its price.

## The order today

Bazaar and lowest BIN of 2026-12-30, about 2:15 PM ET, for pieces with a reforge and the usual books. What comes from the Enchantment Table is not listed.

**Hyperion (mage)**: Smite VI +1.0% damage for 66.2k, Giant Killer VI +3.0% damage for 857.2k, Critical VI +1.8% melee damage for 63.5k, Ender Slayer VI +0.4% damage for 278.1k, Sharpness VI +3.0% melee damage for 1.6M, Recombobulator +0.9% damage for 10.3M, 2 locked gem slots +1.3% defense for 23.3M, 5 Fuming Potato Books +3.7% melee damage for 7.6M, Prosecute VI +3.0% damage for 79.1M. Left out: The Art of War, Cleave VI, Cubism VI, First Strike V, Lethality VI, Looting VI, Scavenger V, Thunderlord VI, Ultimate Wise V, Venomous VI, Champion, Divine Gift, Tabasco, Vicious.

**Terminator (damage)**: Overload IV (4 I books) +3.1% damage for 3.6M, 5 Fuming Potato Books +3.7% damage for 7.6M, Soul Eater IV (4 I books) +2.0% damage for 4.1M, Toxophilite +1.0% damage for 4.8M, Vicious +1.7% damage for 13.6M, Power VII +3.0% damage for 89.4M, Tabasco +0.3% damage for 8.5M, The Art of War +0.5% damage for 24.3M. Left out: Cubism VI, Looting VI, Snipe IV, Divine Gift.

**Necron Chestplate (damage)**: Ancient reforge (Precursor Gear) +4.4% damage for 764.1k, Vivacious Vitality +0.1% damage for 150k, Last Stand IV (2 II books) +0.5% defense for 511.5k, True Protection +0.7% defense for 1.1M, 5 Fuming Potato Books +1.4% defense for 7.6M, Protection VI +0.5% defense for 3.4M, Growth VI +0.4% defense for 3.4M, Recombobulator +1.1% damage for 10.3M, 2 Flawless Jasper +0.7% damage for 6.9M, The Art of Peace +1.0% defense for 50.9M, Counter-Strike +0.3% defense for 21.3M. Left out: nothing.

**Storm Chestplate (mage)**: Hardened Vitality +0.1% defense for 141.2k, True Protection +0.7% defense for 1.1M, 5 Fuming Potato Books +1.4% defense for 7.6M, Protection VI +0.5% defense for 3.4M, Growth VI +0.4% defense for 3.4M, 2 locked gem slots +1.7% defense for 23.3M, The Art of Peace +1.0% defense for 50.9M, Counter-Strike +0.3% defense for 21.3M. Left out: Rejuvenate.

**Titanium Drill (mining)**: Fortune IV +0.7% ore for 9k, Lapidary +0.3% ore for 16k, 1 empty gem slot (Fine Amber) +0.6% speed for 35.7k, 2 locked gem slots +1.9% ore for 9.3M, Prismatic II (1 I book) +0.4% gems for 1.7M, Divan Powder Coating +8.3% speed for 56.1M, 5 Silex +1.7% speed for 17.1M, 5 Polarvoid Books +0.8% speed for 14.9M, Recombobulator +0.4% speed for 10.3M. Left out: Paleontologist.

**Wheat Hoe (farming)**: Turbo-Wheat +0.2% crops for 94.2k, Delicate a must-have for 3.1M, Dedication +0.7% crops for 431.7k, Harvesting VI +0.5% crops for 1.3M, 5 Farming for Dummies +0.2% crops for 910.7k, Feast +1.0% rare crops for 1.7M, 4 locked gem slots +0.7% crops for 12.9M, Recombobulator +0.1% crops for 10.3M. Left out: nothing.

**Fermento Chestplate (farming)**: 2 locked gem slots +0.3% crops for 2.5M, Recombobulator +0.2% crops for 10.3M. Left out: 10 Hot Potato Books, 5 Fuming Potato Books, The Art of Peace, Growth VI, Protection VI, Counter-Strike, Vivacious Vitality, Rejuvenate, True Protection.

**Figstone Axe (foraging)**: 1 star, 100 Forest +0.07% speed for 22.5k, Karma +0.2% logs for 112.2k, 4 more stars, 1,400 Forest +0.3% speed for 314.9k, Petalfall +0.2% logs for 504.6k, Absorb +1.8% logs for 4.9M, Wood Singularity +2.3% logs for 8M, 2 locked gem slots +0.5% logs for 2.5M. Left out: Recombobulator, Tabasco.

**Rod of the Sea (fishing)**: Corruption +0.3% catches for 31.5k, 5 Wet Books +1.3% speed for 217.3k, 2 locked gem slots +1.3% speed for 342k, Lure VI +1.5% catches for 641.4k, Angler VI +0.5% sea creatures for 645.9k, Expertise +3.0% sea creatures for 4.9M, Luck of the Sea VI +0.5% treasure for 884.7k, Quick Bite +0.8% catches for 3.4M, Recombobulator +0.5% sea creatures for 10.3M. Left out: Charm, Tabasco.

**AOTV (utility)**: 4 Transmission Tuners +7.0% range for 84.7k, Ultimate Wise V (4 II books) +10% mana for 346.5k. Left out: Recombobulator, 10 Hot Potato Books, 5 Fuming Potato Books, The Art of War, 1 empty gem slot, Sharpness VI, Champion, Divine Gift, Tabasco, Vicious.

**Molten Necklace (damage)**: Prosperity +0.08% defense for 551.9k, 1 star, 2,500 Crimson +0.05% defense for 2.9M, Cayenne +0.4% defense for 35.7M. Left out: Recombobulator, 9 more stars, Quantum.

**Goldor Chestplate (tank)**: 10 Hot Potato Books +1.6% defense for 510k, True Protection +0.7% defense for 1.1M, Hardened Vitality +0.06% defense for 141.2k, 5 Fuming Potato Books +0.8% defense for 7.6M, Recombobulator +1.0% defense for 10.3M, 2 locked gem slots +1.1% defense for 22.5M, The Art of Peace +0.7% defense for 50.9M. Left out: Counter-Strike, Rejuvenate.

Rebuild the gem amounts with `tools/recipes/build_gems.py`. After a patch adds a book, `UpgradeWorthTest` fails until `enchant_worth.tsv` judges it.

## Tool parts

One row per slot keeps alternatives out of the total and the purse calculation. The audit prefers a known price, then
the greatest weighted gain per million coins. With no prices it picks the largest gain. A tank has no rated stat,
so only an empty slot gets a choice. An unknown installed ID suppresses that slot. No drill-specific limits appeared
in the item descriptions. The listed Heart of the Mountain tier never filters a purchase.

For example, Titanium over Mithril adds 75 Mining Speed and 10 Mining Fortune. At the mining job's estimates that
counts as 0.75 + 10/21 percentage points before caps. Sunny Side over Starfall gains 40 Fortune but loses 25 Speed.
Only Starfall's permanent stats count. Fuel, ability cooldown, powder, extra perk levels and Cold have no score.
A drill that holds such a module (Blue Cheese, Spicy, Pesto, plain Goblin Omelette, Tungsten Regulator) gets no advice for that slot.
Compare the finished part with one Forge recipe using Bazaar prices and typical BIN prices. Charge every ingredient,
including any predecessor, unless a separate copy of that predecessor is in the inventory. If the only copy is
mounted, quote the finished part alone. No recovery credit or removal fee is assumed. Missing input prices rule out
that recipe. The shopping list gets exactly the priced inputs together.

SkyHanni's SkyBlockItemModifierUtils and EstimatedItemValueCalculator read installed upgrades. Skyblocker's
ItemUtilsTest shows lowercase module and tank IDs. No next-part comparison was found there or in SBO.
SkyHanni FishingApi.getFishingRodPart reads `line.part`. Only an empty line is rated. Treat two extra percentage
points of Double Hook Chance as two extra catches per hundred casts in the fishing job estimate. Only Fishing Speed
from Speedy Line contributes to the two caps planned by `/sbu fishing`.

Rebuild `tool_parts.tsv` with `python -I tools/recipes/build_tool_parts.py <NEU checkout>`. The item descriptions
and Forge inputs in NotEnoughUpdates-REPO supply every row. `DRILL_ENGINE` is Drill Motor, `FUEL_TANK` is a
canister and `TUNGSTEN_KEYCHAIN` is Tungsten Regulator. The five engine stat pairs agree with the Forge guide.

## Item comparison

`GearDiff` combines the lore differences and unseen enchantment effects before `UpgradeWorth.changes`
applies the same room as Missing upgrades to each net change. The starting total includes the worn piece
or the old hotbar tool as if held. A pin needs a matching worn or held copy. Crit Chance counts in full
on armor and equipment or if either weapon is a Terminator or has Overload. Other caps still apply.
The percentage denominators remain the job estimates. With no usable reading the comparison stays silent
about caps. Missing upgrades already gives the menu hint.

## Not settled

- Caps are checked for each step alone: with 5 Fishing Speed left, two steps of 5 both count in full.
- Left out, because nobody can say it for sure: Mining Speed (no cap; its steps depend on the block, see [mining tick breakpoints](../mining.md)), Pristine, Overbloom and Bonus Pest Chance (no cap known).
- The totals of a real endgame player per job. A look at a few profiles would replace our estimates.
- Which **ultimate** enchantment to take stays the player's choice: it depends on the class and the boss.
- The list judges for a finished player. Early on, plain damage and survival are worth more than here. That order is not worked out.
- Attributes, pets, accessories and essence shop perks come before most of this list, the forum players say. One list over all of them would be the
  next step, if Marc wants it.
