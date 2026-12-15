# Settings feel: motion and sound (round 4)

Marc on the round 3 settings screen (feedback-round4.md): "something still feels amateur. Likes the
left menu. More clear, clean, interesting and satisfying: good animations, sounds, transitions
between menus." The mock is [mocks/r4-settings.html](mocks/r4-settings.html) (PNGs
`r4-settings-garden`, `-mining`, `-transition`; open it with `?demo` to watch the loop). This page
is the spec the build follows. It extends design-language.md section 7 (motion) and 9.12
(settings screen); where they differ, this page wins for `/sbu settings`.

## 1. Why r3 felt amateur

What premium settings screens (Linear, Raycast, visionOS, Destiny 2's options) share, and what r3
missed:

| Premium trait | r3 | r4 |
| --- | --- | --- |
| One container; groups are whitespace | Cards inside the sheet, bordered chips and controls | One sheet. A group is a small caps label plus 28 px of space. One hairline, under the header |
| Strict columns | Labels and controls drifted per group | One label edge (after a 32 px icon tile), one control edge, 8 px rhythm: rows 52, labels 28 above, header 72 |
| Few type steps | Six sizes and weights | Four: title 28/600, label 15/500, hint 13/400 muted, section 11/600 caps +0.16 em |
| Everything answers | Hover only | Every input has a visual reply within 100 ms and, where it changes something, a sound and a "Saved" mark |
| Motion explains the change | Pages cut | The indicator travels, the old page lifts away, the new one rises row by row |
| Quiet by default | Hint text on every row | A hint shows only on the hovered row, with a chevron when the row opens details |

## 2. Motion

All durations at 60 fps; under "Reduce motion" (accessibility) every movement becomes a 90 ms
fade and the ambient glow stops. Curves: **spring** `cubic-bezier(.34,1.56,.64,1)`, **out**
`cubic-bezier(.2,.8,.2,1)`, **in** `cubic-bezier(.4,0,1,1)`.

| Moment | What moves | Timing |
| --- | --- | --- |
| Screen opens | Sheet fades in and rises 12 px, scale .98 to 1; rail items stagger 16 ms; content as a page change | 220 ms out |
| Screen closes | Sheet fades and drops 8 px | 140 ms in |
| Hover a row | Wash fades in (accent 9 % to 4 %, left to right), label brightens, hint opens (height 0 to 18), chevron slides in 4 px | 140 ms linear, hint 180 ms out |
| Hover a rail item | Faint wash, icon colour | 120 ms linear |
| Press anything | Scale .97 (rail) or .985 (buttons), back on release | 90 ms out |
| **Change page** | 1. old page: opacity 0, up 8 px, 2 px blur. 2. indicator: travels to the new item, stretches to 1.12 in height mid-way and overshoots 3 px. 3. new header: rises 10 px. 4. each section label and row rises 12 px, 22 ms apart. 5. the ambient glow shifts to the area's tint | 1: 140 ms in. 2: 320 ms. 3: 240 ms out from 90 ms. 4: 260 ms out from 130 ms. 5: 600 ms out |
| Toggle | Knob stretches to 20 px on press; on release it springs 18 px; track fill fades in; a ring pulses out 10 px; the row's icon tile lights | knob 260 ms spring, fill 200 ms, ring 520 ms out |
| Segmented control | The lit pill slides and resizes to the new option | 280 ms spring |
| Slider | Thumb grows to 1.12 with a 5 px halo while held; a value bubble rises 4 px above it; the number at the end follows live | 160 ms spring, bubble 200 ms spring |
| Colour swatch | Hover scales 1.15; selection ring draws in | 200 ms spring |
| Saved | A green check and "Saved" fade in at the rail's foot, hold, fade out. Any later change restarts it | 1.8 s total |
| Ambient | Area glow breathes (scale .96 to 1.04, 9 s); two aurora fields drift 30 px (22 s); grain is static | loops, never on text |

Rules: text never moves except as part of a page change; nothing animates longer than 320 ms on
input; one spring at a time per element; a page change interrupted by another reverses from where
it is (no queue).

## 3. Sound

Only vanilla sound events (no new assets), played on the client, at the **UI** volume, never sent
to the server. A setting "Interface sounds" (General, on by default) turns them all off.
Pitch varies by up to 3 % at random so repeats do not sound mechanical.

| Moment | Sound event | Volume | Pitch |
| --- | --- | --- | --- |
| Screen opens | `ui.toast.in` | 0.35 | 1.25 |
| Screen closes | `ui.toast.out` | 0.30 | 1.25 |
| Change page (rail click) | `item.spyglass.use` (a soft swoosh) | 0.30 | 1.45 |
| Press a button or row | `ui.button.click` | 0.18 | 1.5 |
| Toggle on | `ui.hud.bubble_pop` | 0.40 | 1.35 |
| Toggle off | `ui.hud.bubble_pop` | 0.35 | 0.95 |
| Segmented option, swatch, dropdown pick | `ui.stonecutter.select_recipe` | 0.30 | 1.2 |
| Slider, each step | `block.note_block.hat` | 0.10 | 0.8 to 1.6, mapped to the value; at most one every 40 ms |
| Apply a preset | `block.amethyst_block.chime` | 0.45 | 1.0 |
| Reset to default | `item.book.page_turn` | 0.40 | 1.1 |
| Invalid input (search with no result, value out of range) | `block.note_block.bass` | 0.20 | 0.7 |
| Hover | none | | |

Hover is silent on purpose: hover sounds tire within a minute.

## 4. Build notes

- Animations run on our own clock (`core.ui` animation), not frame-count: a 320 ms spring is 320
  ms at any frame rate. Springs are pre-baked curves, not physics.
- Sounds go through one `UiSounds` service in `platform` (the only place that touches Minecraft's
  `SoundManager`), keyed by the moments above so features never pick events directly.
- The "Saved" mark is driven by the settings store's save event (two seconds after the last
  change it is written; the mark shows at once, on change).
- Each area's tint is a token on its module descriptor, limited to hue 215 to 255 (indigo family)
  so the accent budget (design-language.md section 5) still holds.
