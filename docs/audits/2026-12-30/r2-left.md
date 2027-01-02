# What the first round left open

Asked: fix what is certain and cheap in the "Still open" parts of recent, start, names and value, then read the features the "start" page had not read
(missing starting state, warps, text that no longer matches, wrong or stale display). Nothing here was played live.

## Fixed

| File | What the player saw | Proof |
| --- | --- | --- |
| `mining` `VeinStock` | Between two emptied veins the second one stayed on the route: only the first empty place was looked at, again and again | `VeinStockTest.anEmptyVeinDoesNotHideTheOneBesideIt` |
| `everyday` `Sprint` | Turning Sprint off set Minecraft's option to Hold, also for somebody who had Toggle before our mod | `SprintTest.whoHadToggleBeforeKeepsIt`, `whatIsChosenInControlsStays` |
| `items` `ListingPrice`, `AuctionUndercut` | One dear rival became the suggested price while a part of the item had no price of its own. Now there is no suggestion, only a hint, when copies cost more than twice the part of the worth that is known | `AuctionUndercutTest.aDearRivalAndAPartWithoutAPriceIsNoAdvice` |
| `items` `AccessoryPage`, `AccessoryDetails` | "You have everything for it" although the shop also wants coins the purse lacks. Now a Coins row and "Save up for" | `AccessoryPageTest.coinsForTheShopAreAMaterialToo` |
| `api` `StorageStock`, `items` storage pages, `everyday` `NetWorthBook` | A level 100 pet kept as an item in a Backpack or Ender Chest counted like one of level 1, in `/sbu storage` and the net worth | `StoragePreviewTest.aTrainedPetIsWorthMoreThanOneOfLevelOne` |
| `everyday` `EffectPatterns` | Without a God Potion no potion was read from the tab list's footer: it has one line there ("You have 7 active effects. Use "/effects" to see them!") that ended the reading | live recording 2026-12-29 (722 tab lists), `EffectPatternsTest.liveFooterWithoutAGodPotion` |
| `core` `names.tsv` | In the rule and widget editor `great_spook.active` was called "The Great Spook is on". It says that you took part this session and stays true after the event | `GreatSpook.refresh`, [customization](../../customization.md) |

## Checked and fine

Cakes, chat channel (a remembered channel is shown as unconfirmed), Dark Auction, Barn fishing timer, Slugfish timer, creature routes, wormholes, contest calendar
(menu and saved days), Great Spook's fear timer, Beacon tuner (starts from live changes on purpose). Diana burrow guesses: found burrows, guesses and chains wait through a
warp and only go with another profile; half-seen burrows and the last arrow do not, on purpose. The recordings hold no ritual, Great Spook, Dark Auction,
Barn, wormhole or beacon line, so whether their text still matches the game is not proven.

## Still open

- **Sprint, for players who already use our mod with Toggle:** what they had before was never saved, so they keep Toggle when they turn it off.
- **F4 Spirit Bear after a rejoin:** reading all lamps needs 3,600 block columns, the budget of `Mobs.watchArea` is 1,024. What it says ("3+ kills") stays true.
- **F6 Terracottas after a rejoin:** no known text says that the phase runs or since when.
- **Skins of pets in storage:** the saved name shows only the level, so a skinned pet is counted without its skin.
- **Beacon tuner:** after a warp its card is empty until the tab list changes; the cooldown there counts down, so only "available" stays unsaid.
- From the first round, untouched because they need a recording or a larger change: Kuudra after a disconnect, the Kuudra overview turned on in the middle, a nick in
  dungeon rewards, `auction.outbid`, crafting costs from bare copies, prices without an average, the rows of [names](names.md).

## Pull requests read before or after their merge

- #1693 (collection log), fixed here: after the sea creature repair "since last" stood at 0 until the old, too high count was reached; a drop of
  a slayer boss got the count before its boss, because the drop line comes 5 ticks before "SLAYER QUEST COMPLETE!".
  With the Slayer card off (`combat.slayer`) the log counted no slayer kills: fixed on 2026-12-31, the shared reading `SlayerKills` tells of them.
