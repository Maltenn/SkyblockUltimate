# In-game notes (`/sbu note`)

See something wrong, or something that should not have popped up? Write it down without leaving the
game. Each note is saved with a picture of the screen and what the mod was showing, so nobody has to
search a long recording for it. Issue #794.

## Writing one

- **Press `\`** (rebind it in Controls: "Note this moment"). The picture is taken at that instant,
  then a small box asks what you noticed. Under it are the cards and alerts of the last minute, also
  the ones that are already gone: click one to say "this one". **Enter** saves, **Esc** drops it. It
  works in menus too, and the menu comes back afterwards.
- **Or type `/sbu note pest timer showing in the Hub`** in chat. The picture is taken as soon as
  `/sbu note` stands in the chat box, not when you finish typing. `/sbu note` alone opens the box.
- `/sbu notes` says how many are waiting and opens their folder.

"Noted" on the screen means it is saved. If a menu opens while you are typing, what you had is
saved. During a [guided playtest](playtest.md), `\` still marks the moment without asking for
words, and `/sbu note` adds its text to the playtest's own log as well.

## What is saved

In the game folder, under `skyblockultimate/notes/` (for our launcher that is
`%APPDATA%/io.github.maltenn.skyblockultimate.launcher/instances/skyblock/minecraft/skyblockultimate/notes`):

| File | What |
| --- | --- |
| `<time>.json` | your words, what you pointed at, the place, the open menu, the cards on screen and gone in the last minute with their text, each alert and sound with the feature it came from, and the `/sbu diagnostics` report |
| `<time>.png` | the screen, before the note box opened |
| `<time>.jsonl` | the last minute of what the game sent, in the format of `/sbu record`, with no recording running |

**Nothing is sent anywhere.** The files show other players' names, so they stay on the PC: never
commit them or paste them into an issue.

## Turning notes into fixes (assistants)

On the PC that has the notes:

1. `python tools/playtest/notes.py` lists every open note from our launcher's instance and the Prism
   dev instance, with the source file of each feature that spoke or showed a card. `--notes <folder>`
   reads another folder.
2. **Open the picture** of each note before deciding what it is about. "Points at" is the player's own
   pick; without one, the alerts and cards just before the note are the first suspects.
3. **Reproduce it.** The `.jsonl` starts with the state from before its minute (server, island,
   sidebar, tab list, open menu), so it replays through the test kit: `Recording.read(path)` and
   `ReplayHarness`. For a fixture in the repository, scrub it first with `tools/scrub_recording.py`
   as in [recording.md](recording.md), section 3.
4. Fix it, or open an issue for something bigger, in your own words. Then
   `python tools/playtest/notes.py done <id> --why "PR 800"` moves the note to `done/`, so what is
   listed is always what is left.

## For developers

- `platform/NoteHost` takes the moment and writes the files; `platform/ui/NoteScreen` and
  `core.note.NotePage` are the box; `core.note.NoteDraft` is the file format; `core.note.CardLog`,
  `core.alert.AlertLog` and `domain.fact.FactWindow` remember the last minute. The memory is bounded
  (60 cards, 60 alerts, 4,000 facts) and nothing touches the disk until a note is saved.
- `AlertCenter.forFeature` tells the log whose alert it is, so a new feature needs nothing extra.
- Tests: `NotePageTest`, `NoteDraftTest`, `CardLogTest`, `FactWindowTest`, and `NotesGameTest` with
  the real keys: `./gradlew :platform:runClientGameTest -PsbuNotes`.
