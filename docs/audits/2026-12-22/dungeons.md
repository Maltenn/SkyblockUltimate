# Dungeons bug hunt, 2026-12-22

Covers `features/dungeons`, the features merged after PR 817 first. Reference mods and the recordings were used to
check game facts. Every fix has a test that fails without it.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Terminal times (`TermSections`, #761) | A device done early repeats the counter, and that closed the section | Only a full section or a counter reset closes it (Odin TerminalTimes.kt) |
| Kuudra history (`KuudraRecords`, #917) | A Paid Chest that costs a key had no offer | The offer comes from `combat.kuudra_profit`, with the key cost taken off |
| Phoenix and mask timers (`Invincibility`, #898) | Its own profile name fallback did not match the pet history, and a Phoenix already out was forgotten when the profile id arrived | Uses the shared profile key and reads the pet again |
| Teammates (`TeamBook`) | The tab list still showed a player alive just after the death line: fake revive, second death alert, death counted twice | A list that says "alive" is ignored for 3 s after the death line |
| Spirit Leap (`LeapRoster`) | The same late tab list wiped the "Dead Ns" timer | Only a change from dead to alive clears it |
| Run stats (`DungeonStats`) | A failed run could set the personal best time | Below S, the run needs its `Defeated` line |
| Splits (`DungeonSplits`) | If the Team Score came before the `Defeated` line, the whole run was thrown away | On the last step it waits one second |
| Run clock (`DungeonRun`) | Arabic and similar languages showed their own digits | Always 0 to 9 |

## Checked, nothing to fix

Dungeon map, copilot, Party Finder, M7 relics and dragons (coordinates match Odin), F3 Guardians, Goldor tasks, Livid
finder, terminal solvers and practice, Target Practice, Lights On, Simon Says, Arrow Align, Water Board, Boulder, Blaze,
Creeper Beams, Ice Fill, Ice Path, Teleport Maze, Tic-Tac-Toe, Three Weirdos, Quiz, puzzle status, blessings, class
milestones, Spirit Leap selector, starred mobs, rare rooms, Terracotta, Shadow Assassins, Spring Boots, cleanup and rare
rewards. `dungeons/breaker` was left alone (PR 983).

## Needs a live check or a decision

- **Early devices:** no recording shows what the counter does on an early device line. The fix follows Odin.
- **Order of `Team Score` and `Defeated`:** not shown by any reference. Splits and stats now accept both.
- **Live score:** Skyblocker and Odin differ from ours: 10 points per failed puzzle (ours 14), a skill score that grows
  with cleared rooms, and blood and boss rooms counted ahead. For the Entrance they use a 1200 s limit (ours 600) and a
  0.7 factor. Compare a live run with its real score first.
- **Collection log:** counted failed runs as boss kills. Fixed: it now counts the new trigger `dungeon.boss_defeated`,
  which needs an S rank or the `Defeated` line.
- **Kuudra offer:** stays unknown when `combat.kuudra_profit` is off.
- **Rare rewards:** "2nd today" counts since the game started, not since midnight.
- **Water Board:** the flow timing constants were not proven.

## Second pass: warps

Only state that must outlive one run was checked. Tests: `WarpTest`.

| Where | What was wrong | Now |
| --- | --- | --- |
| Invincibility | Bonzo, Spirit and Phoenix cooldowns, the save count and learned cooldowns were lost on every warp | They run on. Another profile or turning the feature off clears them; "ready" is not said for one that ended long ago |
| Rare rewards | The count and value started again after each run, so "2nd today" almost never came | Kept until the game closes, per profile |

### Checked, nothing to fix

Saved per profile already: Croesus pages and its warning (said once), Kuudra history (a run left by warping counts as
unfinished once), Kuudra and dungeon split records, run stats, personal secrets, Party Finder classes. The chest profit
card belongs to one chest menu.

### Needs a live check or a decision

- **Do mask cooldowns survive a server change?** Odin clears them on every world change; our design and test say they
  stay. Use a mask, warp, and compare the item's own cooldown.
- State within one run was left out, so rejoining a run in progress was not looked at.