- Findings in 1670, 1673, 1679, 1681, 1683, 1684, 1691, 1695, 1702 and 1704 went to those who build them.
- Taken after #1679 merged: "Through walls" now holds at any distance for Montezuma, relics and the lobby hunt, and the next Rift button stand gets an
  outline there when names are off. The buttons themselves stay hidden behind walls on purpose. Enigma Souls and Dark Monoliths were right already.

## Round 3, 2026-12-31

- Read without a fault: Great Spook, Cakes, Cake Counter, Dark Auction, wormholes, creature routes, Slugfish, Diana spade guesses.
- Barn timer: "not enough space" from a full lobby taught it a limit of, say, 3, and it warned at every third creature. Fewer than 10 is no longer learned.

## Round 4, 2026-12-31

- Slayer kills are told by `SlayerKills`, not by the Slayer card (`SlayerTrackerOffTest.theKillIsStillTold`).
- Chat channel: with its alert on, every island change said "Check chat channel" again for a channel that was only remembered
  (`ChatChannelTest.aWarpIsNoNews`).
- Read again after their merge: the repairs of #1673, #1679, #1681, #1683 and #1695. All findings are solved.
- Read without a fault: active effects, contest calendar, Beacon tuner, the Sprint key's host, card places and the dock.

## Round 5, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `combat` `FreezeCircle` | An "Empyrean Manticore" was counted and labelled as frozen, though a Manticore cannot be | `FreezeCircleTest.onlyThoseInsideAtImpactFreeze` |
| `combat` `Zealots` | A corrupted Zealot would not count: its name ends in the mark that reads as the letter a. Not seen live | examples of `mob.combat.zealot` |
| `everyday` `Auctions` | "99% under lowest BIN" when the only listing was absurd, and "over lowest BIN" for a starred item against a plain copy | `AuctionsTest.oneAbsurdListingIsNoLowestPrice`, `aStarredItemIsNotCalledDearAgainstAPlainOne` |
| `domain` `MobReader` | The color of a mob came from what floats on top (`BOSS`, `MINIBOSS`, a speech bubble), so a runic mob could go unseen for a moment | `MobTagColorTest.whatFloatsOverTheNameHasNoSay` |
| game test | A section that needs prices failed alone or in another order. Every section now starts with the fixed ones | six price sections run on their own |

- Pet skills: Wisps gain no skill XP, so their missing rows are right.
- Read without a fault: Safari, its visits and encounters, capsules, critters; what #1599, #1601, #1613 and #1623 had left unread, without the setup
  tour's own drawing (`TourStage`, `MotionShow`, `Confetti`); #1718, #1723, #1724; later changes of #1670, #1691, #1701, #1702, #1704, #1705, #1708.

## Round 6, 2026-12-31

The cost limits in the strict mode (`:bench:run -PsbuPlain`), which GitHub does not run: it counts every byte.

| What | Bytes before | Bytes now | Why |
| --- | --- | --- | --- |
| Fusion Box, each changed icon | 34,560 | 17,216 | The list of possible fusions made two lists for each of 69 recipes, also without a single shard |
| A soul found | 37,430 | under 36,000 | One text for each missing soul, joined afterwards |
| Tree timers on Galatea | 3,784 | under 3,600 | An iterator per tree with each reading of the name tags |

- With every shard owned the list of fusions takes 144 KB instead of 693 KB. Old and new code gave the same 253,507 fusions for 2,000 random boxes.
- Still 1 to 4% over in that mode only: Fusion Box, confirm fusion, attributes, starred mobs in the dragon fight, a Diana item in the hand
  (eight features together). The menu panels of the terminals and the forest tree are over by more; they belong to the visual overhaul.
- Read without a fault: all of #1729 (lost items, Autopet rules, stat caps, the possessed wolf); Three Weirdos, Tic-Tac-Toe, Blaze;
  Chronomatron, Ultrasequencer, Superpairs, Harp; the terminals' boards and answers, Simon Says' sequence and grid.
