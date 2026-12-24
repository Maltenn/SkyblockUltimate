# Round 18: events, profile prices and one guide line

Read: PR 1344 (event timers, Scorpius, Mining Fiesta, Fairy Soul guide), PR 1343 (every guide gives way to a line you asked for;
farming, pest and minion income by profile) and PR 1346 (mining, fishing and foraging income by profile). PR 1342 is documentation.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| With Finnegan's Grand Feast, Harvest Feast runs outside its dates. The clock card then kept it as its first row, so the next Dark Auction was hidden until autumn | `EventTimers.settled`: a long event outside its dates gives way too | `EverydayTest.theGrandFeastGivesWayBeforeAutumnToo` |
| Park quests: when the quest changed while a line you asked for was leading, the new giver was marked as if a way was known, because the last giver had one | `ParkQuests.lead` asks again when the goal changes | `ParkQuestWaysTest.anotherGiverIsSettledAgainWhileALineAskedForLeads` |

## Read without a fault

- Years 534, 536 and 539 and the twelve-year step, windows kept until they end, a PC clock that is set back.
- Special candidates after Scorpius: 536 Derpy, 544 Jerry, 552 none.
- A Fiesta fires its trigger, and the event that runs beside it keeps its place, its end and its time.
- Fairy Soul marks: those that stay are kept, and the first soul is still the newest target, which warp suggestions follow.
- NPC-only totals: unknown is `?`, a total with gaps has `~` or `+?`, and nobody is charged for keys or scrap that cannot be bought.
  Choices a player saved before stay as they are; only the default is automatic.

## Needs the live server

- The calendar menu in Year 534 (from 2026-12-25 13:55 UTC).
- Pristine sizes during a Mining Fiesta: one sound per chosen size, not doubled.
- The event card under Grand Feast: Harvest Feast says "Now", and the next Dark Auction stands above it.
