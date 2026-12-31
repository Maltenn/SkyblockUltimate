# Is the advice right: mining, world and everyday

Issue #1568. Every recommendation of `features/mining`, `features/world` (without Diana) and the parts of `features/everyday` that are
not about money, read from the code and worked through for an early, a middle and a late player, an Ironman where coins appear, and for
odd states (nothing read, maxed, no price). The right answers come from [docs/game/guides](../../game/guides/README.md) as they stand on
2026-12-28; a name in brackets is the guide. Read and calculated, not played: nothing here was checked on the live server.

**Fixed** has a test with the player's numbers. **Right** means our code gives the guide's answer. **Open** can only be settled in the game.

## Fixed

| Where | Player | Right answer | What we said | Verdict |
| --- | --- | --- | --- | --- |
| Commission route | HotM 3 or more, new to the mod | Emissaries take commissions after 5 of them (commissions) | Go to the King, until we had counted five ourselves | fixed: a read tier of 3 is enough |
| Mining speed breakpoints | HotM 8, Strong Arm 50, on Mithril or Titanium | +5 speed per level on all Dwarven metals (heart-of-the-mountain) | Counted it for Tungsten and Umber only: 250 speed too little, a breakpoint "missing" that was reached | fixed |
| HotM perk tooltip | One token, perk still locked | A tier or the perk before it may be missing | "You can afford 1 level" in green | says nothing now |
| Nucleus, what to bring | King's Scent ran out or touched water | Another Goblin Egg (crystal-hollows) | The egg stayed ticked off for this lobby | fixed |
| Bingo tip, Lapis Warrior | Any Bingo player with that goal | Craft it: each Prospector piece plus 4 Enchanted Lapis (mining-chapters) | "Luck 5 and Looting 3, aim for Magic Find": the armor no longer drops | fixed in the review |
| Carnival perks, buy now | 1,500 tokens, one shop nearly done, others open | Every 1,000-token tier last: each tier gives 2 SkyBlock XP (events-calendar) | Named the 1,000-token tier of the first shop | fixed |
| Fossil Muncher line | Ironman without the fossil | Cannot buy it | "costs about 412,000 coins" | says "you have 0" now |
| Wishing Compass | All five crystals found, none placed | The Nucleus (crystal-hollows) | The name of the zone corner it lies in, such as "Lost Precursor City" | fixed |
| Refused `/warp kuudra` | Has done Basic to Fiery | The scroll is in paid chests of Infernal only, about 1 in 125 (islands-and-travel-scrolls) | "paid Kuudra chest" | fixed |
| `/sbu guides`, Vampiric Timecharm | Never killed a Sven Tier III | Vampire Slayer opens outside the Rift (rift) | "6 Bloodbadge, at Vampire Slayer III", not what opens it | fixed |

## Mining

