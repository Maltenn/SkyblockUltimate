# Chest menu mock: art-direction notes

Critique of `chest-menu.html` against [design-language.md](../design-language.md) and Marc's brief
("really clean, minimalistic", "less is more"), 2026-12-15. Three passes; the mock and
`chest-menu.png` show the result.

## What looked wrong

1. **Menu buttons drawn as storage.** With filler hidden, every SkyBlock Menu item still sat in a
   dark well, so the panel read as scattered dark tiles with holes between them.
2. **Rarity confetti.** A 2 gp full-width bar under 14 inventory items in six colours was the
   loudest thing on screen, louder than the items.
3. **Checkerboard inventory.** 30 empty wells at full strength outweighed the items in them.
4. **Unreadable lore grey.** Hypixel's `§8` (`#555555`) is 2.4 : 1 on `tooltip_background`
   ("Sword", "Mana Cost"). Vanilla neutral greys also clashed with the indigo surfaces.
5. **Tooltip glued to the panel.** The mock placed it 16 gp from the pointer (the doc says 8); at 8
   it overlaps the panel edge by 6 gp. A pointer-anchored tooltip also jitters as the mouse moves
   inside a slot.

## Proposed changes to the design language

- **9.5, menu buttons have no well.** On a confirmed menu, real items draw straight on the panel;
  the `slot_hover` well appears only under the pointer. Navigation items keep the `surface_raised`
  well, so it is the one tile left and reads as "control". Storage-like menus (backpacks, ender
  chest, sacks) keep wells: the data repo marks a menu as `buttons` or `storage`.
- **9.4, rarity mark is a 1 gp underline**, inset 3 gp from each side and 1 gp from the bottom, at
  80 %. Not 2 gp across the well.
- **9.4 and 6.2, empty storage wells recede:** `surface_sunken` at 60 % (new token
  `slot_empty` `0x990B0C1D`). Filled wells stay opaque.
- **9.6, lore greys join the palette.** Only the two non-semantic greys are remapped inside our
  tooltip: `§7` to `#A9ADCF` (8.0 : 1) and `§8` to `#7A7FA8` (4.5 : 1). Every other colour stays
  as Hypixel sent it. Setting: part of **Harmonise colours**, but on by default for these two greys.
- **9.6, anchor slot tooltips to the slot, not the pointer.** Left edge 12 gp right of the hovered
  18 gp cell, top level with the cell; right side first, flipping left only when it would not fit
  (replaces "the side with more room", which would cover the menu every time). It stays still while
  the pointer stays in the slot. Non-slot tooltips keep the 8 gp pointer rule.

## Not changed, noted

- The empty first row and the gap above the bottom row are Hypixel's slot layout. We never move
  slots, and cropping the panel would leave live click areas outside it, so the space stays.
- The other mocks use three different pixel fonts (VT323, Tiny5, Jersey 10). They should share
  one stand-in, so side-by-side comparisons are fair.

## Round 2 (2026-12-15)

The mock now follows the round 2 spec: Inter in place of the pixel font, lit surfaces with grain,
and real item art.

- **Type.** Inter from `fonts/` (OFL, `fonts/ofl.txt`) with `tnum`, `cv05`, `cv08`, +0.016 em and
  kerning off, which is what the baked game files will do. Title SemiBold 12, tooltip name SemiBold
  10, lore Regular 9, prices Medium 9. Slot counts stay in the game font, drawn from the game's own
  `ascii.png`.
- **Surfaces (4.5).** Both sheets are lit from above and have the glass edge, 5 % grain and the
  45 % shadow. The chest sheet is the frontmost sheet, so its top highlight is the signature
  gradient at 35 %; the inventory sheet's is white at 7 %. Filled wells use the inverted gradient,
  the 2 gp inner shadow and the 4 % lip. Empty wells get the gradient only. The Close button
  is a raised tile with its 9 % highlight. The tooltip has raised lighting, 4 % grain, the 32 % shadow and
  the static 12 % rarity header band.
- **No motion on this screen.** 9.5 (chest menus: no 7.1 motion) and 9.6 (tooltips never animate)
  rule it out, so the mock has no colour loop.
- **Item art is not in the repo.** The HTML reads it at view time from two git-ignored folders:
  `sources/hypixel-pack/` (SkyBlock items) and `sources/vanilla-26.4/` (vanilla items on the
  SkyBlock Menu buttons, the Steve head, chest and crafting table faces, and `font/ascii.png`,
  unzipped from the local 26.4 client jar). The SkyBlock Menu buttons are vanilla items on
  Hypixel, and Hypixel's pack does not contain those. Without these folders the slots are empty.
