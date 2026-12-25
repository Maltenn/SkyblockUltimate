# Sweep, round 2, 09: what reports 08 to 27 left open

Every "found, not fixed" item of those reports was tried with a test or followed through the code. The fixes of
round one in the same areas were then read again for new faults: none found. Each test below was seen to fail on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| **Medium.** Warp suggestions: a warp that is locked on one profile was locked on all of them, so a second profile got no suggestion for a warp it owns, or one for a warp it lacks | Locks are kept per profile, landings stay shared. Locks saved by an older version count until a profile has its own list. The burrow route and `/sbu area` read the same locks | `WarpSuggestTest.whatIsLockedOnOneProfileIsNotLockedOnTheOther`, `.aLockSavedByAnOlderVersionMovesToTheProfile` |
| **Medium.** Barn clues: fetching the Hungry Hiker's food on another island, or any warp, forgot the request and the treasure clue | Both stay with the profile that heard them until they expire, and come back quietly | `BarnCluesTest.aTripForTheFoodKeepsBothUntilTheyExpire` |
| **Medium.** To-do list: a task ticked in the main lobby lost its tick on joining SkyBlock | Lobby ticks are added to the first profile that is joined, once | `TodosTest.ticksFromTheLobbyBelongToTheProfileThatIsJoined` |
| **Medium.** Bazaar orders: chat shortens large prices ("202k each"), which matched no order at 201,812.4, so a claimed order stayed on the card until the menu was opened | A shortened number matches within its last digit, the closest order first | `OrderBookTest.shortenedNumbersInChatStillFindTheOrder` |
| **Medium.** Wood rates: logs taken out of a chest while holding an axe counted as chopped | The first inventory reading after a menu is a new baseline | `WoodRateTest.logsTakenOutOfAMenuAreNotChopped` |
| **Low.** Supercraft max: the first profile line after a warp threw the inventory away, so no maximum showed until an item moved | Only a real profile switch does | `SupercraftMaxTest.profileLineAfterAWarpKeepsWhatIsCarried` |
| **Low.** Hoppity Hitman: a Chocolate Factory opened before the profile id arrived lost the saved slot costs | The saved costs are joined to the new reading when the slots are the same | `HoppityRabbitsTest.aFactoryOpenedBeforeTheProfileIdKeepsTheSlotCosts` |
| **Low.** Pest finder: the profile id, which comes after the tab list, reset the finder, and rules on "plot infested" ran twice for each plot | The same profile resets nothing | `PestFinderTest.anIdAfterTheTabListTellsNoPlotTwice` |
| **Low.** Fishing: "You caught an a Shinyfish Shard!" (SkyHanni, `AttributeShardsData.kt`) was read as "a Shinyfish Shard", which has no price | A second article is skipped | `FishingPatternsTest.theGameWritesTwoArticlesBeforeSomeShards` |
| **Low.** Sidebar: the title `SKYBLOCK ☀` (SkyHanni, `HypixelData.kt`) is a Stranded profile, we read no mode | It reads as Stranded, like the ☀ line did | `SidebarParserTest.liveCurrenciesAndIronmanTitle` |

**One old test changed its mind.** `BarnCluesTest.travelSwitchesAndDisable` asserted that travel forgets the clue, and
the docs said so. Round one listed it as a fault: the food often lies on another island. Test and docs now say the
clue stays. Its other checks are untouched.

## No fault, or not ours to change

- Recipe book after a recipe reload: no path in the mod reloads recipes, so it cannot happen.
- Diana sharing, coordinates typed by hand: needs a line without the player's own name. Not reproduced.
- Accessories, a lower tier beside its upgrade: no rule tells a wanted duplicate from a forgotten one.
- Quiver at first install, auctions of another player, McGrubber and the Safari checklist work as documented or as SkyHanni does.
- Decisions, not faults: a mining event known by name but not by start time after a warp, crystals kept on a Nucleus
  run, two equal Bazaar orders, the first lap of an ordered route, Composter profit and coins per Bit on Ironman.

## Left open

- Greenhouse and Harvest Feast save a menu that is read before the profile id to the last profile. It needs a menu
  opened within the second after joining another profile. That order is the task of round 2, 01.
- The Pest finder starts a new plot layout at the very first profile id after the game starts: an older test wants it.

## Read without a fault

The round-one fixes in everyday, fishing, foraging, garden, mining, world, items and domain, against their commits.
Not read again: the fixes in core, platform and performance.

## Only live Hypixel can settle

- Wood rates: take a stack of logs from a chest while holding an axe. The Wood card must not move.
- Bazaar: claim an order worth more than a million coins and send the chat line. The order should leave the card at once.
- Stranded: record the sidebar title on a Stranded profile.
