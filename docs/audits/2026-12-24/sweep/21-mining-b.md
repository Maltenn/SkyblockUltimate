# Sweep 21, mining, classes H to Z

Read: every class in `features/mining` whose name starts with H to Z. Helpers with other names only where a fix needed them.

| Fault | Fix | Test (failed before the fix) |
| --- | --- | --- |
| Mining weight counted powder twice after a Heart of the Mountain reset, and kept the wrong score. The refunded powder was added to the amount still remembered as spent (`mining.weight`) | A reset forgets the spent amount until the menu shows it again | `MiningWeightReplayTest.aHeartResetDoesNotDoubleThePowder`, `WeightInputsTest.aResetMovesPowderWithoutCountingItTwice` |
| Powder given back by a reset counted as mined: millions in the session, the hourly rate and the saved total (`mining.powder`) | Gains in the ten seconds after the reset line do not count | `MiningTest.powderGivenBackByAResetIsNoGain` |
| "Pity 90%" stayed silent for a whole round when the last mineshaft was found without the mod seeing it (`mining.mineshaft`) | Lower progress arms the steps again | `MineshaftsTest.aSpawnTheModDidNotSeeArmsTheStepsAgain` |

A score or powder total that a reset already spoiled is not repaired.

## Read without a fault

- **Trackers across warps:** they keep the last profile, so pity, King, Star Cult and Sky Mall reminders do not repeat when the profile id comes late.
- **Heart of the Mountain:** Hotm, HotmCost, HotmCosts, HotmPerk, PerkGoals, SpreadMap, PrecisionTarget
- **Crystal Hollows:** Hollows*, Metal*, Nucleus*, Scatha*, Worm*, TreasureChests, WishingCompass, Vein*, Zone*
- **Dwarven Mines and Tunnels:** MiningDailies, KingRotation, Monolith*, Muncher*, Puzzler*, Shaft*, MineshaftMarks, Tunnel*, Scrap*
- **The rest:** MiningEvents, MiningHud, MiningQuiet, MiningTab, PickaxeAbility, Pickobulus*, Pristine sizes, SkyMall*, routes and weight tables

## Seen, not changed

- A mining event is forgotten on every warp, so the event row and the Don Expresso row stay away until the next start line. The tab line `Mining Event: ...` could bring the name back, but not when it began. That is a choice for the feature, not a plain bug.

## Only live Hypixel can settle

- Reset the Heart in the Dwarven Mines with the Powders widget on: does the refund reach the tab list within ten seconds of the chat line?
- Do the same with only the first Heart page opened afterwards: does the mining weight stay as it was?
