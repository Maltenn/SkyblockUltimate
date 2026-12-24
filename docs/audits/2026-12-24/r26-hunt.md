# Bug hunt: rounds, ways and bundled places in combat, fishing, foraging and mining

Scope: `git diff 647baf09 HEAD` in `features/combat`, `features/fishing`, `features/foraging` and `features/mining` (PRs 1301, 1303, 1307,
1311, 1315, 1319), with core `WalkedPathBook` read as the contract. Heights of bundled places were not part of it.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `foraging/RoundLead` (Honeyhives) | With one hive left that was visited in vain, every update after leaving it asked for a new round: a search over the whole island on the client thread, more than five times a second, until the hive was closed or looted. | One question per visit. |
| `foraging/RoundLead` (Honeyhives) | When every hive had been visited in vain, the new round could begin with the one just left, and choice, beam and line jumped there for one update. | The one just left waits until another was tried. |
| `combat/QuestLead` | A quest target that was gone (its boss died) handed over to the next quest with the old waiting time. The guide could go away seconds after it named a new target, and it took the nearest place as the crow flies without waiting for the round on foot. | A new target gets its own two minutes and its own wait for the round. |

Tests: `RoundLeadTest` (both), `QuestLeadTest.aBossKilledByOthersHandsOverToTheNextQuest`. All three fail without the fixes. The short
wait for a round is not tested by itself: the test kit works rounds out at once.

## Checked, nothing to fix

- **Ends in time:** lines, marks and timers of all guides end on a warp, a profile change, their switch and the feature's switch. A round asked for
  earlier never answers a later one (`over` drops the job, and answers are read by the list they were asked for).
- **Quiet on day one:** critter places need a find of that critter in the last 30 minutes, hive places a loot in the last 30 minutes, wormhole
  places their switch (off by default), Park givers an open quest, faction quests news or a look at the board, gem spots a commission or a chosen gem.
- **Own places first:** no bundled place is saved or counted. An own find replaces only the one nearest bundled place. Old saves of Park
  quests, critters, Safari and veins load as before.
- **Islands:** the lists carry our ids and are asked for with `Islands.id`; gem spots and commission places use the live name in both.
- **Two lines at once:** the gem line and the commission line give way to each other in one direction only, so they cannot wait for each other.

## For core, not changed

- `WalkedPathBook.from(feet)` begins at the place the player walked last, whatever `feet` is. `Matriarch` asks for the way out from the last
  pile, not from the player. When the player stands nearer to the exit, the answer begins at the player and the feature hides it. So the faint
  preview from the last pile is often missing; the line after the last pearl is not affected. Found by reading, not reproduced.

## Needs a live check

- Heavy Pearls: is the faint line from the last pile to the exit there while piles are left?
- Honeyhives: loot one, visit a "Ready" hive that gives nothing, walk on: the line goes to another hive and stays there.
- Faction quests: read the board with two miniboss quests open; when the first boss is killed by others, the line changes to the second and stays.
