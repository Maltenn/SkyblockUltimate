# Is every built-in number right: world, everyday, items and the game facts

The numbers the mod carries itself in `features/world` (without Diana), `features/everyday`, `features/items`, `features/social`, `api`, `core`
and `domain`, compared with [docs/game/guides](../../game/guides/README.md) (its name in brackets), the live recordings of 2026-12-14 and
2026-12-17, Hypixel's open API and the wikis. **Recorded** means the game itself showed the number. Nothing was played for this page.
Layout, throttles and performance limits are left out. Advice and profits are in [the advice audit](../2026-12-28-advice/world.md).

## Fixed

| Where | Ours | Right | Source | Test |
| --- | --- | --- | --- | --- |
| Rabbit Hitman: free slots, next slot, all slots | An opened slot rests 20 minutes, always | 2.5% less per level of Hitman Cooldown, 15 minutes at X | hoppity; the -25% at X is recorded | `HitmanStateTest`, `HoppityRabbitsTest` |
| Kat: Zombie pet, Uncommon to Legendary | 1,000, 2,500 and 5,000 coins | 2,500, 5,000 and 10,000 | wiki page Zombie Pet, pets (18,000 in all) | `RecipeDataTest`, `test_recipes.py` |
| Kat: Silverfish pet, Uncommon to Rare | 1,000 coins | 2,500 | wiki page Silverfish Pet, pets | the same |
| Minion XP before the first collection: Enchanted and Absolute Ender Pearl | 48 and 7,680 Combat XP | 6 and 480 | wiki page Enderman Minion; 20 pearls at 0.3 | `XpRatesTest` |
| The same: Enchanted and Mutant Nether Wart | 48 and 7,680 Farming XP | 32 and 5,120 | wiki page Nether Wart Minion; 160 at 0.2 | the same |
| The same: Sunflower | 0.2 Foraging XP | 0.3 Farming XP | wiki page Sunflower Minion | the same |
| The same: Enchanted Sugar, Enchanted Sugar Cane | Alchemy XP | Farming XP | patch 0.28 of 2026-12-08, wiki page Sugar Cane Minion | the same |
| The same: Red and Brown Mushroom Block | 0.3 Farming XP | 2.7 | wiki page Mushroom Minion; nine mushrooms at 0.3. The overview page Minions has 0.3 | the same |
| The same: Enchanted Rabbit Hide | 115 Farming XP | 32 | wiki pages Rabbit Minion and Enchanted Rabbit Hide; 160 at 0.2. 115 is the 576 hides of before 0.23.1, and the overview still has it | the same |
| The same: Enchanted Sponge, Enchanted Wet Sponge | 20 and 800 Fishing XP | 80 and 12,800 | wiki pages Fishing Minion and Enchanted Sponge; 160 at 0.5. 20 is the 40 Sponge of before patch 0.28, and the overview still has it | the same |
| Great Spook: next Primal Fear with 116 Fear or more | down to 0 seconds | never under 15 seconds | wiki page Primal Fear | `GreatSpookTimerTest` |
| Bingo guide: Puzzler | resets at night | 24 hours after the last solve | wiki page Puzzler (rev 890680, 2026-12-04), newer than the guide's sources; no recording | text only |

Every test named here was run against the old numbers and failed there. The minion XP comes from an old SkyHanni-REPO table: `FIXES` in
`tools/recipes/build_minion_xp.py`. The wiki's overview page Minions has 9 for the Enchanted Ender Pearl, its own page and the minion's have 6.

With the Hitman attribute we said too many slots were free. Without its level read we keep 20 minutes, which is right for everybody without the shard.
The Kat prices come from an old row in NotEnoughUpdates-REPO: `KAT_FIXES` in `tools/recipes/build_recipes.py` keeps them right after a rebuild.

## Proven by a recording or by Hypixel's API

| Numbers | Proof | Verdict |
| --- | --- | --- |
| Calendar: epoch, day length, start of Jerry, New Year, Hoppity, Fishing Festival, Election, Booth, Zoo, Harvest Feast, Spooky | 26 "Starts in" lines, all within about a second | right |
| Lengths: Hoppity's Hunt and Harvest Feast 31 h; Fishing Festival, Zoo and Spooky 1 h | the same menus | right |
| Essence shops: 11 shops, 79 perks, tiers of each | level task menu | tiers right; costs below |
| Skill XP per level, 1 to 60, for the ten skills with a goal | Hypixel's skills resource, 2026-12-28 | right |
| Crafted minions: 668 of 798, slots, 32 more to the next | menu | right |
| Bank brackets and rates; a co-op member's own account at a fifth | menu | right |
| Pet skill of 67 pets | pet items | right |
| Enchanted Clock 48 h; listing fee and time | menus | right |
| `/warp` words of the 25 places in the warp menus | menus | right |

## Compared with the guides

