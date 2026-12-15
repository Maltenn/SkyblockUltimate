# Design system

Written 2026-12-14. The in-game look of Skyblock Ultimate: tokens, components, motion, the HUD
and the HUD editor. Code: `api.ui` (`ThemeTokens`, `Tone`, `Ui`, `BoxStyle`), `core.ui` (`Themes`,
`ElementLayout`, `AlphaPainter`), `core.hud` (`HudRuntime` motion), `core.hud.editor`
(`HudEditorView`, `EditorChrome`). How the toolkit works underneath: [ui-toolkit.md](ui-toolkit.md).

**Goal (Marc, 2026-12-14):** clearly beat SkyHanni, Skyblocker and SBO on looks. Really clean,
smooth, minimal wording, responsive, blue. The bar is restraint: in play you see your numbers, in
the editor you see what you control, and nothing else.

![HUD cards built from the components](images/design-hud.png)

## Principles

1. **One anatomy for every widget.** A card with an optional header (icon, title, one chip), then
   label and value rows, meters and hints. Players learn it once.
2. **Colour means something or nothing.** The indigo accent is "on, selected or current".
   Green is done or good, amber is soon or check this, red is lost or failed. Everything else is
   three greys of text. Features pick a `Tone`, never a colour.
3. **Words are labels, not sentences.** "Pests", not "Pests alive:". No colons. Units after the
   number, in the muted tone ("38/h"). Commands and help live in the shortcuts card, not on screen.
4. **Readable over anything.** Cards are 92 % opaque deep indigo with a hairline edge and no
   shadow, so they read the same against a bright sky and a dark cave (a test proves it at the
   80 % floor). Text on cards is flat (no Minecraft shadow); text straight over the world keeps the
   shadow.
5. **Nothing jumps.** Widgets fade in and out in place, and glide when a neighbour
   disappears. Values change instantly (numbers you read must be current).
6. **Cheap.** Motion replays the cached draw lists through an `AlphaPainter`; shadows are two
   fills; rounded corners are rectangles. A frame with nothing changing still allocates nothing.

## Tokens (theme `modern`, the default)

