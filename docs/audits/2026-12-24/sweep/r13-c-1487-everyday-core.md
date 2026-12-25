# Round 13, part C: PR 1487 in api, core, platform and features/everyday

Read from the code, not played. Every fix has a test that was seen failing first.

| Where | What was wrong | Now |
| --- | --- | --- |
| `ReminderBook.again` | A repeating reminder that came due more than once while the game was closed was told, then told again a second later with the bell. Only ones already told were moved on. | Untold ones move on too: one alert, due since the last time. `RemindersTest` |
| `ReminderList` (editor) | The clock was read twice, once for the time and once for the length. `every 1h` became 59 m 59 s and `every 1m` was refused with "At most once a minute". | One reading for both. `RemindersTest` |
| `ProfileViewer`, `SavedPages` | `/sbu pv` in the seconds before the profile ID read counters that belong to no profile yet, and they went into the next profile's sheet. | The four saved pages wait for the ID. `ProfileViewerTest` |
| `EarnedDays` | With the PC clock or time zone set back over midnight the day's counters start at nothing, and the kept day was wiped or replaced by a few coins. | An earlier day only changes when it grows. The last day follows the counters as before. `EarningsTest` |
| `EventLeads` | `dark auction 10m; dark auction 5m`: the second entry replaced the first. | Both count. `EverydayTest` |
| `TodoTask` | `/sbu todo reset <task> ,` saved a task with no schedule at all. | Refused with the usual line. `TodoClockTest` |

## Checked, nothing to fix

- **`Earnings`:** "today" and the kept days use the same midnight (the PC's). The sums are rebuilt from the trackers, so a warp or a late profile
  ID adds nothing twice; each profile's days lie in its own file. The save stops at 60 lines. Crops, Pests, Diana and Dungeon chests write to
  separate trackers, and the four new counters add up instead of replacing.
- **`EventTimers`:** a time told before a warp is not told after it; joining late says nothing; the usual reminder still comes.
- **`TodoClock`:** weekdays across midnight, Hypixel's hour and the week's end.
- **`SavedPages`:** the formats match what `MuseumBook`, `BestiaryMemory`, `MinionCodec`, `CropMilestones`, `GardenLevel` and `PlotCosts` write; the tabs share no slot.
- **`ReeledItemWatch`, `CoinHeads`:** only `CatchName` reads reeled items, and it treats coins apart, so `COINS` is never priced or counted.
- **`ShardLines.LOOT_SHARE`:** still accepts every line it did before; an old remote pattern without the new groups gives an empty name.

## Open

- A daily reminder between 2:00 and 3:00 moves an hour later for good on the night the clocks go forward: only the moment is saved, not the hour.
  A trip to another time zone moves daily ones the same way. Needs the hour in the saved line.
- With 30 reminders saved, snoozing a repeating one is refused, as the extra one needs a place.
- Coins earned in the last two seconds before midnight or before quitting can be missing from that day's line. The trackers themselves have them.
- One damaged Bestiary line leaves the whole Bestiary page out of the viewer until the Bestiary feature has cleaned it up.
- Whether a museum, plot or milestone page seen as a guest is kept out is up to the features that save it. Not checked here.
