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
