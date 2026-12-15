# Settings mock: art-direction notes

Review of `settings.html` / `settings.png` (GUI scale 2, 640 × 360 gp) against
[design-language.md](../design-language.md) and Marc's brief ("really clean, minimalistic", "less
is more"). The previous version is replaced; the current mock already applies everything below.

## What was wrong with the first mock

- **Too big.** The sheet filled 95 % of the screen (608 × 328 gp), so the blur and scrim behind it
  did nothing and the screen read as a wall of navy.
- **Card inside a card.** The sidebar and the preview stage were inset panels with their own
  rounded fills inside the sheet, which section 1 forbids.
- **Empty preview.** A 160 × 296 gp stage with a cartoon sky/grass/dirt band, a tiny card in its
  corner, plus a "Preview" header and a "Pest tracker" caption repeating each other.
- **Toggles looked like batteries.** On: a dark knob on violet reads as a hole. Off: the
  `surface_sunken` track nearly vanishes on `surface`, leaving a floating grey square.
- **Uneven row rhythm.** The segmented control and slider were 20 gp tall inside 16 gp rows
  (negative margins), so those rows looked fatter than the others.
- **Loudest thing on screen was a demo state.** The keyboard-focus ring on the "Warn at" thumb drew
  the eye before any content. Focus belongs in the click-test screenshots, not in the look mock.
- **Clip-art icons.** 1 gp-stroke 10 gp outline icons at scale 2 read as doodles (Combat as an
  arrow, Fishing as a "J") and doubled the sidebar's noise.
- **Small things:** the title sat 4 gp above the first section label and read as one more label;
  the `▾` came from a fallback font at a different size; the master toggle on "Tracking" made a
  fifth toggle in one column; the HUD preview card had 4 rows plus a meter (over the anatomy).

## What the mock does now

- Sheet 544 × 276 gp, centred, so the blurred world shows on every side.
- Sidebar 88 gp, flush with the sheet's left edge, full height, text only. Selection bar is 2 gp,
  inset 4 gp top and bottom.
- Content 280 gp, preview 150 gp, padding 8. Title gets 8 gp before the first section.
- In-row controls are row-tall: segmented choice 16 gp (pill 12), slider target 16 gp.
- Toggle: on = `accent` track, light knob; off = `surface_selected` track, `text_muted` knob.
- Slider fill flat `accent`; the gradient appears once on screen, in the HUD card's meter.
- Preview: one compact stage (74 gp) with the card at real size over a softly blurred scene; no
  caption.
- Dropdowns use a 5 × 3 gp chevron drawn as a shape, not the `▾` glyph.

## Proposed changes to design-language.md

1. **Toggle knob when on: `text`, not `text_on_accent`** (6.2). The knob is a shape, not text, so
   WCAG 1.4.11 asks 3 : 1; `#EDEEFF` on `#7C74FF` is about 3.2 : 1. A light knob is the switch
   everyone recognises; a dark one reads as a hole.
2. **Off tracks use `surface_selected`, not `surface_sunken`** (toggle and slider track, 6.2).
   Sunken on `surface` is about 1.1 : 1 and the control disappears; `surface_selected` stays
   visible on both `surface` and `surface_hover`.
3. **Controls inside a list row are row-tall (16 gp)**: segmented choice 16 with a 12 gp pill,
   slider target 16. Today 4.2 says rows are 16 but segments and slider targets are 20, which
   cannot both be true.
4. **Sheet at 640 gp and wider: about 544 × 276, centred**, not "grows to at most 624". Content
   column minimum 280 (not 320) when the preview shows; 280 holds a 2-word label, a 72 gp slider
   and a value with room to spare.
5. **Sidebar flush with the sheet edge, and no area icons** (9.12). An inset sidebar is a card in a
   card; the icons do not survive scale 2. If icons come back, use 16 gp item sprites, not
   outline drawings.
6. **The gradient stays off sliders** (2.3). Keep it to HUD meters and the boss bar so it remains
   the signature; a settings screen full of gradient sliders dilutes it.
