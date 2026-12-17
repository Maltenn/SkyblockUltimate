# Guided playtest with voice notes

`/sbu playtest` walks you through everything the mod still needs to have tested on live
Hypixel SkyBlock, one step at a time. Each step says where to go, what to do and what to judge
out loud. While you play, the mod keeps `/sbu record` running, so every menu and line you pass is
captured for the text checks. It also notes when each step starts and ends. If you turn the
microphone on, your spoken comments are saved to a file on your PC. Afterwards
`tools/playtest/report.py` transcribes that file on your PC and files every remark under the step
you made it in. Issue #425.

The mod only shows the way. It never moves, clicks or sends a command for you, so this is safe
under Hypixel's rules. The microphone is off until you turn it on. While it records, the playtest
card shows a red **● mic** chip, and chat tells you the file it writes. Nothing is uploaded.

## How long it takes

You can split it by area, over several days or between Marc and Lucas. Progress is saved in
`config/skyblockultimate/playtest.json`, and `start` picks up at the first step not done yet.

| Area (`/sbu playtest start <id>`) | Where | Minutes (required, with optional) |
| --- | --- | --- |
| `hub`: everyday HUD values, skills and pickups, AH, Bazaar, protection, storage, menus, tooltips, search, cooldowns, chat tools, waypoints, settings | Hub | 28 to 30 |
| `combat`: mobs, slayer quest and boss, Zealots (Voidgloom and Blaze optional) | Hub, End | 15 to 30 |
| `fishing`: bobber, bites, catches, crowd (rare and trophy optional) | any water | 10 to 20 |
| `mining`: commissions, HotM, Forge (Hollows and Glacite optional) | Dwarven Mines | 15 to 25 |
| `foraging`: trees, Heart of the Forest (beacon and hunting optional) | Galatea | 8 to 15 |
| `garden`: overview, farming, visitors, composter (pests optional) | Garden | 16 to 20 |
| `dungeons`: Dungeon Hub, one run (puzzles and terminals optional) | Dungeon Hub | 18 to 35 |
| `crimson`: miniboss timers (Kuudra optional) | Crimson Isle | 10 to 20 |
| `rift`: Rift time, Rift Guide, Enigma Souls | The Rift | 15 |
| `events`: Diana, Chocolate Factory, Hidden Jerry, Island Beacon, effects (all optional) | depends | 0 to 15 |

That is about **2.25 hours** for the required steps (54 steps in all) and **3.75 hours** with every optional one.
`/sbu playtest` in game prints the same table with your progress. A good first session is `hub` (about 30 minutes).

## Before the first session (10 minutes, once)

1. Install the newest test build as in [recording.md](recording.md), step 1.
2. **Microphone:** in game, run `/sbu playtest mic on` once. The choice is remembered, but the
   microphone only records during a playtest. It uses Windows' default recording device. Pick
   your headset in Windows Settings > System > Sound > Input. Also check that Privacy > Microphone
   allows desktop apps. If the mic hears nothing for 15 seconds, the chip turns yellow and chat
   tells you.
3. **Transcription, on the PC that will make the report:** install Python 3.10 or newer, then
   `pip install faster-whisper`. The first run downloads the Whisper model, once (`small` is about
   500 MB). After that, everything runs offline on your PC.

## Playing it

1. Join SkyBlock and run `/sbu playtest start` for the whole route, or `/sbu playtest start garden`
   for one area. Tab completes the area names.
2. **Nothing to set up:** starting a run turns on every feature its steps test, as a temporary
   override on top of your settings. Nothing is saved, and `/sbu playtest stop` (or closing the
   game) puts your own settings back. A feature the remote kill switch turned off stays off.
   Each step says exactly where to go and what to do.
3. The steps panel stays open at the top left the whole run, so you can play while reading it:
   numbered things to do, then what to verify (**check**: does the mod's number or warning match
   the game?). During a run the HUD shows only that panel and the cards the current step tests,
   fully open and side by side in columns, never on top of each other; no key to hold. The rest
   of the HUD comes back when the run stops. Chat only gets the step title. How things look is
   not part of the playtest; the visual overhaul covers that. Talk freely the whole time: what looks wrong,
   what you would change, what feels great.
4. Keys, rebindable in Controls under Skyblock Ultimate:

   | Key | What it does | Command |
   | --- | --- | --- |
   | `]` | step done, next step | `/sbu playtest next` |
   | `[` | previous step | `/sbu playtest back` |
   | `\` | mark this moment (e.g. "look at this!") | `/sbu playtest mark [note]` |
   | | skip a step you cannot do (it stays open) | `/sbu playtest skip` |

5. `/sbu playtest stop` ends the session and saves everything. Closing the game also saves.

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
| `<time>.report.md` / `.report.json` | the report, made by the tool below |

## Making the report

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

The report has your own words and no game data, so it can go to the assistant as it is. The `.jsonl`
recording still has other players' names: handle it as in [recording.md](recording.md), section 3.

- **Marc:** tell your assistant "process the playtest report". It follows "Playtest reports" in
  [working-together.md](working-together.md).
- **Lucas:** the same with your assistant, or post the `.report.md` in `#dev-chat`.

## For developers

- The route is data: `domain/src/main/resources/skyblockultimate/playtest.json`. A copy saved as
  `config/skyblockultimate/playtest-route.json` replaces it at the next start, without a new build
  (an invalid file is logged and ignored) (areas, then steps
  with `title`, `where`, `todo`, `judge`, `features`, `enable` and `optional`). `enable` lists the
  feature ids (`@RegisterFeature`) the run switches on; the test fails on an unknown id. `features` names
  [parity.md](../parity.md) rows. `judge` lines are things to verify against the game (numbers,
  warnings, what a feature finds), never opinions on looks; `PlaytestTest` fails on an unknown row or on a line longer than
  60 characters. When a feature lands that needs a live check, add it to a step.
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
