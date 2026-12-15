# Tooltip, chat and tab list mock: review notes

Mock: [tooltip-chat.html](tooltip-chat.html), screenshot [tooltip-chat.png](tooltip-chat.png)
(1280 × 720, GUI scale 2). This is a component sheet: in the game the tab list, an open inventory
and the closed chat are never on screen together. Round 1 is in git history.

## Round 2 (2026-12-15)

Built from the round 2 design-language.md (3, 4.5, 7.1, 9.4, 9.6 to 9.8, 9.10).

- **Font:** Inter Regular, Medium and SemiBold from [fonts/](fonts/) (SIL OFL, `OFL.txt`), the
  same files as branch `claude/font-prototype`. The `tools/fonts/` bake is emulated in CSS:
  `tnum`, `cv05`, `cv08`, +0.016 em, kerning off. Tooltip name SemiBold 10 gp, lore Regular 9 gp on
  an 11 gp line, values Medium; server bold (`§l`) in SemiBold.
- **Game font stays** for chat and the XP level number (3.2), with VT323 as the stand-in as in
  round 1. The `×3` duplicate chip is ours, so it is Inter Medium 8.
- **Surfaces (4.5):** lit gradients with the exact `_top`/`_bottom` stops, glass edge
  (white 10 % to 3 %), top highlights, grain generated in the page (seeded two-sided noise, one
  texel per screen pixel: 3 % tab list, 4 % tooltip, 5 % panel and wells), shadows 32 % (tooltip)
  and 45 % (panel). Chat backing: lighting only. Tab list: `hud_border` under the glass tint, no
  shadow.
- **Tooltip:** 2 gp rarity edge, the static Legendary header band (12 % to 0 over the name row),
  attached 12 gp right of the hovered slot and level with it. Nothing on it moves.
- **Motion:** only the XP bar's signature gradient drifts (10 s, midpoint ±15 %, ends fixed), the
  one place on this sheet where 7.1 allows it. Tooltip, chat and tab list are static by spec.
- **Item icons** are Hypixel's SkyBlock pack textures, referenced in place from
  `../../../../sources/hypixel-pack/` (git-ignored, never copied), drawn pixelated. The mock needs
  that folder locally to show them.

## Invented for this mock (not in the spec yet)

- The inventory crop (2 × 5 slots) exists only to show the slot-attached tooltip.
- The HUD hotbar look (a HUD card strip with sunken wells and a `text` 80 % selected frame) is not
  specified in 9.10; it is a placeholder.

## Round 2: art-direction review (2026-12-15)

Two critiques of the first round 2 build: Claude as art director, and Codex (OpenAI) as a senior
UI designer (its verdict: 7/10; Inter 8/10 "clean and professional, keep it", shading 6/10 because
grain showed more than light, animation subtle, hierarchy 5/10). Visual references only from
praised game UIs and premium apps (Destiny 2 item cards, Raycast, visionOS), never mods.

**What was wrong**
- The tooltip name sat 1 gp above the first stat; the 12 % header band was invisible, so the
  rarity edge read as a stripe pasted on a flat box (no item identity before the stats, as
  Destiny 2 does it).
- Grain was drawn at twice its token (the mock's generator doubled the alpha), so the tooltip read
  as paper and the panel as dusty, while the 3 to 4 % lighting gradient was hardly visible: texture
  without light.
- The tooltip had no 9 % top highlight (4.5.2), only the rarity edge.
- Our price rows looked like more lore; server bold (`RIGHT CLICK`, `LEGENDARY SWORD`) in SemiBold
  competed with the name.
- Tab list headings had 0 gp below them (3.3 says 2), so headings ran into the rows.
- The hovered slot nearly vanished behind the purple sword; the hotbar's selected frame sat
  outside the well and touched the strip's glass edge (a double outline).

**What changed in the mock**
- Tooltip: padding 7 gp at the sides and top; name SemiBold 10 with 3 gp below it; header band
  16 % (was 12 %) fading to 0 at 23 gp, just past the name group; 9 % white highlight right under
  the 2 gp rarity edge; grain 3 % (was 4 %, now a true peak); stronger raised stops for the box
  (`#22264A` top, `#15182F` bottom).
- **Footer tray** for our additions: a flush region at the bottom of the tooltip, black 22 % fading
  to 7 % (no line, no seam), full width, part of the box like the settings sidebar is part of the
  sheet (not a card in a card). It separates Hypixel's lore from our data at a glance.
- `Shift` as a keycap (6.2 keycap, raised gradient, Medium 8) followed by `2 more` in `text_muted`.
- Server bold in lore draws in **Medium**; SemiBold is reserved for the name, so the name is the
  only heavy line.
- Grain generator: the token is now the peak alpha (removes the ×2).
- Tab list: 2 gp under each heading.
- Hovered slot: lighter well (`#383F76` to `#292E55`), 11 % top highlight, edge `#7F86CC`.
- Hotbar: the selected frame is drawn inside the well.
- Not changed: palette, chat and XP level in the game font, the XP drift (10 s, ±15 %; the only
  motion on this sheet). Rejected from Codex: a 22 px (11 gp) name (off the type scale) and a
  separate darker muted token for tooltip greys (the hierarchy fixes above were enough).

**Proposed spec changes**
1. **9.6 Box:** padding 7 gp at the sides and top (was 6 × 5; with no additions, 6 gp at the
   bottom), with 3 gp between the item name and the lore.
   Grain 3 % on tooltips (4.5.4 table: tooltips move from 4 % to 3 %).
2. **9.6 Rarity:** header band 16 % (was 12 %), fading to 0 3 gp below the name row. The name
   keeps 5.9 : 1 over the band's strongest point (legendary measured).
3. **9.6 Our additions:** drawn in a **footer tray** flush with the tooltip's sides and bottom:
   black 22 % → 7 % over the tooltip fill, no line; 4 gp padding above, 5 below. The Shift hint
   becomes a keycap `Shift` + `2 more` in `text_muted`. Section 10 item 12 ("keycap boxes") stays
   limited to the settings search hint.
4. **9.6 Lore type:** server bold (`§l`) in tooltip lore draws in Medium, not SemiBold (3.1 rule
   amended: SemiBold only for titles and the item name).
5. **4.5.1:** new tokens `tooltip_top` `0xF722264A` and `tooltip_bottom` `0xF715182F` (tooltips
   only; other raised surfaces keep their stops). Contrast on `tooltip_top`: `text` 12.7,
   `text_secondary` 8.8, `text_muted` 5.1, `rarity_ultimate` 4.66, but `mc_dark_blue` `#6B7BFF`
   falls to 4.09, so lift **`mc_dark_blue` to `#7686FF`** (4.59 there, 5.8 on `surface`).
6. **4.5.2:** say explicitly that the tooltip's 9 % highlight sits directly under the rarity edge.
7. **4.5.4:** define the token as the **peak** alpha of the two-sided noise, not the mean.
8. **6.2 Slot hover:** `slot_hover_top` `#383F76` / `slot_hover_bottom` `#292E55`, 11 % highlight,
   `slot_hover_edge` `#7F86CC` (was `#5A5FA0`), so an item of the accent's own hue stays visible.
9. **9.10 hotbar:** the selected-slot frame is drawn inside the slot (inset), never touching the
   strip's edge.
