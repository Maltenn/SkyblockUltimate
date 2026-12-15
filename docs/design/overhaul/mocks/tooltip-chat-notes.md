# Tooltip, chat and tab list mock: review notes

Mock: [tooltip-chat.html](tooltip-chat.html), screenshot [tooltip-chat.png](tooltip-chat.png)
(1280 × 720, GUI scale 2). This is a component sheet: in the game the tab list and an item tooltip
are never on screen together.

## What the review found and what changed (2026-12-15)

- **Consolas made it look like a code editor.** Switched to VT323 at 20 px, the same stand-in
  `chest-menu.html` uses, with ligatures off. All mocks should share one stand-in font.
- **Raw Minecraft colour codes looked neon** (`#5555FF`, `#55FF55`, `#FFFF55`) and fought the
  indigo palette; vanilla `§9` blue on the chat backing was 3.5 : 1, `§8` grey 2.4 : 1. Every
  colour code now maps to a tuned value (proposal 1 below).
- **Tab list was 488 gp wide**, wider than the 480 gp design width. Columns are now sized to their
  content: about 300 gp.
- **Tab list noise:** brackets around levels dropped; an invented "Profile" heading with a
  "Profile" row under it renamed to Hypixel's "Info"; player levels in `text_secondary`, not
  `text_muted` (no `text_muted` on the HUD).
- **Tooltip additions** repeated "coins" on every row. Prices are coins by default in SkyBlock;
  the unit is gone and the exact values stay right-aligned.
- **Tooltip** now sizes to its content (142 gp, under the 200 gp cap) instead of a fixed 196 gp,
  and is anchored 8 gp right of a real pointer.
- Chat: the duplicate chip sits 2 gp after the text; `§8` separators are lifted to
  `text_secondary` on the chat backing.

## Proposed changes to design-language.md

1. **Tuned server colours, on by default for tooltips and chat.** Section 2.7 already remaps
   rarity name colours, but leaves every other `§` code at vanilla's values, so a tooltip mixes
   tuned and neon colours. Proposed: one table that maps all 16 codes to tokens, applied to lore
   and chat by default. The setting becomes **Original server colours** (default off). This
   replaces "Harmonise chat colours (default off)" in 2.7 and 9.7.

   | Code | Value | On `tooltip_background` |
   | --- | --- | --- |
   | `§0` | `surface_sunken` (only if drawn on a light fill; otherwise `text_secondary`) | |
   | `§1` | `#6B7BFF` | 4.9 |
   | `§2` | `#3FBF6F` | 7.4 |
   | `§3` | `#3FC6C6` | 8.5 |
   | `§4` | `rarity_ultimate` `#F45F74` | 5.6 |
   | `§5` | `rarity_epic` `#BC85FF` | 6.6 |
   | `§6` | `rarity_legendary` `#FFB547` | 10.0 |
   | `§7` | `text_secondary` `#C3C7EE` | 10.6 |
   | `§8` | `text_muted` `#9196C8`; `text_secondary` on the HUD and chat | 6.2 |
   | `§9` | `rarity_rare` `#7A9BFF` | 6.7 |
   | `§a` | `rarity_uncommon` `#5EE08A` | 10.5 |
   | `§b` | `rarity_divine` `#5EE3FF` | 11.6 |
   | `§c` | `rarity_special` `#FF7A8A` | 7.0 |
   | `§d` | `rarity_mythic` `#FF73D9` | 7.3 |
   | `§e` | `#FFE07A` | 13.5 |
   | `§f` | `text` `#EDEEFF` | 15.3 |

   Hex colours sent as RGB text components (not `§` codes) are left alone.
2. **Tab list column gap.** 9.8 gives 8 gp gutters. That works between a label and its value,
   but between Hypixel's columns a right-aligned value then runs into the next label
   ("684 Strength"). Proposed: 8 gp between label and value, 16 gp (`gap_xl`) between columns.
3. **Units in tooltip additions.** The Numeric rule in section 3 puts units in their own column.
   For coin prices, proposed: no unit at all; the label ("Lowest BIN", "NPC sell") already says
   it is a price.
4. **One stand-in font for all mocks** (VT323 20 px / 22 px line, ligatures off), noted in the
   mock folder, so screenshots compare fairly. The real build uses Minecraft's font.