| Advice | Compared with | Verdict |
| --- | --- | --- |
| Heart of the Mountain: price of the next, next N and all levels, reset, goals, "Ready" | heart-of-the-mountain, all perks and caps | right |
| Commission route: which stop next, King or emissary, places | commissions | right after the fix |
| Daily bonus: "n bonus commissions" | commissions: first four a day, midnight New York | right |
| Commission targets, count left | commissions | right |
| Breakpoints: ticks, speed to the next, "cannot break" | heart-of-the-mountain, block strengths | right after the fix; hidden Strong Arm parts open |
| Pickobulus and Efficient Miner spread | heart-of-the-mountain | right, visible blocks only |
| Ability ready | 60 or 120 s, then the player's own cycle | right |
| Sky Mall: buff of today, "swap" | heart-of-the-mountain | right |
| Mineshaft pity, chance per block | glacite-tunnels | right |
| Mineshaft supplies, keys to bring, corpse profit | glacite-tunnels; key cost counted, none on Ironman | right |
| Gem profit, gem worth selling as | Taxed nowhere, as in every tracker of ours | right; see Open for the tier |
| Pristine sizes | The player's own list | right |
| Nucleus: structures left, profit per run | crystal-hollows; both ways to pay for Sapphire | right |
| Hollows lobby: "Locks in", "closes at the latest" | Day 19 and day 35, 20 minutes each | right |
| Hollows pass: time left, where to buy | 6 hours, Gwendolyn | right |
| Wishing Compass: where it leads | crystal-hollows | right after the fix |
| Metal Detector, treasure chest loot | Distances and loot the game shows; no guide number to compare | read, no fault seen |
| Fossil Excavator: next click, chance; profit | glacite-tunnels | right |
| Fossil Muncher: today's fossil, forecast | glacite-tunnels, order of eight; "Probably" and "?" on a guess | right after the fix |
| Fetchur: item of today, amount | commissions, all 12 days, start again on the 1st | right |
| Puzzler block, King of today, Star Cult | commissions | right; the King's order is open |
| Raffle "n more tickets", Don Expresso | commissions, 10 each | right |
| Forge: time left, best job, free slot | forge: Quick Forge 10% to 30%, tax, HotM need, daily volume | right |
| Forge: best job for who is not there when it ends (2026-12-31, #1732) | 100k in 6h against 170k in 12h, two looks a day: with about 6h of waiting 8.3k/h against 9.4k/h (`ForgeAdviceTest`) | **fixed**: ranked the 6h job first; counts your own wait now |
| Glacite gem to farm, veins | The player chooses | right |
| Scatha timer, worm profit | crystal-hollows, 30 s | right |
| Suspicious Scrap per hour | From one minute of shaft time on | right |
| Mining weight | A score, no advice | right |

## World

| Advice | Compared with | Verdict |
| --- | --- | --- |
| Rift Time left, Motes per hour, sale after the bonus | rift; rate from one minute on, bonus learned from a sale | right |
| Zone gates "needs about 8:00" | rift, all six; Barrier Street and Colosseum left out on purpose | right |
| Rift guide: next Timecharm and place | rift, all eight | right |
| Enigma Souls: what a soul needs, which are open | rift, all 52 souls | right |
| Timite aging, tools; Buttons; Hearts | rift | right |
| Agaricus, Blood Effigies: when the next is ready | Learned or read in the game | read, no guide number to compare |
| Ubik's Cube ready | rift, 2 hours | right |
| McGrubber's Burgers left | rift, 12 s and 5% each, 5 in all | right |
| Fairy Souls: left per island, ready for Tia, next backpack slot | fairy-souls, 295 souls, all 17 slots, 5 souls give 10 XP | right |
| `/sbu guides`: all 103 steps of the ten guides | The guide each step names, including the changes of 2026-12-28 | right after the fix |
| Way to an island and what it asks for | islands-and-travel-scrolls, all 16 | right |
| Pad from the Spider's Den to The End | Height 120 there, 119 in our file | right: see below |
| Warp suggestions "saves n m" | Measured on foot, only warps that are open | right |
| Hoppity eggs: next, places left per island, "Mythic Rabbit is not out" | hoppity, six meals, 40 minutes | right |
| Hoppity's call, Rabbit the Fish | hoppity | right |
| Barn clues, Treasure Hunter, Shiny Pigs, Montezuma, relics | Bundled lists | read, answers not all compared |
| Races, parkours, areas | Times and ways of the player | right |

**The pad to The End:** every pad in `island_ways.csv` is the block under the player's feet, one lower than the height the guide gives
(The Barn 72 and 73, The Park 73 and 74, Crimson Isle 87 and 88). 119 and 120 are the same place.

## Everyday

| Advice | Compared with | Verdict |
| --- | --- | --- |
| Skill goals, time to the level | skills | right |
| SkyBlock level tasks, collections, time left | Hypixel's own numbers, skyblock-level, collections | right |
| Mayor forecast, "Now" and "Over" on the login card, minister | mayors, every perk; nothing for Scorpius' turn | right |
| Event timers and reminders, New Year Cake missing | events-calendar | right |
| Carnival goals, tokens per game, perks to buy | events-calendar | right after the fix |
| Great Spook timer, Primal Fears | events-calendar | right; the 6 minutes are open |
| Spooky candy bracket, Jerry's Workshop, gifts | events-calendar | right |
| Hoppity collection, places, 10 copies, Time Tower | hoppity | right |
| Traveling Zoo pet, pet check, Derpy | pets, mayors; no price compare on Ironman | right |
| Bits per cookie, rank, bank interest, coins at risk | cookies-bits-potions; Stranded and co-op handled | right |
| Refused warp: which scroll, where from | islands-and-travel-scrolls, every row | right after the fix |
| Levels missing and bottles for them | enchanting; cheaper bottle by price | right |
| Bingo: next goal, nearest bonus, how | bingo; a tip names the month it is from | right |
| Century invitation, raffle tasks | The item's own lore | right |
| "Waiting for you", `/sbu today` | Values of other features, unknown is left out, only what the player does | right |
| To-do templates | commissions, rift, dungeon-runs | right |
| Cooldowns and effects running out | What the server shows | right |
| Weather "warp there" | Fast Travel names | right |
| Witches Stew: what is missing; Beach Ball: bounces to the full 40, treats | The menu's own list; events-calendar | right |

## Open: only the live game can say

1. Strong Arm on Pure Ores, and up to +2,500 on Hard Stone in the air: one wiki says so, we count neither.
2. Does Vampire Slayer really need a Sven Tier III first (rift, open question 2)?
3. King's Scent: does the tab line go away at once in water, and before the Amber Crystal counts as found? Does the footer name every effect beside a God Potion? A footer of the store line alone (right after a warp, in the recordings) no longer counts as "no scent".
4. Great Spook: 6 minutes between Fears, 3 s less for each, from one source.
5. The order of the seven Kings by day.
6. Gem profit, tier `auto`: it values gems as the dearest tier, Flawless too, without knowing whether the player can craft it.
7. The hour at which the Fossil Muncher changes his mind: New York midnight, as for Fetchur, is a guess.
8. HotM perk tooltip, fixed in review: a locked perk that says **Click to unlock!** stays green when a token is spare; **Requires Tier n** does not. The words are from SkyHanni, not in our recordings.
9. Bingo tips, fixed in review: a tip written for another amount (3 pets on a card that asks for 12) shows what it was for and claims no difficulty; Dirty Reforger and Ferocious are hard. Left: the community bonus is not counted, and a secret goal is ranked by its old tip.
10. Dungeon Hub races: one best per race and direction for both rule sets (with and without abilities). Neither the timer nor any text a mod reads names the rule set, so they cannot be kept apart yet.
