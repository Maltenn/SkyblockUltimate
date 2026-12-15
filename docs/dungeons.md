# Dungeons (milestone 5)

Module `features/dungeons`, active only in a dungeon (Hypixel Mod API mode `dungeon`). Roadmap
area 10. Game knowledge: [game/dungeons.md](game/dungeons.md).

**Nothing here is checked in game yet.** No dungeon run has been recorded, so every sidebar, tab
and chat line below comes from the wiki and the reference mods. Record one run with
`/sbu record` (any floor, ideally with a failed puzzle and a death) and turn it into a replay test.

## Live score (`dungeons.score`)

Every half second it reads the sidebar and the whole tab list (searching every line, since we do
not know yet how the dungeon tab list splits into widgets):

| Text | Where | Used for |
| --- | --- | --- |
| `The Catacombs (F7)` (E, F1-F7, M1-M7) | sidebar | floor |
| `Time Elapsed: 05m 12s` | sidebar | time |
| `Cleared: 60% (180)` | sidebar | rooms cleared |
| `Secrets Found: 50%` and `Secrets Found: 30` | tab | secret share and count |
| `Crypts: 2`, `Team Deaths: 1`, `Completed Rooms: 18` | tab | bonus, skill |
| `Water Board: [✔]` / `[✖]` / `[✦]` | tab | puzzles solved, failed, open |

Score = skill + exploration + speed + bonus, the community formula from the wiki (marked "Confirm"
there), assuming the boss dies and open puzzles count as failed:

- skill = 100 − 2 per death − 14 per failed or open puzzle (min 20)
- exploration = 60 × rooms cleared + 40 × secrets found / the floor's secret requirement
- speed = 100 until the floor's allowance + 8 minutes, then the wiki's steps
- bonus = crypts (max 5) + 2 for a mimic on F6/F7 (seen from a "Mimic killed!" party message)

HUD widget `dungeons.score`, no title (the sidebar shows the floor and the run time): `Score 287 S`
and `Secrets +6` (amber while secrets are missing) on the HUD; crypts, deaths, puzzles, full speed,
PB and the run time while the HUD details key (Left Alt) is held and in the editor. It fades after
10 s without a change of score, secrets, crypts, deaths or puzzles, and stays while it shows a
warning. Alerts once per run at S (chat) and S+ (title, chat,
sound); settings `dungeons.score.s_alert`, `dungeons.score.s_plus_alert`. Values:
`dungeon.floor`, `dungeon.seconds`, `dungeon.score`, `dungeon.rank`, `dungeon.secrets_needed`,
`dungeon.crypts`, `dungeon.deaths`, `dungeon.puzzles`, `dungeon.full_speed_left`. Trigger
`dungeon.score_reached` (`score` 270 or 300).

## Callouts (`dungeons.callouts`)

| Chat line | Callout | Trigger |
| --- | --- | --- |
| `Player1 has obtained Wither Key!`, `A Blood Key was picked up!` | title `Wither Key` + bell | `dungeon.key` |
| `[BOSS] The Watcher: That will be enough for now.` | title `Blood spawned` | `dungeon.blood_spawned` |
| `[BOSS] The Watcher: You have proven yourself. You may pass.` | title `Blood done` | `dungeon.blood_done` |
| `PUZZLE FAIL! ...` | title `Puzzle failed` | `dungeon.puzzle_failed` |
| ` ☠ ... became a ghost.` | warning sound | `dungeon.death` |

Each has a switch: `dungeons.callouts.keys`, `.blood`, `.puzzles`, `.deaths`.

## Run stats (`dungeons.stats`)

On `Team Score: 287 (S)` at the end of a run: counts the run in tracker `dungeons` (`runs`,
`runs_f7`, `score_f7`, `s_plus_f7`), keeps the best time per floor in the setting
`dungeons.stats.best.<floor>` (seconds) and says `New best on F7: 6:30` when it improves
(`dungeons.stats.pb_alert`). Values `dungeon.best_seconds`, `dungeon.runs_session`,
`dungeon.last_score`; trigger `dungeon.run_finished`.

## Next (part 2)

Puzzle solvers (show only), Croesus and chest profit with prices, F7 terminal highlights, room
detection and the map. Solvers need world block reading, which the API does not offer yet.
