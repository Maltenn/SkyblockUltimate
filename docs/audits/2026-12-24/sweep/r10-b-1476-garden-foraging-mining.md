# Sweep round 10, part b: PR 1476 in garden, foraging and mining (2026-12-25)

Scope: `git diff 0fd2f1279^1 0fd2f1279 -- features/garden features/foraging features/mining`. Read from the code and the
tests, not in the game. Each fix has a test that failed before.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `HuntLoot` | with a hunting tool in hand, putting an inventory into the sacks counted all of it as loot, and what had been picked up twice; selling loot out of the sacks took its coins off the session again | a sack message counts for nothing while a menu is open or was within its seconds plus five, as in the fishing profit |
| `ShardTracker` | after `/sbu tracker reset`, hunting loot without a shard stayed in the values until the next gain | follows `Tracker.onReset` |
| `VisitorClock`, `Visitors` | once a visitor was due behind a full queue, making room lets him in at once. If the tab list never showed the free place, "Waiting for room" stayed and the next one was never announced | a new name in a queue that stayed full starts the wait again |

## Checked, nothing to fix

| Where | Why it holds |
| --- | --- |
| `HotmCost`, `PerkGoals`, `Hotf` | cached panels and hover cards follow every plan, balance, goal and level setting |
| `BestCrop`, `CropCoins`, `IncomeReadings` | the split is used only with the price source it was saved at; no price at all falls back to the order by tier |
| `ComposterAway`, `ComposterCost`, `ComposterQuote` | only the own Garden is read; the line comes once and only if it ran when last looked at; one click sends one command |
| `FarmTime` | recipe keys match the bundled recipes, also cocoa; the depth is limited |
| `ContestEnd`, `ContestMedals`, `ContestBook.Best`, `CowMilestone` | kept per profile over a warp, told once, no old news |
| `PestProfit`, `GemProfit`, `WoodRate`, `Powder`, `Commissions` | what is counted stops with the pause; nothing earlier is lost |
| `VacuumTracker`, `PlotBorders`, `PestFinder`, `FarmingTool`, `DnaAnalyzer` | new lines, colours and marks follow their own settings; pests stay hidden by walls |
| `RoundLead`, `FloorDropTour`, `SafariSearch`, `Critters`, `Honeyhives` | the skip key moves on once, also with one place left, and does nothing while another guide leads |
| `SafariHelper` signs, `FusionCard`, `FusionPlan`, `BeaconTuner`, `AttributeCard` | reset with the visit; signs are fixed places, not creatures |
| `ZoneNames`, `ZoneMap`, `AreaWalls`, `Cold`, `MetalDetector`, `TreasureChests` | drawn again on a new map version; the rope is only offered |

## Open

- **Pausing trackers does not stop the shard tracker**, which now shows hunting coins per hour. The list in
  `docs/everyday.md` names it neither way. It needs a decision: the shards also feed the critter, Safari and Diana lists,
  which must go on, so the counts cannot simply be switched to `Tracker.count`.
- `/gfs` with a hunting tool in hand and any menu opened before the sack message leaves the fetched items counted as loot.
- `PestProfit`: a drop booked with an estimate before a pause and priced exactly during it keeps the estimate in the
  totals. The difference is small and rare.
- Not checked live: the Safari entrances, the Farming Toolkit title, the names of the Moonglade Beacon buttons, and
  whether the visitor clock runs on while the player is away.

## Not covered

The game itself, the changed settings words, the changed lines in classes where only the mark category or the order of the
settings changed (looked at, not read whole), and the code in `api`, `core` and `platform` behind these features.
