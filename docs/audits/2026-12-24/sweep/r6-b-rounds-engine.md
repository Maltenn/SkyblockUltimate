# PR 1443 (rounds 12 and 13): api, core, domain, platform

Read as a diff against main, new classes whole. `:core:test` is green. The game was not started.

| Where | What was wrong | Now |
| --- | --- | --- |
| `RuleDraft.unknown` (rule editor) | A card title over 500 characters, then the card's text cleared: the page threw an error with every frame | The hidden title is left out, as when saving |
| `WaypointReader`, `IslandNames` | The list of one mineshaft layout (`mineshaft/TOPA_1`) could be exported and deleted, but our own import refused the code. Skyblocker and Skytils got an island name they do not know | The code reads back into that layout; other mods get the plain island |
| `BoardLines` | Only 60 scoreboard lines were read back, while the editor lists 100 and more. With an order of the player's own, hidden lines past the 60th came back | 300 |

## Open, not changed

- `UpdateNotifier.whatsNew`: after an update that skips a version, with notes known for the skipped one only, chat says
  "is now 0.4.0:" with the first change of 0.3.0, and the real notes are never announced when they come.
- `PicturesScreen`: away from the large picture and back to it within one frame leaves "Loading" until another one is opened.
  The page forgets the size, and the screen sees no change. Needs the game to test.
- `WayFix`: a `close` box also ends a launch pad's leap whose straight line passes through it. The docs say "every step", so
  it is as written, but whoever closes a bridge can lose a pad far away.
- `Waypoints.replace` (the editor) moves a place all mineshafts share for all of them, `/sbu waypoint add` only for this layout.

## Not read

`Mp3Tables` and the second half of `Mp3` (transforms), `names.tsv`, `crystal_hollows.bin`, `playtest.json`, language files,
the game tests, and the unchanged parts of large platform classes. Mixins were read, not run.
