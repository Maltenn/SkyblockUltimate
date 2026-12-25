# Whole-mod bug sweep, 2026-12-24 (#1419)

Every feature area, the engine, the launcher, the tools, the backend and the website were read for bugs by one reviewer
each (reports 01 to 31). Fourteen more then went across the whole mod, each with one question (reports r2-01 to r2-14).
Four more read what other work had merged that day and the joined result (reports r3-a to r3-d).
Every fix has a test that failed on the old code, unless its report says otherwise. About 200 fixes.

| What went wrong most | Where |
| --- | --- |
| What came before the profile's id was dropped, or saved on the profile before | [r2-01](r2-01-late-profile.md) |
| One card switched off took its readings from many other features | [r2-02](r2-02-switched-off.md) |
| `/sbu tracker reset`, midnight and a change of profile left old numbers on cards | [r2-03](r2-03-tracker-reset.md) |
| A visited Garden or island was read as your own | [r2-04](r2-04-guest.md) |
| Shards and books had no price by name | [r2-05](r2-05-item-values.md) |
| A save file that could not be read was replaced | [r2-06](r2-06-core-unread.md), [r2-10](r2-10-saved-data.md) |
| Item protection let a plain click in a shop through | [r2-11](r2-11-two-clicks.md) |
| Player lines were taken for server lines | [r2-13](r2-13-chat-swallow.md) |
| Your own rules stayed silent with the built-in alert off | [r2-14](r2-14-alerts.md) |

PR 1476 (rival mods, rounds 14 and 15) was read by four reviewers: r10-a to r10-d. After their reports, pests, Garden
visitors and Jerries got the same rule as other mobs (no waypoint look shows them through walls), and the pause of all
trackers also stops hunting shards and coins.

PR 1479 (the look of everything) and PR 1478 (text audit, round six) were read by four reviewers: r11-a to r11-d.

PR 1481, 1484 and 1487 were read by seven reviewers: r12-a to r12-d and r13-a, r13-c, r13-d.

PR 1493, 1494 and 1495 were read by six reviewers: r14-a to r14-c and r15-b to r15-d.

## New checks for every feature

`AfterEveryTest` now also plays, after every feature test: the profile lines last, a tracker reset, a change of profile,
features off and on, and every setting at its ends ([testing.md](../../../testing.md)). New for features:

- `SharedReading` (`api.feature`): publish what several features need for as long as one of them is on. Never let a card
  be the only source of a value that others read.
- `ProfileSwitch` (`api.skyblock`): forget on a real change of profile, not when the id arrives.
- `Tracker.onReset`: show session numbers again after a reset.
- `SaveSlot` and `AtomicFiles`: a file that could not be used is kept as `<name>.broken`.
- `ChatFilter.addLast`: for a filter that must see a line after all folds.

## Open

Each report ends with what was found and not fixed, and with what only live Hypixel can settle. The live checks are on
issue #1016. Nothing here was checked on live Hypixel.