7. **Preview stage sized to the card**, top-aligned, no caption (9.12).
8. **Sheet padding: one value.** 6.3 says 12, 9.12 says 8; use 8.
9. **Group master toggles only for groups of 5 or more rows**, so a short group never shows a
   toggle above toggles.
10. **12 gp between the title and the first section label** (3, Title row), so the accent title is
    not read as another section label; colour alone is too close (`accent_text` vs `text_muted`).
11. **No keycap box in the search field**: the `/` hint is plain `text_disabled`.
12. **Dropdown arrow is a drawn 5 × 3 gp chevron**, not a font glyph (the bitmap font may lack
    `▾`).

## Round 2 (after Marc's review of round 1)

`settings.html` / `settings.png` now show the round 2 look (design-language.md 3, 4.5, 7.1, 9.12):

- **Inter** (Regular 400, Medium 500, SemiBold 600) from `fonts/` (SIL OFL, `fonts/OFL.txt`):
  Title SemiBold 14 gp in `accent_text`, Section Medium 9, labels Regular 9, values Medium 9 with
  tabular digits. No pixel font anywhere on the screen.
- **Surfaces:** every fill is the top-lit gradient of its level; 1 gp top highlights (sheet: the
  static signature gradient at 35 %; hover and selected 11 %; toggle on 22 %; HUD card 7 %);
  glass edge 10 % to 3 % white on the sheet and the HUD card; 45 % drop shadow under the sheet;
  sunken wells (search, segmented strips, preview stage) with the 2 gp inner shadow and 4 % lip;
  grain at one texel per screen pixel (backdrop 6 %, sheet 5 %, raised 4 %, HUD card 3 %).
- **Motion (one clock):** the signature-gradient midpoint drifts 35 % to 65 % over 10 s on the
  selected-area bar and the preview card's meter; two aurora glows drift in the margin (23 s and
  31 s). Text, rows, toggles, sliders and the list body never move.
- **Area shown:** Appearance, so the round 2 settings are visible (Accent, Font Smooth / Game
  font, High contrast, Ambient motion, Reduce motion, Card opacity, Card outline, Show). The
  preview header is gone (9.12: no caption); the stage starts level with the first section.
- No item icons: 9.12 keeps the sidebar text-only and the HUD card has no icon.

### Round 2: art-direction review (pass 2, 2026-12-15)

Harsh review of the round 2 mock against design-language.md and Marc's words ("very clean and
professional", "more shading and texture", "slight gradient animation"), plus an independent
review by Codex (7.5 / 10: "a well-designed settings form, not yet Linear or Destiny 2"). Visual
references only from praised game UIs and premium apps, never other mods. Three screenshot passes;
`settings.png` shows the result.

**Verdict on what was there.** The font is right: Inter at the exact size reads clean and
professional, and the title is good. The palette holds. What failed:
- **The shading Marc asked for was not visible.** The 3 to 4 % top-light stops vanished under the
  5 % grain, so the sheet still read as flat navy, and up close the grain read as dust, not finish.
- **A void on the right.** The preview stage was 72 gp tall at the top of a 150 gp column, leaving
  about 165 × 150 gp of empty navy: the biggest shape on screen was nothing.
- **The preview scene was clip art** (hard sky/grass bands, a green blob), the cheapest-looking
  element next to otherwise premium type.
- **Section labels read as disabled rows** (muted colour, 8 gp above, 2 below).
- **Square toggles with square knobs** still looked mechanical beside Inter's round shapes.
- **Segmented strips had ragged left edges** (each sized to its words).
- **The aurora drifted behind the opaque sheet**, so the ambient colour motion was mostly unseen,
  and its CSS `alternate` durations made 46 s and 62 s cycles instead of 23 and 31.
- Hover row and sidebar selection competed (same weight band).

**What changed in the mock:**
1. **Top light about 6 % each way:** sheet `#191C38` → `#111328` → `#0D0F22`, sidebar `#232749` →
   `#1A1D3A` → `#151831`, hover, selected and accent stops one notch wider; stops at 42 % / 66 %.
2. **A static key light on the sheet:** a soft radial sheen from the top (`rgba(150,160,255,.055)`,
   70 % × 55 % at 38 % across), like a visionOS glass pane catching light. Never animated.