| Numbers | Guide | Verdict |
| --- | --- | --- |
| Reminder lead times, Spooky ranks, Carnival tickets and points, Beach Ball, New Year | events-calendar | right |
| Daily resets: Fetchur, Advent, commissions in New York; NPC and Bazaar limits at 0:00 UTC; Puzzler, Rollim and Kaus 24 h after the last time | commissions, crimson-isle | right |
| Fame ranks, all 24; Bits, cookie | economy-minions, cookies-bits-potions | right |
| Dark Auction: hourly at :55, ten-second clock | events-calendar | right |
| Experiments: clicks, where XP stops, grids, bonus charges in Bits | enchanting | right |
| Museum milestones; Accessory Power per rarity; Power Stone formula | museum, accessories | right |
| Stacking enchantments, all goals to X | enchanting | right |
| Reforge stone fees, all 93 by the stone's rarity | item-upgrades; Hypixel's item list and the wiki for the last seven | right |
| Essence perk prices, 11 shops | wiki | right: nine shops add up to its overview; Forest and Safari match their own pages perk by perk, the overview does not |
| Minion XP, the other rows | wiki page Minions | 192 of 225 stand there and agree (the five rows of mushroom blocks, Rabbit Hide and sponges above also stood there, with numbers of old recipes), 23 are not listed there. The other five are the two pearls (the overview has its own numbers), the Poisonous Potato and its enchanted form (Open) and the old Enchanted Hay Bale, right for what it was |
| Sphinx: 15 questions and answers | wiki page Sphinx, diana | right |
| Gifts: Generow's 600 players | events-calendar | right |
| City Project, Coral's fish | none needed | amounts are read from the menu, none are built in |
| Kat: coins and times of every other pet, 0.3% per level, Taming needs | pets | right |
| Minion seconds, storage, harvest | minions | right |
| Kuudra armor: prestige coins and stars | kuudra | right |
| Bazaar order sizes, instant size, daily coins; time to sell a listing | trading | right |
| Death coins, Piggy Bank, dice, Midas caps, Stonks month, evolving items 300 h | economy-minions, cookies-bits-potions, item text | right |
| Travel Scrolls: source, tier, MVP+, portals | islands-and-travel-scrolls | right |
| Abiphone names | abiphone-contacts | right, all 66 contacts of the guide found |
| Fairy Souls: 278 with a place, per island, 295 in all; Tia's 5 souls and 10 XP | fairy-souls | right |
| Relics 28; Montezuma's nine pieces and places | npc-quests, rift | right |
| Shiny Pigs: 90 seconds, two at once | events-calendar | right |
| Barn clues: 23 places, hourly riddle | npc-quests | number right; places have one source |
| Rift: 52 souls, 56 buttons, Highlite 32, 32 and 16, McGrubber 12 seconds and 5% each, Sun Gecko 250 health | rift, recipe list, item text | right |
| Chicken Head 5 s, Gyrokinetic Wand 30 s | item text | right |

## Open: only the live game can say

1. How long a Hitman slot rests at Hitman Cooldown X: open one egg and read the factory page (expected 15 minutes).
2. Is the highest Bazaar order 1 billion coins or 2,147,483,647?
3. Weather in the mod's forecast: the hour cycle, 20 minutes of rain and every third a thunderstorm rest on one source.
4. Coins and time of Kat's first three Megalodon steps. We show only the last.
5. Training Weights: 5,500 minutes to +50 Strength comes from one mod.
6. XP of one collected Enchanted Ender Pearl, Enchanted Nether Wart and Sunflower: the bar should say 6, 32 and 0.3 without boosts.
7. XP of one collected Mushroom Block, Enchanted Rabbit Hide and Enchanted Sponge: the bar should say 2.7, 32 and 80 without boosts. Enchanted Leather (115, recipe 160 at 0.2) and Enchanted Egg (115, recipe 144 at 0.2) look like the same kind of old number and were not read.
8. Does a Poisonous Potato from a minion give XP? We say none, the wiki 0.1 Farming XP (16 for the enchanted one).

## Not reached

Inferno Minion rates, North Star chances (not built in), and the places marked "one source" below.

## Places: a sample check by script

Distance from each of our places to the nearest one in another list. No place stands twice in a table and every height is between 0 and 255. A few
stand far from the rest of their island (three Crimson Isle eggs, one each in the Hub, the Dwarven Mines and the Dungeon Hub, one Enigma Soul, one
lobby present); that alone is no fault.

| Table | Compared with | Result |
| --- | --- | --- |
| Enigma Souls, 52 | rift guide, Skyblocker | all within 5 blocks; the Sun Gecko's is the farthest |
| Montezuma, 9 | rift guide | all within 3 |
| Fairy Souls | fairy-souls guide | all within 5; 26 recorded soul heads on the Hub, the Spider's Den and The End, every one at one of our places |
| Relics, 28 | Skyblocker | the same 28, two of them 3 and 4 blocks off |
| Blood Effigies, 6 | SkyHanni-REPO, Skyblocker | the same six; Skyblocker marks each 6 blocks higher |
| Mirrorverse routes, 141 points | Skyblocker | 133 within 2.5; 8 are 3 to 9 off, Skyblocker has no point farther than 6 from ours |
| Hoppity eggs 228, wooden buttons 56, Dungeon Hub races 159 | SkyHanni-REPO, their own source | copied without a slip; one source. The recorded walks pass within 20 blocks of only four eggs and show none |
| Barn clues 23, lobby presents 95, Berberis fields 6 | none | one source; only duplicates and outliers were looked at |
| `area_places`, `island_ways`, Deep Caverns descent | not compared | not reached |
