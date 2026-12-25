# Round 8, part D: PR 1456 in `features/` and `bench/`

Old and new code compared line by line. **No fault found, so no code changed.**

## Checked, nothing to fix

| Where | What could have gone wrong | Why it holds |
| --- | --- | --- |
| `CollectionBook` | the saved text of the two long parts goes stale, or old saves break | every change to a slot or a discovery clears its part; loading is unchanged; a missing island name was already refused when loading |
| `CollectionLog`, `CollectionView`, `CollectionCatalog` | partial view after a kill or drop differs from a full one, or belongs to the profile before | a slot belongs to one source; both callers stop between profiles, and a new profile builds the whole view; edits by command still build it whole |
| `ProfileViewer`, `ProfileCapture`, `ProfileBook` | readings held back are lost or land in the next profile | they are put in the book before a profile change, a save, stopping and opening the screen; whatever is held back also has a save planned |
| `ProfileSheetCodec`, `FetchurDay` | the same text read for another profile | a sheet's text holds its key; a Fetchur day follows from its text alone; the values are immutable |
| `CakeBook`, `FarmStartBook`, `FrogBook`, `SetBook` | labels or counts differ | same label names and order; the shared empty frog row is never written |
| `EggSpots`, `SoulBook`, `SoulCatalog`, `LandingBook`, `GuideBook` | bundled places merged differently, stale counts | an empty book always merges our list the same way; counts are cleared with each find; the short ways out only take text the expressions leave alone |
| `ChatCompact`, `CompactCatch`, `QuizFilter` | remote corrections or the kill switch no longer reach them | `GameSession.setPatternOverrides` applies both to the pattern constants too |
| `SeaCreatureSpecies`, `FishShare` | one shared list names the wrong species | the match carries the declared pattern, whose key is unique |
| `ShopCheck`, `MenuFocus`, `Fame`, `HotmCost`, `PerkFlags`, `TabWidgets` | stale answers, a skipped side effect | icons are compared as objects and expressions checked each time; Fame lines are dropped on every refresh; the rest is the same rule in another order |
| `Boulder`, `SilverfishScan`, `SafeSpots`, `TunnelsMap`, `BreakMeter`, `DianaCrownReading` | a changed room not noticed, first use of an empty meter | same hash and same equality; nothing reads the meter's times before the first hit |

## `BudgetTest`

- Every kind of work in the made-up scenes has a limit today (checked with a temporary assertion, one run, green). On the
  tour `aWastefulFeatureIsOverBudgetOnTheTour` already fails for work without one.
- Open: `Warps` measures "2 s after a warp" and prints it, but `Budget` has no limit for it. A feature that puts its
  heavy work into the first ticks after a warp instead of its start passes the warp test. Not changed: a limit has to be
  chosen from measurements.
- No reason found for it to fail without a cause. The time limit for one line of chat needs a pause of 10 ms in both rounds.

## Not covered

`GuideScenes`, `MomentScenes`, `PlayScenes` and `LongSession` were not read; of the changed feature tests only `BudgetTest`
was. The engine side (`ChatDispatcher.onAny`, `TextPattern`) was read only as far as these features use it. No feature
module tests were run, since nothing in them changed.
