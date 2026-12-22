# New dungeon and Diana features, and rejoining a run (third pass, 2026-12-22)

Scope: dungeon rooms and the map card, Kuudra Fresh Tools, the Diana burrow route and learned travel times
(PRs 983, 998, 1003), then the dungeon puzzle solvers when you disconnect and rejoin, or leave for another run.
Every fix has a test that fails without it. Nothing was checked on the live server.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `DungeonRun` | Rejoining a run announced S and S+ again, with title and sound. The card forgot the stage and the finished Blood room. | Kept for the run. |
| `DungeonSpecial` | After a rejoin a killed Mimic, Prince or Bat counted as open again, so the bonus score was too low and "Mimic not found yet" came back. | Kept for the run. |
| `DungeonSplits` | A disconnect threw the whole run's splits away. | The splits go on after a rejoin. |
| `ClassMilestone` | After a rejoin the milestone was 0, so entering the boss warned "no chest yet". A new run on the same server and floor could keep the old milestone. | Kept for the run; a new run is seen by its clock. |
| `DungeonRooms` | After a rejoin all room names on the map and the room count were gone, and rooms were "entered" again. | Kept for the run. |
| `TeamBook`, `PuzzleLedger`, `Quiz`, `BlazeOrder` | A teammate already dead, or a puzzle already solved, when you (re)joined was reported as new: "Steve died", puzzles cleared, Quiz and Blaze done. | The first reading is a baseline without news. |
| `MapLayout` | On the Entrance and F1 the map starts at pixel 22 (Odin `DungeonScan.kt`). With the green room in the first column or row, we took it to start at 0, one tile off. Room names, and your own marker when the map has none, sat one tile too far. | The first room is at 22. |
| `DianaBurrows` travel times | Only warps the route may suggest were recognised. Typing `/warp crypt`, or any warp with route warps off, was learned as a very fast flight, so later routes and times were wrong. | Every Hub warp with a known landing is recognised. |
| `DianaBurrows` warp hint | All guesses share one id. After the first hint for a warp, later guesses never got a hint for that warp. | Each new guess may get one. |
| `DianaBurrows` | The profile id arrives a moment after landing and wiped burrows and guesses found until then. | Only leaving or a real profile switch clears them. |

"Kept for the run" is the new `KeptRun`: same server, same floor and a run clock that fits within 30 seconds. Another
run, a new run on the same server, a profile switch or turning the feature off starts fresh.

One existing test changed: `MapLayoutTest.rechecksEntrance` used a map starting at pixel 0, which no floor has. It
now uses 11, as on F2 and F3.

## Checked, nothing to fix

- Room identification: `RoomCore` (hash compared with Odin `WorldScan.kt`), `RoomGrid`, `RoomFrame`, `RoomScan`, `RoomCatalog`.
- Kuudra Fresh Tools: `KuudraFresh`, `FreshTimers`, `KuudraFreshPatterns`, `KuudraBuild`, against Odin `KuudraUtils.kt` and
  `FreshTools.kt`.
- `BurrowRoute`, `TravelTimes`, `TripWatch`, `LandingBook`.
- Leaving for another run: Three Weirdos, Quiz, Blaze, Teleport Maze, Water Board, Creeper Beams, Boulder, Tic-Tac-Toe,
  Ice Fill, Ice Path and the puzzle status all start clean. Teleport Maze, Water Board, Creeper
  Beams, Boulder, Ice Fill and Ice Path also do not repeat "done" after a rejoin.

## Needs a live check or a decision

- **Can you see the rejoin at all?** The run is recognised from server id, floor and "Time Elapsed" in the sidebar.
  Record one disconnect and rejoin to confirm all three come back unchanged.
- **Still lost on a rejoin**, harmless but not kept: Three Weirdos lines already heard (click the NPCs again), used
  Teleport Maze pads, the Quiz question number until the next correct answer, puzzle names on the map, death counts,
  personal secrets, the key count and the Blood room timer.
- **Rejoining in the boss room:** the map and room scan do not know the boss has started until its next line.
- **F1 map start:** pixel 22 comes from Odin, not from a recording of ours.
