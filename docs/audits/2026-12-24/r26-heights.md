# Review round 26 (2026-12-24): heights of every bundled place (#1300)

Every bundled list was compared with its source's published code and data, and with a second source where one exists.
Nothing here was checked on live Hypixel. "Feet" is the cell the feet are in; "floor" is the block underfoot.

**Result:** no bundled height had to change. PR #1303 was right to lower commission and Trevor places by one and to leave the relics.
Three half-block faults in our own code are fixed.

## What the sources record

| Source | Rule | Where |
| --- | --- | --- |
| SkyHanni graph nodes | The cell of the player's **eyes**, rounded down: feet + 1 on a full block, feet + 2 on a slab or stair (from 0.38 of a block up). A node can be moved by hand; a split edge gets its middle | `utils/GraphUtils.kt` `updatePlayerPosition`, `test/graph/GraphEditorNodeOperations.kt` `addNode`, `GraphEditorInput.kt`. The same in releases 0.26, 0.27, 1.0.0, 1.1.0, 2.0.0, 3.0.0, 4.0.0, 5.0.0, 7.0.0 and 9.0.0 |
| How SkyHanni draws nodes | Box on that cell, lines through its middle, no height offset. So its line runs at eye height | `GraphEditorRenderer.kt` `drawNode`, `drawEdge`; `data/navigation/PathRenderer.kt` |
| SkyHanni parkours (rescue, races, Mirrorverse) | The **floor** block; reached when the feet are near the middle of its top | `ParkourHelper` `offsetCenter`, `axisAlignedBB`. Upside Down takes one off all three numbers first (`RiftUpsideDownParkour.kt`) |
| SkyHanni souls, eggs, effigies | The object's own block, no offset | `EnigmaSoulWaypoints.kt`, `HoppityEggLocator.kt`, `RiftBloodEffigies.kt` |
| Skyblocker | The object's own block (`Waypoint`); Kuudra spots are floor blocks; the metal chest is one below the measured point | `utils/waypoint/Waypoint.java`, `KuudraWaypoints.java`, `MetalDetector.java` |
| NotEnoughUpdates-REPO fairy souls | Drawn on the listed block, no offset, as in Skyblocker | NEU `miscfeatures/FairySouls.java`, Skyblocker `FairySouls.java` |

Independent proof of "feet + 1": wiki NPC positions in `tunnel_landmarks.csv` are exactly one below the node for all six NPCs and stations that
have both. Rescue stops (floor) are two below the node beside them in 235 of 254 cases, race stops in 114 of 128.

## Every file

| File | Change by the build script | How we use it | Verdict |
| --- | --- | --- | --- |
| `ways/*.bin` | node y - 1 | feet; way lines along the ground, a little above the feet | right |
| `area_places`, `park_givers`, `quest_places`, `hunt_places` | node y - 1 | feet cell; box, beam or label in its middle | right |
| `commission_places` (also gem spots) | node y - 1 | feet cell | height right; **label half a block off, fixed** |
| `trevor_zones` | node y - 1 | feet | height right; **beam half a block off, fixed** |
| `rescue_places` guards | node y - 1 | feet | right |
| `rescue_places` people, `tunnel_landmarks` | wiki, none | feet | right |
| `fishing_places` | node y - 1; Lotus wormholes y | feet, or the water's surface | right: Lotus wormhole nodes are one below the hotspot nodes on the shore beside them (16 of 20 within 10 blocks) |
| `spider_relics` | node y | mark beside the relic | right in 24 of 28, see below |
| `rescue_routes` | floor + 1 | feet cell | height right; **reach measured from the block's corner, fixed** |
| `dungeon_hub_races` | floor, fraction dropped | floor block; a stop counts at its top, within the radius | right |
| `deep_caverns_route` | node y - 2 | floor block, as recorded routes | right |
| `mirrorverse_routes` | floor; Upside Down - 1 | platform; feet measured one above | right. All three match Skyblocker's list; its Lava Maze marks are drawn one above the platform |
| `kuudra_spots` | none | floor block, stood on at + 1 | right |
| `enigma_souls` | none | the soul's block | 47 of 52 are Skyblocker's numbers exactly, see below |
| `fairy_souls.json` | none | small box in the listed cell | as both other mods draw it |
| `hoppity_eggs` | none | the egg's block; own finds use stand + 2, as Skyblocker | right |
| `blood_effigies` | none | lowest block of the effigy | right: the same block as Skyblocker's compact mark for all 6; nodes are one above |
| `metal_chests` | none | chest block, one below the measured point | right |
| `monolith_spots` | none | the egg's block | right: SkyHanni's own 14 monolith nodes agree with floor level |
| `treasure_hunter` | none | the chest's block, arrival within 4 and 6 in height | right; 17 of 23 lie at the feet of the nearest node |
| `kloon_terminals` | empty | | |

Centres of the Crystal Hollows areas are worked out, not places. `rooms.csv` holds no positions.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Rescue missions (`RescueBook`, `Rescue`) | The reach was measured from a corner of the stop's block. With radius 1, one corner of the block itself did not count, and every radius reached 0.7 further to one side | Measured from the middle, as SkyHanni does. Saved routes stay valid |
| Commission route (`CommissionPlaces`) | The job label stood on a corner of the marked block | Over its middle. Learned places are unchanged |
| Trevor (`TrevorZones`) | The zone's beam stood on a corner of its block | In the middle. Learned zones are unchanged |

## The relics stay

Skytils ticks a relic off when the block the player clicks is in its list (`RelicWaypoints.kt`), so that list holds the relics' own
blocks. Skyblocker's 28 are the same. Our mark is 1 to 4 blocks beside the relic and at its height in 24 of 28. Numbers 6, 2 and 14 are one too
high and 22 is two too high. Those exact blocks come from a wiki under a non-commercial licence and an AGPL project, so we cannot ship them.

## Needs the live server

1. **Relics:** at relic 22 (-297, 52, -220), is the relic 3 blocks beside and 2 below the mark?
2. **Glacite gem spots:** stand at one with a step below it. 65 of 146 of these nodes are one above the path beside them. Is the disc on the ground?
3. **Fairy Souls:** is the small box around the soul's head, or a block under it? No source says which part of the soul was noted.
4. **Enigma Souls:** the two sources differ by one in height at "Rose's End Flower Pot" (ours 97) and "Ubik's Boxes" (ours 107). Which is right?
5. **Slabs:** ask for a way over stairs. Where the mapper stood on half a block, the line can be one block high.
6. **Lotus Atoll:** does the grey "Wormhole may open" label float just above the water?
7. **Hoppity:** find an egg at a bundled place. Does the blue box stay where it was?