- Next: Water Board, Boulder, Ice Fill, Silverfish, Teleport Maze and Creeper Beams; Quiz; the anvil, Brewing Stand and Supercraft helpers.

## Round 7, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `items` `AnvilPlan` | With both items in, the card follows the game's own preview, and then said "Legion I added" in green while it replaced Ultimate Wise V. The same for conflicting enchantments and for books the item did not take | `AnvilPlanTest.previewStillWarnsOfWhatIsLost`, `previewNamesWhatTheBookDidNotAdd` |
| `dungeons` `IceFill` | "New route" while running along the line: positions come every 4 ticks, so a runner skips tiles, and that counted as leaving the route | `IceFillTest.runningOverSeveralTilesBetweenTwoReadsKeepsTheRoute`, `anotherWayAroundACornerIsNoticed` |

- Not seen live: whether the Anvil's preview carries all enchantments, and Ice Fill at speed.
- Read without a fault: #1734, and before their merge #1733 and #1736 (at 5e9e39be9); Water Board, Boulder, Silverfish, Teleport Maze, Creeper Beams, Quiz; Brewing Stand, both Supercraft helpers.

## Round 8, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `combat` `Vanquisher` | The outline and name jumped a whole block at a time behind a Vanquisher, because its place was rounded to a block | `VanquisherTest.theOutlineFollowsAMobWithinOneBlock` |
| `Alerts` and 34 features | What the player had set up or turned on by name (own timers, `/sbu remind`, price alerts, watched items, goals, "Small notice when all pests are gone") was one gray line in chat since small notices are off by default. With "Alerts as a small notice" on, a Golden Fish or Queen Ant showed less than with it off | `asked(icon, text, seconds)` in `Alerts`; `RemindersTest`, `TimersTest`, `PestFinderTest` with small notices off |
| `combat` `TrevorCard` | Inside the zone, with nothing measured yet and no time known, only a title stood there | no card without a row |
| `platform` `PartyLinkTest` | Nothing in the game. A late answer made the test fail on a busy machine | the test waits for the next try |

- A search over all features found no other mark on a mob that is rounded to blocks. Not seen live.
- Read without a fault: Golden Fish, bank interest, Dwarven dailies, Arachne, Sweep, quests in the world, farm start, Lootshare, Hotspots,
  Weather, Mineshaft marks, M7 dragons, Blood room, minion storage, own profit lists, Honeyhives, the lasso, Kuudra profit, experiment profit,
  Auctions, Park quests, pest profit, mining breakpoints, Slayer profit, Pest finder's route, Hoppity eggs, the commission route, rare Diana mobs' loot share; before their merge the code of #1738 (at 81d91edc0) and #1740 (at d3b290f26); #1742 after its merge.

## Round 9, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `everyday` `EventTimers` | An event reminder, which is off until the player turns it on, was one gray line in chat | `EverydayTest.moreReminderTimesPerEvent` |
| `everyday` `TimeTower`, `Weather`; `combat` `Bestiary`; `world` `RiftEffigies`; `fishing` `GoldenFish` | The same for a charge of the Time Tower, weather that starts soon or ends, kills left to a tier, an effigy that comes back and "no lava cast for": all off until set, then hardly to be seen | they call `Alerts.asked`; found by a search for `line` and `notice` beside settings that are off or 0 |
| `foraging` `HotfPerk`, `HotfCosts` | A perk of Tiers 4 to 8 showed no price for its next level, because only Forest Whispers were read. The Desert price is now shown and never set against Forest Whispers | `HotfCostsTest.desertWhispersAreShownButNeverCountedAsForestOnes`; the wording follows the guide, not seen live |

- Read without a fault: deployables, ordered routes, Tunnels gems, gem profit, farm guide, farming rate, tree timers, shard goals, the ready-to-fish
  check, trophy frogs, Enigma Souls, the room walk, the storage browser, auction comparison, Greenhouse layouts, event timers apart from the above;
  #1744, #1745 and #1748 after their merge.

