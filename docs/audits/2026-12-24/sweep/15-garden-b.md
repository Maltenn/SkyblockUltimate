# Sweep 15: Garden, classes I to Z

Every fix has a test that failed on the old code. Nothing was checked on the live server.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| **Medium.** `garden.pest_warp`: the first profile id after landing threw away the tab list and the "While you were offline" spawn line read before it. With eight pests the Pests widget does not change again (live recording 2026-12-14: tab list at tick 18122, id at 18170, no change for the rest of the visit), so the warp key had no plot all visit | Only a change from a known profile starts over | `PestWarpTest.theFirstProfileIdKeepsWhatCameBeforeIt` |
| **Medium.** `garden.plots` and `garden.pest_finder`: walking on another player's Garden taught that player's plot names to your own plots. Plot borders saved them to your profile, and the pest warp key and plot map would send them. SkyHanni (`DiscordStatus.kt`) reads the plot in the sidebar of a visited Garden | No names are learned while the sidebar title says GUEST | `PlotBordersTest.aVisitedGardenDoesNotRenameTheOwnPlots`, `PestWarpTest.anotherPlayersPlotNamesAreNotLearned` |
| **Low.** `garden.sprays`: on a visited Garden the card showed your own spray for the plot of the same name, and a tab list without a spray would have deleted your timer | A visited plot has no spray of yours | `SpraysTest.ownSpraysAreNotShownOnAVisitedGarden` |
| **Low.** `garden.sprays`: when the tab list was a little late with the last second, "Spray ended" (and "Repellent ended") came twice, with two pings | Within three seconds of the end, a tab list reading of three seconds or less starts nothing new | `SpraysTest.aLateTabReadingOfTheLastSecondIsNoSecondEnd` |
| **Low.** `garden.pests`: emptying one of two full traps, or baiting one of two, sent the alert again for the other | Only a trap that was not on the list is news | `GardenWarpTest.emptyingOneOfTwoTrapsIsNoNews` |
| **Low.** `garden.visitor_log`: with a full queue the first profile id emptied the list of waiting visitors. One that left was not counted, and "Not accepted" in the logbook counted the waiting ones | The queue stays, the saved history is read again | `GardenWarpTest.visitorLogKeepsTheFullQueueReadBeforeTheProfile` |

`PestWarpTest.contextChanges` now sends a first id before the second one. It used the first id of the session as "another profile".

## Read without a fault

Pest profit and its ledger (SkyHanni's special cases: books without a message, Overclocker, Field Mouse), trap bait, plot costs, prices
and sheet, plot map, plot shapes, trail solver, visitor offers, values, quotes, marks, shopping list, logbook pages, vacuum, tool level, tool
check, rare crops, Mantid, mouse lock, steady crops, Phantomleaf, Look card, shops, Rancher sign, income readings.

## Left as it is

- A visitor who returns in the same visit with the same rare reward gives no second alert, but does after a warp. The guide and a test
  want the first. Whether a new visit should count again is a decision.
- After a profile id arrives, the pest finder fires `garden.pest_plot_infested` once more for each plot. Only own rules can notice.

## Only live Hypixel can settle

- **Visited Garden:** visit a friend's Garden, open the tab list. Are Pests, Visitors or Composter there? If so, `garden.pests`,
  `garden.visitors` and the shopping list would read the friend's.
- **Guest title:** does the sidebar title end in GUEST from the first moment of the visit?
- **Spray end:** stand in a sprayed plot for its last ten seconds with `/sbu record` on. Does the tab list show `(0s)`, and how late is it?
- **Two full traps:** empty one. Does the Full Traps line drop only that number?
