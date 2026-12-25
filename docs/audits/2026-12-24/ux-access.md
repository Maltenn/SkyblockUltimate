# Usability: accessibility (2026-12-24)

Read: `core/ui`, `core/hud`, `core/alert`, `platform/ui`, the drawing hooks in `platform`, and every `sound(` and raw
color in `features`. Checked by unit tests; nothing was run in the game. With every option off the pictures are meant to
be the same: the theme objects and marks are then the very same instances (tested), and no screenshot was compared.

## Changed

| | Before | Now |
| --- | --- | --- |
| Good and bad for a color-blind player | Success and danger 7 apart (deuteranopia), success and information 6 (tritanopia) | **Color-blind safe colors**, off by default: 18.5 at worst. One set serves all, so one switch |
| Where it counts | | Tones, meters, boss bars, our fixed shades in cards and world marks, every mark on an item slot |
| Reduce motion | Zoom, sliding world marks, the Crop Fever items and glow, the save animation and tooltip scrolling still moved | They are there at once, or not shown (falling items, save animation) |
| Custom look off | Reduce motion was silently off too | It still counts |
| Hide Lightning Flashes | Our health bar flashed on a hit | It does not |
| High Contrast (the game's option) | Ignored | Quiet text as bright as the main text, clear borders, solid cards |
| Narrator | Our big messages and notices were never read; settings read "Pest alert on"; waypoints, keys, sounds, lists and widgets read only the page | Read once; "Pest alert, toggle, on"; the chosen control too. Also the shortcut wheel, notes and the collection log |
| HUD editor | No way to pick one card without a mouse | Page Up and Page Down |
| Collection log | Drops below the fold needed a mouse wheel | Page Up and Page Down |
| Searching "accessibility", "epilepsy", "color blind", "dyslexia" | Not covered by search words | The look settings and chat size come up |

## Checked and fine

- Chat glide, smooth swaps, smooth teleports, tooltip embers, NPC dialogue, HUD transitions, the wheel and the tour obey Reduce motion.
- No feature gives a sound without something to see. A player who hides the message card in the HUD editor chose that.
- Menu background blur, text background opacity and the narrator for chat were respected already. We add no view distortion.
- Settings, sounds, keys, waypoints, lists, notes and widgets: Tab reaches every control, each has a name and a role and
  stays on the screen down to 320x240, the smallest the game allows at any GUI scale (new `WithoutMouse` test helper).

## Left, and why

The first three are done since, see [ux2-tones.md](ux2-tones.md).

- **Game green and red in the world** (`55FF55`, `FF5555`) also name things there, so they are not swapped. These use them
  for good or bad and should take a `Tone`: Summons, Shurikens, BlazeMarks, WeirdoMarks, TicTacToeMarks, VisitorWorld,
  VisitorBook, Honeyhives, PlotShapes, PestFinder, Cocoons, BossHighlight, RiftAgaricus, WandPreviewView, partly RiftGecko.
- **Chest reveal** (`dungeons.chest_reveal`, off by default) shows a 90 ms flash per item: the feature should skip it with Reduce motion.
- The dungeon map tells room types apart by color alone, as the game's map does.
- Server colors in chat and tooltips stay; the words beside them say the same.
- The HUD editor's F1 list does not name Page Up and Page Down: that would change a picture. The narrator help does.
- Not looked at in the game: how cards overlap at scale 4 with GUI scale 2 to 6. Needs `-PsbuCritique` with large cards.

## For Marc

1. **One size for all HUD cards.** Your rule stands (chat size is the only size setting; the rest lives in the HUD
   editor), so no "Text size" was added. The layout file already holds one scale for the whole HUD (`hud_scale`, 0.25 to
   4) that nothing shows. Proposal: an "All cards" size in the HUD editor's strip. Today: Ctrl+A, then `+`.
2. Should the setup tour offer **Color-blind safe colors** next to Reduce motion? It is only in the settings now.
