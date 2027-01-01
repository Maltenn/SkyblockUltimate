# What raises damage as a whole

Written 2026-12-30 for #1658. Marc: "There should be a page you can access that tells you what upgrades you can get to make your damage as a
whole go up. Aka attributes and MP and all that." This page says how [More damage](../prices.md#more-damage-itemsdamage) (`/sbu damage`)
works things out, where the numbers come from and what it does not count. How single pieces are judged is in [upgrade-value.md](upgrade-value.md).

## One scale for everything

Every step changes the player's own numbers, and the page asks one question: how much more does a hit do afterwards, in percent. That percent for
a million coins is the order. So a star, a shard, an accessory and a pet can stand in one list.

- **Melee and arrows:** (5 + Damage) × (1 + Strength / 100) × (1 + Crit Chance × Crit Damage / 100) × (1 + all "deals more damage" together / 100) ×
  (1 + Attack Speed / 100, up to 100) × (1 + Ferocity / 100, up to 500).
- **Abilities:** (1 + Intelligence / 100 × scaling) × (1 + Ability Damage / 100) × (1 + all "deals more damage" together / 100).

What adds up inside one bracket is worth less the more of it is there, and brackets multiply. That is why the same book is worth more for one player
than for another, and why "with your purse" is worked out for all steps together, never by adding their percents.

## Where the player's numbers come from

| Part | Read from | Without it |
| --- | --- | --- |
| Weapon, armor | What was last fought with. Farming in between changes nothing | "Hold your weapon once" |
| Everything else in the stats | **Stats & Equipment** or **Your Stats Breakdown**, minus what is worn and held | Base stats, equipment, skills, power and tuning added up |
| Attributes | The Attribute Menu | Left out |
| Accessory Power, power, tuning | Accessory Bag and Thaumaturgy, and the steps of `/sbu ap` | Left out |
| Pets | The Pets menu, the pet that is out, the bank for the Golden Dragon | Left out |
| Essence shop perks | The shops | Left out |
| Skills | The skill menu | Taken as 0 |

The page names the one thing to open that improves the numbers most. The stats menu is not read in a dungeon (every stat is raised there), in the Rift (it has stats of its own) or with a
Terminator in the hand (it divides Crit Chance by four).

## Decisions

- **Accessories come in bundles.** One more accessory is next to nothing. Three bundles bring about 1%, 3% and 8% more, each after the one before.
- **Attributes take as many levels as half a percent needs**, and say what level 10 costs.
- **Attack Speed is never advised in tuning.** Hits are counted in ticks, so a few points often do nothing.
- **Another weapon or set** is compared without the upgrades on either and needs 2% to be named. It stands next to the upgrades for the old piece, and
  those say "Look at … first". A purse is never spent on it, because it would change all the rest.
- **What needs a level, a floor or a slayer first** comes last with that need, once the level is known and too low. What nobody has seen says "Check …"
  and is never called missing: that holds for every floor and Kuudra tier that no worn gear proves. In the Catacombs the item list asks for a level of its own.
- **What the player has is not sold to them.** Another weapon or set in the inventory, the wardrobe or the storage is free, and pieces of a set they have
  cost nothing. What costs coins then has to beat it.
- **A piece holds one ultimate enchantment.** Two may be shown, the best for the coins and the strongest, but the purse counts one.
- **Pets count what they and their text say at the top level.** The old pet is taken off first, so every pet with such a stat is in the table, not only
  the good ones. A young pet comes under "Needs something first" with the XP it takes. Rarities of one pet often have the same stats and differ in their
  perks: a Common Griffin has the Strength, Crit Damage and Attack Speed of a Mythic one, but not Sacred Strength (+15% Strength from Epic on).
- **A pet perk that is not counted is said.** Perks that need something nobody reads (Defense, a Gold collection, mobs that hit you) stand in the details
  as "Not counted", for the pet that is offered and for the one that is out. The builder stops when a pet no longer has such a perk.
- **A perk that is not always on counts by how often it is:** the Tiger's +100% against a lone mob counts for bosses, the Skeleton's combo by half, the
  Lion's bonus after a hit taken not at all.
- **What does less than 0.01% for a million coins** is left out, the same line as in Missing upgrades.

## Pet items

Open every page of /pets. The menu supplies the held item ID from PetInfo. We keep distinct copies, including
pets whose only counted benefit comes from the item. An active flag can tell two Tigers of the same level apart.
Without that flag, match type, rarity when known and level, allowing for a pet that leveled since the menu.
Ambiguous items stay unknown. Read /pets before /equipment so the saved stats include the right pet and item.

