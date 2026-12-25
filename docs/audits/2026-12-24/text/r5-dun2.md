# Round 5: dungeon score, secrets, map and rooms (PR 1433)

Checked against Marc's recordings and the copies of Skyblocker, Odin and SkyHanni. No recording holds a dungeon run, so
nothing here is proven by our own capture. Nothing was played.

| | |
| --- | --- |
| New text | 1 pattern, `actionbar.room_secrets`: Skyblocker `Room.java` and Odin `ActionBarListener.kt` search for the same words |
| Read again because the new code depends on it | Sidebar floor, time, cleared; tab secrets, crypts, deaths, rooms, puzzles, party; keys, doors, Blood, Bat, Prince, Mimic, death and disconnect lines, Team Score, summary secrets: all in a reference |
| Patterns changed | 0 |
| Source notes corrected | 2 |
| Without a proof | 7 rows in the unproven list |

## What was tried

- **Action bar.** All 540 recorded bars with `3/7 Secrets` put into every gap, in six spacings (17,280 texts): health, defence, mana,
  overflow, vitality, stacks and XP gains stay the same and the count is read. None of the recorded bars is mistaken for a count. The one way it fails is
  a count glued to a digit of the text before it. One recorded shape is now a test.
- **Tab list.** `RunScreen` fed a made-up order of lines. It now lays out the four columns as Skyblocker captured them (`DungeonsTabPlaceholder.java`); the four
  whole runs, with their rejoins through the hub, pass unchanged.
- **Score.** Limits, secret shares, 20 + 80 x rooms, 10 per puzzle, 2 per death, the two rooms ahead, five crypts, Mimic 2, Prince 1, EZPZ 10 and
  70 % on the Entrance agree with Skyblocker's `DungeonScore.java`; one point per player's Bat agrees with Odin. The speed steps past the limit follow the wiki and differ from Skyblocker.
- **Map and rooms.** Colours, grid offsets, the score picture test and the map kept behind a bow's arrows agree with Odin or Skyblocker. `rooms.csv` equals Odin's
  `rooms.json` in name, shape, secrets and crypts for 273 cores; the 274th belongs to two rooms and is left out on purpose. The rotation of an L agrees with Skyblocker in all four cases.

## Corrected

| Where | What was wrong | Proof |
| --- | --- | --- |
| `RoomFrame.java`, `docs/dungeons.md` | Said Odin looks for the blue clay at every corner of long and square rooms, and that no reference takes one fixed way | Odin `DungeonRoom.kt` does take one fixed way there and looks for clay in single cells only |
| `DungeonMap.java` | Named SkyHanni-REPO for the two Spirit Leap ids | Odin `MapRenderer.kt` |

NoammAddons and IllegalMap, which the pull request names too, are not in our copies and were not checked.

## For others

- `RoomScan`: in a room of several cells the last corner left counts as blue without being read. If the clay is not where we look, a long room comes out the
  wrong way round, and finds would be saved mirrored. Reading that corner as well would be safer.
- `DoorKeys` counts keys from chat only, so a rejoin forgets them. The sidebar has them (`Keys: ■ ✗ ■ 1x`, SkyHanni 9.8.0 `ScoreboardPattern.kt`).
