# Launcher interface (2026-12-23)

Read whole: `launcher/ui/index.html`, `main.js`, `style.css`, `style/look.js`, `style/style.js`, `style/scene.js`,
`style/look.css`, `launcher/core/src/style.rs`, the commands in `launcher/app/src/main.rs`, and the mod's `StyleCode`,
`StyleRequest`, `SavedStyles` and `Styles`. The page was driven in Chromium against a stand-in for the backend with the
same command names, argument names, answers and error texts. That is not the real thing: the WebView2 window on Windows,
real downloads and a real sign-in were not run.

The tests are `tools/launcher/test/ui.test.mjs` (29) and `style.test.mjs`. Every row below failed on the old page first.
Eight screens (hub, Settings, Mods, looks, a picked look, two tour pages, last page) are the same pixel for pixel as before.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| Hub, Play (high) | Any refresh in the middle of an install or start (the background sign-in finishing is enough) unlocked Play again: two installs could write the same files. Repair could also run beside Play, and **while the game ran** | One job at a time; Play and Repair stay locked until it ends, Repair also while the game runs |
| Hub, Stop (high) | Pressing Stop on Windows showed "Crashed (exit code 1)." in red, because a killed game ends with code 1 | Our own Stop is no crash; a real crash still says why |
| Look page (high) | A look that could not be written (disk full, no access) still said "All set. Your game starts like this." | Says "Not saved" with the reason; Done tries again, and the hub says so if that fails too |
| Mods, offline (high) | Starting the launcher offline said "Nothing published yet. The first release is on its way.", and never looked again until a restart | Says it can't reach the server; opening Mods, or a good Play or Repair, tries again |
| Whole window | F5, Ctrl+R or the menu's Reload forgot the running game: no Stop, no play time | Reloading is off (paste by right click still works; dev builds keep the menu) |
| Hub | A game gone before Play answered left "Stop" up for good | Shows Play and the reason |
| Hub | Progress arriving after the end wrote over "Installed. Press Play." | Ignored once the job is over |
| Hub | An older answer to `overview` could replace a newer one (signed out, then "signed in" again) | Only the newest counts |
| Hub | A second click during sign-in started another one, which failed on the busy port and hid "Continue in your browser" | One at a time |
| Hub | If the settings file could not be written on the first start, the page never filled in | Works, and says what failed |
| Hub, errors | A failed download showed `https://long/address: io: ...` | "Can't reach <host>. Check your connection." The full text is on hover |
| Play time | A session over midnight counted wholly for the day it ended; a damaged value left the page stuck on "Stop" | Each part on its own day; damaged values start again |
| Settings | Errors (window size, memory, folder) appeared on the hub, behind the dialog | Shown in Settings |
| Settings | Repair said "All good" even when a file was in the way | Names the skipped files |
| Settings | A refused Java argument and its red error were still there when Settings opened again | Shows what is saved |
| Mods | A switch that could not be saved said nothing | The reason stands at the top |
| Codes | A code with a number out of range (made by hand) was accepted here and then silently refused by the mod | Refused in both, with the same words |
| Look page | "That code is not complete" stayed after the code was deleted | Goes away with it |
| Look page | A style from a newer mod showed as "Pick one" | Shows its name or "Your mix" |
| Look page | More saved styles than fit could not be reached with a mouse (no scroll bar) | The wheel scrolls the row |
| Look page, keyboard | Every step threw the keyboard back to the start of the page; Tab on "Hold to compare" left the old look standing | Focus stays, or goes to the next step's main button |
| Offline account (dev builds) | Enter pressed Cancel, Cancel needed a valid name, Escape signed in with the last name | Each does what it says |

## Launcher and mod agree

- `style-builder.json` equals the mod's file (`style.test.mjs`), and `looks.json` equals the mod's current looks (`LooksTest`).
  Both checks existed already, run in CI, and pass today.
- New check: each number in a code has a slider whose range the launcher now enforces, as the mod does.
- 24,000 random codes (good, damaged, cut short, from older tables, out of range with a right checksum) were read by the real
  Java codec and the launcher's: same style, or the same refusal in the same words, every time. A one-off run, not in the suites.

## Checked, nothing to fix

- Page code in names, mod ids, saved style names, crash texts and errors: only ever shown as text; no element is made from it.
- Command names, argument names (`onPlay`, `text`, `mb`), option values (`fullHd`, `own`, `microsoft`) and events match `main.rs`.
- Listeners do not pile up when pages open and close; the timer behind Customize ends with its page.
- 820 x 540 with a 16-letter name, a 20-letter style and all tour pages: nothing is cut off.
- `style.rs`: request, worn and saved files; a broken `styles.json` counts as empty, as in the mod. No change.

## For the owner of `launcher/app` and `launcher/core`

Seen while reading `main.rs`; not changed and, unless noted, not reproduced.

1. **Expired sign-in (high).** `play` uses the stored account as it is. `expires_at` is never compared with the time, and
   `refresh` runs only at start. A launcher left open past the token's life starts a game that cannot join Hypixel. Refresh in `play` when it is near its end.
2. **Playing offline or during a Mojang, Fabric or GitHub outage (high).** `own::prepare` always fetches the version list, so an installed game
   does not start without a network. Fall back to what is on disk.
3. **No lock in the backend.** `install` does not check for a running game or another install, and `play` checks "already running" long before it
   sets `game`. The page now prevents it; the backend should too.
4. **Sign-in cannot be started again for 5 minutes** after the browser tab is closed: the first attempt holds the port. Needs a cancel command,
   or let a second `sign_in_microsoft` end the first. The page now keeps saying "Continue in your browser" meanwhile.
5. **Updates.** `play` installs the manifest read at the launcher's start; docs/launcher.md section 8 says it is checked before every Play.
6. **`restore_account` against the player.** If it answers after the player signed in with another account, it replaces that account and its kept token.
7. `overview` should say whether the game runs, and `stop_game` should mark the exit as wanted, so both survive anything the page forgets.
8. One unreadable value in the launcher's `settings.json` resets all of it, the last serial (rollback protection) included.

## Needs a live check or a decision

- On Marc's PC: Stop shows no crash line; F5 does nothing; right click pastes into the code box.
- CI skips the page tests, because Playwright is not installed there. One step in `build.yml` (`npm i -g playwright` and
  `npx playwright install chromium`) would run them; that is a workflow change, so it is left as a choice.
