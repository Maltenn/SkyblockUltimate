# HUD editor mock: notes

## Proposed changes to design-language.md (section 9.13)

Found while art-directing `hud-editor.html` (2026-12-15).

1. **No inspector panel.** The first mock added a permanent "Inspector" sheet (scale, opacity,
   lock) that 9.13 never asked for; it covered the world and doubled the chrome. Per-card options
   belong in a **selection bar**: a 20 gp `surface_raised` strip, 4 gp under the selected card
   (above it when there is no room), shown only after a drop, never while dragging. It holds
   scale (`−` 100% `+`), a lock glyph and a hide glyph, each a 20 × 20 icon button. Opacity stays
   a global setting in `/sbu settings`, not a per-card control in the editor.
2. **Scope chip is neutral, not `warning_soft`.** Editing the Garden layout is normal, not a
   problem; amber reads as an alert and pulls the eye harder than Done. Use the neutral chip
   (`surface_sunken` + `text_secondary` on the `surface_raised` strip). Keep `warning` for overlap.
3. **Undo and Redo are icon buttons** (10 gp glyphs, 20 × 20 targets); Redo shows
   `text_disabled` when there is nothing to redo. Text buttons made the strip 370 gp wide.
4. **`?` icon button instead of the `F1` keycap.** A keycap on `surface_raised` has no visible
   fill and reads as stray text. `?` opens the shortcut sheet; its help line names F1.
5. **Coordinates** show as `512, 180` in `text_muted`, only while dragging, in a fixed-width slot
   so the strip never changes width.
6. **Name tag only for untitled cards.** A tag reading "Garden" above a card whose first row is
   "Garden" is noise. Show the tag when the card has no title row (clock, compact mode).
7. **Snap guides are segments**, drawn only between the aligned objects (card edge to card edge),
   not across the whole screen. A screen centre line is the only full-length guide.
8. **No `min-width` on strip buttons.** Padding 6 gp each side, nothing more; the strip hugs its
   content (now about 246 gp at 640 gp wide).

## Round 2

