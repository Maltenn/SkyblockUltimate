# Round 4, b: the new features of PR 1428 (garden, mining, items, dungeons)

Every test below was seen failing on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| Medium. Farming rate off: the milestone goal and its warning never spoke, and Sowdust per hour and its time left stayed empty. Both have their own switch and nothing said they need the other | The crop, its rate and its milestones are a `SharedReading` (`GardenReadings.FARMING`). The Garden card still leaves out the rate, profit and tier rows. `garden.sowdust` now rests on another player's Garden, because the reading saves milestones from the tab list | `WidgetsOffTest.theMilestoneGoalAndSowdustNeedNoFarmingRate` |
| Medium. `mining.forge_warp` was `forge` in a Glacite Mineshaft: a press for the Forge would end the visit, and there is no way back in | Empty there, and the notice names no command. The notice still comes | `CommissionCallsTest.theWarpKeyDoesNotLeaveAMineshaft` |
| Low. Commission tracker off: the call key never named Queen Mismyla | `CommissionTab`, a `SharedReading` for the number of finished commissions | `CommissionCallsTest.theCallKeyNeedsNoCommissionTracker` |

Three older tests publish the crop by hand with Farming rate off. They now switch off the two other readers too; no assertion changed.

## Read without a fault

- Garden: Anita plan (no price on Ironman), contest calendar, schedule and watch (one reminder for both), Zorro's Cape, pest clock and cooldown,
  season perk, Sowdust meter, visitors, Garden card.
- Mining: bonus day (midnight in New York, saved per profile), call patterns, Commissions menu, daily commissions, Forge alerts and reminder.
- Main code of the two test commits: Water Board hints, accessories counted once, auction search, Museum prices, farming weight, collection log,
  HUD editor, item looks, waypoint marks, time names, Rift effigies.
- Combat and foraging have only new tests in that pull request.

## Found, not fixed

- Forge timers off: the call key does not name Fred for a finished item. The saved slots belong to that feature.
- Contest medals get no pace when Farming rate, milestone goal and Sowdust are all off. That feature also runs on a visited Garden, where the
  farming reading must not.
- Low. A filter first seen in the inventory in the seconds before the profile id is learned only at the next inventory change.

## Only live Hypixel can settle

| Question | Check |
| --- | --- |
| Does `/warp forge` work from the Rift, and does it end the visit? | In the Rift with a Forge item ready, press the key bound to `warp {mining.forge_warp}`. If it leaves, the value should be empty there too. |
| Does the rate still count on your own Garden from the first second? | Farming rate off, milestone goal set, warp home and farm: the details show "To goal" within a few seconds. |
