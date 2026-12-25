# Sweep 08: Everyday, classes A to F

Every test below was seen to fail on the old code and passes now. All 1,248 tests of `features/everyday` pass.
The first three rest on the order in which the game shows things after a warp: sidebar, tab list, then the profile lines in chat.

| Fault | Fix | Test |
| --- | --- | --- |
| **Active Effects lost saved timers.** When the tab footer, a widget or a potion message was read before the profile id, the saved God Potion and mixin timers were never loaded, and the short new list was saved over them. | The saved timers load first, then what was read early is applied to them. | `ActiveEffectsTest.savedTimersSurviveATabReadBeforeTheProfileId` |
| **Active Effects repeated a warning.** An effect about to end was announced again after a warp when its tab line came before the profile id. | No warning until the profile is known. | `ActiveEffectsTest.anEffectAnnouncedBeforeAWarpIsNotAnnouncedAgain` |
| **Coin tracker dropped the first purse change after every warp**, for example a large sale. | Only a real profile switch skips a change. | `EverydayTest.coinTrackerCountsTheFirstSaleAfterAWarp` |
| **Bits dropped the first gain after every warp:** no line, not in the session, and the pool stayed too high. | The sidebar balance is kept when the id only confirms the profile. | `BitsStatusTest.firstGainAfterAWarpCountsWhenTheProfileIsNamedLate` |
| **"Auction expired" came again** when Manage Auctions was opened more than ten minutes later with the item unclaimed. | An expired auction is remembered for a day after it was last seen. | `AuctionsTest.anUnclaimedExpiredAuctionIsNamedOnceNotAtEveryVisit` |
| **Calculator wrote a price one coin off on signs:** 4.35 * 100 gave 434. | A result within binary rounding of a whole number counts as that number. | `CalcFormatTest.signIsNotOneOffFromBinaryFractions` |

## Read without a fault

Ability cooldowns, alias, Alpha notice, away, beacon, bestiary block, cakes, camera views, Carnival with the fruit solver,
chat alerts, bridge, channel, compact, confirm, filters, format, Markdown, motion, peek and repeats, chumcap, collection log,
connection, custom profit, dice ledger, distance enchantments, Enchanted Clock, event timers, extra stats, Fame Rank table,
Fire Sales, Frozen Treasure, Fruit Bowl and full inventory.

## Not fixed

- Opening another player's expired auction also prints "Auction expired". The menu text we have does not say whose it is.

## Only live Hypixel can settle

- Active Effects: drink a God Potion, warp three times, then check that `/effects` and the card still agree.
- Coin tracker and Bits: warp, sell or earn at once, and check that the first change is counted.
- Coin tracker: right after a warp, check that the sidebar never shows a purse of 0 first. That would count the whole purse as income.
