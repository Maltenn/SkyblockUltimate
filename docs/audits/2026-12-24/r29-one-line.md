# Round 19: one guide line across all areas

Read: PR 1348 (`api.world.GuideLines` and `GuideLineOrder`, all 13 guides that draw a ground line, trophy fish advice on
Ironman). Nothing else changed code since PR 1351.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| Rescue missions: some blocks beside the way around the guards there can be no way for a moment (five of nine ready-made routes, on a walk that steps 7 blocks aside). The line was given up at once, so one you asked for came back, which knows no guard places | `Rescue.lead` keeps the line for its two seconds, as every other guide does | `RescueWaysTest.aGapInTheWayAroundTheGuardsBringsNoOtherLine` |

## Read without a fault

- The order itself: nested changes, equal ranks, two lines of one feature, a feature that is switched off, breaks or warps.
- Every guide gives the line back when its goal, its switch or the player's place is gone. None can hold it without looking again.
- The gem to farm, the commission route and the spare gem way change places without two lines or none.
- Fairy Souls: the end of a hunt lets others go first, before the line for every visit asks.
- The asked line keeps its marker, beam, distance and arrival while a way out of danger is drawn.
- Trophy fish: without the Auction House nothing is marked for sale, and Magmafish without an NPC price give no estimate.

## Needs the live server

- A rescue mission with `/sbu area` on: only the way around the guards is drawn until the first stop, then the asked line returns.
