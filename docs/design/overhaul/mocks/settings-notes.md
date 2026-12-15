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
