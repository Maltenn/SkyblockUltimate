# Sweep, round 2, 02: what goes silent when another feature is switched off

A script listed every value, event and tracker with who writes it and who reads it: 464 links between features.
Where the only writer had a switch, the question was what the player loses. Each new test failed on the old code.

The fix is the same everywhere. `SharedReading` (`api.feature`) holds a reading that has no switch. Every feature that
needs its values joins when it starts, it runs once for all of them, and it moves on when that one goes off.

| Fault | Fix | Test |
| --- | --- | --- |
| High. Slayer card off: some 15 other slayer features never learned of the quest (minibosses, Blaze daggers, laser countdown, wrong quest warning, profit, level). | `SlayerSidebar` | `SlayerTrackerOffTest`, `RevenantTest.demandAndDisable` |
| High. Fishing panel off: rare sea creatures, fights, loot share range, barn timer, records, treasure, areas and clutter never noticed that you fish. | `FishingActivity` | `FishingPanelOffTest` |
| High. Dungeon score card off: no floor and no run time for the Next card, map, roles, Blood room, Discord status, key contexts and to-do templates. | `DungeonClock` | `ScoreCardOffTest.theFloorAndTheRunTimeAreStillThere` |
| Medium. Pest tracker, Garden visitors or Jacob's contest off: the pest finder, pest warp, plot map, visitor marks, bait and spray advice got nothing from the tab list. | `GardenReadings`. The Garden panel still leaves out the rows of a feature that is off. | `WidgetsOffTest` |
| Medium. Mayor panel off: slayer quests at full price, minion estimates without Turbo Minions, no carnival helper, no Jerry marks, no Diana lobby alert. | `MayorPerks` | `PanelsOffTest.theActivePerksAreKnown`, `CarnivalTest` |
| Medium. Pet panel off: Diana, farming fortune, Guardian check, fishing mute and pet profit did not know your pet. | `PetReadings`. The max level line stays with the panel. | `PanelsOffTest.thePetIsKnownWithoutTheMaxLevelLine` |
| Medium. Heart of the Mountain marks off: the block breaking card said "Open /hotm once" for good, and the cost planner was empty. | `HotmReading` | `HotmKeptTest.thePlansStayWhenThePageMarksAreOff` |
| Medium. Run statistics off: no end of a run, so the Croesus count, the arrow check after a run and run to-dos stopped. | `DungeonClock` says it while the statistics are off | `ScoreCardOffTest.aRunEndsOnceWithTheStatisticsOnOrOff` |

Some older tests wrote these values by hand. They now feed the sidebar, tab list, bobber or election instead. The fishing
clutter test now expects the filter to last between two casts without the panel, as it does with it.

Limits: a value stays as long as one feature that joined is on. The perks need one of mayor panel, event timers, carnival
or Jerry marks; the pet needs the pet panel or the profile viewer; the mountain needs its marks, the cost planner or the
mining weight. When the feature that carries a reading goes off, its values are away for one tick.

## Read without a fault

Links with a fallback or a visible hint: Griffin check, Hidden Jerry, EZPZ in the dungeon score, Exp Sharing, starred
mobs, dungeon splits, Guardians, Terracotta, tick timers, Kuudra build, Goblins, Diana Magic Find ("Rare drops is off").

## Found, not fixed

- Kuudra supplies off: no run phase, so the health card shows `Phase -`, the "Kuudra close" alert stays silent and a
  daily Kuudra quest is ready only when the Crimson Isle tab list says so. The docs name this link and two tests hold it: it stays.
- Low. Fishing panel off: a trophy fish quest is ready only when the tab list says so, and area profit is missing.
- Low. Mining events off: no Mithril Gourmand rows in the Dwarven dailies.
- Low. Shard tracker off: critters and Diana loot miss shards. Loot share range off: rare drop and Diana lines do not say
  "shared". Kuudra splits off: no Kuudra records.

## Only live Hypixel can settle

| Question | Check |
| --- | --- |
| Whether the quest is known at once after a warp without the slayer card | `combat.slayer` off, start a quest, warp to another island: the miniboss marks still show. |
| Whether the floor is there from the first second without the score card | `dungeons.score` off, start a run: Discord status and the Next card name the floor. |
| Whether a cast alone wakes the fishing helpers | `fishing.tracker` off, cast once: another player's rare sea creature is marked. |
| Whether borrowed Jerry perks are read without the panel | In a Jerry term, `everyday.mayor` off, open the calendar: `/sbu values` shows that mayor's perks as active. |