- **Noticed, not changed.** The 2 gp tooltip rarity edge covers where the 9 % top highlight would
  go, so the tooltip has no white highlight. The header band does that job. The spec could say so in 9.6.
  At 35 %, the signature highlight on the chest sheet is only just visible at GUI scale 2. It is worth
  a look when tuning effect strengths (section 16).

### Round 2 art pass: critique and fixes (2026-12-15)

A harsh review of the round 2 mock against Marc's words ("very clean and professional", "more
shading and texture", "slight gradient animation") and Marc's follow-up rule: visual references
are only praised game UIs and premium apps, never other Minecraft mods. Codex reviewed it
separately as a senior UI designer (scored it 6.5/10). Three render passes followed, at 1280 × 720.

**Verdict before the pass.** Inter fixed the font complaint. The rest fell short:
- **Flat.** The sheet gradient was 6 to 10 levels per channel over 280 px, so you could not see it.
  "More shading" did not show on screen.
- **Grain too strong.** At 6 % and 5 % it read as a noisy photo over the sky and the empty chest
  rows. This is the pixel look Marc rejected, in another form.
- **Panels of equal weight.** The chest and the inventory looked like two windows of equal rank.
- **Title too small.** It was drawn at 12 gp, but 3.3 says 14 when the screen is 640 gp wide.
- **Weak hover.** A purple sword on a purple well with a dim `#5A5FA0` edge. You could not see at
  once which slot the tooltip belonged to.
- **Rarity underlines looked like durability bars.** Codex's point, and correct: a 2 px coloured
  bar under a sword is how the game shows durability.
- **The tooltip read as one block.** Our price rows ran straight on from Hypixel's lore, and the
  orange edge, wash, name and lore made the screen more orange than indigo.
- **The signature highlight was barely visible** at 35 %.

**What changed in the mock:**
1. **Light.** The sheet is now one continuous gradient (`#171933` → `#111328` at 45 % → `#0E1023`,
   at 96 %). A 1 gp bottom shade (black 25 %) sits inside the foot. The shadow has two layers: a
   contact layer (y +1 gp, 2 gp blur, black 30 %) and an ambient layer (y +4, 14 gp blur, indigo
   black 50 %).
2. **Key light, frontmost sheet only.** One soft indigo pool (`#7C74FF` at 16 %) comes from the
   upper left, over 95 × 80 % of the sheet. It is static. Other sheets get a centred white 3 % sheen.
   This is the "one light source" idea from visionOS and Destiny 2's menu backdrops.
3. **The inventory is quieter.** It is one step darker (`#13152C` → `#0B0D1D`), with a smaller
   shadow and its top highlight at 60 %.
4. **Grain halved:** backdrop 3 %, sheets 3 %, wells and tooltip 2.5 %. You find it only by
   looking for it, and it still breaks up banding.
5. **Title 14** (SemiBold, 16 gp line box, −0.005 em), `accent_text`. Codex wanted a near-white
   title and an accent dash under it. Rejected: the title is our one static use of the accent, and
   a dash would be ornament.
6. **Signature highlight** at 65 % → 72 % (mid stop `#8475FF`) → 62 %, ends fading over 20 %.
7. **Lit hover well.** It runs `#3E4480` → `#2D325E` → `#272B53` at 165°, with a 1 gp `#7F7BE6`
   edge and a soft inner top light (accent 14 %, 2 gp). It changes instantly and does not glow or
   pulse.
8. **Rarity is a tinted well floor**, not an underline: the tier colour from 0 at 40 % of the well
   to 16 % at the bottom, plus a 1 gp floor line at 45 % that fades at both ends. This follows the
   tier backgrounds in Destiny 2, Diablo IV and Apex. It can never be read as durability, and at
   these values it is quieter than the round 1 bar.
9. **Tooltip.**
   - The rarity edge is now 1 gp, and the header wash is 11 %, fading to the right (105°) and down
     by the end of the name row. The name keeps its rarity colour.
   - Side padding is 8 gp.
   - Our rows sit in a **footer strip**: full width, sunken tint 30 to 42 %, with a 1 gp dark inner
     top edge and no line. Hypixel's lore and our additions now read as two zones, as on a Destiny 2
     item card.
   - Lore wraps balanced (`text-wrap: pretty`), so no word is left alone on the last line.