Since the visual overhaul (#160, step 1) the `modern` theme is the token set of
[design/overhaul/design-language.md](design/overhaul/design-language.md) section 2: deep indigo
surfaces that separate by lightness, one indigo-violet accent, rarity and tuned server colours.
That doc is the full reference; the names are constants in `api.ui.ThemeTokens` and the values in
`core.ui.Themes`. The ones widgets use most:

| Token | Value | Use |
| --- | --- | --- |
| `surface_sunken` | `#0B0C1D` | Wells: fields, tracks, slots |
| `surface` / `surface_raised` | `#111328` / `#1A1D3A` | Sheets / buttons, sidebar, chips |
| `surface_hover` / `surface_selected` | `#23274C` / `#2D325E` | Under the pointer / selected row, pressed button, toggle track off |
| `text` / `text_secondary` / `text_muted` / `text_disabled` | `#EDEEFF` / `#C3C7EE` / `#9196C8` / `#6A6F9E` | Values / labels / hints (never on the HUD) / disabled |
| `accent` | `#7C74FF` (indigo) | Shapes only: toggle on, slider fill, primary button, caret, selection bar |
| `accent_text` | `#B7B4FF` | Accent-coloured text: titles, chip text, the Choice value |
| `accent_hover` / `accent_pressed` / `knob_on` | `#8E87FF` / `#7068FA` / white | Primary button states, the knob of a switch that is on |
| `accent_start` → `accent_end` | `#5B8CFF` → `#A66BFF` | The one gradient: HUD meters, XP and boss bar only (painter support comes in step 9) |
| `focus_ring` / `focus_gap` | `#DEF5FF` / `#0A0B19` | Keyboard focus: a dark gap line, then the ice-white ring |
| `success` `warning` `danger` `info` (+ `_soft`) | `#4FD6A8` `#FFC870` `#FF7A92` `#6CCBFF` | Status text, meters, chips (`Tone`) |
| `hud_background` / `hud_border` / `bar_track` | `#111328` at 92 % / `#343A68` / `#22264A` | HUD cards |
| `scrim` / `scrim_opaque` / `scrim_rail` / `editor_scrim` | 55 / 78 / 85 / 40 % of `#0A0B1E` | Behind screens, without blur, behind the pause column, behind the HUD editor |
| `tooltip_background`, `menu_background`, `divider`, `slot_*`, `dim` | see design-language.md 2.1 and 2.6 | For the tooltip, container and slot steps |
| `rarity_*` (12), `mc_dark_blue` `mc_dark_green` `mc_dark_aqua` `mc_yellow` | see design-language.md 2.7 | Item names and edges; tuned `§` colours |
| `shadow`, `glow` | transparent | Off: elevation is lightness, not shadow |

Numbers: `radius_small` 2, `radius` 3, `radius_large` 5; `gap_xs`…`gap_xl` 2/4/8/12/16;
`pad_control` 6, `pad_panel` 8, `pad_sheet` 8; `row_height` 16, `control_height` 20, `hud_row` 9;
`hud_padding` 4 × `hud_padding_v` 3; `hud_opacity_min` 80; `surface_text_shadow` 0; durations
`duration_fast` 80, `duration` 120, `duration_slow` 160, `duration_exit` 80 ms, `help_delay` 350,
`notice_hold` 2600.

**Contrast test (fails the build).** `core/src/test/.../ThemeContrastTest` runs the table of
design-language.md 2.9 for every built-in theme with every accent choice (WCAG 2.2 ratios through
`core.ui.Contrast`): text on every surface, accent text, ink on the accent, the knob, every status,
rarity and server colour, and HUD text on a card at the 80 % floor over snow, sky, lava and a
cave. A translucent screen surface is measured over the theme's opaque scrim over snow, the
hardest backdrop. A new token value that is hard to read cannot be merged.

### Appearance settings

`/sbu settings appearance` (module "Appearance", feature "Custom look", `platform/ui/Appearance.java`)
changes the HUD live, without a restart: **Theme** (`modern` or `vanilla`), **Accent**
(`indigo` `#7C74FF`, the default; `blue` `#6E8BFF`; `violet` `#9472FF`; each sets `accent`,
`accent_hover` and `accent_pressed`, list in `Themes.ACCENTS`), **Card opacity %** (80 to 100,
default 92; 80 is the floor the contrast test measures), **Text only** (no card or edge, HUD text
straight over the world with the game's shadow; harder to read over snow) and **Reduce motion**
(every duration 0; off by default). Switching "Custom look" off returns to the built-in `modern`.
The settings screen follows a change at once.

The `vanilla` theme defines every token with game-like values (square, no shadow, game text
shadow, the game's aqua accent), for players who want the HUD to look like Minecraft. It shares
the tuned rarity and server colours. Tests check that both themes define every token and pass the
contrast table.

### Widgets

The interactive widgets in `core.ui.widget` paint with the state colours of design-language.md
6.2: **Button** `surface_raised` with a `text_secondary` label, `surface_hover` and `text` under
the pointer, `surface_selected` pressed, no border; **Toggle** off is a `surface_selected` track
with a `text_muted` knob, on is the `accent` track with the `knob_on` knob; **Slider** a
`surface_selected` track with a flat `accent` fill and a `text_secondary` thumb; **TextField** a
`surface_sunken` well with an `accent` line along the bottom and an `accent` caret when focused;
**Choice** its value in `accent_text`. Disabled controls use `text_disabled` and sunken tracks.
Focus is a `focus_gap` line then a `focus_ring` line around the control. Geometry (row heights,
the 18 × 10 track) changes with the settings rebuild (step 2).
## Components (`api.ui.Ui`)

| Component | Anatomy | Example |
| --- | --- | --- |
| `card(title, rows…)` / `card(header, rows)` | Theme panel (5 × 4 padding, adius, hairline); rows stacked 2 px apart and stretched to the widest; 5 px under the header | every widget |
| `header(itemId, title, trailing)` | 12 px item icon, title in ccent_text, a chip pushed to the right | `Garden` + `4 pests` |
| `row(label, value[, tone])` | Secondary label left, value right-aligned, at least 10 px apart | `Copper    12,480` |
| `row(label, Span…)` | Value made of spans, for muted units | `38` + `/h` |
| `itemRow(itemId, label, value)` | 9 px icon, label, right-aligned value | menu value lines |
| `meter(progress[, tone])` | 3 px bar across the card, rounded ends | skill, RNG, contest |
| `chip(text, tone)` | Soft tone fill, tone text (Tone.text(): ccent_text for the accent), radius 2, 3 × 1 padding | `Boss`, `+412k/h` |
| `line(text)` / `hint(text)` | A sentence in text / muted colour | notices, "+3 more" |

A card whose rows are all empty and that has no header is `Element.EMPTY`, so the widget hides
and the stack under it closes the gap (with a glide).

## Motion

| What | Duration | Curve (CSS cubic-bezier) | Effect |
| --- | --- | --- | --- |
| Widget appears | `duration` 120 ms | .2, .8, .2, 1 | Fades in, in place |
| Widget disappears | `duration_exit` 80 ms | .4, 0, 1, 1 | Fades out in place (old content kept for the fade) |
| Widget moves (stack reflow, context change) | `duration_slow` 160 ms | .2, .8, .2, 1 | Glides to the new place |
| Editor opens | `duration` 120 ms | enter curve | Chrome and canvas fade in, `editor_scrim` tints in |
| Status toast | 2.6 s, last 0.4 s fading | linear | Under the editor bar |
| Drag | none | | Follows the pointer exactly |

Time comes from `AnimationClock` (steps clamped to 100 ms). Reduced motion, or a theme with
durations of 0, makes everything instant. Item icons cannot be faded, so they appear once a fade
passes 60 %.

## HUD editor

![The HUD editor](images/design-editor.png)

- **Bar** (top centre, opaque, radius 6): scope (`Everywhere` or `Only Garden`, amber when that
  is not where you are), screen preview, undo and redo (dimmed when there is nothing to undo),
  `?` for shortcuts, and a blue `Done`. It moves to the bottom when the selected widget is under it.
- **Contextual line** under the bar: idle hint ("Drag to move · Right-click for settings"); with
  a selection, its name, scale and `Hide` / `Lock` / `Reset`; while dragging, X and Y.
- **Shortcuts card** (`?` or F1): every key, the only place long help text appears.
- **Canvas:** idle widgets have a faint edge, the hovered one a clear edge, the selection a focus
  ring 2 px outside with four handles and a name tag. Hidden widgets are ghosts at 35 % with a
  dashed edge. Overlaps show a soft amber tint where they meet, only for the selected or hovered
  widget. Snap guides are thin accent lines.

## Settings screen

The settings screen (built in #116 by the QoL thread) uses the same tokens. Review on 2026-12-14
added: an opaque surface over a tinted backdrop, fields on `surface_raised` so they stand out from
the page, a placeholder that stays visible in an empty focused search field, and a live colour
swatch before every colour setting.

![Settings screen](images/design-settings.png)

Next for it (open): a section list on the left with a jump-to (SkyHanni has categories; a list plus
search beats it), one-line descriptions under settings, and a live preview of the widget beside its
settings.

## Where we stand

| Against | Before | Now |
| --- | --- | --- |
| SkyHanni (text lines, optional background) | level | ahead: cards, hierarchy, tones, motion |
| Skyblocker (fancy tab HUD, status bars) | behind | ahead on HUD widgets; their tab HUD is still richer than anything we draw from the tab list |
| SBO | level | ahead |

Checked in screenshots from the client game test (`gradlew :platform:runClientGameTest`,
`sbu-gametest-design.png`, `sbu-gametest-editor.png`, `sbu-gametest-settings.png`). Not yet seen
on Hypixel itself.

## Rules for new widgets

- Build with `Ui`. No `BoxStyle`, no raw colours, no `Element.panel` in features.
- One header, at most one chip in it. Title is the thing, chip is its state or count.
- Give realistic preview values so the editor shows a filled card.
- Default placement: general widgets stack in the left column (`Placement.below` the previous);
  island widgets share the slot under the sidebar, since only one island shows at a time.