- Flat bonuses apply in full. Iron and Gold Claws, Remedies, Textbook and relics multiply only the pet's own
  stats at its level. For example, Antique Remedies adds 40 Strength to a level 100 Lion with 50 Strength.
  Its Primal Force perk is separate. We have no evidence that relics scale perks.
- Tier Boost uses the next rarity's stats and perks only if that row exists, up to Mythic. Removing it goes
  back to the base row. ItemReader takes the base tier from petInfo, as does PetScore for XP. The menu lore
  can already show the raised rarity (RarityRulesTest, Epic Rabbit with Legendary lore).
  SkyHanni PetData and Skyblocker Pet also check for a higher tier. Confirm the level and rarity live.
- The model uses the normal Attack Speed factor for +35 and +50, capped at 100 for melee and shortbows.
  At 85, +35 gives an estimated 200 / 185 minus one, about 8.1%. Actual hits fall on ticks. Ordinary bows
  and abilities get nothing. Crit Chance caps at 100 after the weapon adjustment.
- The Pets tab compares the best loose item you have, the most gain for the coins above that, and the strongest
  remaining improvement. The purse allows one replacement and skips swaps. The details of a suggested pet show
  separate gains measured **after** that switch or level gain. A market pet has an unknown item, so its estimate
  uses only the pet. A known item on an owned pet goes with it.
- Replacing an item gets no refund in the estimate. Keep the XP or other benefits of the named old item in mind,
  especially Exp Share and Growth Boosts. Defense scales and relics can help on Stay alive. Shelmets give True
  Defense and knockback immunity, neither of which increases the effective health used here.
- A saved pet is type, base tier and level separated by semicolons, with an optional fourth field for the ID
  or a dash for an empty slot. The same encoding sits inside the version 1 body. A three-field pet has an unknown
  item. For the same type and effective tier with one unknown reading, assume the item stayed put so it cannot
  be added twice. Refresh the stats after checking /pets. A bad pet entry leaves its neighbors and body stats
  readable. Older builds skip four-field pets and keep the body totals without adjusting that pet.

## Staying alive

Added 2026-12-31 for #1731. The last tab asks the same steps another question: how much more effective health, Health × (1 + Defense / 100), in percent.

- **Only with real numbers.** What Defense is worth hangs on both numbers, so without the stats menu there is no list, only the way to it.
- **What it costs.** Every step also runs through the damage side. More than 0.5% less damage puts it under "Costs damage", also when it is cheap or free, and
  such a step is never spent from the purse. A gain in damage is said, but does not change the order.
- **Reforges** are offered three ways: the best basic roll, the stone with the most for the coins and the strongest one, each against the reforge on the piece.
  In the damage list the job of the piece decides instead ([reforge_jobs.tsv](../../features/items/src/main/resources/data/items/reforge_jobs.tsv)).
- **Pets** that give percent of the player's own Health or Defense take that part out of the menu's numbers when they go, before the new pet comes.
  "Not counted" in the details names perks that hang on something nobody reads.
- **Defense against one kind of mob** (the Resistance attributes) counts in that fight in full and against anything by its share, as with damage.
- **No other armor and no other weapon.** Which set to wear depends on the set bonus and the fight, and that is not something this formula knows. Nothing is
  said about Kuudra sets.
- **Not counted:** true damage (it ignores Defense), healing, absorption, and what happens after a hit. The page says so in its head line.
- **Checked on paper** with prices of 2026-12-31 for a player with 1,420 Health and 670 Defense and one with 3,220 and 1,020, in three fights. Hot Potato Books,
  the Refrigerate enchantment and one reforge came first; Heavy and Giant on Fierce armor cost about 40% damage for 40 to 50% more effective health and
  stand apart. More of the same stat is worth less to the second player, as it should be.
- **Found on the way:** the Zombie pet's damage only counts against zombies, so it is now for Revenant alone.

Sources: Health and Defense tiles of the live recording of 2026-12-14; attributes from the recorded Attribute Menu and NotEnoughUpdates-REPO (MIT); skill rewards
from its `constants/bonuses.json`; pets as above, second table in the builder.

## Checked by playing on paper

