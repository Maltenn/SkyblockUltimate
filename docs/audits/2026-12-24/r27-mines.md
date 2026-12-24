# PR 1333, dungeons and mining (pass 27, 2026-12-24)

Scope: `features/dungeons`, `features/mining`, `tools/dungeons`, `tools/mining`.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `MapDoors` | Doors from the Magical Map, their line and the next step vanished whenever your arrow stood between two map squares: in every doorway and in the middle of every joined room (about 6 blocks wide). | The grid found once is kept for that map and floor, so the marks stay. A map that does not fit the player still marks nothing. |
| `GoldorTasks`, `GoldorSpots` | “Last: terminal 2” could name the terminal that was just done (chat comes before its tag goes), or one done earlier and only remembered from over 40 blocks away. | A number is given only for a tag in the latest reading, and not right after another task of the same kind. Otherwise “Last: terminal”. |

## Checked, nothing to fix

- **Map doors:** origins and scale for the Entrance to F7 agree with Odin; both door directions match the boxes of Skyblocker and Odin
  to the block. Half-loaded map, missing arrow, wrong grid, unopened rooms, another map id, run end, rejoin and warp give no marks. Player markers are not
  map pixels. North is always up on the item. Blocks in reach win over the map. Only the item in slot nine is read, nothing is guessed.
- **`DoorScan` three deep:** a door seen in part grows to the full one and stays one door.
- **Goldor places:** all 29 rows equal the source; sections 1 to 4, seven tasks each and eight in section 2; one place per tag.
- **Blood starting values:** 410 ticks, 78 and 38 ticks, 16.1 and 11.9 blocks are Odin's. They give way after the first measured room of that floor; old saves load
  unchanged, a starting value is never saved, and with `learn` off they simply stay.
- **Tunnels ground:** all 825 graph nodes of the Tunnels pass the filter and none of the 3,031 of the Dwarven Mines does. Not counted or saved as walked, back after a warp.
- **Natural vein places:** one lookup reads a few squares, not 5,345 rows, twice a second, and only with the feature on (it is off by default). “Nothing here” is kept per lobby, over warps.
- **Zone borders:** old saves load. An estimate never counts as a crossed side and a contradicting position moves it at once.

## Data files

All four commits exist. Re-running `tools/mining/build_places.py` on the sources gives the four mining files byte for byte.

| File | Source and licence | Verdict |
| --- | --- | --- |
| `goldor_tasks.csv` | Skyblocker `a82a6ab4`, LGPL-3.0 | Fine. Not one of the GPL room files. |
| `BloodTimes.java` | Odin `925f0863`, BSD-3-Clause | Fine, full notice kept |
| `natural_veins.csv` | Coleweight `c5ed23d0`, MIT | Fine |
| `commission_places.csv` | SkyHanni-REPO `cf1cf3a7` (MIT), nine rows from Skyblocker `a82a6ab4` (LGPL-3.0), compared with Coleweight (MIT) | Fine |
| `metal_chests.csv`, `monolith_spots.csv` | Skyblocker `a82a6ab4`, SkyHanni-REPO | Only the commit changed, rows equal |

## Needs a decision

- The **dungeon map card** (`MapLayout.find`, #954, older than this PR) hides in the same gaps as the doors did. That is documented and tested, so it was left.
- A door we scanned and a teammate opened while we were over 8 blocks away stays marked until we come back, even when the map already shows it open.
- One sighting of a vein of your own hides the faint place there, while **Show single finds** is off: nothing is marked until the second lobby. Documented.
- Playtest step `area-walls` said “Nucleus lines appear after crossing each side”; an estimate now shows before, so its wording was changed.

## Needs a live check

- F1 and F7: does a door marked “map” sit on the real door, also in height, and does its mark go when a teammate opens it?
- Walk through a doorway and the middle of a 1x2 room: do the door marks stay?
- F7 phase 3: is every tag within five blocks of its place, and do the numbers match what players call them?
- First Blood room on a floor: does “Kill blood” come as the Watcher moves, and do heads stop at the marks?
- Where exactly does the sidebar change to Crystal Nucleus? The graph says 37 to 43 blocks from the middle, SkyHanni's walls, Skyblocker and SkyOcean 47 to 53.
- Precursor Remnants with places on: do the white frames sit on gem blocks?