10. **Motion: one proposed exception.** The chest's signature highlight drifts on the 7.1 clock
    (10 s, ±15 % of its midpoint). It is a 1 gp edge, not content: slots, items, title and tooltip
    stay still. Codex disagrees and would keep chest menus fully still. Marc asked for "slight
    gradient animation", and the chest menu is the screen players see most, so it is offered as a
    choice for Marc (below). The PNG shows phase 0.

**Not taken from Codex:**
- Name 11 gp and a 12 gp lore line box: they make long SkyBlock tooltips about 10 % taller, and
  9.6 already fights height.
- A separate muted style for the "Sword" line: it is Hypixel's own lore line, and we do not restyle
  individual server lines.
- Per-role tracking beyond the title: the bake in 3.1 already tracks per size.

**Still not the best Minecraft UI, and why.** The chest's empty first row and its gap row are
Hypixel's layout, and we cannot crop them. So the top of the panel stays empty, and the key light
is what keeps it from looking dead. The game-font counts ("16", "64") are the one place pixel text
is left on screen, sitting on our Inter type. A drawn replacement for counts would be the next
biggest step, but 9.4 keeps vanilla's count layer untouched on purpose (compatibility). Worth
deciding with Marc.

### Proposed spec changes (round 2 art pass)

- **4.4 / 4.5.4 grain:** backdrop 6 → 3 %, sheets and wells 5 → 3 % and 2.5 %, raised and tooltips
  4 → 2.5 %. Tune range 2 to 5 %, not 2 to 8 %. The mock's noise is Gaussian; ship the blue-noise
  texture the spec names.
- **4.5.1:** the surface gradient runs continuously top to bottom (`_top` → flat at 45 % →
  `_bottom`), with no plateau, and the `_top` / `_bottom` steps are about 5 % lightness instead of
  3 to 4 %. New **4.5.1b key light:** the frontmost sheet only gets one static `accent` radial at
  16 % from the upper left (centre 10 %, −12 %; radius 95 × 80 % of the sheet). Other sheets get a
  centred white 3 % sheen. It never moves.
- **4.5.2:** add a 1 gp **bottom shade** inside sheets (black 25 %, ends fading like the
  highlight). Signature highlight 35 % → 65 / 72 / 62 % with a `#8475FF` mid stop.
- **4.5.5 shadow:** two layers, a contact layer (black 30 %, y +1, 2 gp) plus an ambient layer
  (`#030410` 50 %, y +4, 14 gp). Supporting panels (the inventory under a chest) use 26 % / 36 %
  and are one surface step darker, with the top highlight at 60 %.
- **9.4 rarity mark:** replace the 1 gp underline with a **tinted well floor**: the rarity colour
  from 0 at 40 % of the well height to 16 % at the bottom, plus a 1 gp floor line at 45 % inset
  4 gp, ends fading. It still respects the setting and the "known tier only" rule. Contrast check:
  the item must still separate from the floor (screenshot review, all six tiers).
- **6.2 / 9.4 slot hover:** a lit hover well (`#3E4480` → `selected` → `surface_hover` bottom at
  165°), a 1 gp `#7F7BE6` edge (new token `slot_hover_edge`, replacing `#5A5FA0`), and an inner top
  light of accent 14 % over 2 gp. It changes instantly.
- **9.5 title:** state plainly that chest titles follow 3.3's width rule (14 gp at 640 gp and up;
  at GUI scale 2 on 1280 × 720 that is always 14).
- **9.6 tooltip:**
  - 1 gp rarity edge (was 2).
  - Header wash 11 %, fading right (105°) as well as down.
  - Padding 8 × 5.
  - **Our additions sit in a full-width footer strip** (`surface_sunken` at 30 to 42 %, with a
    1 gp inner top edge of black 18 %) instead of after a bare 6 gp gap.
  - Lore wraps balanced: never leave a single word on a wrapped last line when moving one word
    back fits without adding a line.
- **7.1 / 9.5 (for Marc):** allow the signature drift on the **chest sheet's top highlight only**
  (one 1 gp edge, 10 s, ±15 %, freezes with Ambient motion off, Reduce motion and in combat
  contexts). Everything else in chest menus and tooltips stays still. Codex recommends against it.
  Default: on if Marc likes it in motion, otherwise static.