3. **Grain down:** sheet and wells 3.5 %, raised 3 %, backdrop 4.5 % (was 5 / 4 / 6).
4. **Glass edge 12 % at the top** (was 10 %), falling to 4 % by 35 % of the height; a second tight
   contact shadow under the sheet (`0 1px 3px` black 35 %).
5. **Sidebar shaded edge:** a 1 gp inner shade (black 18 %) on its right side instead of a line.
6. **Section labels:** 12 gp above, 4 gp below (was 8 / 2). Colour unchanged.
7. **Pill toggles:** track radius 5 gp, round 6 gp knob, slight inner shade on the off track, the on
   knob white with a 1 gp soft drop.
8. **Segmented choice:** fixed 116 gp strip, equal segments, the chosen pill Medium with a 1 gp
   drop. Both strips now share one left edge.
9. **Selected area label Medium 500;** row hover highlight 7 % (was 11 %), so navigation outranks
   hover.
10. **Preview is a full-height window** (150 × 204 gp, from the first section label to the last
    row): the world blurred 6 gp, desaturated, under an indigo tint (`#111328` 38 % at the top to
    `#0D0F22` 80 % at the bottom) and a soft inner vignette. The HUD card sits at real size 8 gp
    from the top-left corner, where a card sits on screen. The column now carries atmosphere
    instead of emptiness, and still says nothing.
11. Dropdown value Medium with a 3 gp gap to its chevron; reset glyph 8 gp; slider thumb lighter
    with a 1 gp shadow, track with a faint inner shade.
12. **Aurora centres moved into the visible margin** (18 %, 8 % and 91 %, 80 % of the screen) with
    true 23 s / 31 s cycles.

**Proposed spec changes (design-language.md):**
1. **4.5.1: lighting stops at about 6 % lightness each way, not 3 to 4 %,** for sheet, panel and
   raised levels (values above); stops at 42 % and 66 %. At 3 to 4 % nobody sees it, which is the
   opposite of Marc's ask.
2. **4.5.4: grain 3.5 % on sheets and wells, 3 % raised, 4.5 % backdrop** (range 2 to 6 %). At 5 %
   it reads as compression dust beside smooth Inter.
3. **4.5 new item, key light:** the frontmost sheet gets one static radial sheen from the top
   (`rgba(150,160,255,.055)`), never animated, never on the HUD.
4. **4.5.3: glass edge top 12 %** (was 10 %), reaching 4 % by 35 % of the height.
5. **6.2 toggle: pill track (radius 5 gp) and a round knob.** Square knobs look like a 2010s
   checkbox next to Inter. `RoundedRect` already draws it.
6. **6.2 segmented choice: fixed width per screen column (116 gp in settings), equal segments,
   chosen label Medium.**
7. **9.12 Section labels: 12 gp above, 4 gp below** (3.3 says 8 / 2). The list area still fits:
   3 sections and 8 rows use 210 of the 216 gp available at 640 × 360.
8. **9.12 preview: one full-height window** in the preview column (first section label to the last
   row), the world tinted toward `surface`, the card at real size near the top-left. Replaces
   "stage sized to the card; calm space below stays empty": that calm space was the largest shape
   on the screen.
9. **9.12 sidebar:** selected area label Medium; its right edge gets a 1 gp inner shade (not a line).
10. **6.2 row hover highlight 7 %** (was 11 %), so the selected area outranks a hovered row.
11. **7.1 aurora:** centres in the visible margin (top-left and bottom-right of the sheet), not
    behind it; periods are full cycles (an `alternate` animation runs half the period).

**Left for the HUD mock's owner:** at real size the 4 × 3 gp card padding looks cramped beside the
roomier settings rows ("Farming 42" nearly touches the edge); worth trying 5 × 4 in `hud.html`.
Codex also proposed brightening section labels to `#A9AEDB` and narrowing the sheet to 520 gp; not
taken: spacing fixed the hierarchy without a new colour, and the full-height preview fixed the
emptiness that made the gaps feel long.