## Round 10, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `garden` `PestProfit`, `CropFever`; `foraging` `GiftLoot`; `fishing` `TreasureTracker`; `everyday` `DiceLedger` | One absurd auction listing (the only Slug pet at 300M) counted as that much income | `PestProfitTest.oneAbsurdListingIsNoIncome`; all use `Prices.usualBin` now |
| `fishing` `TrophyInventory` | The same listing said "sell" for a trophy fish that is better filleted | `TrophyCollectionFeatureTest.oneAbsurdListingIsNoReasonToSell` |

- What a loot or a sale brings is `worthOf`, `valueOf` or `usualBin`; `lowestBin` is for what buying one costs today.
- Searched through the whole mod without a find: settings nobody reads, values that are read but never filled, one id with two types or two
  defaults, copies of an on/off setting with another default than its feature, triggers that are listened to but unknown.
- Read without a fault: #1740, #1746, #1750, #1751; Masks and Phoenix, area bosses, End Stone Protector, Crystal Nucleus, goblins, the chocolate shop, Bits,
  Frozen Treasure, sack watch, dragon profit.

## Round 11, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `combat` `EnderNodes`, `Trevor`; `fishing` `TreasureTracker`; `foraging` `TreeProgress`; `items` `SackChanges` | "Pause all trackers" did not hold them: nodes, treasure, pelts, trees and sack value went on counting, and with them the coins per hour | `EnderNodesTest.pausedTrackersCountNoNode`, `TreasureTrackerTest.aPauseHoldsTheGainsAndNotTheStreak`; the other three by reading |
| `everyday` `CollectionTiers` | The other way round: a collection and its goal stood still during a pause, so the amount was too low until its menu was opened again | `CollectionTiersTest.aPauseOfTheTrackersKeepsTheCollectionRight` |

- Read without a fault: contest rewards, Ghosts, Kuudra records, Nucleus profit, slayer rewards and best times, Goldor tasks, the Livid finder, rare
  Diana mobs, carries, the Minion helper, Hoppity rabbits, auction search, sea creature kinds, F7 tick timers, races; #1754 after its merge.

## Round 12, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `garden` `ContestWatch`, `PestProfit`; `mining` `Mineshafts`, `Forge`; `items` `BazaarWatch`, `ShoppingList` | A reminder the player had turned on by name (a contest, a chosen kind of mineshaft, a finished item still in the Forge, a filled Bazaar order, a target that is done) was one gray line in chat | `ContestCalendarTest`, `MineshaftsTest`, `BazaarWatchTest.whatWasTurnedOnShowsWithoutSmallNotices`; the others call `Alerts.asked` too |
| `fishing` `TreasureTracker`, `SeaCreatureFights`, `Volcano`, `FishingNotices`, `Hotspots`; `world` `RiftVermin`, `AreaGuide` | The same for a dry streak, a sea creature fight, the volcano, day and night, a new hotspot, the Vermin goal and the next step of a way asked for with `/sbu area` | `FishingNoticesTest`; the others by reading |

- Rounds 8 and 9 missed these because the call sits in a helper method, away from its setting. Every `line` and `notice` beside a setting that is off by
  default was looked at again.
- Read without a fault: Dwarven dailies, Kat, the clean-out list, NPC shop profit, essence, Earnings, slayer levels, faction quests, Tunnels gems, the
  Blood room, tree timers, auction comparison, the to-do list, lootshare range, pinned sack items, wood rates, the best crop.

## Round 13, 2026-12-31

