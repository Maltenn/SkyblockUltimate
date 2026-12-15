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
