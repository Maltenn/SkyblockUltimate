# Review round 15 (2026-12-24): Deep Caverns descent and Treasure Hunter places

Read after it merged: PR #1293 (#1287, #1291). Not checked on live Hypixel.

## Fixed

1. **Your own descent or Gunther route could not be made or removed by hand.** The guide looked for its groups under our own
   island id (`deep_caverns`, `the_rift`), while `/sbu waypoint add`, `list` and `remove` use Hypixel's live name (`mining_2`,
   `rift`). Points added on the spot were never used, and a recorded route could not be deleted there. The groups lie under the live
   name now; older ones move over at the next run.
2. **Treasure Hunter places gave no warp suggestion**, for the same reason: the target was kept under our island id.

## Read and found right

| Question | Answer |
| --- | --- |
| When the guide speaks up | Only at a locked Lift Operator, or a Lift menu that names a layer but not the last one. |
| Falls, lifts, steps back over a border | The way goes on from a stop that needs no climb; a lift marks the run as not timed; five idle minutes end it. |
| A damaged row in either file | Descent: the whole file is dropped, so no way leads through rock. Riddles: no places, one line in the log. |
| Best times | The saved route version no longer changes with each game start. Splits saved before that are dropped once; the times stay. |
| Treasure arrival | Counts within 4 blocks and 6 in height, so not from the plateau above a cave. The mark goes a minute later. |
