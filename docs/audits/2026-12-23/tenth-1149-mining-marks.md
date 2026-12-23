# Tenth pass: PR 1149, fossil solver, Hollows caves, room marks, mark editor (2026-12-23)

Read whole, with their tests: the Fossil Excavator solver, the caves on the Crystal Hollows map, dungeon room marks and
the editor that room marks and waypoints now share. Nothing was seen in the game.

## Fixed

| Severity | Where | Was | Now |
| --- | --- | --- | --- |
| High | `RoomMarkBook` | A mark you placed as a chest (lever, item and so on) on a spot the mod had also learned as one was saved, but dropped at the next load, which is every new dungeon. The next change then wrote the loss to disk | Placed and learned marks are told apart when loading |
| High | Mark editor (`MarksPage`), also `/sbu waypoint edit` | Type in Name or Colour, choose another mark, go on typing: the keys still went to the old field, whose whole text was then written to the newly chosen mark. The old waypoint page did not do this | The same field of the new mark takes the keys |
| Medium | Fossil solver | When the last tile came out but the progress line was a dig behind, the card said "Not possible" and the "lost" trigger fired | A fossil with no tile left is done, whatever the line says |
| Medium | Mark editor | Kind "Warp" brings its own marker and size, but the strips kept showing the old ones, and choosing the one already shown did nothing | Fields that move along are shown anew |
| Low | `RoomMarkBook` | With all 600 marks in use, "pack off" and the pack for new marks were forgotten at the next load | They load |
| Low | `RoomMarkBook` | A pack that was off, cleared and then imported again stayed hidden | It shows |
| Low | `RoomMarkBook` | A code with a pack called `mine` made a second pack that no command could reach beside `Mine` | It becomes `Imported` |
| Low | `/sbu room set` | Suggestions failed with an error in the log after a repeated word or several spaces | They go on |

Every one has a test that failed first, except the `mine` pack, whose test was written with the fix.

## Checked, nothing to fix

- **Fossil shapes:** all six shapes, tile counts and turns are the same as in Skyblocker `FossilTypes.java`, 204 ways in all.
  The turning code agrees with its `FossilCalculations.java`.
- **Fossil cost:** 20,000 random boards with a fresh solver, 5 to 29 charges, half of them without a percentage: 6 ms at
  worst on this machine, once per dig and only off the opening list. Mean 0.25 ms. Memory is bounded and goes with the feature.
- **Fossil boards:** impossible boards, garbage lore, the start page, a closed and reopened menu and a warp are quiet or
  right. The chance shown is the true one under the stated odds (the test plays all 204 ways).
- **Hollows caves:** one block ray every 4 ticks and one 9 KB copy a second at most. At most 8 lobbies, each gone after 520
  minutes. Kept per lobby across a warp and a restart, damaged text costs only itself, files from before load and an older
  version skips the new part.
- **Room marks:** saves and `SBU-DR1` codes from alpha.13 load the same, and a plain book is still written that way. Size,
  row, room and pack limits hold and an import that does not fit changes nothing. Marks follow the room in all four turns.
- **Waypoint editor against the old one:** same fields, order, colours, opacity limits, arrow keys, delete and empty text.
  Opening it changes nothing. A half-typed colour keeps the old one.

## Needs a live check or a decision

- **Tusk:** SkyHanni `FossilType.kt` lets a Tusk lie in all 8 turns, Skyblocker in 4, and we follow Skyblocker. If "No known
  fossil fits" ever appears with 12.5% on the first tile, SkyHanni is right.
- Whether Hypixel closes the excavator at once after the last tile, or shows the finished board for a moment.
- Caves right after arriving: a look through ground that has not loaded yet counts as open space for up to 32 blocks. It
  would draw a thin false line. Not proven.
- An import skips a mark where you already learned a secret and counts it under "you have". Learned secrets also use up
  the 24 places of a room. Both as before.
- Two packs whose names differ only in case can still come from one code. Commands then reach only the first.
- Going back to alpha.13 drops marks with a look or a pack at its next save.
