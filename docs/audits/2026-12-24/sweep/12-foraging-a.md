# Sweep 12: foraging, classes A to H

Attributes, Throwing Axe helpers, Beacon, Hunting Box, capsules, clean trees, contests, coupons, critters, Desert Temple, Floor Drops,
Frog Mask, fusion, Tree Gift loot, honeyhives, Heart of the Forest and the Huntrap guard. Read as an evening of play. The game was not started.

## Fixed

| Fault | Fix | Test (failed on the old code) |
| --- | --- | --- |
| A Hunting Box, Attribute Menu or Fusion Machine opened in the first seconds after a warp stayed without panel, marks and saved reading: the profile was not known yet, and the menu was not looked at again. | The menu waits for the profile and is read then, unless it was closed or the profile changes. | `HuntingBoxTest.aBoxOpenedBeforeTheProfileIsKnownIsRead`, `AttributesTest.aMenuOpenedBeforeTheProfileIsKnownIsRead`, `FusionTest.aMachineOpenedBeforeTheProfileIsKnownIsRead` |
| Shards sent to the Hunting Box did not count as owned in Attributes and Fusion until the next warp or box read, so "to buy", "ready" and repeats were wrong. The docs promise that they count. | Both read the saved box again when the number of sent shards changes. | `shardsSentAfterTheBoxWasReadCount` in `AttributesTest` and `FusionTest` |
| Honeyhives kept a "refill 20% faster" perk from the last session, although it changes every SkyBlock day (20 minutes). Hives looted after logging in were called ready 12 minutes early, and the learned refill time was wrong too. | A perk last heard on an earlier SkyBlock day no longer counts, as Lottery already does it. | `HoneyhivesTest.yesterdaysPerkDoesNotSpeedUpTodaysHives` |

## Read without a fault

All other classes from A to H: axe flight, sight and throws, beacon board, timing and pitch, capsule aim, filter and helper, clean trees,
contests, coupons, critters with places and lead, Desert Temple, Floor Drops and tour, Frog Mask, fusion sounds, Tree Gift loot, Heart of
the Forest with costs and learning, Huntrap guard. Coupons and capsules lose their inventory count when the profile arrives, but the platform
sends the inventory again right then.

## Only live Hypixel can settle

- **Syphon order:** if the Hunting Box repaints before the "+1 ... Attribute" line comes, Attributes takes the shard off twice until the box
  is read again. Check: syphon one shard in the box, then compare "in box" in `/am` with the real count.
- **Beekeeper on joining:** check whether a "New buff" line comes when you join, or only when the day changes. Without one the perk counts as
  unknown until the next day begins, so a timer can be up to 12 minutes too long.
- **Masterful capsules:** throw one and record the line. The mod knows only "You threw a Critter Capsule at the ...".
