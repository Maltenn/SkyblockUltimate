# Feature round 2

- **Feature round 2 (2026-12-30, #1709 to #1711), what no other mod answers:** next candidates in [feature-candidates.md](../research/feature-candidates.md).
  What pays you best: `/sbu earned` ranks activities by the player's own coins an hour, with a goal in hours ([how](../everyday.md#what-pays-you-best)). `Tracker.activeTime` is no clock for a rate where gains lie more than
  3 minutes apart: use `PayClock`. A new money counter goes into `Earnings.SOURCES` and `PayActivity`, or into `Earnings.ASIDE` with the reason; `PayTest` checks it.
  Minion planner: `/sbu minions` ([how](../prices.md#minion-planner-sbu-minions)). What a minion makes comes only from `MinionYield` and `minion_facts.tsv` (`tools/recipes/build_minion_facts.py`, a source per row); the Minecraft Wiki (CC BY-NC-SA) is no source for data we ship: NEU, Hypixel, a Minecraft rule or one named Fandom fact, else an `unknown` row, same for dyes.
  Clean out: `/sbu clean` gives everything owned one verdict with its reason ([how](../prices.md#clean-out-itemsclean_out)). `CleanRules` holds the order, a doubt goes to "Your call" and never into the total, a new reason to keep goes into `CleanReserved`. Each item has its own played days (`CleanDays`): whatever is unclear makes it younger.
  Buying on the Auction House costs `CraftCost.typical` (three-day median), selling brings `CraftCost.usual`, never the raw `lowestBin`. What the Museum misses comes from `MuseumReading`.
  A feature that joins `SackCounts.READING` or `EquipmentReading.READING` is also named in the reader lists of `CraftStepsTest`, `NpcShopProfitTest`, `SlotMarksGameTest` and `EquipmentTest`. `-PsbuCritique` with `-PsbuPages=dyes,earned` takes only those pages.
