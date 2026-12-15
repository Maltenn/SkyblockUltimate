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
2. **Colour means something or nothing.** Blue is "this is the thing" (titles, the main meter).
   Green is done or good, amber is soon or check this, red is lost or failed. Everything else is
   three greys of text. Features pick a `Tone`, never a colour.
3. **Words are labels, not sentences.** "Pests", not "Pests alive:". No colons. Units after the
   number, in the muted tone ("38/h"). Commands and help live in the shortcuts card, not on screen.
4. **Readable over anything.** Cards are 85 % opaque deep navy with a hairline edge and a soft
   shadow, so they read the same against a bright sky and a dark cave. Text on cards is flat (no
   Minecraft shadow); text straight over the world keeps the shadow.
5. **Nothing jumps.** Widgets fade in rising, fade out sinking, and glide when a neighbour
   disappears. Values change instantly (numbers you read must be current).
6. **Cheap.** Motion replays the cached draw lists through an `AlphaPainter`; shadows are two
   fills; rounded corners are rectangles. A frame with nothing changing still allocates nothing.

## Tokens (theme `modern`, the default)

| Token | Value | Use |
| --- | --- | --- |
| `text` | `#F1F6FF` | Values, primary content |
| `text_secondary` | `#BBCBE1` | Labels |
| `text_muted` | `#8197B5` | Hints, units, disabled |
| `text_on_accent` | `#0B1322` | Text on a blue fill (the Done button) |
| `accent` / `accent_soft` | `#69ADFF` / `#1C3657` | Titles, main meter, selection / chip and selected fill |
| `success` / `success_soft` | `#52D9A3` / `#153A33` | Done, gains |
| `warning` / `warning_soft` | `#FFC466` / `#3E3220` | Attention, overlaps, "only on this island" |
| `danger` / `danger_soft` | `#FF7587` / `#43202A` | Boss, losses, deaths |
| `surface` | `#0D1524` (opaque) | Screens, editor chrome |
| `surface_raised` | `#17243A` | Fields, key caps, menus |
| `surface_hover` | `#1F3150` | Control under the pointer |
| `border` | `#30435E` | Hairlines on screens |
| `focus_ring` | `#91C8FF` | Keyboard focus, selected widget ring |
| `hud_background` | `#0B1322` at 85 % | HUD cards |
| `hud_border` | `#486A96` at 25 % | HUD card hairline |
| `bar_track` | `#263953` | Empty part of a meter |
| `scrim` | `#050B16` at 52 % | Behind screens (60 % of it behind the editor) |
| `shadow` | black at 31 % | Two-layer soft shadow under raised boxes |

Numbers: `radius` 4 (cards, controls), `radius_small` 2 (chips, meters, keys), `radius_large` 6
(screens, bars, popovers); `spacing` 4; `hud_padding` 5; `surface_text_shadow` 0; durations
`duration_fast` 100, `duration` 180, `duration_slow` 240 ms.

### Appearance settings

`/sbu settings appearance` (module "Appearance", feature "Custom look", `platform/ui/Appearance.java`)
changes the HUD live, without a restart: **Theme** (`modern` or `vanilla`), **Accent blue**
(`bright` `#69ADFF`, the default; `soft` `#7AA2F7`, the earlier one; `deep` `#4C8DFF`), **Card
opacity %** (30 to 100, default 85; the old panels were 56) and **Reduce motion** (off by
default). Switching "Custom look" off returns to the built-in `modern`. The settings screen itself
picks up a new accent the next time it opens.

The `vanilla` theme defines every token with game-like values (square, no shadow, game text
shadow), for players who want the HUD to look like Minecraft. A test checks both themes define
every token.

## Components (`api.ui.Ui`)

| Component | Anatomy | Example |
| --- | --- | --- |
| `card(title, rows…)` / `card(header, rows)` | Theme panel (5 × 4 padding, radius 4, hairline, shadow); rows stacked 2 px apart and stretched to the widest; 5 px under the header | every widget |
| `header(itemId, title, trailing)` | 12 px item icon, title in accent, a chip pushed to the right | `Garden` + `4 pests` |
| `row(label, value[, tone])` | Secondary label left, value right-aligned, at least 10 px apart | `Copper    12,480` |
| `row(label, Span…)` | Value made of spans, for muted units | `38` + `/h` |
| `itemRow(itemId, label, value)` | 9 px icon, label, right-aligned value | menu value lines |
| `meter(progress[, tone])` | 3 px bar across the card, rounded ends | skill, RNG, contest |
| `chip(text, tone)` | Soft tone fill, tone text, radius 2, 3 × 1 padding | `Boss`, `+412k/h` |
| `line(text)` / `hint(text)` | A sentence in text / muted colour | notices, "+3 more" |

A card whose rows are all empty and that has no header is `Element.EMPTY`, so the widget hides
and the stack under it closes the gap (with a glide).

## Motion

| What | Duration | Curve (CSS cubic-bezier) | Effect |
| --- | --- | --- | --- |
| Widget appears | `duration` 180 ms | .16, 1, .3, 1 | Fades in, rises 4 px |
| Widget disappears | `duration_fast` 100 ms | .4, 0, 1, 1 | Fades out, sinks 2 px (old content kept for the fade) |
| Widget moves (stack reflow, context change) | `duration_slow` 240 ms | .22, 1, .36, 1 | Glides to the new place |
| Editor opens | `duration_slow` | enter curve | Chrome and canvas fade in, backdrop tints in |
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
