# Marc's feedback on round 15 (2026-12-21)

Round 16 brief: "Another round of options first". Only the sounds and the size of the pause menu card are
still open. Mocks: `mocks/r16.html` (`#sounds`, `#pause`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Tab list | Two halves, colour edges, 80 %; "Clean now" | Decided |
| Branch with many options | Two columns | Decided |
| Title screen | Build this: Huge, Blocks letters | Decided |
| Dungeon card | This is it | Decided |
| Together | They match | Decided |
| Pause menu | Above the level, Blocks letters; more even, perhaps the profile larger than the name | `#pause`: three balances next to round 15's; recommended: Profile first |
| Sounds | Switch: Click and note. Open and close: Air and a note. Level up: his pick, but "something much quicker and different for the level ups drops", rework the rare mob, use the satisfying clicks in more places, keyboard sounds when typing, a click when picking up items | `#sounds`: a small screen to try them on, plus new options for typing, items, clicks, level up, rare drop, huge drop and rare mob |

## Built from the settled answers

| Part | Where | Notes |
| --- | --- | --- |
| Boss bars | `BossBarStyle`, `BossBarText` | Name left, value right; mining event names shortened from proven patterns; other bars show how full they are |
| Pop-ups | `Alerts.notice`, `AlertCenter` | News ("Inventory full", "Outbid") is a card with a picture at the top right for at least 3 seconds. Lines that need a reaction this second ("REEL", boss moves) stay near the crosshair, now plain outlined words without the box |
| Title screen | `VanillaMenus`, `HypixelJoin` | As picked: Huge, Blocks |
| Tab list | `TabSheet`, `TabHalves` | Two halves |
| Settings | `SettingsPage` | Branch lines; above five settings, short switches share a row. Sliders, choices and texts keep the whole width so no name is cut |

| Pause menu | `VanillaMenus`, `MenuIcon` | Profile first card; Advancements, Statistics, Friends, Report players and Report bugs as pictures with tooltips, the last button holds the rest |
| Sounds | `MenuSounds`, `UiSound` | Marc's set, bundled as ogg (145 KB). Settings: menu sounds, item sounds, our alert sounds, typing (off), volume |
| Dungeon card | `DungeonCard` | One card; see [dungeons.md](../../dungeons.md) |

## The new sounds

- **Quick rewards:** level up 0.3 to 0.5 s, rare drop 0.6 to 0.8 s, huge drop 1.2 to 1.3 s (round 15: 1.7 to
  3.8 s). They start on a click and land at once; no swells.
- **Typing:** five key sets with 5 to 7 different presses, plus space, delete and Enter. A set never plays
  the same press twice in a row, and pitch and level move a little each time.
- **In the mod:** typing sounds in chat, search and signs only play for keys that change the text, follow
  the game's sound sliders and have their own switch. Item sounds play for a real pick-up or put-down, never for
  a click Hypixel cancels. Whether typing is on by default is asked in the review.
