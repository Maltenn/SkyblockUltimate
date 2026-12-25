# Text audit, round 2: the sidebar

SkyHanni dropped its Custom Scoreboard after 9.8.0, so round 1 could not re-read `ScoreboardPattern.kt`. This time every sidebar
pattern of ours (95 `sidebar.*` keys, `streamer.sidebar_*`, `foraging.quest.objective_progress`, `foraging.safari.captured`) was
compared with the tag 9.8.0, its `ScoreboardEvent*.kt` files, and the sidebars in our recordings.

All lines that name the file are really in it and are read from the sidebar. The sources now say `SkyHanni 9.8.0`, and the
"could not be checked again" notes are gone. 41 keys round 1 listed as unproven are now read by a named reference; that is
OBSERVED, not seen in a recording of ours.

## Fixed

| Key | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `sidebar.combat.slayer_progress` | The game cuts a long line. `(660/6.6k) Combat X` was not read, so there was no progress, no spawn warning and no kill check on that quest | recording 2026-12-17, 58 lines | The last word may be cut; the card shows it whole |
| `sidebar.objective` | Only four arrows. An objective to the left, right, upper left or lower left (`⬅ ➡ ⬉ ⬋`) was lost | recordings have three arrows, SkyHanni accepts any tail | Any one sign |
| `sidebar.server` | Not read in dungeons, where the room follows: `m4F 830,-420` | SkyHanni 9.8.0 `DungeonApi.kt` room | Room optional |
| `sidebar.time` | An unknown weather sign lost the time and with it the area | SkyHanni accepts any tail | Any one sign |
| `sidebar.purse`, `bits`, `copper`, `motes`, `north_stars` | A gain cut off before its `)` lost the balance | SkyHanni accepts any tail | Tail free after ` (` |
| `sidebar.combat.dojo_points`, `dojo_time`, `sidebar.everyday.carnival_score`, `sidebar.combat.trevor_pelts` | The same | SkyHanni accepts any tail | Tail free; the gain is read only when whole |
| `tab.known_widget` | `Dungeon Player 1`, and `Dungeon Deaths`, `Downed`, `Puzzles`, `Discoveries` are names inside Skyblocker (`PlayerListManager.updateDungeons`), not server text | no reference reads them from the server | Removed; `Dungeon Stats` and `Dungeon Buffs` stay |

## Relabelled

- UNVERIFIED to OBSERVED (12): six `sidebar.winter.*`, `sidebar.spooky.festival`, `sidebar.dungeon.f3_guardian`, `meter_queue`,
  `meter_tier`, `sidebar.items.dark_auction_item`; and `sidebar.combat.trevor_location`. `tab.spooky.candy`: its start only.
- To VERIFIED in the code comments: `slayer_progress`, `slayer_fight`, `slayer_boss`, `sidebar.garden.plot`.
- `tab.section.group_dungeon_party` in game-state.md follows round 1 (UNVERIFIED).

## Still unverified

`sidebar.garden.contest_collected` (only a settings sample in SkyHanni) and `contest_bracket`, `sidebar.fishing.festival`,
`sidebar.weather.cycle`, the area names `Dojo Arena` and `Restless Cave`, negative Dojo points, a Dojo time over a minute, how a Master Mode queue is
written, and the candy counts in the tab list.