Art-direction pass on 2026-12-15 against the revised design-language.md and Marc's round 1
feedback ("clean and professional" font, "more shading and texture", "slight gradient
animation"; visual references only from praised game UIs and premium apps, never other mods).
Second opinion from Codex (senior UI designer review, 7/10, "everything feels equally
important"). Before and after: the round 2 start was Inter with lit surfaces already in place.

### Verdict on the round 2 start

- **Font: solved.** Inter at exact size reads clean and professional. No display font.
- **Shading: tasteful but too timid on cards, too loud on chrome.** The card ramp was barely
  visible, while the lavender `hud_border` plus a 10 % glass tint framed every card like a
  sticker. The sunken `Garden` chip read as a black hole, darker than anything else on screen.
- **Hierarchy: inverted.** The ice-white selection ring and four white handles were the loudest
  pixels on screen, louder than Done. Labels and values were nearly the same weight.
- **Motion: right.** Only the meter and the XP bar drift on one 10 s clock. Kept as is.
- **"Preview":** muted text with a black shadow over the sky looked dirty and nearly vanished.

### What changed in the mock

1. **Strip 24 gp tall with a 2 gp inner inset** (was 20, controls flush with the edge). Every
   control keeps a 20 gp target; Done no longer touches the strip's edge. Strip radius 4 gp,
   button radius 2 gp (nested radii: outer = inner + inset). Figma's and Linear's toolbars.
2. **Hairline group dividers** (1 gp, white 7 %, 10 gp tall) between Widgets | undo, redo |
   scope, coordinates | ?, Done. Grouping instead of equal spacing.
3. **Scope chip is a tint, not a well:** white 6 % fill, `text_secondary`, no inner shadow.
4. **Widgets label in `text_secondary`** (was `text_muted`, which read as disabled).
5. **Selection ring in `accent_text`** (`#B7B4FF`) over the 1 gp `focus_gap`; **no handles while
   dragging** (they return after the drop, 4 × 4 gp, white, 1 gp `accent_text` border, radius 1).
   `focus_ring` stays for keyboard focus only. Figma and Sketch.
6. **Snap guides `#A69BFF` at 85 %** over a 1 device-px dark underlay at 25 % (was `accent` at
   60 %, which vanished into the sky).
7. **HUD cards:** side padding 6 gp (was 4; text sat on the edge), a stronger light ramp
   (`#1A1D3A` → `#111328` at 45 % → `#0D1022`, alpha unchanged), and a quieter glass tint over
   `hud_border` (white 6 % to 1 %, was 10 % to 3 %). `hud_border` itself is unchanged, so the cave
   contrast of 2.5 holds.
8. **Hierarchy in type:** the title row's value is SemiBold 9 (the one number the eye should land
   on); other values stay Medium. `text_secondary` labels `#B3B8E2` (was `#C3C7EE`), `text`
   `#F1F2FF` (was `#EDEEFF`), so labels step back without failing contrast (about 5.1 : 1 at 80 %
   card opacity over white, against the 4.5 floor).
9. **"Preview" is a 10 gp pill** (`surface` at 88 %, 1 gp white 4 % edge, Medium 8,
   `text_muted`), 3 gp under the card, no text shadow.
10. Pointer moved off the text (it sat over "Session"); mock-only.

### Codex suggestions not taken

- Grouping the clock, purse and contest into one shared surface: a layout feature, not a style
  fix, and it is a card inside a card in the editor. Could be a later "Stack" option.
- Meter 3 gp: 2 gp stays (thicker reads as a loading bar; the drift already gives it life).
- Card vertical padding 4 gp and 3 gp row gaps: would make the 3-row card 48 gp tall and break
  the 15 % screen budget for the default layout. Side padding only.
- Card grain down to 2 %: invisible at 3 % already on 1:1 screenshots; leave at 3 and tune in game.

### Proposed spec changes (design-language.md)

- **9.13 Top strip:** 24 gp tall with a 2 gp inner inset (controls stay 20 × 20), radius 4,
  buttons radius 2; 1 gp `divider` lines (white 7 %, 10 gp tall, 2 gp air) between the four
  groups; the scope chip is `chip_quiet` (white 6 % on `surface_raised`, `text_secondary`), not
  `surface_sunken`; Widgets in `text_secondary`.
- **9.13 Cards, Selected:** ring in `accent_text` over `focus_gap`, not `focus_ring`. Handles are
  white with a 1 gp `accent_text` border and radius 1, shown only when not dragging. Update the
  2.3 `focus_ring` row: "keyboard focus only".
- **9.13 Dragging:** snap guides in a new token `guide` (`#A69BFF`) at 85 % with a 1 device-px
  `focus_gap` underlay at 25 %, instead of `accent` at 60 %. `accent` row in 2.3 loses "snap
  guides".
- **9.13 Opening:** "Preview" is a pill (`surface` 88 %, 1 gp white 4 % edge, Caption style in
  `text_muted`, 10 gp tall, padding 4) 3 gp under the card, never shadowed text.
- **9.11 Box:** padding 6 × 3 (was 4 × 3); target width stays 112, so the label column loses
  4 gp. Surface ramp for HUD cards `#1A1D3A` / `#111328` (45 %) / `#0D1022` (4.5.1 gets a
  `hud_top` / `hud_bottom` pair); glass tint on HUD cards white 6 % → 1 % (4.5.3).
- **3.3 Roles:** add "Key value: SemiBold 9, tabular, `text`; the title row's value only, at most
  one per card".
- **2.2 Text:** `text_secondary` `#B3B8E2`, `text` `#F1F2FF`; rerun the 2.9 contrast test (HUD
  labels at 80 % card opacity over white must stay at 4.5 : 1 or more).
