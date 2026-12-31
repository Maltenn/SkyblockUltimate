# Guided playtest

`/sbu playtest` walks you through everything the mod still needs to have tested on live
Hypixel SkyBlock, one step at a time. Each step only says where to go and what to do. **You record
your screen while you play**; you don't judge anything. Afterwards `tools/playtest/frames.py`
cuts the video into stills for each step, and a reviewer (usually the assistant) looks at them and
checks that the mod's numbers and warnings match the game. While you play, the mod also keeps
`/sbu record` running, so every menu and line you pass is captured for the text checks, and it
notes when each step starts and ends, which is how the video lines up with the steps. Issue #425.

Marc chose this on 2026-12-17: most checks are "do these numbers match", which is quicker to see
in a video than to describe out loud. The microphone (`/sbu playtest mic on`) still works for
anyone who wants to talk through it; see "Voice notes" below.

For a remark while just playing, without a playtest, use [in-game notes](notes.md): the same `\` key or
`/sbu note <text>`.

The mod only shows the way. It never moves, clicks or sends a command for you, so this is safe
under Hypixel's rules. Nothing is uploaded.

## Short on time: the quick run

`/sbu playtest start quick` is one run of about an hour that holds what unblocks the most, best first
(issue #1112). **Stop whenever you like:** every step stands on its own, and the first three (27 minutes)
settle the most. It only asks for views; the log and the video do the rest.

| Step | Minutes | What it settles |
| --- | --- | --- |
| 1 Menus | 8 | Lore no reference mod reads: accessory bag (9 texts), Farming Fortune (10), Heart of the Forest and Mountain, Hunting Box, Attributes, Loadouts |
| 2 One dungeon run (F7, else F5) | 12 | The largest open area: 54 rows in [better-than.md](../better-than.md) wait for a run. Score formula, rejoin, Livid, early devices, Goldor's cycle, chests |
| 3 Garden round | 7 | 33 rows: visitors, plots, composter, SkyMart, Anita and Phillip |
| 4 Hub round | 8 | Bazaar coins before or after tax, Museum clicks and Armor Sets, power stones (6 texts), tuning |
| 5 Crimson Isle and one Kuudra run | 10 | What the supply Giant holds (#837), the drop tag, build progress, faction quests, Dojo menu |
| 6 One slayer boss | 6 | Maddox menus (5 texts), rewards, kill time and profit |
| 7 The Rift | 5 | Rift Guide chapters (7 texts), Crux names |
| 8 Galatea | 5 | Both coupon shops, tree and wood cards |
| 9 Dwarven Mines | 5 | Commissions, Forge, gem veins |
| 10 Limbo and one warp | 2 | Time away, and whether the chat tab survives a warp |

"Rows" and "texts" are counts of 2026-12-23: rows marked as waiting for a live check, and text patterns
marked `UNVERIFIED`. The minutes are estimates; nobody has played it yet. Diana, Hoppity, the winter island and other events are not in it: they
depend on the calendar and have their own steps in `events`.

**Only the game texts, without a panel?** [Unproven texts](../unproven-text.md) lists what no recording proves, with a walk of
14 stops for `/sbu record start`. Every row names the step here that visits it.

## How long it takes

You can split it by area, over several days or between Marc and Lucas. Progress is saved in
`config/skyblockultimate/playtest.json`, and `start` picks up at the first step not done yet.

| Area (`/sbu playtest start <id>`) | Where | Steps (required / all) | Minutes (required, with optional) |
| --- | --- | --- | --- |
| `hub`: everyday HUD values, skills and pickups, AH, Bazaar, protection, storage, menus, tooltips, search, cooldowns, chat tools, waypoints, settings | Hub | 24 / 159 | 29 to 31 |
| `combat`: mobs, slayer quest and boss, Zealots (Voidgloom and Blaze optional) | Hub, End | 4 / 43 | 15 to 30 |
| `fishing`: bobber, bites, catches, crowd (rare and trophy optional) | any water | 2 / 29 | 10 to 20 |
| `mining`: commissions, HotM, Forge (Hollows and Glacite optional) | Dwarven Mines | 3 / 40 | 15 to 25 |
| `foraging`: trees, Heart of the Forest (beacon and hunting optional) | Galatea | 2 / 31 | 8 to 15 |
| `garden`: overview, farming, visitors, composter (pests optional) | Garden | 7 / 34 | 17 to 21 |
| `dungeons`: Dungeon Hub, one run (puzzles and terminals optional) | Dungeon Hub | 9 / 37 | 18 to 35 |
| `crimson`: miniboss timers (Kuudra optional) | Crimson Isle | 2 / 23 | 10 to 20 |
| `rift`: Rift time, Rift Guide, Enigma Souls | The Rift | 2 / 25 | 15 |
| `quick`: the short run above; not part of the whole route | all over | 10 / 10 | 68 |
| `events`: Diana, Chocolate Factory, Strays and Hitman, Hidden Jerry, Frozen Treasure, Island Beacon, effects, winter gifts (all optional) | depends | 0 / 45 | 0 to 20 |
| `world`: Fairy Souls (optional) | Hub | 0 / 1 | 0 to 3 |
| `items`: recipe book, shopping list (all optional) | any island with a Bazaar | 0 / 2 | 0 to 3 |

That is **55 required steps of 479** in 12 areas, not counting `quick` (counted 2026-12-25). The minutes are older: about
**2.3 hours** for what was required when the route had 174 steps. Nobody has timed the optional steps added since, so the
second number is far too low where an area has many.
The optional secret chime checks fit inside the same 18 to 35 minute dungeon run.
**A run only holds the required steps** (since the first walkthrough, 2026-12-21): `/sbu playtest start hub full`
adds the optional ones, and `events` has nothing else, so it always shows them. Fewer steps also switch on
fewer features at once. Steps never ask you to "record" or "capture" a line of text: the log does that by itself.
The 2026-12-21 pattern re-audit added its live checks to existing steps rather than new ones
([audit summary](../audits/2026-12-21/README.md#what-still-needs-a-live-test)).
`/sbu playtest` in game prints the areas with your progress; its minutes come from the same old estimates. A good first session is `hub` (about 30 minutes).

## Before the first session (10 minutes, once)

1. Install the newest test build as in [recording.md](recording.md), step 1.
2. **Screen recorder:** OBS (Display Capture or Game Capture of Minecraft) or the Xbox Game Bar
   (Win+Alt+R). Keep the default file names: they hold the start time, which lines the video up
   with the steps. Record at least 1080p and 30 fps so numbers stay readable. Turn the game's GUI
   scale up a step if text looks small in a test clip.
3. **For the review, on the PC with the video:** Python 3.10 or newer and ffmpeg
   (`winget install ffmpeg`). Both are already on Marc's PC.

## Playing it

1. **Start the screen recording first.** Then join SkyBlock and run `/sbu playtest start` for the whole route, or `/sbu playtest start garden`
   for one area. Tab completes the area names. Add `full` for the optional steps.
2. **Nothing to set up:** starting a run turns on every feature its steps test, as a temporary
   override on top of your settings. Nothing is saved, and `/sbu playtest stop` (or closing the
   game) puts your own settings back. A feature the remote kill switch turned off stays off.
   Each step says exactly where to go and what to do.
3. The steps panel stays open at the top left the whole run, so you can play while reading it:
   numbered things to do. Do them, **hold each view for about 2 seconds** (an open menu, a hovered
   tooltip, the cards next to a game number) so a still frame catches it, then press `]`. What to
   check stays off screen; the reviewer checks it on the video. During a run the HUD shows only
   that panel and the cards the current step tests, fully open and side by side in columns, never
   on top of each other. The rest of the HUD comes back when the run stops. Chat only gets the step
   title. How things look is not part of the playtest; the visual overhaul covers that.
4. Keys, rebindable in Controls under Skyblock Ultimate:

   | Key | What it does | Command |
   | --- | --- | --- |
   | `]` | step done, next step | `/sbu playtest next` |
   | `[` | previous step | `/sbu playtest back` |
   | `\` | something looks off: flags this moment for the reviewer | `/sbu playtest mark [note]` |
   | | skip a step you cannot do (it stays open) | `/sbu playtest skip` |

5. `/sbu playtest stop` ends the session and saves everything. Closing the game, or a crash, also
   keeps everything up to that moment; `start` again picks up at the first step not done. Then stop
   the screen recording. One video may hold several sessions, and one session may span several
   videos: the review tool matches them by time.

Steps marked **(if you can)** depend on your profile or on timing, such as a mayor, an event or
a rare spawn. Skip them with `/sbu playtest skip`, or with `]` once you have seen what you can.
`/sbu playtest reset` clears all progress.

## The files

Everything is in the instance's `minecraft/skyblockultimate/recordings/` folder. One session
writes these files, all named after its start time:

| File | What |
| --- | --- |
| `<time>.jsonl` | the normal recording: what the game showed (has other players' names) |
| `<time>.playtest.jsonl` | step changes, marks, captures and microphone events, each with the wall clock |
| `<time>.wav` | your voice (16 kHz mono), only with the microphone on; `-2`, `-3` if it restarted |
| `<time>.report.md` / `.report.json` | the voice report, made by `report.py` |
| `<video>.review/` (next to the video) | frames per step and `review.md`, made by `frames.py` |

## Reviewing the video

```
python tools/playtest/frames.py "E:/Videos/2026-12-17 15-08-49.mp4"
```

It finds the playtest in the Prism instance "SkyblockUltimate-Dev" that overlaps the video, takes
a frame every 2 seconds of each step plus three frames around each `\` flag, and writes them with
`review.md` into `<video name>.review/` next to the video. `review.md` lists each step with what was
done, what to **check**, and its frames. Options: `--log` for another marker file or folder
(for our own launcher: `%APPDATA%/io.github.maltenn.skyblockultimate.launcher/instances/skyblock/minecraft/skyblockultimate/recordings`),
`--start "2026-12-17 15:08:49"` when the file name has no time, `--offset 1.5` (seconds) if the
panel in the frames is a step ahead or behind, `--every 1` for more frames.

Then the reviewer opens each frame and, for each **check** line, writes pass, fail (with what the
game showed against what the mod showed) or "not visible" (the step needs to be shown again). The
panel's header in every frame (area and step number) confirms the frames belong to that step.
Assistants follow "Playtest reports" in [working-together.md](working-together.md).

## Voice notes (optional)

Run `/sbu playtest mic on` in game to record your voice with the steps. The choice is remembered,
but the microphone only records during a playtest, using Windows' default recording device. While
it records, the panel shows a red **● mic** chip; if it hears nothing for 15 seconds the chip turns
yellow. To turn it into a per-step report, install `pip install faster-whisper` once, then use the
report tool below.

## Making the voice report

```
python tools/playtest/report.py
```

With no arguments, it takes the newest playtest from the Prism instance "SkyblockUltimate-Dev". You
can also pass a folder or a `.playtest.jsonl` file. Useful options:

- `--model medium` for better accuracy (slower), `--model base` for speed. The default is `small`.
- `--language auto` if you mix languages. The default is English.
- `--audio obs.mkv --audio-start "2026-12-17 20:15:03"` to use a recording from OBS or a phone
  instead of the mod's microphone. Give the local time that recording started. If remarks land a
  little early or late, add `--audio-offset 2.5` to shift them (in seconds).
- `--no-audio` for steps, marks and captures only.

The report has a table first: time spent, remarks, marks and captures per step. Then each step
gets a section with its features, its questions and everything you said, with timestamps.
Remarks made between steps get their own section. Steps of the area you never reached are listed
at the end. The transcript is cached as `<audio>.transcript.json`, so running the tool again is
quick.

## Sending it back

Tell the assistant where the video is (for example "review the playtest video in E:/Videos").
It runs `frames.py` on your PC and checks the frames, following "Playtest reports" in
[working-together.md](working-together.md). The video, its frames and the `.jsonl` recording show
other players' names: they stay on your PC and never go into the repository (the recording is
handled as in [recording.md](recording.md), section 3). Lucas: the same with your assistant.

## For developers

- The route is data: `domain/src/main/resources/skyblockultimate/playtest.json`. A copy saved as
  `config/skyblockultimate/playtest-route.json` replaces it at the next start, without a new build
  (an invalid file is logged and ignored) (areas, then steps
  with `title`, `where`, `todo`, `judge`, `features`, `enable` and `optional`). `enable` lists the
  feature ids (`@RegisterFeature`) the run switches on; the test fails on an unknown id. `features` names
  [parity.md](../parity.md) rows. `judge` lines are things to verify against the game (numbers,
  warnings, what a feature finds), never opinions on looks; `PlaytestTest` fails on an unknown row or on a line longer than
  60 characters. When a feature lands that needs a live check, add it to a step.
- Texts nobody could prove are rows of `docs/audits/2026-12-24/text/unproven.tsv`; `tools/playtest/unproven.py` builds the page from
  them (`--add`, `--settle`, `--settled`) and its test fails when a row names a step that is gone. A pull request
  changes the table only; a review round builds the page.
- Code: `domain.playtest` (`PlaytestScript`, `Playtest`, `PlaytestLog`), `platform/PlaytestHost`
  (panel, keys, marker file; it sets `HudRuntime.setFocus` to the panel plus the step's `enable` ids,
  which shows only those cards, never folded, in non-overlapping columns from the top left) and `platform/MicRecorder` (Java Sound API, header rewritten every
  3 seconds so a crash still leaves a playable file). The report tool is `tools/playtest/report.py`,
  standard library only, with `faster-whisper` or `openai-whisper` used when installed. Tests:
  `python -m unittest discover tools/playtest/test`.
- Marker file format (one JSON object per line; `wall` is epoch ms, `tick` the recording tick):
  `session` (recording, scope, steps), `step` (step, area, title, position, of, judge,
  features), `left` (step, how: done, skipped, back, stopped), `mark` (note), `captured` (key,
  hint), `mic` (state: on, off or failed; file, rate, detail), `end` (reason).
- Not tried on a live server yet: the microphone on Marc's Java runtime (if it lacks
  `javax.sound`, chat says so and OBS is the fallback), and the default keys on non-US keyboards. Minecraft 26.x key codes are not GLFW's (a raw 93 became
  keypad 5), so always use `InputConstants` names.
