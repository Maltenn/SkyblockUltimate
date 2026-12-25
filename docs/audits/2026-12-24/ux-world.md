# World: easy to use without the docs (#1375)

Covers `features/world`: Diana, the Rift, waypoints, routes, areas, Hoppity eggs, souls and relics. Not played: the wording is
checked against the code and by tests only.

## What was confusing, and what changed

| Kind | Before | After |
| --- | --- | --- |
| Name says something else than the code | "Big message for a new best" (it is a notice at the edge) | "Small notice for a new best" |
| Wrong unit | "Hide upgrades above, coins (0: none)", but 5 meant 5 million | "Hide upgrades above, million coins", with "0 is off." below |
| Numbers with a code | "Your Tracking (-1: read it)" | "Your Tracking", with the -1 explained in the description |
| Name nobody would look for | "Walked paths" | "Guide lines around walls" (the old name still finds it) |
| Abbreviations on cards | "LS", "~2", "0s", "share ~ok" | "(shared)", "within 2 m", "0 seconds", "loot share likely safe" |
| Two words for one thing | "Profile", "this term" | "All time", "This event" |
| Internal ids in chat | "Bank (deep_caverns)" | "Bank (Deep Caverns)" |
| Errors that only gave the usage | "Use /sbu route jump <stop>" | "Say which stop, like /sbu route jump 5" |
| Dead ends | "No Diana event saved for year 400" | The same, plus the years that are saved |
| Color alone | A new best Magic Find was only highlighted | " · new best" beside it; dry streaks say "dry" |
| Data sources in tooltips | Diana gear named files of other mods and formulas | Stat names in words |

About 100 names and descriptions changed. Setting ids, choices and defaults did not. Search has 25 more queries in
`settings-queries/world.txt`.

Small behavior fixes, with tests changed where they covered them:

- Importing Enigma Souls or Skyblocker's Fairy Souls always answers in chat, also when nothing was imported.
- `/sbu relics` takes capital letters. `/sbu crown reset event` is a second name for `reset term`.
- The route card has its own line for skipped stops, and only when there are any.
- The Fairy Souls card no longer credits a source on screen (rule 4 in CLAUDE.md).

## Left as it is

- "Forget the places now" for Blood Effigies works only in the Rift. Switched on elsewhere, it stays on until the next visit and
  then clears the places. The description says so.
- The loot share percentage for rare Diana mobs comes from other mods and is not checked live. It is called an estimate.
- `playtest.json` still uses the titles "Walked paths" and "Diana loot" for the features called "Guide lines around walls" and
  "Diana profit". Outside this area.

## Needs Marc's choice

- The Diana lobby warning plays the warning sound by default. Players joining is minor news, so by quiet rule 2 a soft sound or
  none would fit. Sounds were not to be changed in this work.

## Requests for shared files

- `setting_word.range` and `radius` in `sbu_shared` say "Distance in blocks"; the word list wants "Distance, blocks".
- `rows`, `hud_rows` and `max_rows` say "Rows on the card"; the word list says "line".
- `combat.shuriken.names.desc` speaks of "Diana mob info". The feature is called "Diana mob health".
- `SbuCommands.line` says "Guide line is off. /sbu settings guide line". The area guide now says "Turn on Guide line first: ...".

## Second reader

- `/sbu area` named the switch "Guide line"; it is called "My own guide line".
- `/sbu paths` answers with `clear`, the word the help shows.
- The test for `(hub)` in small letters is back beside `(Hub)`.
- The line ends with one word everywhere: `/sbu line off` says "Line ended" and "No line to end", as `/sbu area off` does.
- Card lines over 45 letters shortened: the warp card ("No known warp is closer. Using one learns it") and three Diana gear notes.
- Playtest steps quote the new words (Fairy Souls, Zone borders).
