# Usability, round two: the settings screen (2026-12-24)

Three gaps of the settings screen (#1375). Checked by unit tests; nothing was run in the game.

## Changed

| | Before | Now |
| --- | --- | --- |
| Colors | A code had to be typed; "red" was refused | A swatch of the current color opens 12 named colors; the field takes codes and names |
| A wrong color | Silently the default | "No such color. Try red or FF5555" |
| Which text is a color | Several readers with different rules | One, `ColorCode`, for the screen and every feature. Ids and saved values stay |
| A setting that does nothing right now | Looked like any other | Dimmed, with why: "Needs Play a sound". It can still be found |
| HUD editor opened from the settings | Closed into the game | Returns to the settings |
| The "Mod" part (`sbu.*`) | Not covered by `SettingsWordsTest` | Covered |

About 440 settings in all feature areas name the one they need (`onlyIf`, `onlyIfNot`). The mark is for the screen
only: no feature reads it. Tests find needs that point to an unknown setting or in a circle, and color settings that
cannot be picked. The pages pass `WithoutMouse.check`.

## One difference for a feature

`items.cooldown_slots` refused colors with eight digits and used its default. It now uses the color and ignores how
see-through it is, as the screen accepts such a code. Its test was changed to match.

## Left, and why

- **Limits and choices that something else reads too** stay unmarked: a rule trigger, a value or a second switch still
  uses them while the obvious switch is off, so "Needs ..." would be wrong.
- **Two switches where either is enough**, and "needs X to be off" for a switch: there is no short true line yet.
- **Colors shared** by a mark and its label are not marked: one of the two is usually on.
- **Color lists** (`combat.mob_types.colors`, `foraging.critters.color`) are still typed; they hold several colors.

## To check in the game

- `StudioGameTest` has new steps for the way back from the HUD editor. They compile; they were not run.
- The color popover at GUI scale 4 and in every look.
