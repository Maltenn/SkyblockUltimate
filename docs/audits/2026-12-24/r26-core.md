# Review round 16 (2026-12-24): known ways in the core, and the Safari and minion batch

Read after it merged: the core part of PRs #1301, #1303, #1307, #1311, #1315 and #1319, and all of #1323. The features of the
first six are in [r26-world](r26-world.md) and [r26-hunt](r26-hunt.md), the heights of bundled places (#1300) in
[r26-heights](r26-heights.md). Not checked on live Hypixel.

## Fixed

**A way asked for from somewhere else began at the player** (`WalkedPathBook`, `WalkLearner`). The Broodmother pearl route shows the
way out from the last pile while piles are left. With walked ground nearby the search began at the place the player last passed, so
the feature threw the answer away and the faint line was missing. The player's own last place now counts only within 4 blocks of them.

## Read and found right

| Question | Answer |
| --- | --- |
| Does a search that stops early give another answer? | No: it stops only where nothing further on can be shorter, and known ground nearest to the target was measured first. |
| Work on the other thread | Orders use copies of the walked ground and of the closed steps. An answer for an old question, island or map is dropped. |
| Walls that came up | An own step is forgotten, a mapped one is closed until the game ends. Both give a new way at once. |
| Bundled ways and saves | Never saved, counted or forgotten with the player's own ground, and off on the Alpha network. |
| Safari round | A place counts as looked at within 9 blocks where its way ends, and only while he is not in sight. |
| Flares by their skin | Yours only after your own click. One that was already burning says "up to" and gives no warning. |
| Minion XP from the table | Marked "base", and apart from the learned value that rules read. |
| Licences | Skins, XP table, menu lists and ways: SkyHanni-REPO, MIT, with commit and notice beside each file. |
