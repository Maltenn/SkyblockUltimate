# Usability, round 2: marks and tones (2026-12-24)

Read: every raw color constant in `features` (about 295), all terminal helpers and puzzle solvers, the dungeon map and the
chest reveal. Checked by unit tests; nothing was run in the game. With **Color-blind safe colors** off every mark is the
very same object as before (tested for each group below), so no picture changes.

## Changed

| | Option off | Safe colors on |
| --- | --- | --- |
| World marks in the game's own green, gold and red that mean good, soon or bad | Same colors | The safe color, same alpha: Summons, Shurikens, Cocoons, slayer boss, Bloodfiend, Revenant ring, fire pillars, mob health, pearl spots, visitors, plot borders, pests, honeyhives, Agaricus, Berberis, routes and races, Blaze order, Tic Tac Toe, Three Weirdos, Quiz, wand preview, Rift snake, Diana boss warnings |
| Marks only their color told apart | Same | A short word: Hurt, Nearly dead, Steak, Too close, On target, Build limit, Takes away, Copy, Friendly, Hostile, Charging, Sees you, Used, Shoot, Hold, Lowest, Next, Ready |
| Marks whose label the player switched off | No label | Visitor state, hive "Ready", treasure chest seconds and Simon Says numbers come back |
| Dungeon map | Color only | `#` puzzle, `▲` trap, `★` miniboss, `♥` fairy, `☠` blood, in the room and in the legend. No letters: those are the classes |
| Terminals: click, done, wrong | Green or dark tint | `▶` click, `✔` done, `✖` not this one; the order terminal counts on with `+1`, `+2`; Same Color always marks a right click with `R` |
| Slots | | Two more golds and the game's yellow count as "soon" |
| Chest reveal | 90 ms flash per item | (own rule) No flash with Reduce motion or Minecraft's Hide Lightning Flashes: the cover stays until the item shows |

How: a group of marks says once what a color means (`WorldShapes.Handle.meaning`) and may pass words for the option
(`set(marks, words)`); the registry applies both. `Comfort` tells a feature the two wishes. [accessibility.md](../../accessibility.md).

## Checked and fine

- Water Board, Boulder, Ice Fill, Arrow Align, Blaze, Weirdos and Tic Tac Toe already use numbers, words or a filled box.
- The Etherwarp preview, Kuudra supplies and doors, starred mobs, critters and gems have a word or a name beside the mark.
- A color the player picked in a setting is never swapped: only the default shade is.

## Left, and why

- Range rings (loot share, deployables, hotspots) change color at the edge: you see whether you stand inside.
- Ashfang's underlings and orbs share a red; their labels tell them apart. The Kuudra build ramp shows its percent.
- Map doors stay color only: a sign does not fit in a 4 pixel gap.
- The default shade typed in by hand counts as the default and is swapped too.
- Not seen in the game: how the new words sit above mobs and whether the map signs fit at small room sizes.