| File | What the player saw | Proof |
| --- | --- | --- |
| `world` `DianaLoot`; `everyday` `FrozenTreasure`, `BeachBall`; `mining` `TreasureChests` | "Pause all trackers" did not hold them: burrows, coins, drops, treasure, treats, chests and powder went on counting, and so did their hours | `DianaLootTest.aPauseOfTheTrackersHoldsTheProfit`, `FrozenTreasureTest.aPauseHoldsTheFindsAndStillTellsThem`, `TreasureChestsTest.aPauseOfTheTrackersCountsNoChest`, `BeachBallTest.aPauseOfTheTrackersHoldsTheTreatsAndNotTheResult` |

- Marks, timers, news and best results go on during a pause. What counts per run (Kuudra, Nucleus, dragon fights, experiments) goes on as before; [everyday.md](../../everyday.md#pause-all-trackers-everydaytracker_pause) lists it.
- Read without a fault: Sweep, M7 dragons, island chests, "Waiting for you", my profit lists; #1757 to #1760 after their merge.

## Round 14, 2026-12-31

The faults of Marc's last play (alpha 48), looked for in the whole mod. None of the fixes is tried live.

- **The name tag of a dead mob counted as a new one.** The tag stays about a second after the body, under an id of its own. A Crimson
  miniboss that was just killed went back to "alive" and lost its respawn timer; a killed Inquisitor or other rare Diana mob could be announced as
  a second one nearby, offered for sharing and enter the kill times; the same for Vanquishers. New experimental `Mobs.leftOver(mob)`, used by all of them and by the slayer
  minibosses in place of their own copy. The new tests fail without it.
- **Wild profit per hour at the start.** Diana and Crop Fever multiplied the first drop by up to hundreds. They show the rate after 10 minutes, a
  player's own profit list after 1 minute (often steady farming).
- Read without a fault: PR 1763 and 1764, warp suggestions, Nukekubi heads, target health, Kuudra throws, lasso, Bazaar amounts, area minibosses,
  rare sea creatures, Barn timer, Queen Ant, goblins, Zealot marks.

## Round 15, 2027-01-01

Neither fix is tried live. Both have a test; the one for the minibosses was seen to fail without its fix.

- **A killed dungeon miniboss was announced again.** Its name tag stays about a second after the body under an id of its own, so "Shadow Assassin
  nearby" came a second time, with its sound if that is on. Dead starred mobs also stayed in the count, which held the "Last" hint back. `StarredMobs` now asks `Mobs.leftOver`.
- **A dead summon was called weak first.** Its tag shows 0 health for a moment, and the urgent warning "Tank Zombie 0%" could come right before
  "died". A summon at 0 is now gone.
- Read without a fault: #1767 and #1768, Diana burrows, room marks, Water Board, Safari, critter capsules, kits, damage upgrades, Diana gear, chat filter,
  Mining and Garden cards, Bits, chat alerts, wrong slayer quest, soul watch.

## Round 16, 2027-01-01

One kind of fault through the whole mod: every static method that turns a number into text was asked about round numbers. Nothing is tried live.

- **"1000k" for a million.** Slayer sums, Ghosts, Ashfang, Kuudra keys and quest needs, the F3 Guardians, net worth, sack changes, the experiment table, mining and
  corpse profit, Farming Fortune prices, Starlyn coupons and Motes wrote 999,999 as "1000k" (or 999,999,999 as "1000M"). Most use `ShortNumber` now.
  Mining sums know billions. `RoundNumbersTest` in `bench` asks every feature again, so a new form of its own cannot bring it back.
- Quest needs write "12.4k coins" like everything else, and "1 coin".
- Times at round numbers ("59.96 s", "24h ago") are as meant.
- Read without a fault: #1770 and #1772 (Forge advice with auction items).

## Round 17, 2027-01-01

One kind of fault through the whole mod: one and many. Nothing is tried live.

- **Game lines that say "1 minute".** All patterns with a counted word were listed. Those where the game can write one thing already take both forms: no fault.
- **Our own "1 kills".** About 30 cards and messages wrote the many form for one, most often in the last step of a countdown ("1 kills to tier 5", "1 hits", "1 pests!",
  "1 points to"). They use the new experimental `api.text.Plural` now. Left as they are: settings with a fixed high number, sums of coins, and "1/3 charges".
- Nothing else was merged since round 16.

## Round 18, 2027-01-01

Every item id in our code and tables compared with Hypixel's item list and the Bazaar (`python3 tools/recipes/check_ids.py`). Nothing is tried live.

- **Compost Bundle** is `ENCHANTED_COMPOST`, not `COMPOST_BUNDLE`: the next Garden plot was always priced as 160 Compost, never at the bundle's own price.
- **Attack Speed attribute** (Inferno Demonlord Shard) is `SHARD_BURNINGSOUL`: `/sbu damage` left the player's level out and knew no price for the next one.
- **Enchanted Hay Bale** is `ENCHANTED_HAY_BALE`; enchanted Sunflower, Moonflower and Wild Rose were missing: the wrong tool check did not count them as crops.
- **A Looting book from a Shiny Pig** was asked for under the old id, which has no offers.
- Read without a fault: what was merged since round 17 (1775 to 1778), dates around the new year, 4,398 settings (declared twice, without effect, needing a restart),
  lists whose order could change from one start of the game to the next, enchantments and shards in all other tables.

## Round 19, 2027-01-01

Our built-in numbers compared with what Hypixel publishes itself (items, skills, collections). Nothing is tried live.

- **Skill XP from minions:** about ten items had the XP of older recipes, Enchanted Cactus 12,800 for 5,120 the most used. The table comes from Hypixel's item list now,
  with 18 items more. Every compacted item there gives its material times our recipe, except Mithril, so the recipes are right too.
- **Divan's Powder Coating** was spelled "Divan Powder Coating": a coated drill was valued without it.
- **NPC shops under Diaz:** his perk Shopping Spree sells 6,400 of an item a day, but the ways to a material, crafts that pay and the skill cost planner
  always counted with 640. They ask `NpcStock.today` now.
- No fault: levels of all 12 skills, 1,222 collection steps, brewing XP, rarities of mutations, sea creatures of the Fishing levels, Warrior's 4% and 1%.
- Read without a fault: Greenhouse layouts for every mutation (1782), RNG meters besides slayers (1783).

## Round 20, 2027-01-01

What changes a number of ours, and more of Hypixel's item list compared. Nothing is tried live.

- **Drill modules (1791):** Missing upgrades called Starfall Seasoning or a Sunny Side omelette a gain for a drill that holds a Blue Cheese omelette or a Tungsten Regulator,
  because perk levels, Cold and fuel have no score. Such a drill gets no advice for its module now.
- **Enchantments an item is made with:** only the Stonk was known. An Advanced Gardening Hoe or Axe counted its own Replenish as an upgrade (about 560,000 coins for the book), and Spring Boots or a Dragon
  Shortbow showed a book without a price. The eight items come from Hypixel's list (`value_weights.tsv`).
- No fault: every mayor perk against what reads them (fees, minions, medals, Forge, slayers, score, pets, NPC stock); odd input after every command is already in `TypedCommandsTest`; tiers and storage of the minions.
- Left open: Hypixel's list names a Tier XII of the Pufferfish, Salmon, Sponge, Squid and Tropical Fish Minion. Neither the recipes nor the wikis know a way to get one, so ours end at XI.
- Read without a fault: net worth with upgrades (1788), Kat's materials and the Collections page (1794), Kuudra teammates (1796), the resource pack answer (1799).

## Round 21, 2027-01-01

What a currency is worth. Nothing is tried live.

- **Gold medals (#1808):** the Farming Fortune advice counted one as 16 tickets. The sums of the contests guide (PR 1809) were checked again with the Bazaar of 17:00 UTC: sold at once and after tax a Mechamind Chip brings
  812,000 coins, half an Overdrive Chip 778,000, 16 tickets 402,000. The guide's payback times follow from its own prices. Its Auction House prices rest on 30 minutes of sales and stay out of the mod.
  The advice takes the best of the three now. It cannot know whether Jeff's quest Gearing Up, which the chips need, is done.
- **The same fault elsewhere:** Brass already counts at the best purchase after fees everywhere. Accessories, recipes and shops show a currency as its own amount, never as free. No fault.
- Read without a fault: the page of all runs and island chests in net worth (1803), real sizes in the tour (1804), the address of the online service (1761), menus outside SkyBlock (1801), pet items on More damage (1807).

## Round 22, 2027-01-01

Every item name we write, compared with Hypixel's own list. Nothing is tried live.

- **Ore earnings (1812):** the game calls redstone "Redstone Dust" and "Enchanted Redstone Dust", and the compacted lapis "Enchanted Lapis Lazuli Block". Ours had other names, so what went straight
  into a sack under these names was not counted.
- Only the spelling: Do-not-eat-shroom and All-in Aloe in Greenhouse layouts, Zombie's Heart in the sample of the pickup log.
- No fault: about 400 more names beside an item id and 140 near matches. They are short names on purpose, minions, places, or spellings another table already translates (Coven Seal, Combo Maniac, Rune Sack).
- Read without a fault: the recording guide in plain words (1813).

## Round 23, 2027-01-01

How the mod writes times, in every card and message. Nothing is tried live.

- **Long times in seconds only:** about a dozen rows wrote seconds without an end, such as "No quest for 1800s" on the Maddox card or "Froze 1.3s · 3600s ago" on the Connection card. They now read
  "30m" and "1h ago", like every other time: slayer, Kuudra and Target card (Dies in), Kuudra building, pickaxe ability, Pickobulus, mineshaft portal, Spooky chest. Under a minute nothing changes.
- No fault: 338 methods that write a duration, asked one by one (no "1h 60m", no "1d 24h"); prices that are not known counted as free; the buy and the sell price of the Bazaar mixed up;
  product and shard ids the Bazaar does not know.
- 47 game texts that Marc's recordings prove left the list of unproven texts. Rows that ask for a special form of a proven text stay.
- Read without a fault: 1814, 1816, 1819, 1821, 1823, 1826.

## Round 24, 2027-01-02

What the mod remembers as locked, and when it forgets it. Nothing is tried live.

- **A craft stayed hidden after its unlock:** a recipe page seen with "Recipe not unlocked!" kept the craft out of every list until that same page was opened again. Now the Slayer level or collection tier
  it was waiting for opens it. A page that was locked although the needs were met stays locked: it knows better than our table.
- **Collection level-ups in chat were not read:** after "COLLECTION LEVEL UP Ice IX➜X" all crafts still said what they need until the Collections menu was opened. Now the tier counts at once.
- **Taming level-ups too:** the Exp Sharing card used the level of the last look at Your Skills.
- No fault: the other features that read skill levels (they also read the tab list, or need the XP of the menu). The Heart of the Mountain tier after a tier-up still waits for the menu: no recording shows its chat line.
- Read without another fault: 1827, 1831, 1832, 1835.

## Round 25, 2027-01-02

What stops working when the player switches another feature off. Nothing is tried live.

- **Craft cost kept a craft locked after the unlock** when the Shopping list was off: only the list compared a seen page with new levels. The page itself now remembers that it waits for a level or tier,
  and every list checks that for itself. It also holds for a level reached while the list was off.
- **Trophy fish quests of the Crimson Isle did not count** with the Fishing tracker off. The quest card now reads the catch from chat itself.
- All values that one feature publishes and another one reads were listed by script, about 350 pairs. No feature that is off by default is needed by one that is on. Left as it is: the rope from the sacks
  needs Glacite cold (documented), and a list whose every reader is off stops ([rules](../2026-12-27/r23-switched-off.md#left-as-it-is)).
- Left open: Sludge crowds (off by default) hides Sludges during a Sludge Slayer commission when Commissions is off too.
- Read without another fault: 1838, 1841.

## Round 26, 2027-01-02

Numbers that say "this session" but started over with every island change, which starts each feature again. Nothing is tried live.

- **A dozen counts began at zero after every warp:** Ragnarok and Fire Freeze casts, lines hidden and moved by the chat filter, Discord messages, names masked by streamer mode, game questions, wrong farming tools, floor drops,
  plants, stopped Huntraps, Metal Detector chests, Volt strikes and the time on the precision spot. They now run until the game closes.
- **Names that promised the wrong time:** a rare dungeon reward said "2nd today" and the Volt card "Strikes today", both counted the session. Six values in the widget editor said "this session" and count something else (rare catches in
  all, capsules of this tool, tokens of this game and others).
- **Old numbers on screen:** runs this session stayed from the last profile until the next run, and Throwing Axe throws stayed after `/sbu tracker reset`.
- `AfterEveryTest` now checks after every feature test that no value named "this session" in `names.tsv` is smaller after a warp.
- **The memory limit measured next to nothing:** `LongSessionTest` ran after other tests that had loaded the same lists, and saw 3 MB. Run first, the mod keeps 30 MB, 7 more than on 2026-12-25. Nothing grows during play; about 200 pull
  requests of new features and lists came in between, and no single one stands out. The test now always runs first, with a limit of 32 MB instead of 26.
- Left as it is: session XP is empty after a warp until the first XP, since it belongs to the skill trained last.
- Real days were looked at too (midnight New York, UTC or the SkyBlock day): every feature follows its guide. Read without a fault: 1844.

## Game test

It downloaded live prices, so a changed price could turn every pull request red, and did. Now nothing is downloaded there
([testing.md](../../testing.md#the-game-test)).

## Round 27, 2027-01-02

What stays on screen when a player walks away, and what is missing when a feature is switched on while playing. Nothing is tried live.

- PR 1846, 1847 (guides) and the open PR 1849 (Ender pieces at the Draconic Altar, head b74f51d64) read, no fault.
- **Cards that said nothing:** "Garden shops", once added, stood on every island as a title with nothing under it until a shop was opened. Diana's "Burrows" did the same while the
  ritual is on and nothing is found, for players whose burrow marks show no names. "Pinned items" said "0 coins" before any sack was read. `AfterEveryTest` now draws every card after
  each feature test and stops on a title alone.
- Every feature test was played again and then left for the Hub, the private island, the Crimson Isle and a lobby, with every card on: no card of the old place stays.
- Every feature switched off and on without a warp, and 192 values compared: what does not come back is memory that switching off ends on purpose, comes back with the next
  line of the sidebar or tab list, or was missing only because the test names no profile.

## Round 28, 2027-01-02

Every sentence the mod says and every card it draws in all feature tests was written to a list and read as a player would: about 1,500 messages and 2,300 cards. Nothing is tried live.

- **Cards far too wide:** nothing keeps a card on the screen, its widest row decides. The fishing areas card put the count of every rare creature into one row, 609 of 960 wide; the fishing
  tracker (Top earners), the sea creature card (Caught by area), Sweep and the details of the Diana odds did the same. Lists now go on in the next line (new experimental `Ui.rowLines`), and
  `AfterEveryTest` stops on a card wider than 400. The widest left is about 390 (`world.diana_mobs`).
- **Wrong or odd words:** "Radiant out of range left", "1 per 1 catches", "1 kinds", "1 spots learned", "after 1 attempts", "341m left" for bait, "All ready in 0m" with every hive ready, "Prices 0m old",
  "in ~0s–5m" for a boss that can come any moment, "+0" for an experiment whose reward has no price, "1250 essence" and "3980 XP" without a comma, a plain hyphen before the farming angles, and
  spaces that center a line in the game's chat on the chat filter's card. Sky Mall cut its text off in the middle of "Golden and Diamond Goblins".
- The mod named three commands for the same tab menu; it is `/tab` everywhere now.
- Left as it is: raw ids such as `MAGMA_CORE` in the lists come from tests without the item list; "0s–30s" for the Broodmother; the alert text for a bite is cut at 24 characters by design.