Prices of 2026-12-30. Seven players: an Aspect of the End with nothing else, an Aspect of the Dragons, a Giant Cleaver with Shadow Assassin, a Voidedge
Katana for Voidgloom, a Juju Shortbow for dragons, a Terminator and a Hyperion with nearly everything; one of them again without a market. What was wrong and
is fixed now:

- Ten lines of one attribute level each, all far below 1%.
- A reforge stone compared with no reforge, though a roll costs 500 coins.
- The same book for each of four pieces, in four lines.
- Another weapon counted with the books of the old one taken away.
- Tuning into Attack Speed.
- Pets missing altogether, although the first good one is worth more than any book.
- A pet from an auction advised to a player who has the same one at home.
- "No price" above every line on Ironman.
- Pets out that the table did not know (Tyrannosaurus, Rat, Phoenix, Megalodon and more) counted as no pet, so any swap looked too good.
- The Ender Dragon's +50 Damage and +30 Strength for the Aspect of the Dragons, and the like for the Pigman and Yeti Swords, left out.
- No weapon known and an Ender Dragon out: the page crashed.
- Two ultimate enchantments on one sword added up.
- "Needs Fishing 47" at Fishing 50, because nobody read that level.
- A pet that is out but lies on a page of the Pets menu never opened counted as nothing. Now nothing is said about pets until it is read.
- A power stone above the player's Combat level stood under "For coins".

### Three checks with pet items, 2027-01-01

DamagePlanTest.paperPlayers uses fixed example prices in coins. Big Teeth costs 12k, Spooky Cupcake 60k,
Crochet Tiger Plushie 250k, Hephaestus Plushie 30m, Minos Relic 20m, Hephaestus Relic 70m, Fuming Potato
Books 1.3m each and a Recombobulator 9m. The two pet items on a list are alternatives.

| Player | First | Second | Third | Fourth | Fifth |
| --- | --- | --- | --- | --- | --- |
| Early, Aspect of the End, level 12 Common Lion | Spooky Cupcake 13.89% | Hephaestus Plushie 50% | Lion to level 100 30.10% | Combat 9 3.25% | Foraging 6 0.93% |
| Middle, melee, level 85 Epic Tiger with Exp Share | Enchantment Table 166.95% | Big Teeth 4.66% | Hephaestus Plushie 50% | 5 Fuming Potato Books 9.86% | Recombobulator 7.59% |
| Late, Juju Shortbow in Catacombs, level 200 Golden Dragon, 1b bank | Enchantment Table 7.95% | Spooky Cupcake 3.06% | 5 Fuming Potato Books 4.23% | Recombobulator 2.77% | Hephaestus Relic 13.95% |

Hand check. The Lion's owner gains 30 / 216 from the cupcake. The Tiger's owner gets
5 × 1.725 / (100 + 49.25 × 1.725) from Big Teeth for just 12k, at the cost of Exp Share.
The large free table gain bundles the missing enchants on a bare sword. The archer is already at 100 Crit
Chance and 80 Attack Speed. The cupcake adds 30 / 980. The relic adds 25 Strength and only 20 usable
Attack Speed, giving (1005 / 980) × (200 / 180) minus one. It beats the plushie for raw gain but costs
more per percent than the books and Recombobulator.

## Not counted

Potions, set bonuses, other pet item effects such as Speed and XP, the perks of cakes and mixins, an ability beyond its scaling, swapping weapons as a mage, and the
stats dungeons add. The numbers are for the order, not for a claim about one hit. Whether pet perks add up with other bonuses or multiply is only known
for the Ender Dragon (they add up); all are counted that way, which is the careful reading.

## Sources

- Formula and caps: Minecraft Wiki, Damage Calculation, Stats, Attack Speed, Ferocity.
- Accessory Power: 29.97 × ln(1 + 0.0019 × AP)^1.2, checked against our own recordings; one Tuning Point for every ten.
- Attributes: `damage_attributes.tsv`, from the shards' own text.
- Pets: NotEnoughUpdates-REPO `constants/petnums.json` (MIT), perks typed from the pets' text in `tools/pets/build_damage_pets.py`.
- Pet items from NotEnoughUpdates-REPO (MIT), commit 31a2df0261a91e70e323c96c43b9824da6f6b935,
  `items/<id>.json`. Run `node tools/pets/build_damage_pet_items.mjs` to check every ID against Hypixel's
  item list and rebuild the table. A changed effect stops the build before writing. No new live text patterns.
- Stats menus: live recording of 2026-12-14.
