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

With the Hitman attribute we said too many slots were free. Without its level read we keep 20 minutes, which is right for everybody without the shard.
The Kat prices come from an old row in NotEnoughUpdates-REPO: `KAT_FIXES` in `tools/recipes/build_recipes.py` keeps them right after a rebuild.

## Proven by a recording or by Hypixel's API

| Numbers | Proof | Verdict |
| --- | --- | --- |
| Calendar: epoch, day length, start of Jerry, New Year, Hoppity, Fishing Festival, Election, Booth, Zoo, Harvest Feast, Spooky | 26 "Starts in" lines, all within about a second | right |
| Lengths: Hoppity's Hunt and Harvest Feast 31 h; Fishing Festival, Zoo and Spooky 1 h | the same menus | right |
| Essence shops: 11 shops, 79 perks, tiers of each | level task menu | tiers right; the costs are not in a recording |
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
| Daily resets: Fetchur, Advent, commissions in New York; NPC and Bazaar limits at 0:00 UTC; Puzzler, Rollim and Kaus 24 h after the last time | commissions, crimson-isle | right; see Open for the Puzzler |
| Fame ranks, all 24; Bits, cookie | economy-minions, cookies-bits-potions | right |
| Dark Auction: hourly at :55, ten-second clock | events-calendar | right |
| Experiments: clicks, where XP stops, grids, bonus charges in Bits | enchanting | right |
| Museum milestones; Accessory Power per rarity; Power Stone formula | museum, accessories | right |
| Stacking enchantments, all goals to X | enchanting | right |
| Reforge stone fees, 86 of 93 by the stone's rarity | item-upgrades | right; seven stones not looked up |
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
2. Does the Puzzler wait 24 hours after the last answer (commissions, and ours) or reset at night (bingo)?
3. Is the highest Bazaar order 1 billion coins or 2,147,483,647?
4. Weather in the mod's forecast: the hour cycle, 20 minutes of rain and every third a thunderstorm rest on one source.
5. Coins and time of Kat's first three Megalodon steps. We show only the last.
6. Training Weights: 5,500 minutes to +50 Strength comes from one mod.

## Not reached

One by one: the 228 egg places, the 6 Blood Effigies' and the Enigma Souls' coordinates, dungeon hub and Mirrorverse routes, Sphinx answers, essence perk
prices, minion XP, Inferno Minion rates, City Project and Coral's fish amounts, gift and Great Spook numbers.
