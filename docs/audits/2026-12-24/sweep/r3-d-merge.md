# Round 3: faults born from joining the branches

Read: every merge of the sweep with `git show --remerge-diff`, the 43 files that more than one branch changed, and the last commits by hand.
No conflict resolution lost a line, and no value has two owners.

| Fault | Fix | Test |
| --- | --- | --- |
| Low. Contest rewards reads the contest crops from the tab list, but was the one reader that did not join the shared reading. With the contest alert, best crop, medals, disc, sprays and bait all off, no contest was ever "likely". | It joins `GardenReadings.CONTEST`. | `ContestRewardsTest.likelyWithEveryOtherContestFeatureOff` (seen failing before) |
| Docs only. `architecture.md` told of one `.broken` copy; `SaveSlot` numbers them. | Text says both ways. | |

A note in `GardenReadings` now says that only `ownOnly` features may join the pest and visitor readings. Tried out: with
`VisitorStock` joining, `GuestGardenTest` fails, so the rule is checked.

## Read without a fault

- `SharedReading` and all its readings: slayer sidebar, fishing activity, dungeon clock, Garden, mayor perks, pets, HotM.
- `ProfileSwitch` beside `WarpMemory.onProfile`: two helpers for the same idea, but no feature uses both. Left as they are.
- `Kept` and `AcrossWarps`; Bestiary, Broodmother and Pest finder reading again when the profile id comes: one way each.
- `SaveSlot` beside `AtomicFiles`: the damaged file is moved before the write, the backup stays, nothing is moved twice.
- `dungeon.run_finished` has two senders; one is silent while the other runs.
- `CardFlow.pack` and `room`: fewer overlaps than before in a trial with random cards (15, 19 and 20 of 60 screens, before 23, 24 and 29,
  with 20, 40 and 60 cards). About 15 to 75 percent slower on such overfull screens, and only when the layout changes.
- `ProductNames.find`, `ChatPatterns.PUBLIC` with `ANY_EMBLEM`, `Arachne`, `AreaBosses`.

## Found, not fixed

- Low, not from the joining: with visitors, visitor value and visitor marks all off, the shopping list keeps visitors who left.
  It runs on every island, so it cannot simply join the owner's reading.
- When the feature that runs a shared reading is switched off, its values are away for one tick (known, by design).

## Only live Hypixel can settle

- Switch off all other contest features, farm a contest crop for over a minute in a contest: "1 contest likely" shows after it ends.
