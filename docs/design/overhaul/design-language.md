# Skyblock Ultimate visual language

**Status:** adopted 2026-12-15 (Marc's overhaul brief; decisions.md). Points in section 16 use the recommended option until Marc answers. Where this doc and
[docs/design-system.md](../../design-system.md) disagree, this doc describes the target and
design-system.md describes what is built today. Section 14 lists which earlier decisions it would
replace. Revised the same day after six art-direction passes on the mocks in [mocks/](mocks/);
section 17 lists what changed. **Round 2** (same day, after Marc's review of the round 1 mocks):
a smooth font instead of the pixel font, light and texture on surfaces, and slow colour motion on
accent elements. The palette is unchanged. Research behind it: `docs/research/ui-overhaul/round2-*.md`
(praised game UI, font choice, font rendering, shading and texture, animated gradients) and the
in-game font prototype on branch `claude/font-prototype`. **Round 2 art pass** (same day): six
mock reviews, each with a second critique by Codex, found the round 2 light too faint to see and
the grain too strong; the numbers in 2, 4.5, 6.2, 7.1 and 9 were retuned from those mocks (section
17).

**Visual references (Marc, 2026-12-15).** Looks are taken only from the most praised clean game
UIs (Destiny 2, NieR: Automata, Returnal, Death Stranding, Ghost of Tsushima, The Last of Us
Part II) and premium apps (Apple's visionOS materials, Linear, Raycast). Other Minecraft mods and
clients are never a visual reference; they may be read only for technical how-to (for example how
text rendering works).

**How it was made.** Four competing drafts are in [drafts/](drafts/): Solid, HUD-first, Glass and
Codex's Meridian. Five judges reviewed them. Four judges chose **Solid** as the base; one chose
HUD-first, and Codex ranked its own draft first. This doc starts from Solid and adds the best
ideas from the other three drafts:
- **From HUD-first:** HUD card anatomy, contrast test and accent budget.
- **From Meridian:** the input contract, focus ring, settings geometry, motion cuts and chat
  backing.
- **From Glass:** the pause menu, the tooltip rarity edge and the High-contrast option.

It also fixes every problem the judges raised (section 15). All contrast figures come from the
WCAG 2.2 formula applied to the hex values below. A HUD figure is measured after blending the card
with the backdrop at the card's drawn alpha.

All sizes are in **GUI pixels (gp)**, the scaled units Minecraft lays screens out in. One gp is
2 to 4 screen pixels. Screens are designed at **480 × 270** (1080p at GUI scale 4) and
stress-tested at **320 × 240**. They are also checked at 640 × 360 and 960 × 540.

---

> **Density first (Marc, 2026-12-15, after round 2): "don't overwhelm with information and keep spare text to a minimum. The biggest thing is trying to have the HUD be simple and as minimally crowded as possible."** This rule wins over every other section and over the mocks wherever they show more. Concretely:
> - **Every screen:** no sentence where a word works, no word where an icon or the value alone works. No helper or description lines by default (show them on hover or focus only). No captions, subtitles, version strings or hints that repeat what is visible. Section labels only where a list has more than one group.
> - **HUD defaults:** at most **3 cards** on screen at once by default (more only if the player adds them); each card **1 or 2 rows** by default (the rest on the HUD hover key or in the editor); **no title row** by default; units and labels shortened (`Pests 2`, `412k/h`); **Show: When active** is the default for every card except the clock (cards fade out after 10 s without change, back in on change or alert). The default layout covers under **8 %** of the screen. An icon (item texture) may replace a label word.
> - Nothing on the HUD that the vanilla HUD or the sidebar already shows.

> **Blocky, and alive (Marc, 2026-12-19, round 8): "I like the blocky buttons more for everything than I do the smooth edges ones."** This wins over every radius, pill and "no spring" rule below. Every surface has square corners, a 1 gp bevel and a dark outline (4.3); smoothness comes from how things move (7). The built version is in design-system.md, "Blocky shapes" and "Menus move".

## 1. The idea in five lines

1. **Quiet surfaces, one colour.** Deep indigo panels separate by lightness, not lines. One
   indigo-violet accent means "on, selected or current". The world, the items and the numbers are
   the only loud things.
2. **The signature is the accent gradient, used sparingly, and it breathes.** A blue-to-violet
   run (`#5B8CFF` → `#A66BFF`) appears only on progress lines (HUD meters, the XP bar, the boss
   bar) and on the two "you are here" marks (the active tab underline and the selected row bar).
   Its midpoint drifts slowly on one shared 10 s clock (section 7.1). It marks the mod without
   decorating anything else. (Lighting gradients on surfaces, section 4.5, and dark backdrop fades,
   section 8, are not accent and do not count.)
3. **Less is more, measured.** A card shows at most 4 rows. The accent covers under 5 % of a card
   and under 10 % of a screen. Labels are at most 2 words, and there is never a card inside a card.
4. **The shape that lights up is the shape that responds.** The UI draws, hit-tests, clips and
   narrates every control from one layout (section 6.1). This fixes "clicking doesn't work", and
   every screen must pass the click test before it ships.
5. **Sharp, smooth, lit.** Our text is Inter, rasterised at the exact screen size, never the
   pixel font and never scaled or tweened (section 3). Surfaces are lit from above, with a fine
   highlight, a glass edge and grain too faint to point at (section 4.5). Text, numbers, items and
   anything that signals a state never move.

---

## 2. Colour tokens (the new `modern` theme)

The `vanilla` theme stays as it is, as the "looks like the game" fallback. It must define every
new token below; the existing test already checks that both themes define every token.

### 2.1 Surfaces and lines

| Token | ARGB | Use |
| --- | --- | --- |
| `surface_sunken` *(new)* | `0xFF0B0C1D` | Wells: slots, text fields, meter and slider tracks, the inventory model recess |
| `surface` | `0xFF111328` | Screen sheets, settings content, chest and inventory panels |
| `surface_raised` | `0xFF1A1D3A` | Buttons at rest, the settings sidebar, chips, popovers |
| `surface_hover` | `0xFF23274C` | Anything under the pointer |
| `surface_selected` *(new)* | `0xFF2D325E` | Selected row, active segment, pressed secondary button |
| `tooltip_background` *(new)* | `0xF715172F` (97 %) | Tooltips |
| `menu_background` *(new)* | `0xF5111328` (96 %) | Container and chest panels (over blur, so the world barely shows) |
| `border` | `0xFF2A2E55` | Flat fallback for the glass edge (section 4.5.3) when gradients are off (vanilla theme, a failed primitive). Never inside a panel |
| `divider` *(new)* | `0xFF22264A` | 1 gp break between groups when spacing alone is not enough (dense tables only) |
| `scrim` | `0x8C0A0B1E` (55 %) | Tint over the vanilla blur behind full screens |
| `scrim_opaque` *(new)* | `0xC70A0B1E` (78 %) | Used instead of `scrim` when the player's blur slider is 0 |
| `scrim_rail` *(new)* | `0xD90A0B1E` (85 %) | Pause menu: behind the button column, easing to `scrim` across the rest of the world (9.2). Free text on a flat 55 % scrim fails over snow |
| `editor_scrim` *(new)* | `0x660A0B1E` (40 %) | Behind the HUD editor, with no blur |
| `shadow` | `0xFF000000` | Tint of the drop-shadow sprite on screens (section 4.5.5); its strength comes from `shadow_alpha_*`. *Round 2: on (was off)* |
| `glow` *(new)* | `0x387C74FF` (accent at 22 %) | Peak of the hover glow on buttons, 3 gp falloff (section 7.1). Follows the Accent setting. *Round 2: on (was off)* |

The surface steps are wider than in Solid's draft, so raised and hover can be told apart at GUI
scale 2 (judge 4). Luminance roughly doubles from step to step: sunken → surface → raised → hover
→ selected. The flat values above stay the reference colour of each level; round 2 draws each one
as a top-lit gradient between its `_top` and `_bottom` stops (section 4.5.1).

### 2.2 Text

| Token | ARGB | On `surface` | On `surface_hover` | Rules |
| --- | --- | --- | --- | --- |
| `text` | `0xFFEDEEFF` | 15.9 | 12.5 | Values, names, focused labels |
| `text_secondary` | `0xFFC3C7EE` | 11.1 | 8.7 | Labels on screens and tooltips. On the HUD, labels, units and card titles use the quieter `hud_label` (2.5) |
| `text_muted` | `0xFF9196C8` | 6.4 | 5.0 | Section labels, hints, the description line. **Never on the HUD, never on `surface_selected`** (4.3 there) |
| `text_disabled` *(new)* | `0xFF6A6F9E` | 3.7 | | Disabled labels only. A disabled row always shows its reason in the description line |
| `text_on_accent` | `0xFF0B0A1E` | 5.4 on `accent` | | Ink (text) on the primary button. Never white text (white on the accent is 3.6 : 1, under 4.5) |

### 2.3 Accent

| Token | ARGB | Use |
| --- | --- | --- |
| `accent` | `0xFF7C74FF` | **Shapes only:** toggle track when on, slider fill (always the flat colour, never the signature gradient), the primary button fill, the caret, and the fallback for the selection bar and tab underline. 5.1 : 1 on `surface`. Fills get the lighting gradient of 4.5.1 |
| `knob_on` *(new)* | `0xFFFFFFFF` | Toggle knob when on. A shape, so it needs 3 : 1 against the track: 3.6 on `indigo`, 3.1 on `blue`, 3.4 on `violet`. A light knob is the switch everyone recognises; a dark one reads as a hole |
| `accent_hover` *(new)* | `0xFF8E87FF` | Primary button hover (ink 6.6 : 1) |
| `accent_pressed` *(new)* | `0xFF7068FA` | Primary button pressed (ink 4.7 : 1) |
| `accent_text` *(new)* | `0xFFB7B4FF` | Accent-coloured text: screen title, active tab label, search match highlight, a highlighted HUD value. 9.6 : 1 on `surface` |
| `key_value` *(round 17)* | `0xFFB7B4FF`, Classic `0xFFFFFFFF` | The one number of a HUD card or menu panel the player came for (section 5) |
| `accent_soft` | `0xFF272A60` | "New" chip fill. `accent_text` on it reads at 6.9 : 1 |
| `accent_start` / `accent_end` *(new)* | `0xFF5B8CFF` / `0xFFA66BFF` | The signature gradient, along the filled part (left to right; top to bottom on the vertical selection bar). On a meter it spans the fill, not the track, so every fill shows both ends; on the underline, the bar and the highlight the fill is the whole shape. Used only on: HUD meters, menu progress meters, the XP bar, accent boss bar fills, the active tab underline, the 2 gp selected-row bar, the one hero halo per screen (7.1) and, at 65 to 72 %, the top highlight of the frontmost floating sheet (4.5.2). Its midpoint drifts (7.1). A run shorter than 8 gp along the gradient uses flat `accent`, because a short gradient looks stepped. Never on sliders, toggles, buttons, text, rails, panels or backgrounds, so it stays the mod's signature |
| `focus_ring` | `0xFFDEF5FF` | 1 gp keyboard-focus outline only. Ice white, so it is never mistaken for "on". (The HUD editor's mouse selection uses `accent_text`, 9.13) |
| `guide` *(new)* | `0xD9A69BFF` (85 %) | HUD editor snap guides, over a 1 device-pixel `focus_gap` underlay at 25 %, so they show over the sky (9.13) |
| `focus_gap` *(new)* | `0xFF0A0B19` | The 1 gp dark line between a control and its focus ring, so the ring shows over bright fills and snow |

There is one accent hue. Location and action do not get separate colours (a judges' verdict
against Meridian). The flat accent sits in the middle of the gradient, so the gradient reads as
"the accent, moving".

**The "Main color" setting** (`appearance.style.accent`) has six choices. All of them pass the same contrast tests:
- `indigo`: `#7C74FF`, the default.
- `blue`: `#6E8BFF`. Ink 6.3 : 1, and 5.9 : 1 on `surface`.
- `violet`: `#9472FF`. Ink 5.7 : 1, and 5.3 : 1 on `surface`.
- `tide`, `moss` and `graphite` (round 17) are whole color sets: panels, lines and quiet text turn with the
  accent. `core.ui.ColorSet` turns every indigo color in OKLCH and keeps its WCAG luminance, so the
  figures of the indigo table hold (text shades get 2 % more light against rounding). Status, rarity
  and server colors never turn.

| Set | Panels: hue, chroma × | Accent: hue, chroma × | `accent` | `accent_text` |
| --- | --- | --- | --- | --- |
| Tide | 222, 0.85 | 192, 0.62 | `#0B9693` | `#86C7C7` |
| Moss | 158, 0.42 | 122, 0.78 | `#769107` | `#ACC48A` |
| Graphite | 262, 0.13 | 252, 0.52 | `#568AC3` | `#A5BEDF` |

  Moss was drawn with the accent at hue 149 (`#249A49`). That stood 6 apart (OKLab × 100) from `success`,
  so what is on looked like what is good. At 122 it stands 9 apart, and its gradient ends keep half the spread, away
  from `warning`. A test holds every accent at least 8 from `success`. Fixed shades of night blue in the
  code go through `Themes.night(theme, shade)`; a new one must too. New sets go at the end of `Themes.ACCENTS`.

Each choice sets `accent`. `accent_hover` and `accent_pressed` are derived by moving the colour one
lightness step up or down.

### 2.4 Status

| Token | Fill | `_soft` (chip fill only) | On `surface` | On its soft fill |
| --- | --- | --- | --- | --- |
| `success` | `0xFF4FD6A8` | `0xFF14302E` | 10.0 | 7.7 |
| `warning` | `0xFFFFC870` | `0xFF3A2F22` | 12.0 | 8.5 |
| `danger` | `0xFFFF7A92` | `0xFF3D1B2C` | 7.4 | 6.1 |
| `info` *(new)* | `0xFF6CCBFF` | `0xFF162E45` | 10.1 | 7.7 |

The `_soft` fills are now contrast-checked (the judges flagged this as open). Status colour
appears only as text, a meter fill or a chip, and never as a panel or button background. **Colour
is never the only signal.** A status always carries a word, a symbol (`!`, `✓`, `×`) or a signed
number (`+1.2k`, `−3`).

### 2.5 HUD

| Token | ARGB | Use |
| --- | --- | --- |
| `hud_background` | `0xEB111328` (92 %, the default) | HUD cards and closed-chat backing. The opacity slider runs 30–100 % (round 11) and fades the border with it. Beside an open menu cards are solid at every setting, like the menu, so the scoreboard does not shine through |
| `hud_border` | `0xFF2C3260` | Base of the 1 gp edge on HUD cards and the hotbar, so cards stay apart over dark caves. The glass tint (white 12 % → 2 %, 4.5.3) lies over it: 2.3 : 1 against a cave at the top, 1.7 at the bottom, where the card alone is 1.04 : 1. *Round 2 art pass: was `#343A68`, which made the frame the loudest part of the card* |
| `hud_label` *(new)* | `0xFFB8BDE6` | HUD labels, units and card titles. Quieter than `text_secondary`, so values lead without a second weight |
| `bar_track` | `0xFF22264A` | Empty part of a meter |

The floor is 80 % opacity because of the contrast test. At the floor, measured on the card's
lightest point (the `surface_top` stop of 4.5.1) over the worst backdrops:

| Backdrop | `text` | `hud_label` |
| --- | --- | --- |
| White | 7.7 : 1 | 4.8 : 1 |
| Sky `#78A7FF` | 9.9 : 1 | 6.2 : 1 |
| Lava `#FF8A00` | 10.4 : 1 | 6.5 : 1 |

A darker `hud_label` (`#A9AFD8`) was tried and measured 3.9 over white, so it was dropped. At
HUD-first's 72 % floor, labels over white fall under 4.5 : 1, which is why the floor is no longer
72 %. Players who want less card can switch to **Text only** (section
13.10), which shows a warning that it is hard to read over snow.

### 2.6 Slots and overlays

| Token | ARGB | Use |
| --- | --- | --- |
| `slot_hover` *(new)* | `0xFF2D325E` | Flat reference of the slot well under the pointer, drawn **behind** the item. It replaces vanilla's white square drawn over the item. Drawn as a lit well: `slot_hover_top` `0xFF383F76` → `slot_hover_bottom` `0xFF292E55`, with an 11 % top highlight |
| `slot_hover_edge` *(new)* | `0xFF7F86CC` | 1 gp inset edge of the hovered well. *Round 2 art pass: was `#5A5FA0`, which an item in the accent's own hue hid* |
| `slot_empty` *(new)* | `0x990B0C1D` (60 %) | Empty slot in a storage container, so empty wells recede and the items lead. Filled slots keep the opaque `surface_sunken` well |
| `dim` *(new)* | `0xA60B0C1D` (65 %) | Over a slot that misses a search, or over the world behind a popover's sheet |

### 2.7 Rarity (display colours for names and the slot or tooltip edge)

| Token | ARGB | Vanilla | On `surface` | On `tooltip_background` |
| --- | --- | --- | --- | --- |
| `rarity_common` | `0xFFE8EAF6` | `§f` | 15.3 | 14.7 |
| `rarity_uncommon` | `0xFF5EE08A` | `§a` | 10.9 | 10.5 |
| `rarity_rare` | `0xFF7A9BFF` | `§9` | 6.9 | 6.7 |
| `rarity_epic` | `0xFFBC85FF` | `§5` | 6.9 | 6.6 |
| `rarity_legendary` | `0xFFFFB547` | `§6` | 10.4 | 10.0 |
| `rarity_mythic` | `0xFFFF73D9` | `§d` | 7.6 | 7.3 |
| `rarity_divine` | `0xFF5EE3FF` | `§b` | 12.1 | 11.6 |
| `rarity_special` | `0xFFFF7A8A` | `§c` | 7.3 | 7.0 |
| `rarity_very_special` | `0xFFFF7A8A` | `§c` | 7.3 | 7.0 |
| `rarity_ultimate` | `0xFFF45F74` | `§4` | 5.9 | 5.6 |
| `rarity_admin` | `0xFFF45F74` | `§4` | 5.9 | 5.6 |
| `rarity_unknown` | `0xFFC3C7EE` | n/a | 11.1 | 10.6 |

Rules for rarity colours:
- Rarity text never sits on `surface_selected` (`rarity_ultimate` measures 3.9 there).
- Rarity colour never goes on a control, and the accent never goes on an item name.
- Rarity is read from the tier word in the lore, never guessed from a coloured name. An unknown
  tier keeps the formatting Hypixel sent.

**Server colours.** Every `§` colour code in tooltip lore, chat and the action bar maps to one
value below, on by default, so a tooltip never mixes tuned rarity names with vanilla's neon
`#5555FF` / `#55FF55` / `#FFFF55`. The meaning of each code is kept; only the value is tuned. One
setting, **Original server colours** (default off), restores vanilla's values everywhere. Hex
colours sent as RGB text components are left alone.

| Code | Value | On `tooltip_background` |
| --- | --- | --- |
| `§0` | `text_secondary` (black is unreadable on our dark surfaces) | 10.6 |
| `§1` | `mc_dark_blue` `#7686FF` (lifted from `#0000AA`; round 2 art pass lifted it again from `#6B7BFF`, which measured 4.1 on the lighter tooltip top stop) | 5.5 |
| `§2` | `mc_dark_green` `#3FBF6F` | 7.4 |
| `§3` | `mc_dark_aqua` `#3FC6C6` | 8.5 |
| `§4` | `rarity_ultimate` `#F45F74` | 5.6 |
| `§5` | `rarity_epic` `#BC85FF` | 6.6 |
| `§6` | `rarity_legendary` `#FFB547` | 10.0 |
| `§7` | `text_secondary` `#C3C7EE` | 10.6 |
| `§8` | `text_muted` `#9196C8`; `hud_label` on the HUD, `text_secondary` on the chat backing | 6.2 |
| `§9` | `rarity_rare` `#7A9BFF` | 6.7 |
| `§a` | `rarity_uncommon` `#5EE08A` | 10.5 |
| `§b` | `rarity_divine` `#5EE3FF` | 11.6 |
| `§c` | `rarity_special` `#FF7A8A` | 7.0 |
| `§d` | `rarity_mythic` `#FF73D9` | 7.3 |
| `§e` | `mc_yellow` `#FFE07A` | 13.5 |
| `§f` | `text` `#EDEEFF` | 15.3 |

Vanilla's `§8` (`#555555`) is 2.4 : 1 on our tooltip and `§9` is 3.5 : 1 on the chat backing, so
both failed before this table.

### 2.8 Drop-in Java (replaces `Themes.MODERN`)

```java
// surfaces and lines
.color("surface_sunken",     0xFF0B0C1D)
.color("surface",            0xFF111328)
.color("surface_raised",     0xFF1A1D3A)
.color("surface_hover",      0xFF23274C)
.color("surface_selected",   0xFF2D325E)
.color("tooltip_background", 0xF715172F)
.color("menu_background",    0xF5111328)
.color("border",             0xFF2A2E55)
.color("divider",            0xFF22264A)
.color("scrim",              0x8C0A0B1E)
.color("scrim_opaque",       0xC70A0B1E)
.color("scrim_rail",         0xD90A0B1E)
.color("editor_scrim",       0x940A0B1E)   // 58 % (round 8)
.color("shadow",             0xFF000000)
.color("glow",               0x387C74FF)   // 22 %
// lighting (section 4.5): each level's top and bottom stop, about 6 % lightness from the flat colour
.color("surface_sunken_top",   0xFF080914).color("surface_sunken_bottom",   0xFF0E0F22)
.color("surface_top",          0xFF191C38).color("surface_bottom",          0xFF0D0F22)   // also HUD cards
.color("surface_raised_top",   0xFF232749).color("surface_raised_bottom",   0xFF151831)   // also tooltips
.color("surface_hover_top",    0xFF2A2E57).color("surface_hover_bottom",    0xFF1F2345)
.color("surface_selected_top", 0xFF363B6D).color("surface_selected_bottom", 0xFF282D56)
.color("accent_top",           0xFF8B84FF).color("accent_bottom",           0xFF7068F4)
.color("slot_hover_top",       0xFF383F76).color("slot_hover_bottom",       0xFF292E55)
.color("highlight_surface",  0x12FFFFFF)   // 7 %, sheets and panels
.color("highlight_hud",      0x1AFFFFFF)   // 10 %, HUD cards and the hotbar
.color("highlight_raised",   0x1FFFFFFF)   // 12 %, buttons, sidebar, keycaps
.color("highlight_tooltip",  0x17FFFFFF)   // 9 %, under the rarity edge
.color("highlight_hover",    0x24FFFFFF)   // 14 %, hovered buttons and selected items
.color("highlight_row_hover",0x12FFFFFF)   // 7 %, hovered list rows (quieter than selected)
.color("highlight_slot",     0x1CFFFFFF)   // 11 %, hovered slot well
.color("highlight_accent",   0x42FFFFFF)   // 26 %
.color("shade_bottom",       0x40000000)   // 25 %, 1 gp inside the foot of sheets
.color("shade_sidebar",      0x2E000000)   // 18 %, 1 gp inside the right edge of the settings sidebar
.color("lip_sunken",         0x0AFFFFFF)   // 4 %, bottom of wells
.color("inner_shadow",       0x66000000)   // 40 %, top of deep wells
.color("edge_top",           0x1FFFFFFF)   // 12 %, reaches edge_bottom by 35 % of the height
.color("edge_bottom",        0x0AFFFFFF)   // 4 %
.color("hud_edge_top",       0x1FFFFFFF)   // 12 %, over hud_border
.color("hud_edge_bottom",    0x05FFFFFF)   // 2 %
.color("button_edge_top",    0x14FFFFFF)   // 8 %, buttons drawn over the world (title, pause)
.color("button_edge_bottom", 0x05FFFFFF)   // 2 %
.color("contact_ring",       0x4D000000)   // 30 %, optional HUD ring
.color("key_light",          0x1A7C74FF)   // 10 % peak, frontmost sheet only (4.5.6)
.color("chip_quiet",         0x0FFFFFFF)   // 6 % over surface_raised (HUD editor scope chip)
.color("strip_divider",      0x12FFFFFF)   // 7 %, between groups in a toolbar strip
.color("guide",              0xD9A69BFF)   // 85 %, snap guides
.color("aurora_a",           0x1F5B8CFF)   // 12 %, drawn additively
.color("aurora_b",           0x1AA66BFF)   // 10 %, drawn additively
// text
.color("text",               0xFFEDEEFF)
.color("text_secondary",     0xFFC3C7EE)
.color("text_muted",         0xFF9196C8)
.color("text_disabled",      0xFF6A6F9E)
.color("text_on_accent",     0xFF0B0A1E)
// accent
.color("accent",             0xFF7C74FF)
.color("accent_hover",       0xFF8E87FF)
.color("accent_pressed",     0xFF7068FA)
.color("accent_text",        0xFFB7B4FF)
.color("accent_soft",        0xFF272A60)
.color("knob_on",            0xFFFFFFFF)
.color("accent_start",       0xFF5B8CFF)
.color("accent_end",         0xFFA66BFF)
.color("focus_ring",         0xFFDEF5FF)
.color("focus_gap",          0xFF0A0B19)
// status
.color("success", 0xFF4FD6A8).color("success_soft", 0xFF14302E)
.color("warning", 0xFFFFC870).color("warning_soft", 0xFF3A2F22)
.color("danger",  0xFFFF7A92).color("danger_soft",  0xFF3D1B2C)
.color("info",    0xFF6CCBFF).color("info_soft",    0xFF162E45)
// HUD and slots
.color("hud_background",     0xEB111328)
.color("hud_border",         0xFF2C3260)
.color("hud_label",          0xFFB8BDE6)
.color("bar_track",          0xFF22264A)
.color("slot_hover",         0xFF2D325E)
.color("slot_hover_edge",    0xFF7F86CC)
.color("slot_empty",         0x990B0C1D)
.color("dim",                0xA60B0C1D)
// rarity_*: section 2.7
// server colours that have no other token (section 2.7)
.color("mc_dark_blue",  0xFF7686FF).color("mc_dark_green", 0xFF3FBF6F)
.color("mc_dark_aqua",  0xFF3FC6C6).color("mc_yellow",     0xFFFFE07A)
// geometry (section 4)
.number("radius_small", 2).number("radius", 3).number("radius_hud", 4).number("radius_large", 5)
.number("radius_toggle", 5)   // pill track (half its 10 gp height)
.number("spacing", 4)
.number("gap_xs", 2).number("gap_s", 4).number("gap_m", 8).number("gap_l", 12).number("gap_xl", 16)
.number("pad_control", 6).number("pad_panel", 8).number("pad_sheet", 8)
.number("row_height", 16).number("control_height", 20).number("hud_row", 9).number("hud_row_gap", 3)
.number("segmented_width", 116)   // settings content column; equal segments
.number("hud_margin", 8).number("hud_stack_gap", 4)
.number("border_width", 1)
.number("hud_padding", 6).number("hud_padding_v", 4).number("hud_label_gap", 8).number("hud_min_width", 40)
.number("hud_meter", 3).number("hud_meter_gap", 4).number("xp_bar", 2)
.number("hud_opacity_min", 80)
.number("surface_text_shadow", 0)
// lighting, texture, shadow (section 4.5)
.number("light_mid_stop", 45)   // percent of the height where the flat colour sits
// grain: PEAK alpha of the two-sided noise, in tenths of a percent
.number("grain_backdrop", 40).number("grain_surface", 30).number("grain_raised", 25)
.number("grain_hud", 30).number("grain_accent", 20).number("grain_hud_min_height", 24)
// shadows: alphas in percent
.number("shadow_contact_sheet", 30).number("shadow_alpha_sheet", 50)   // contact y+1 2 gp; ambient y+4 14 gp
.number("shadow_contact_support", 26).number("shadow_alpha_support", 36)
.number("shadow_alpha_float", 32).number("shadow_alpha_drag", 40)
.number("shadow_alpha_button", 28)   // buttons over the world: y+1, 3 gp
.number("inner_shadow_depth", 2).number("highlight_fade", 15)
.number("sheet_highlight_accent", 65).number("sheet_highlight_accent_mid", 72)
// type (section 3): sizes in gp, tracking in thousandths of an em
.number("text_caption", 8).number("text_body", 9).number("text_card_title", 10)
.number("text_title", 12).number("text_title_large", 14).number("text_display", 20)
.number("tracking_baked", 16)        // in the font files (3.1); for reference only
.number("tracking_caps_extra", 60)   // chips and keycaps, applied per glyph
// motion (section 7)
.number("duration_fast", 80).number("duration", 120).number("duration_slow", 160)
.number("duration_exit", 80).number("help_delay", 350).number("notice_hold", 2600)
.number("glow_in", 120).number("glow_out", 200).number("glow_falloff", 3)
.number("drift_period", 10000).number("drift_amplitude", 10)
.number("shimmer_sweep", 1600).number("shimmer_rest", 3400).number("shimmer_alpha", 12)
.number("rise_sweep", 600).number("hero_halo_alpha", 55).number("hero_halo_spread", 5)
.number("aurora_period_a", 23000).number("aurora_period_b", 31000).number("aurora_travel", 8)
```

The `vanilla` theme sets every lighting `_top`/`_bottom` stop to its flat colour and every
highlight, shade, edge, key light, grain, glow, shadow, halo and aurora value to 0, so it still looks like the game.

### 2.9 The contrast test (fails the build)

A test in `core` runs these checks for every theme and every accent choice:

| Token | Minimum | Where |
| --- | --- | --- |
| `text` | 7 : 1 | `surface_sunken`, `surface`, `surface_raised`, `surface_hover`, `surface_selected`, `tooltip_background` |
| `text_secondary` | 7 : 1 | `surface`, `surface_raised` |
| `text_secondary` | 4.5 : 1 | Everywhere else |
| `text_muted` | 4.5 : 1 | `surface`, `surface_raised`, `surface_hover`, `tooltip_background` |
| `accent_text` | 4.5 : 1 | Every surface |
| `accent` | 3 : 1 | `surface` and `surface_raised` |
| `text_on_accent` | 4.5 : 1 | `accent`, `accent_hover`, `accent_pressed` |
| `knob_on` | 3 : 1 | `accent`, for every accent choice |
| `mc_*` server colours | 4.5 : 1 | `surface` and `tooltip_background` |
| `text_muted` | 4.5 : 1 | `scrim_rail` blended over `#FFFFFF` (snow): 4.6 : 1 |
| Every status colour | 4.5 : 1 | `surface` and its own `_soft` fill |
| Every rarity colour | 4.5 : 1 | `surface` and `tooltip_background` |
| `text` and `hud_label` | 4.5 : 1 | `hud_background` at its `surface_top` stop, blended at `hud_opacity_min` over `#FFFFFF`, `#78A7FF` (sky), `#FF8A00` (lava) and `#101010` (cave). Default theme: `hud_label` 4.8 over white |
| *Round 2:* every row above | same minimum | Also against the lighter `_top` stop of each surface (the worst case of the lighting gradient; tooltips use `surface_raised_top`). Measured for the default theme with the round 2 art pass stops: `text` ≥ 9.1, `text_secondary` 8.7 on `surface_raised_top` and 6.4 on `surface_selected_top`, `text_muted` 4.55 on `surface_hover_top` (the tightest pass), `accent_text` ≥ 5.5, `rarity_ultimate` 4.6 and `mc_dark_blue` 4.5 on `surface_raised_top` |
| *Round 2:* `text_on_accent` | 4.5 : 1 | `accent_top` and `accent_bottom` for every accent choice: 6.4 and 4.6 for `indigo` (a bottom stop of `#6F67EA` measured 4.46 and failed) |
| *Round 2:* `knob_on` | 3 : 1 | `accent_top` and `accent_bottom`: 3.1 and 4.2 for `indigo` (a top stop of `#958FFF` measured 2.7 and failed). The blue and violet choices need the same two checks |

Grain is two-sided with a mean of zero (4.5.4) and highlights sit only on the 1 gp edge, never
under text, so neither enters the contrast test.

---

## 3. Type

*Round 2 replaces the bitmap font in our UI.* Marc: "I don't like the pixely Minecraft-looking
font. I want something looking very clean and professional." Research:
[font choice](../../research/ui-overhaul/round2-font-choice.md),
[font rendering](../../research/ui-overhaul/round2-font-rendering.md), and the in-game prototype
(branch `claude/font-prototype`, screenshots in [round2/](round2/)).

### 3.1 The font

> **Round 9 (Marc, 2026-12-19): the UI font is Oxanium**, with the same weights and soft shadow. What
> follows about Space Grotesk is history; its measurements do not apply.
>
> **Round 5 (Marc, 2026-12-16): the UI font is Space Grotesk, option A** (Medium body plus a soft
> edge; [font-candidates.md](font-candidates.md), "Round 5"). Inter is gone. Read "Inter" below
> as "the UI font": the rules (exact-size raster, no scaling, per-character fallback, escape
> hatch) are unchanged; the font ids are `ui_<r|m><size>_x<scale>`, each weight draws one cut
> heavier (Regular uses Medium, Medium and SemiBold use SemiBold), digits are tabular through
> `tools/fonts/bake.py spacegrotesk`, and text on our surfaces gets the soft edge (3.3).

- **Family: Inter** (SIL Open Font License, no Reserved Font Name), for every piece of text we
  draw, numbers included. It was the clearest of eleven candidates at 8 to 10 px on our indigo
  surfaces, and its open spacing loses the least when the game drops kerning. Geist is the
  runner-up, for titles only, if Marc wants a sharper "tech" look (section 16).
- **Weights, three at most:** Regular 400 (body, labels, hints), Medium 500 (numbers and values,
  section labels, the selected item of a list or segmented choice), SemiBold 600 (titles and the
  tooltip item name only). No bold, no light, no italic files. Server text marked bold (`§l`)
  draws in **Medium** where we draw it, so in a tooltip the name stays the only heavy line;
  italic (`§o`) uses the game's synthetic slant.
- **Shipped files:** static Regular, Medium and SemiBold TTFs with `OFL.txt` beside them, in
  `assets/skyblockultimate/font/inter/` (file names lower case: the game rejects capitals in a
  resource location). A build script in `tools/fonts/` (fontTools) prepares them before they ship:
  - freezes **tabular figures** (`tnum`) into the default digits, so numbers do not jitter;
  - freezes **`cv05`** (tailed `l`) and **`cv08`** (serifed `I`), so `Il1` cannot be misread in
    item names at 9 px;
  - adds **+0.016 em** to every advance (Inter's own size-based tracking for 9 px; at 8 px the
    formula asks +0.024, at 12 px 0, and the difference is under one device pixel at GUI scale 4);
  - subsets to Latin plus the symbols we draw.
  The game's TrueType loader ignores OpenType features and kerning, so anything we want from them
  has to be in the default glyphs. Commit the generated TTFs and the licence, not the generator's
  inputs. Until the bake exists, the unmodified files work but numbers are proportional (a ship
  blocker for HUD numbers, not for the first screenshots).

### 3.2 How it is drawn

- **The game's TrueType font provider, rasterised at the exact screen size.** One font definition
  per weight, size and GUI scale: `skyblockultimate:inter_<r|m|sb><size>_x<scale>`, a `ttf`
  provider with `size` = the size in gp and `oversample` = the GUI scale, and nothing
  else. The definitions are generated, never written by hand (scales 1 to 6). At
  oversample = GUI scale the text is hinted, sharp and grayscale anti-aliased, like a desktop app.
  At oversample 1 under a higher scale (what a plain resource pack does) it is worse than the
  bitmap font, so that combination is never used.
- **Text never scales.** It is drawn only at its generated size, never under a pose scale, and
  never animated in scale (mid-scale, strokes alternate between 1 and 2 device pixels and shimmer).
  Text fades and slides; only panels may move. Text origins snap to whole **device** pixels.
- **Measuring uses the same font id as drawing.** `TextMeasurer.width(text, TextStyle)` replaces
  the `boolean bold` overload; `TextStyle` holds role, weight and size. Widths differ by 1 to 2 px
  between oversample values, so every layout re-measures on a GUI scale change (6.1, item 6) and
  cached draw lists are kept per GUI scale. `MinecraftTextMeasurer` stays as the measurer for the
  `GAME` role.
- **Fallback, per character.** Characters Inter lacks (Hypixel's private-use icons for stats,
  skills and mobs, `❤`, `✦`, other scripts) are kept in the game's font by `StyledText`
  (`FontCoverage` knows what our font holds), inside the same line. No `reference` in the
  definitions: it loaded the game's whole character set once per definition. They keep their pixel look, except the
  signs we write ourselves (ticks, crosses, arrows, stars, dots, `≈`): those are our own drawings in
  `font/sbu/symbols.ttf`, made by `tools/fonts/symbols.py`, a second provider in every definition.
- **Where the game font stays** (role `GAME`): chat (its scale is the player's free setting, so it
  cannot be rasterised at an exact size; a "Smooth chat font" option is offered later, off by
  default), the action bar, titles and subtitles, signs, books, name tags, item counts and our
  slot text on item art. Everything else we draw (HUD cards, our screens, labels on reskinned
  vanilla screens through the text hook, tooltip boxes with their lore, parsed scoreboard and tab
  list rows, chest menu titles, notices, the boss bar name) is Inter.
- **Escape hatch:** Appearance › **Font**: *Smooth* (default) or *Game font*. *Game font* returns
  every role to the bitmap font at 1× and the round 1 metrics. It is also used automatically if
  the Inter definitions fail to load; `/sbu status` names the text path in use. The forced-Unicode
  game setting does not affect our UI.
- **Never** a mixin into `Font`, never a change to `minecraft:default`, never a global font swap.
- **Later, not needed for round 2:** our own MTSDF text pipeline (font rendering research, 1 to 7)
  for kerning (gaps show today in "AV", "To", "Ty") and smooth text scaling. It would sit behind
  this path as an upgrade, with this path as its fallback.

### 3.3 Roles

- **Shadow:** text on our surfaces has no shadow (`surface_text_shadow` 0). *Round 5:* it has the
  option A soft edge instead, `#07061A` one device pixel down-right at 55 % and straight down at
  30 % (`UiFonts.edge`), which gives depth without blur. Inter text straight
  over the world (boss bar name, Text only HUD mode) gets a 1 **device**-pixel shadow in black
  60 %, drawn as a second pass; the game's 1 gp offset reads as a double image at scale 3 and up.
  Game-font text over the world keeps the game's shadow.
- **Sizes** are in gp, one per role. 8 is a caption size: it reads thin at GUI scale 2, so it is
  drawn in Medium there and never used on the HUD.

| Role | Font | Line box | Colour | Use |
| --- | --- | --- | --- | --- |
| Display | SemiBold 20 | 24 | `text` | Rare: empty-state numbers, the level-up card. At most one per screen. Never a replacement logo |
| Title | SemiBold 12 (14 when the screen is 640 gp wide or more) | 14 (16) | `accent_text` | One per screen: screen or menu title (SkyBlock chest titles included), sentence case, left-aligned. 12 gp below it before the first Section label |
| Card title | SemiBold 10 | 12 | `text` | Title line of a screen card or a popover. Not on the HUD |
| Section | Medium 9 | 12 | `text_muted` | Group labels in lists, sentence case ("Combat", not "ᴄᴏᴍʙᴀᴛ"); 12 gp above the label, 4 gp below. At 8 / 2 the labels read as disabled rows; the space, not a new colour, makes them headings. Dense lists (tab list) keep 2 gp below |
| Body | Regular 9 | 11 | `text` | Item names, focused or hovered row labels, lore |
| Label | Regular 9 | 11 | `text_secondary` (`hud_label` on the HUD) | Row labels at rest, field labels, HUD card titles and units |
| Hint | Regular 9 | 11 | `text_muted` | Description line, key hints, placeholders (only on opaque panels) |
| Caption | Regular 8 (Medium at GUI scale 2) | 10 | `text_muted` | Title screen bottom line, the "Preview" pill under editor cards. Never on the HUD |
| Numeric | Medium 9, tabular | 11 | `text` | Values. Right-aligned in a column sized by measuring the widest expected value. The unit goes in its own column in `text_secondary`; signs stay attached. Exception: coin prices in tooltips carry no unit, because the label ("Lowest BIN", "NPC sell") already says it is a price |
| Chip and keycap | Medium 8, capitals allowed, +0.06 em extra spacing (drawn per glyph) | 9 | per 6.2 | At most two words. The only place capitals are spaced out |

Inter 9 has a cap height of 6.7 gp against the game font's 7 and shares its baseline, so a row
that mixes an Inter label with a game-font icon still lines up. HUD rows stay 9 tall, with 3 gp
gaps (`hud_row_gap`; 2 gp made three Inter rows read as one block).

**Number format (one formatter everywhere):**
- At most 3 significant digits with k, M or B (`1.24M`). The exact value is shown where a decision
  depends on it: prices, costs, thresholds.
- Durations as `3m 5s`, `45s`, `2h 10m`. Rates as `12.4k/h`.
- Zero shows as `0`, and missing data as `–`.

**Words:**
- Labels are at most 2 words. A third word is allowed when clarity needs it, up to 16 characters.
- No colons, no "Enable" prefix, sentence case.
- The description is one line, at most 60 characters at 480 gp wide.

---

## 4. Space, size, radius, elevation

### 4.1 Spacing (4 gp grid; 2 and 3 gp only inside a control or HUD card)

| Token | gp | Use |
| --- | --- | --- |
| `gap_xs` | 2 | Icon to text, inside a control |
| `gap_s` | 4 | Between controls in a group, between buttons in a column |
| `gap_m` | 8 | Panel padding, between a section label's group and the next, sidebar to content |
| `gap_l` | 12 | Between groups, before a destructive button |
| `gap_xl` | 16 | Sheet to screen edge, between independent panels |

### 4.2 Sizes

| Element | Size (gp) |
| --- | --- |
| List row | 16 tall. The whole row is the hit target |
| Button, field, tab, standalone segmented control | 20 tall |
| Control inside a list row (segmented choice, slider target, dropdown value) | Row-tall: 16. A segmented pill is 12. Every row in a list has the same height |
| Sidebar item | 18 tall |
| Utility icon button | 20 × 20 target, 10 × 10 icon (1 gp stroke) |
| Chip | 11 tall (9 text + 1 above and 1 below), 3 padding each side |
| HUD row | 9 line + 3 gap |
| Slot | 18 × 18 cell, 16 × 16 item (vanilla geometry, never changed) |
| Tooltip | Max width 200 (220 for our help tooltips) |
| Smallest click target | 16 tall and 16 wide. Every visible control's full drawn box is clickable |

### 4.3 Radius and edges

**Round 8: every radius token is 0.** Surfaces are square with a 1 gp bevel inside a dark outline;
pressable ones stand on a 2 gp base. The table and the paragraph under it are the round 1 to 7
values, kept for the record.

| Token | gp | Use |
| --- | --- | --- |
| `radius_small` | 2 | Chips, meters, slots, keycaps, scroll thumb, buttons inside a toolbar strip |
| `radius` | 3 | Buttons, fields, rows, tooltips |
| `radius_hud` | 4 | HUD cards, the hotbar, the HUD editor strip |
| `radius_toggle` | 5 | The toggle track: a full pill with a round knob |
| `radius_large` | 5 | Screen sheets, container and chest panels, popovers |

At GUI scale 2, a corner larger than 5 makes small cards look like pills. A radius is capped at
half the short side. Before we lock these, screenshots at scale 2 must confirm that 5 does not
look boxy on full sheets (an open point the judges raised).

**Edges.** Only four things get a 1 gp line:
- Floating sheets (settings sheet, tooltip, popover, container panels) get one glass edge
  (4.5.3) where they meet the scrim.
- Buttons drawn straight over the world or the backdrop (title screen, pause menu) get the
  lighter button glass edge (4.5.3). Buttons on a sheet get none.
- HUD cards get one `hud_border` edge with the glass tint over it.
- In dense tables, groups are separated by one `divider` line.

Nothing inside a panel gets a border. Every other separation comes from lightness or space.

### 4.4 Elevation (light, edge, shadow, grain)

*Round 2 replaces "lightness, no shadow".* Levels still separate mainly by lightness; light from
above, a glass edge, a shadow under floating sheets and fine grain make them read as material.
*Round 2 art pass:* the first round 2 values (3 to 4 % light, 5 to 6 % grain) could not be seen
in the mocks while the grain read as dust, so the light is stronger and the grain lighter.

| Level | Fill (4.5.1) | Top highlight (4.5.2) | Edge (4.5.3) | Shadow (4.5.5) | Grain (4.5.4) | Example |
| --- | --- | --- | --- | --- | --- | --- |
| −1 sunken | `surface_sunken` inverted gradient | none; 4 % bottom lip | none | inner, deep wells only | 3 % | Slot, field, track, model recess |
| 0 backdrop | vanilla blur + `scrim` (or `scrim_opaque` at blur 0) | none | none | none | 4 %, plus aurora on two screens (8) | Behind any full screen |
| 1 surface | `surface` gradient (`menu_background`, `hud_background` keep their alpha) | 7 % (HUD cards 10 %); the frontmost sheet gets the signature highlight and the key light (4.5.6) | glass | sheets: contact + ambient (screens only) | 3 % | Sheet, panel, HUD card |
| 2 raised | `surface_raised` gradient (`tooltip_background` keeps its alpha) | 12 % (tooltips 9 %) | glass on floating ones; button edge on buttons over the world | 32 % on floating ones; 28 % contact on buttons over the world | 2.5 % | Sidebar, button, tooltip, popover |
| 3 hover / selected | `surface_hover` / `surface_selected` gradient | 14 % (a hovered list row 7 %) | none (hovered buttons: accent edge, 7.1) | none | 2.5 % | States of level 2 |
| Accent fill | `accent` gradient (`accent_top` → `accent_bottom`) | 26 % | none | none | 2 % | Primary button, toggle track when on |

A popover is a `surface_raised` sheet with a glass edge and the 32 % shadow. It does not dim the
screen a second time (Solid's extra 40 % scrim is dropped).

**High contrast option** (one setting, taken from Glass):
- Every translucent surface becomes 100 % opaque.
- Edges become flat `#4A4F85`.
- Grain, aurora, key light and the hover glow are off; gradients and highlights stay.
- The HUD opacity floor becomes 94 %.

Nothing else changes.

### 4.5 Surfaces: light, edge, texture, shadow *(new in round 2)*

Marc: "more shading and texture". The look comes from visionOS's lit glass edges and Raycast's and
Linear's inset highlights ([shading and texture research](../../research/ui-overhaul/round2-shading-texture.md)):
light catches the top, the bottom falls into shade, and a film of grain removes banding. All of it
is static. Every value below is a theme token (2.8) and is tuned by side-by-side screenshots of
round 1 and round 2 within the ranges given. **The test is that Marc can see the shading at arm's
length without looking for it, and cannot point at the grain.**

**4.5.1 Light from above.** Every surface is one continuous vertical gradient with three stops:
`_top` at the top edge, the flat colour at 45 % of the height (`light_mid_stop`), `_bottom` at the
bottom edge. The stops are about **6 % lightness** from the flat colour each way (round 2 first
used 3 to 4 %, which nobody could see at GUI scale 2). Sunken wells invert it (darker at the top),
so they read as pressed in. The alpha of translucent surfaces is unchanged; only RGB moves.

| Level | Flat | `_top` | `_bottom` |
| --- | --- | --- | --- |
| Sunken | `#0B0C1D` | `#080914` | `#0E0F22` |
| Surface (sheet, panel, HUD card) | `#111328` | `#191C38` | `#0D0F22` |
| Raised (sidebar, button, tooltip) | `#1A1D3A` | `#232749` | `#151831` |
| Hover | `#23274C` | `#2A2E57` | `#1F2345` |
| Selected | `#2D325E` | `#363B6D` | `#282D56` |
| Slot hover well | `#2D325E` | `#383F76` | `#292E55` |
| Accent fill (`indigo`) | `#7C74FF` | `#8B84FF` | `#7068F4` |

HUD cards and tooltips use these stops too; the HUD and tooltip mocks each asked for their own
pair, and both landed within one or two levels of the surface and raised stops above, so they do
not get separate tokens. For the `blue` and `violet` accent choices the stops are derived the same
way and must pass the 2.9 rows for `text_on_accent` and `knob_on`: the accent stops are the
tightest pair in the theme (ink 4.6 at the bottom, the white knob 3.1 at the top).

**4.5.2 Top highlight, the single most important detail.** A 1 gp line inside the top edge, inset
by the corner radius, full strength in the middle and fading to 0 over the outer 15 % at each end:

| On | Colour at the centre |
| --- | --- |
| Surface (sheets, panels) | white 7 % (`highlight_surface`) |
| HUD cards and the hotbar | white 10 % (`highlight_hud`) |
| Raised (buttons, sidebar, keycaps) | white 12 % (`highlight_raised`) |
| Tooltip | white 9 % (`highlight_tooltip`), directly under the rarity edge (9.6) |
| Hovered button, selected item or segment | white 14 % (`highlight_hover`) |
| Hovered list row | white 7 % (`highlight_row_hover`), so the selected area outranks a hovered row |
| Hovered slot well | white 11 % (`highlight_slot`) |
| Accent fill | white 26 % (`highlight_accent`) |
| Sunken | none on top; a 1 gp **bottom** lip of white 4 % (`lip_sunken`) |
| The frontmost floating sheet or popover (one per screen) | the signature gradient instead of white: 65 % at the ends, 72 % at a `#8475FF` middle stop (at 35 % it barely showed). Static: it does not drift (a drift on the chest sheet only is a question for Marc, section 16) |

**Bottom shade.** Sheets and container panels also get a 1 gp line inside the bottom edge in black
25 % (`shade_bottom`), its ends fading like the highlight, so the foot of the sheet reads as turned
away from the light. Buttons and HUD cards do not: their darker bottom stop is enough.

**4.5.3 Glass edge.** The 1 gp outer edge is a vertical gradient from white 12 % (`edge_top`) at
the top to white 4 % (`edge_bottom`) by 35 % of the height, staying there to the bottom, drawn
over the surface. It replaces the flat `border` on sheets, popovers, tooltips and container
panels.
- **HUD cards and the hotbar:** the tint runs white 12 % → 2 % (`hud_edge_top` / `hud_edge_bottom`)
  over `hud_border` `#2C3260`. The darker base and the lighter tint make the card read as a
  material, not as a box outline, and the edge still holds 2.3 : 1 against a cave at the top and
  1.7 at the bottom (2.5). An optional 1 gp **contact ring** of black 30 % outside HUD cards
  (setting "Card outline", default off) keeps the edge visible over snow and sand and is the
  answer for anyone who needs more over caves.
- **Buttons drawn straight over the world or the backdrop** (title screen, pause menu) count as
  floating: white 8 % → 2 % (`button_edge_top` / `button_edge_bottom`); on the accent fill white
  18 % → 0. Without an edge they read as flat slabs cut out of the panorama. Buttons on a sheet
  (settings, chest navigation) get no edge.
- Still no borders inside panels.

**4.5.4 Grain.** One static texture, `grain.png` (128 × 128, two-sided **blue noise**: each texel
is white or black with alpha |n|, mean 0, so it does not brighten or darken the surface). It must
be high-passed: plain white noise reads as compression dirt over the blurred world. It is drawn at
**one texel per screen pixel**, over the fill and under highlights, icons and text. It is never
scaled to GUI pixels: blocky grain would bring back the Minecraft look Marc rejected. Each value
below is the **peak** alpha of the noise, not its mean.

| Surface | Grain alpha (peak) |
| --- | --- |
| Backdrop (scrim) behind our full screens, aurora | 4 % |
| Sunken wells, sheets, panels, container panels | 3 % |
| HUD cards 24 gp tall or more (smaller cards get none) | 3 % |
| Raised, hover, selected, tooltips | 2.5 % |
| Accent fills | 2 % |

Tune between 2 and 5 %. If you can point at the grain from arm's length, it is too strong; at 5 %
and up it read as dust next to smooth Inter in every mock. Grain never animates (moving grain
makes small text shimmer). The HUD mock tried 4 % on cards; 3 % holds until in-game screenshots
over a bright world say otherwise.

**4.5.5 Shadow.** Screens only, never the HUD (over the moving world a shadow reads as dirt).

| Element | Shadow | Offset | Spread past the edge |
| --- | --- | --- | --- |
| Sheet, dialog, frontmost container panel | two layers: contact `shadow` at 30 %, plus ambient `#030410` at 50 % | contact y +1 gp; ambient y +4 gp | contact 2 gp; ambient 14 gp |
| Supporting panel (the player inventory under a chest) | the same two layers at 26 % and 36 % | same | same |
| Popover, dropdown, tooltip | `shadow` at 32 % | y +1 gp | 6 gp |
| Button drawn over the world or backdrop (title, pause; not the hero button) | contact `shadow` at 28 % | y +1 gp | 3 gp |
| Dragged HUD card in the editor | `shadow` at 40 % | y +3 gp | 8 gp |
| Deep wells (slots, text fields, the model recess; 12 gp tall or more) | inner: black 40 % at the top inside edge fading to 0 over 2 gp | n/a | n/a |

A supporting panel is also one surface step darker than the panel it supports, with its top
highlight at 60 % strength, so two panels never look like two windows of equal rank.

The drop shadow is a pre-blurred nine-slice sprite (`shadow.png`, 48 × 48, 12 px Gaussian
falloff), drawn once per layer. Without it, four rounded rects grow 1 to 4 gp outward at black
10, 6, 4 and 2 %. Meter and slider tracks (2 gp) get no inner shadow; the 3 gp HUD meter track gets
a 1 device-pixel shade at its top (9.11). Buttons and raised cards get no inner shade: the darker
bottom stop already does it, and more would look like a 2010s bevel.

**4.5.6 Key light** *(round 2 art pass)*. The frontmost sheet of a screen (the settings sheet, the
chest panel) gets one soft radial light from its top edge, like light falling on a visionOS glass
pane: `key_light` (`accent` at 10 % at its peak), centred about 30 % across the top edge, its
radius about 90 % of the sheet's width and 75 % of its height, fading to 0. It sits over the fill
and under the grain. Other sheets on the screen get a centred white 3 % sheen instead. Tune
between 5 and 16 % (the settings mock used a pale lavender at 5.5 %, the chest mock `accent` at
16 % from the upper left, where Hypixel's empty top row otherwise looks dead). It is static: never
animated, never on the HUD, never on tooltips, and it does not count toward the accent budget
(section 5) because it is light on a surface, not an accent shape.

**4.5.7 Where none of this goes.** Text (no gradient, glow or texture on glyphs), item icons, the
world, chat lines, and vanilla screens we do not know.

---

## 5. Accent budget (reviewable rule)

- Accent pixels cover **< 5 % of a HUD card** and **< 10 % of a screen**. The accent pixels are
  `accent`, `accent_text`, `accent_soft` and the gradient.
- *Round 17, "One number":* values are `text`. Only good (`success`), soon (`warning`) and bad (`danger`)
  have a colour, and **at most one value on a card, the number the player came for, is `key_value`** (the
  accent text in Overhaul and Lite, plain in Classic). This replaces "accent only for what the player
  picked" for that one number. A plain number beside the card's title gets it by itself; elsewhere mark it
  with `Ui.key` or `Ui.keyRow`. The title stays `hud_label`. `HudCardsTest` checks every card's preview.
- Each screen has one title in `accent_text` and at most one filled primary button.
- On a selected row, the accent is a **2 gp bar** on the left edge. The row fill is
  `surface_selected`, not an accent colour.
- *Round 2:* the hover glow, the hero halo and the signature sheet highlight count toward the
  screen budget; the key light (4.5.6) does not. Every
  drifting accent shares one clock (7.1), so all of them read as one moving colour, never as
  several things competing.

---

## 6. Components

All of these are built from `api.ui.Ui` with `Tone`s. The platform layer paints vanilla widgets
with the same numbers (section 12, step 4).

### 6.1 Input contract (applies to every component and screen)

1. Draw, hit-test, clip and narrate from **one final layout**. No second copy of the bounds.
2. Convert the pointer to GUI units **once** per event, and apply each scroll offset **once**.
3. Throw away targets outside the visible viewport. Clipped rows never react.
4. Hit-test the **frontmost visible child first**. A consumed event never reaches its parent
   (a toggle inside a row does not also toggle the row).
5. A drag stays captured until release or focus loss, even outside the control.
6. Recompute bounds after a resize, a filter change, a GUI-scale change or a scroll.
7. Tab and Shift+Tab follow reading order. When a popup closes, focus returns to the control that
   opened it. Escape closes the innermost layer first.
8. Animations never delay input. A click during an open fade lands on its final target.
9. Mouse and keyboard share one focus model. Hover never steals keyboard focus.

**Gate.** A client game test clicks the centre and all four inner edges (2 gp in) of every
visible control:
- before scrolling, after scrolling, after filtering and after resizing to 320 × 240;
- each click must produce exactly one intended change and zero changes elsewhere;
- a click on a popup must not pass through it;
- a slider released outside its track must keep the last value;
- the whole test is repeated with the keyboard.

No screen ships without this test passing.

### 6.2 State table

Every interactive component has these states. Each state change uses `duration_fast` (80 ms) for
colour and an instant change for pressed. *Round 2:* every fill below is drawn with its lighting
gradient and top highlight (4.5); the table names the flat colour of the level. Buttons also get
the hover glow (7.1). List rows, slots, toggles and sliders do not glow. A hovered list row's
highlight is 7 %, half a hovered button's, so hover never outranks a selection.

| Component | Idle | Hover | Pressed | Focused (keyboard) | Disabled |
| --- | --- | --- | --- | --- | --- |
| **Button (secondary)** 20 tall, padding 6, min width 44 (none in a toolbar strip, which hugs its content), `radius` 3 | `surface_raised`, label `text_secondary` | `surface_hover`, label `text` | `surface_selected`, label `text` | Idle look + `focus_gap` 1 gp + `focus_ring` 1 gp outside the box | No fill, label `text_disabled`, no hover |
| **Button (primary)** one per screen at most | `accent`, label `text_on_accent` | `accent_hover` | `accent_pressed` | + gap and ring | `surface_raised`, label `text_disabled` |
| **Button (quiet)** e.g. "More" | No fill, label `text_muted` | `surface_hover`, label `text` | `surface_selected` | + gap and ring | label `text_disabled` |
| **Toggle** 18 × 10 pill track (`radius_toggle` 5), round 6 gp knob inset 2, at the row's right edge. Square tracks and knobs looked mechanical beside Inter | Off: track `surface_selected` with a faint inner shade, knob `text_muted`. On: track `accent` (accent lighting), knob `knob_on` with a 1 gp soft drop | Row gets `surface_hover`; off knob becomes `text_secondary` | Knob stretches to an 8 × 6 pill for the press | Ring around the track | Track `surface_sunken` in both states, knob `text_disabled` (at the right when on) |
| **Slider** 16-tall target in a row (20 standalone), track 2 tall, min 72 wide; thumb 4 × 10, `radius_small` | Track `surface_selected`, fill flat `accent` (never the gradient), thumb `text_secondary`; value at the right in `text`, unit `text_secondary` | Thumb `text` | Thumb `focus_ring`; follows the drag exactly | Ring around the thumb; ←/→ step, Shift ×10, Home and End | Track `surface_sunken`, fill `surface_selected`, thumb `text_disabled` |
| **Text field** 20 tall, padding 6, `radius` 3 | `surface_sunken`, no border; placeholder `text_muted` | Fill `surface_raised` | n/a | 1 gp `accent` line along the bottom inside the box, caret 1 gp `accent` (blinks 530 ms on/off; does not blink with reduce motion) | Text `text_disabled` |
| **Field error** | n/a | n/a | n/a | The bottom line becomes `danger`; the reason shows in the description line | n/a |
| **Segmented choice** (up to 4 options) 20 tall standalone, 16 in a row (pill 12), on `surface_sunken`. **Fixed width per screen column** (`segmented_width` 116 gp in settings) with **equal segments**, so every strip in a column shares one left edge | Options `text_muted` | Option `text_secondary` | n/a | Ring around the strip, arrows move | `text_disabled` |
| **Segmented choice (chosen option)** | `surface_selected` pill inset 2 with a 1 gp soft drop, label `text` in Medium | n/a | n/a | n/a | n/a |
| **Dropdown** (more than 4 options) | Row shows the value in `text` Medium and, 3 gp after it, a drawn 5 × 3 gp chevron in `text_muted` (a shape, not the `▾` glyph, which the bitmap font may lack) | Row `surface_hover` | Opens a popover (`surface_raised`, glass edge, 32 % shadow, `radius_large`) with 16-tall rows; the current value has a `✓` in `accent` | Ring | `text_disabled` |
| **Tab bar** labels 12 gp apart, 20 tall, no boxes | `text_muted` | `text_secondary` | `text` | Ring around the label | `text_disabled` |
| **Tab bar (active tab)** | `text` and a 2 gp underline the width of the label in the signature gradient, drifting (7.1; flat `accent` only when gradients are unavailable); it slides between tabs in `duration` 120 ms | n/a | n/a | n/a | n/a |
| **List row** 16 tall, full width, `radius` 3 | Transparent; label `text_secondary`, control or value at the right | `surface_hover` with the 7 % row highlight, label `text` | `surface_selected` (instant) | Ring inside the row's bounds | Label `text_disabled`; the reason shows in the description line |
| **List row (selected)** | `surface_selected` + 2 gp bar on the left edge in the signature gradient, top to bottom, drifting (7.1), label `text` | n/a | n/a | n/a | n/a |
| **Changed from default** | An 8 gp `↺` in `text_muted` just left of the control, its own 12 × 16 target | Glyph `text` | Resets that value | Ring | Hidden |
| **Chip** 11 tall, `radius_small`, at most 6 characters, at most one per row or card | Neutral: `surface_raised` + `text_secondary` (`surface_sunken` when the chip sits on `surface_raised`). Status: `<tone>_soft` + `<tone>`. New: `accent_soft` + `accent_text` | Passive (no hover) unless it filters, then it becomes a 20-tall button | n/a | n/a | n/a |
| **Scrollbar** 2 wide, thumb only, min 16 long, `radius_small` | Hidden while the list is at rest | Shows while the pointer is over the list: `text_muted` at 40 %; a thumb under the pointer widens to 4 and becomes 70 % | Thumb `text_secondary`; the drag is captured | n/a | Hidden when everything fits |
| **Scrollbar (behaviour)** | Shows while scrolling and fades out 600 ms after the last scroll (80 ms fade). Its 8-wide hit strip is live whenever the thumb shows, and the strip overlays the content edge, so no gutter is reserved | n/a | n/a | n/a | n/a |
| **Keycap** 11 tall, padding 3, `radius_small` | `surface_raised`, label `text_secondary`; a conflicting key shows its label in `danger` | n/a | n/a | n/a | n/a |
| **Slot** 18 × 18 | Filled: `surface_sunken` well, `radius_small`. Empty storage slot: `slot_empty`. Menu-button slot on a confirmed menu (9.5): no well | Well becomes the lit `slot_hover` well (`slot_hover_top` → `slot_hover_bottom`, 11 % highlight) with a 1 gp `slot_hover_edge` inset, **behind** the item, instantly, with no glow; vanilla's white overlay is not drawn | n/a (vanilla carry and drag unchanged) | n/a | Search miss: `dim` over the whole slot |

*Round 2 notes on the table:* text fields and slot wells
are deep wells: inverted sunken gradient, 2 gp inner shadow, 4 % bottom lip, 3 % grain. Keycaps
use the raised gradient. The primary button and the toggle track when on use the accent lighting
gradient (`accent_top` → `accent_bottom`) with the 26 % highlight, never the signature gradient.
The slider thumb is lit (a light top stop and a 1 gp shadow under it) and its track gets a faint
inner shade.

**Focus ring geometry:** a 1 gp `focus_gap` around the control's box, then a 1 gp `focus_ring`
around that, with radius = the control's radius + 2. Layouts reserve those 2 gp so the ring is
never clipped. A selected row keeps its selection bar while it is focused.

### 6.3 Containers

- **Card (screen).** `surface`, `radius_large`, padding 8. It has no header bar; the title is its
  first line in `accent_text`. Cards are never nested, and an empty card takes no space.
- **Sheet.** A full-screen panel: `surface`, `radius_large`, padding 8 (`pad_sheet`), with the
  lighting, bottom shade, glass edge, two-layer shadow and 3 % grain of 4.5. When it is the
  frontmost floating surface, its top highlight is the signature gradient (65 to 72 %) and it
  carries the key light (4.5.6). A sheet is smaller than the screen,
  so the blurred world shows around it. A
  region that runs flush to the sheet's edge (the settings sidebar) is part of the sheet, not a
  card inside it.
- **The frame of a full screen of ours** *(round 17, all three looks)*: one component,
  `core.ui.widget.SheetFrame`. Never draw a title, a search field or a way out of a sheet by hand.
  - **Bar**, 26 high: the title (12, `accent_text`), the count beside it (small, `text_muted`), then at
    the right the search (120 × 16, `/` or Ctrl+F) and the cross (20 × 20). Nothing else stands there
    but one filter that belongs to the search (the island of the waypoints).
  - **Tabs**, 20 high, only where the page has parts: names without boxes, a 2 gp signature line under
    the open one (`TabRow`). Where they do not all fit, only whole names, and an arrow at the end for more.
  - **Foot**, 26 high, controls 16 high: the usual actions left, a gap, Delete, and last the one main
    action in the accent. A page without actions has no foot. What just happened is said in the gap.
  - The **cross** acts as the mouse button comes up over it, never on the press: the release would go to
    whatever stands behind. Escape does the same. The narrator says "Close".
  - Too narrow: the count goes first, then the title is cut; the buttons of the foot get up to 8 narrower.
    Settings below 240 gp drop the tabs, which only repeat their headings.
  - Our menus in a chest (recipe book, profiles, auctions) keep the chest's place and search box and have
    the cross at the right of the title row.
- **Tooltip.** See section 9.6.
- **Notice (toast).** `surface_raised`, `radius` 3, padding 6 × 4, one line at the top right,
  16 gp from the edges. Glass edge and highlight; a shadow only while a screen is open (none over
  the HUD).
  - It stays for `notice_hold` 2600 ms, then fades in 80 ms.
  - Errors stay until dismissed.
  - At most one notice shows at a time; others queue.
- **Small notices since round 17 (Marc: "these should definitely be off by default").** The cards of `Alerts.notice` have a
  switch, `appearance.notices.show`, off in every look. While it is off, the news is one gray line in chat, and nothing at all
  when chat has it already: from the server just now, or from the same feature in the same tick (`ToldInChat`). Lines at the
  crosshair and big messages are no small notices and stay. A card the player asked for by name (a rule of their own, a chat
  line sent to the corner) shows either way.
  - `appearance.notices.design` = `card` (default) or `unroll`: a 24 gp picture slides in from the edge (160 ms), its words open
    to the left (260 ms), a 2 gp line shows the time left, and at the end it closes and leaves. Reduced motion: open at once.

---

## 7. Motion

**Round 8 replaces three rules here.** Controls press in and spring back, menus assemble with a
short stagger, lists unroll with a spring and pages slide: 80 to 250 ms, interruptible, never
holding up input, off with Reduce motion. SkyBlock chest menus rise 7 gp on the first open (pages of
the same menu still swap at once). Still true: nothing but colour moves while idle.

**The motion round (December 2026) replaces two more.** HUD cards slide 12 gp in from their side of the
screen and unroll when they gain a line, and a new value rises 3 gp into place. The number itself is
always the true one from the first frame; it is never counted up. Exact constants: the Motion section
of [design-system.md](../../design-system.md#motion).

**Five styles (round 18).** What this section describes is Slide, the default. The player can also pick Snap, Spring, Drop
or Page (`appearance.style.motion`): each is a whole character, for menus, parts, cards, pages and switches alike, in 80 to
350 ms. The rules hold for all of them: input at once, text never scaled, chest menus only a nudge, off with Reduce motion.
The table is in [design-system.md](../../design-system.md#motion).

**Two moments of their own (round 17).** Both are off with Reduce motion.

- **Block wipe between islands** (`BlockWipe`, `WarpWipe`; `appearance.style.warp_screen`): 16 x 9 blocks in the
  colour of the island grow from the top left over the game's loading screen (13 ms a step, 200 ms a block), its
  name in the middle, and shrink away the same way over the running game. It only draws: it never opens, holds
  or closes a screen and takes no key, so a warp takes as long as without it. A load shorter than the wipe
  turns the blocks round where they are; a second change of server goes on from there. After five seconds the
  game's own screen shows again. Colours per island: `WarpPlace`; an unknown target uses the accent.
- **Into the slot** (`Landing`): the item of a new drop falls 36 gp into its slot of the log's row in half a second,
  a light in the colour of its rarity runs over the slot, which gives as it lands. Any card can ask for it with
  `ItemIcon.landing`, for one icon.
- **Door and Party** (`Element.Reveal`, round 18; Door is the default): 232 x 80 without a card behind them. Stone is
  square blocks with a 1 px light edge and a dark outline; the light behind the door is the one warm light we
  have. In both the item **builds itself from its own 8 x 8 blocks**, the lowest row
  first, each falling into place (Marc's pick, 2026-12-30), and nothing else flies. **No loose little squares** (Marc: "cheap
  and AI"): no confetti, motes, bits or dust around a drop. Both end like the others: the row of the collection takes the
  place of the words, and the item flies into its own slot in 0.4 s.
- **No sunbursts** (Marc, round 18: "pretty unprofessional"): no rays, no fans and no turning light behind anything, in no
  moment and no menu. Weight comes from size, a band, lines that run out, and parts that light up one after the other.

| Token | ms | Easing | Use |
| --- | --- | --- | --- |
| `instant` | 0 | n/a | Press, focus, values, slot contents, page swaps, drag position, close of a popover |
| `duration_fast` | 80 | linear | Hover colour in and out, scrollbar fade |
| `duration` | 120 | ease-out `cubic-bezier(0.2, 0.8, 0.2, 1)` | Toggle knob travel, tab underline, scrim fade-in, screen open fade |
| `duration_slow` | 160 | ease-out (same) | HUD neighbours settling into freed space, meter fill easing to a new value |
| `duration_exit` | 80 | ease-in `cubic-bezier(0.4, 0, 1, 1)` | Screen close fade, HUD card disappearing |
| `help_delay` | 350 | n/a | Pointer dwell before optional help. Keyboard help and item lore show at once |

**Rules:**
- **Screen open:** the scrim fades in over 120 ms, and the sheet fades from 0 to 100 % alpha over
  120 ms while moving up exactly 2 gp, in whole-pixel steps. There is no scaling and no zoom.
- **Numbers never count up.** A value that stood still for 2.5 s rises 3 gp into place when it changes
  (220 ms); one that changes more often, such as a countdown, only changes. A meter's fill eases (160 ms).
- **SkyBlock chest menus:** even the first open is instant, and page changes are instant.
- **HUD cards:** a card fades in over 120 ms while it slides its last 12 gp from the side of the screen
  it stands on (from below in the middle), and leaves the same way. A line more or less unrolls the
  card over 200 ms. Neighbours settle into the freed space over 160 ms.
- **No pulse, and no bounce unless the player picked Spring or Drop.** Shapes never move while idle. Only the colour loops listed
  in 7.1 run while idle; nothing else loops. A threshold crossing changes the value's colour and
  adds its symbol instantly, and never animates.
- **Text moves only by fading and sliding**, never by scaling (3.2).
- Chat lines appear instantly; a new line never moves a link under the pointer.
- Every animation retargets from its current painted value when reversed, using the existing
  `AnimationClock`.
- **Reduce motion** sets every duration to 0, including fades and reflow, and finishes any running
  transition at once. It also freezes every 7.1 loop at phase 0 and drops shimmer and sweeps, which
  is exactly the static round 1 look. The hover glow becomes an instant colour change. It does not
  shorten the dwell and reading times (`help_delay`, `notice_hold`). It is off by default.

### 7.1 Ambient colour *(new in round 2)*

Marc: "maybe even slight gradient animation to the colors". The rule, from the praised references
(Apple's Siri edge glow, Destiny 2's menus, Persona 3 Reload, Hearthstone; see the
[animated gradient research](../../research/ui-overhaul/round2-animated-gradient.md)): **colour
moves, shapes do not; edges and backgrounds move, content does not; one clock, one hue family.**

**One clock.** Every loop reads one global phase from `AnimationClock` and uses a sine of it (no
sawtooth, so there is no seam). All drifting accents on screen move in step.

| Where | What moves | Period | Amplitude | Notes |
| --- | --- | --- | --- | --- |
| **Signature gradient** (HUD meters, XP bar, accent boss bar fills, the active tab underline, the selected row bar) | The `#5B8CFF` → `#A66BFF` midpoint drifts back and forth | 10 s (`drift_period`) | ±10 % of the run (`drift_amplitude`; ±15 % read as busy on the XP bar); the end colours stay fixed, so the bar never reads as another colour | Evaluated at 20 Hz (client ticks): a step is well under one 8-bit level per frame |
| **Menu progress meters** (mod level, quest and collection progress on our screens) | A white band sweeps left to right over the gradient | 1.6 s sweep, ease-in-out, then 3.4 s rest | 12 % alpha (never above 18 %), 25 % of the bar wide, at least 8 gp | Frame time. Always left to right |
| **HUD meters** | One sweep when the value rises (skill XP gain, timer reset). Never a loop | 600 ms once, ease-out | 12 % | Skipped while the card is fading |
| **Button hover** | Three things at once: the fill steps to `surface_hover`, the edge turns `accent` (45 % at the top → 30 %), and an accent glow (`glow`) outside the button fades in; size and position never change | glow in 120 ms ease-out, out 200 ms; fill and edge `duration_fast` | glow 0 → 22 % alpha, 3 gp falloff | Buttons only (title, pause, settings, editor strip). Not rows, slots, toggles or HUD cards. The glow alone was lost over the bright panorama |
| **One hero halo per screen** (title screen primary button; later the level-up card and a "new release" notice) | A soft halo under the button: the shadow nine-slice, 5 gp past the button (`hero_halo_spread`), tinted per vertex `accent_start` / `accent` / `accent_end` (blue left, violet right). Its midpoint drifts on the shared clock | 10 s, the shared sine clock | 40 to 60 % alpha (55 default, `hero_halo_alpha`); midpoint ±`drift_amplitude` | Replaces round 2's rotating 1 gp border, which read as a thin dark outline on the violet fill, looked like gaming-peripheral RGB and broke the one-clock, sine-only rule with its linear 8 s turn. The hero button has no contact shadow. At most one per screen; never on our settings screen, menus or the HUD |
| **Aurora** behind the title screen and our settings screen only | Two soft radial glows above the scrim and below the sheet, drawn **additively**: A `aurora_a` (blue, 12 %, 60 % of the screen height wide), B `aurora_b` (violet, 10 %, 50 %). Their centres sit in the **visible margin**, not behind the sheet (on the settings screen about (18 %, 8 %) and (91 %, 80 %) of the screen) | 23 s and 31 s per **full** cycle, on Lissajous paths, so they never visibly repeat | Centres move at most 8 % of the screen width | 4 % grain over them, or the radial falloff bands. At 7 % with normal blending, or behind the opaque sheet, nobody saw them. Mocks: a CSS `alternate` animation plays half a cycle per duration, so give it half the period |

**Never animated:** text, numbers, titles (`accent_text` stays static), item slots and icons, chest
menus, tooltips and lore, chat, the settings list body, sliders, toggles, focus rings, panels and
surfaces, grain, and **anything that signals a state** (warning and danger colours, timers about
to expire, cooldowns, alerts, status chips). Decoration must never look like a game state.

**Freezes and pauses:**
- HUD loops freeze at phase 0 and HUD sweeps are skipped in combat contexts (dungeons, slayer
  bosses, Kuudra, any context the HUD marks as combat) and while a HUD alert is showing.
- All loops pause while the window is unfocused or minimised, and while the frame rate is under
  about 30 fps.
- A new Appearance toggle, **Ambient motion** (default on), turns off only the 7.1 loops and keeps
  transitions. Reduce motion turns it off too. This is the WCAG 2.2.2 "pause, stop, hide" control.

**Cost.** Layout and draw lists stay cached. An animated element is a colour op with a phase input
in the cached list; the painter evaluates it when it submits. No relayout, no text rebuild, no
full-screen shader. Ops that are invisible (alpha 0, off screen) are skipped, and the clock-driven
repaint stops when no loop is visible.

---

## 8. Blur and backdrop

We do not use see-through glass over the world for readability: panels stay nearly opaque, and
the "glass" of round 2 is only the lit edge and highlight of 4.5. The backdrop gets 4 % grain on
our own full screens, and the aurora (7.1) on the title screen and our settings screen only.

**Behind full screens** (pause, options, our settings, inventory, chests):
- Draw vanilla's single blur pass at the player's blur setting, with `scrim` (55 %) over it.
- At blur 0, draw `scrim_opaque` (78 %) instead.
- We never add a second blur pass and never blur behind the HUD.

**Spotlight** *(round 17)*. A full sheet of ours stands alone (`Backdrop`, `Surfaces.spotlit`):
- The HUD cards and the scoreboard leave behind it (90 ms, at once with Reduce motion) and are back when it closes. A screen
  that shows them says so with `ClearsCards`: the HUD editor, the looks, the styles, the setup tour and a
  pack on trial keep them.
- Light falls on the sheet from above (`sheet_light` over the top of the surface), a deep shadow lies
  under it (`sheet_depth`, 80 %), and the corners of the screen go dark (`vignette`, 60 %) around a faint
  blue middle. Classic has the shadow and the corners, not the tinted light.
- All of it is cached sprites: nothing is built per frame.

**Backdrop fades.** Where text sits straight on the backdrop, the backdrop darkens under it with a
fade between scrim values (not an accent gradient):
- **Pause menu:** `scrim_rail` (85 %) from the left edge to 16 gp past the button column, easing
  to `scrim` (or `scrim_opaque`) across the rest of the screen (9.2).
- **Title screen footer:** a 24 gp fade from 0 to 70 % of the scrim colour under the bottom line
  (9.1).

**Behind the HUD editor:** `editor_scrim` only, with no blur, so the player places cards over the
real scene.

Solid's no-blur scrim against blur plus scrim is decided by screenshots (section 13, step 1). This
doc's default is blur plus scrim, because it gives depth without glass.

---

## 9. Areas

### 9.1 Title screen

- **Background:** the panorama stays under `scrim` at 35 %. It is the one cinematic moment.
  *Round 2:* the two aurora glows (7.1) drift between the scrim and the buttons, with 4 % grain.
  The primary button carries the screen's one hero halo; the other buttons get the button glass
  edge, the 28 % contact shadow (4.5.3, 4.5.5) and the hover treatment of 7.1.
- **Logo:** the vanilla Minecraft logo stays, centred, at its vanilla position.
- **Buttons:** one centred column 200 wide, 20 tall, 4 apart:
  - Singleplayer
  - Multiplayer (the primary button)
  - Options and Quit, side by side, 98 wide each with a 4 gap
- **Language and accessibility:** 20 × 20 icon buttons in the panel style, language left of
  Options and accessibility right of Quit (as vanilla does), so the column stays centred.
- **Hidden by default, each with a setting:** splash text and Realms.
- **Bottom line:** two items in Caption style (Inter 8, `text_muted`). Left: the version with the mod name once,
  `Minecraft 26.4 · Skyblock Ultimate`. Right: the copyright line, which stays visible. A 24 gp
  fade (0 → 70 % scrim colour) sits under them, because the 35 % panorama scrim cannot keep
  `text_muted` readable over a bright panorama.
- **Round 15 (Marc, "Build this") replaces the layout above:** our hub art fills the screen (a
  stand-in until the artist's), dark behind the column and clear from the middle on; the name
  SKYBLOCK ULTIMATE in block letters, 45 % of the width, instead of the Minecraft logo; one left
  column 7.5 % in, from 42 % down: **Hypixel** (26 tall, the hero button, joins at once, its ping at
  the right), Singleplayer, Multiplayer, then Options with language, accessibility and Quit beside it.
  "Hypixel button" is a setting, on by default; without it Multiplayer is the hero.
- **Joining** does what choosing Hypixel in the server list does, with the player's own entry when
  there is one. The ping is the server list's status request, once a minute at most.
- **Buttons from other mods:** any button we do not recognise is kept, in our style, under our
  column. If the layout collides, the host layout is kept and only the styling applies.

- **Round 17: where the buttons stand is a choice**, `appearance.style.title_buttons`:
  - `column` (default): as above.
  - `row`: Singleplayer, Multiplayer, Hypixel, Options and Quit side by side along the bottom, 30 tall, the hero 40 tall and 1.7
    times as wide; the art is free above them. Realms, the small buttons and those of other mods stand small above the right
    end. Where the words of a language have no room beside each other, the column is used.
  - `words`: large words (18, the game font at twice its size) without faces, under each other; the one under the pointer steps
    14 gp to the right behind an accent square, and Hypixel does while the pointer is on none. Buttons of other mods become words
    too, pictures stay small buttons below.
  - Only the game's own widgets are moved, so the keyboard, the narrator and other mods see the same buttons.

### 9.2 Pause menu

- **Backdrop:** blur + `scrim_rail` behind the column, easing to `scrim` across the open world
  (section 8). No panorama. On a flat 55 % scrim, `text_muted` falls under 2 : 1 over snow; on
  `scrim_rail` it holds 4.6 : 1.
- **Context line:** at x = 24, vertically centred with the column. One line: the server in Hint
  style (`text_muted`), then ` · ` and the island in `text_secondary` Medium (`Hypixel · Garden`;
  in singleplayer, the world name in `text_secondary` Medium). All in muted, it read as a disabled
  option.
- **Buttons:** 8 gp below the context line, one column 160 wide, 20 tall, 4 apart, left-aligned at
  x = 24. They are drawn over the world, so they get the button glass edge and contact shadow
  (4.5.3, 4.5.5). Labels are left-aligned 6 gp in, on the same edge as the context line and More (a
  left-anchored column has left-aligned labels; a centred column, as on the title screen, keeps
  centred labels):
  - **Back to game** (primary)
  - **Options**
  - **Mod settings**
  - then a 12 gp gap and **Disconnect** (or **Save and quit**)
- **More:** a quiet text button under the column, with a drawn 6 gp chevron after its label that
  flips up when expanded (0 ms). It expands **in place**, in 0 ms, to show every
  remaining native action: Advancements, Statistics, Open to LAN, Give Feedback, Report Bugs and
  Player Reporting. Reporting is always two clicks away. The expansion is remembered for the
  session.
- **Other mods' buttons** go under More, so they stay reachable.

### 9.3 Options (vanilla screens)

- These are reskinned, not rebuilt. Vanilla widgets keep their positions, order and logic, so
  other mods' entries keep working.
- **Widgets:** buttons, sliders, cycle buttons, edit boxes, the list background, tabs and the
  scrollbar take section 6 through the built-in resource pack (nine-slice sprites), plus a
  platform hook for text colour.
- **Title:** Title style (Inter SemiBold 12, `accent_text`), left-aligned to the list's left edge.
- **Labels:** every text of the game's menus draws in Oxanium, because the screens get a font of ours
  to measure and draw with (`MenuSkin`, [self-critique.md](self-critique.md)).
- **Sprites:** the nine-slice widget sprites carry the lighting gradient and the top highlight
  baked in (they are pixel art at GUI scale, so grain is not baked in; it would be blocky).
- **List:** the background becomes `surface`. The header and footer separators become one
  `divider` each.
- **Done** stays (it is the host's navigation), drawn as a secondary button.
- **Untouched:** Sodium's video settings screen and any screen we do not know.
- Key conflicts show the key label in `danger` with a `!`.

- **Lite (round 17):** the same screens, flat, with hard edges and the game's letters: no fades on
  hover lines, lists or the title's backdrop, whole pixels everywhere.

### 9.4 Inventory and vanilla containers

- **Panel:** one `menu_background` panel, `radius_large`, padding 8, where vanilla's texture is.
  Container backgrounds are whole textures, so the panel is drawn in the after-background hook and
  the vanilla texture is skipped. *Round 2:* surface lighting, 7 % highlight, bottom shade, glass
  edge, two-layer shadow, 3 % grain and the key light when it is the frontmost panel (4.5).
  Nothing in a container animates.
- **Lite (round 17):** ours too. A well fills its 18 gp cell on whole pixels, the rarity mark is two flat
  steps and a plain line.
- **Slots:** every slot is a section 6.2 well. Empty slots use `slot_empty`, so the items
  outweigh the grid. The hotbar is set off by its existing gap. *Round 2:* filled wells get the
  sunken gradient, the 2 gp inner shadow and the 4 % lip; empty `slot_empty` wells get only the
  gradient, so they recede further.
- **Player model:** a `surface_sunken` recess, `radius` 3, with the same well treatment.
- **Labels:**
  - The "Inventory" label is removed, and so is the player inventory's "Crafting" label (density
    first: the 2 × 2 grid and its arrow already say it).
  - The container title is Label style (Inter 9, `text_secondary`); `accent_text` in Title style
    only for SkyBlock menu titles (9.5).
- **Rarity mark: a tinted well floor** (round 2 art pass, after the tier backgrounds of Destiny 2,
  Diablo IV and Apex). The rarity colour rises from 0 at 40 % of the well's height to 16 % at its
  bottom, with a 1 gp floor line in the rarity colour at 45 %, inset 4 gp, its ends fading. It
  replaces round 1's 1 gp underline, which looked like a durability bar. It is a setting, default
  on, and is drawn only for items with a known tier, only in inventory and container slots: never
  on the HUD hotbar. Screenshot check before it ships: every tier's item must still stand clear of
  its floor.
- **Untouched:** counts, durability, cooldown, enchant glint, carried stack, effects, the recipe
  book and its button, creative tabs and the offhand keep their vanilla layers and positions. Our
  panel follows the inventory when the recipe book shifts it.
- **Slot text:** at most one per slot, bottom right, in the game font (role `GAME`, like the
  vanilla count next to it), `text`, with the game's shadow (it sits on item art).

- **Menus the game draws as one picture** (furnace, anvil, crafting table and the like, since the
  2026-12-21 self-critique): the picture is tinted to our panel colour and our wells, rarity floors
  and arrows go over it. Overhaul and Lite. Art the tint would turn black is replaced: the anvil and
  smithing table are drawn as their items, the furnace's heat, the recipe book's buttons and search
  and the enchanting rows in our own shapes. A result slot is one 26 px well.
- **Tabs for pages of one menu** (wardrobe pages) carry their number, since they share a picture.

### 9.5 SkyBlock chest menus

**Panel and grid.** Same panel as 9.4. The chest keeps its real row count and every slot
coordinate. **We only draw; we never click, page, move or intercept anything.**

**Title row.** Hypixel's title in Title style (Inter SemiBold, `accent_text`; icon glyphs in it
fall back to the game font). Like every title it follows the 3.3 width rule: 14 gp at 640 gp wide
and up, which at GUI scale 2 on 1280 × 720 is always. A page indicator `2/5` in Numeric style, `text_muted`, sits at the
right of the title row, when it is known.

**Still menus.** Chest menus get the 4.5 surfaces and wells but no 7.1 motion at all: no hover
glow, no drift, no shimmer. Opening and paging stay instant. (Whether the chest sheet's 1 gp
signature top highlight may drift is open for Marc, section 16; until he answers it is static.)

**Filler panes are hidden only on confirmed menus.**
- When the data repository lists the menu type **and** the slot as filler, the slot draws nothing:
  no well and no item.
- The menu becomes a panel holding only real items.
- A blank-named pane alone proves nothing, so there is no fallback rule.
- Unknown menus, loading states and puzzle colours (dungeon terminals, experiments) are drawn
  exactly as sent.
- Hovering a hidden filler slot shows nothing and highlights nothing; the click still goes to the
  server as normal.

**Button menus have no wells.** The data repository marks each confirmed menu as `buttons`
(SkyBlock Menu, Skills, Collections and the like) or `storage` (backpacks, ender chest, sacks).
- On a `buttons` menu, real items draw straight on the panel; the `slot_hover` well appears only
  under the pointer. Otherwise the panel reads as scattered dark tiles with holes between them.
- On a `storage` menu and on unknown menus, every slot keeps its well (empty ones `slot_empty`).

**Navigation stays in its real slot.**
- Close, Go Back, the page arrows, Confirm and Cancel stay where Hypixel put them, with their
  original lore.
- They are drawn as quiet icons: the vanilla item over a `surface_raised` well instead of
  `surface_sunken`. On a `buttons` menu this is the only well left at rest, so it reads as a
  control.
- No icon is relocated to a title or footer strip, and no hit-test is remapped.

**Player inventory.** A second, quieter panel under the chest, 4 gp gap, with no title: a
supporting panel (4.5.5), one surface step darker, with the lighter shadow and its top highlight
at 60 %, and no key light.

**Search (Ctrl+F).** Built as a 16-tall strip over the tabs, exactly as wide as the menu's panel: the search glass,
"Search", and `Ctrl+F` at the right in `text_disabled`. A placed chest's title stays in Label style (9.4). The first idea was:
- A 20-tall field replaces the title text while open. It is not auto-focused when you return to a
  menu.
- Items that miss the search get `dim`.
- Esc clears the search, then closes.

**Decorations** are computed once per menu content update and cached. Lore is never parsed per
frame.

**Escape hatches:**
- **Use pack menus** (for Furfsky, Hypixel+ and other packs) turns all of 9.4 and 9.5 off.
- **Show filler panes** brings filler panes back.

**Replacement screens** (storage, wardrobe, AH and BZ search) come later. Each has an "Original
menu" switch, and none of them automates clicks or paging.

### 9.6 Tooltips

Hypixel's progress bars are struck-through spaces: they keep the game font's width in every look, are never
stripped as an indent, joined to the line above or wrapped (`StyledText.startsWithBar`).

**Built in round 8 (#160), and it wins over the older notes below.** SkyBlock items get a card
(`platform/ui/vanilla/TooltipStyle` draws, `ItemCard` lays out, `domain.item.LoreLayout` reads the lore):

- **Frame:** blocky, square corners, dark outline and a 1 px bevel. No line across the top. The
  header band carries the rarity: item in a well, name, rarity and type, stars drawn as pixels.
- **Stats:** value then name, close in size (value a step brighter), the sources muted at the right.
- **Enchantments:** the ultimate alone as a foil heading, maxed ones first in a slow rainbow scroll
  (equal lightness, one loop in 4 s), then the rest. Counters sit at the right.
- **Gems** are sockets with words beside them, **abilities** and set bonuses their own panel with the
  button and cost, **fuel and pet XP** a bar.
- **Foot:** one price and a SHIFT key. Shift shows the other prices, or the value breakdown for
  upgraded gear (docs/prices.md), plus the feature lines marked `asDetail()`.
- **Nothing is lost:** a line no pattern knows is drawn where Hypixel put it, in its own colours.
- **Tall items:** the header and foot stay, the wheel scrolls the middle. At GUI scale 2 to 4.
- **Lite:** the same content in the game's font on whole pixels, Hypixel's `Name: +value` stat lines
  and enchantment lists. **Classic:** the game's own tooltip, with our lines added as before.
- Slot numbers are not drawn over the card. Motion is one 190 ms settle when the item changes.
- **Test:** `gradlew :platform:runClientGameTest -PsbuTooltips` runs only these, every item, look and
  scale; `-PsbuHeads=<file>` supplies head textures, which are Hypixel's and stay out of the repo.

**Before round 8:**

**Box:**
- `tooltip_background`, `radius` 3, with the raised lighting, the 9 % highlight directly under
  the rarity edge, glass edge, 32 % shadow and 2.5 % grain (4.5). It never animates (no fade-in
  drift, no glow).
- Padding 7 gp at the sides and top, 6 gp at the bottom when there is no footer tray; 3 gp between
  the item name and the first lore line (at 1 gp the name ran into the stats).
- Sized to its content, max width 200; then wrap at word boundaries.
- **Type:** the item name in Card title style (Inter SemiBold 10); lore in Body (Inter Regular 9,
  line box 11), with Hypixel's icon glyphs falling back to the game font in the same line. Server
  bold in lore (`RIGHT CLICK`, `LEGENDARY SWORD`) draws in Medium (3.1), so the name is the only
  heavy line. Wrapped lore is balanced: a wrapped last line never holds a single word when moving
  one word down fits without adding a line. Lines
  are 1 gp taller than the game font's, so a long tooltip grows about 10 %; the very-tall rules
  below still apply. *Game font* (3.2) restores the bitmap font here too.
- **Item tooltips attach to the hovered slot, not the pointer:** left edge 12 gp right of the
  18 gp cell, top level with the cell. Right side first; it flips left only when it would not fit.
  It stays still while the pointer stays in the slot, so it never jitters and does not cover the
  menu every time ("the side with more room" would).
- Other tooltips sit 8 gp from the pointer, on the side with more room.
- Every tooltip is clamped 4 gp inside the screen. The pointer passes through it.

**Rarity:**
- A **2 gp top edge** across the full width in the rarity colour (it follows the corner radius:
  drawn as a rounded rect clipped to the top 2 gp).
- The item name in its rarity colour.
- *Round 2, after Destiny 2's item cards:* a **header band** behind the name row: the rarity
  colour at 16 % under the top edge, fading to 0 3 gp below the name row, and also fading toward
  the right, so the tooltip never reads more orange than indigo. Static. The name must keep
  4.5 : 1 over the band's strongest point (legendary: 5.9); the contrast test checks every rarity.
- No rarity chip, no side bar and no coloured frame. Hypixel's own rarity line stays where the
  server puts it, unchanged.

**Lore:**
- Native lines in their original order, with colours through the server colour table (2.7).
  Empty lines become 4 gp gaps.
- Advanced tooltip lines (F3+H) stay, because the player chose them. Trailing empty lines are
  trimmed.

**Our additions** (price, sack count, compare):
- A **footer tray** flush with the tooltip's sides and bottom: black 22 % at its top fading to 7 %
  over the tooltip fill, no line and no seam, 4 gp padding above the rows and 5 gp below. It is part
  of the box, as the settings sidebar is part of the sheet, not a card inside it. Hypixel's lore and
  our data read as two zones, as on a Destiny 2 item card.
- At most 3 rows: label in `text_secondary`, exact value right-aligned in Numeric style (tabular,
  `text`). Coin prices have no unit (section 3).
- More rows behind **Shift**, shown as one hint row: a `Shift` keycap (6.2) followed by `2 more`
  in `text_muted`.

**Very tall lore:**
- Our additions drop first.
- The name always stays visible.
- A 2 gp scroll thumb appears on the tooltip, and PgUp and PgDn scroll it.

**Custom tooltips.** If another mod renders a tooltip we cannot measure, we leave it alone.

**Non-item tooltips** (our help) use the same box, without the rarity edge, max width 220, in
`text_secondary`.

### 9.7 Chat

**Closed chat** keeps one continuous backing behind the visible lines: a single `hud_background`
rect at the player's chat-opacity setting, `radius` 3, padding 4 × 2, fading with the lines. There
is no box per line and no bare text over snow. *Round 2:* the backing gets the surface lighting
gradient only: no highlight, no edge, no grain, no motion. Chat text stays in the game font
(3.2).

**Open chat:**
- One `surface` panel at 92 % behind the history.
- The input is a section 6 text field, full width minus 4 gp margins.
- Command suggestions sit in a `surface_raised` popover above the input.

**Colours:** Hypixel's colour codes keep their meaning, with values from the server colour table
(2.7); on the chat backing `§8` becomes `text_secondary`. **Original server colours** restores
vanilla's values.

**Unchanged:**
- Ranks, links, hover events, history and the scrolled position.
- The player's chat scale, opacity, line spacing and fade timing.
- The chat width is the player's too, but starts narrower (round 6, Marc: the chat "takes almost
  the whole screen width" with blank space beside the words): once, while the game's Chat Width
  slider is still at its default (full, 320 gp), the mod sets it to **60 % (208 gp, about 40 % of a
  1080p screen)** in every look and saves the game's options. A width the player chose is never
  changed, and the slider in Chat Settings moves it freely afterwards.

**Duplicates** (optional, default on): an identical message within 10 s collapses into the earlier
line with a `×3` chip in `text_secondary` on `surface_raised`, 2 gp after the line's text.

**Timestamps** are off by default; when on, they are `text_muted`.

**Round 3: the calm chat** (Marc's walkthrough, issue #174; *built 2026-12-15*, `ChatStyle`,
`ChatSheet`, `ActionBarStyle` in `platform/ui/vanilla`, patterns in `domain/chat`). This replaces
"chat text stays in the game font" above:
- **Smooth font.** Chat lines are wrapped and drawn in Inter **Medium 9** (round 4: Regular read
  too thin; server bold steps up to SemiBold) with no game shadow; the
  backing carries the contrast, at least 62 % opaque while the font is smooth (the player's
  higher opacity is kept; lines still fade). Wrapping happens in Inter, so widths, the backing and
  click targets match what is drawn. Setting **Smooth font** (on).
- **Roomy lines.** 11 gp per line (spacing 0.25) unless the player set more; drawing, page size
  and scrolling all use it. Setting **Roomy lines** (on).
- **Folds** (each a setting, all on): separator lines (removed even inside a message, such as the
  rules around a party invite), lobby chatter (joins, server transfers, profile lines, Watchdog),
  ability spam (cooldowns, kill combo, heals, Autopet, teleport pads, ability damage summaries,
  item cooldowns, no-mana), ads in public chat only, Sky Mall and Lottery notices, and since round 4
  sack updates, warps and visits (warp, visit, spawn-point and menu-throttle notes) and joins and
  leaves (friend and guild presence, GEXP notes). Folded lines stay in the game's history and in the **System** tab; switching a
  fold off shows them again at once.
- **Never hidden** by a fold or a tab: private messages, party, trade, friend and guild invites,
  rare drops and warnings. They show in every tab except Chat, which keeps only those from people.
- **Docked HUD (round 17):** the closed chat's panel stands 8 gp from the edge like the cards, has a card's outline and
  is as wide as the chat, so it does not change with every line; on a window where that would reach the bars in the
  middle it is as wide as its lines. The open chat stays where the game puts it, since clicks go by the game's places.
- **Merge repeats:** the chip is `×N` in a `surface_raised` pill (radius 3) behind it, 2 gp after
  the text.
- **Open chat:** one floating `surface` sheet (92 %, grain 3 %, the signature highlight) from the
  first visible line down to the tab row; below it a full-width sunken input well, 14 gp, with a
  1 gp accent line along its bottom that fades to the right. The game's text field, caret,
  suggestions and scroll bar draw over these unchanged.
- **Channel tabs** along the sheet's bottom: **All, Chat, Guild, System** (round 5, Marc removed
  the Party and Private tabs; party and private lines show in All and Chat). **Chat**
  (round 4, Marc: "a decluttered tab") holds people only: public, party, guild and private chat,
  invites and requests; drops, NPCs and server output stay out. The tabs sit in one sunken track
  (a segmented control); chip pills (Medium 8, 11 gp tall, 6 gp padding, 2 gp gap); the selected
  one is the lit accent pill with a soft accent glow, which slides to a newly chosen tab (frozen
  with Reduce motion), and each label turns to `text_on_accent` as the pill covers it; hover fades
  in `surface_hover`. A tab with lines the player has not seen carries a solid 3 gp `accent_text`
  dot on whole pixels with a faint breathing halo. Tabs only
  filter what is laid out, client-side, by recognising Hypixel's formats through the keyed pattern
  catalogue (`chat.channel.*`, `chat.keep.*`, `chat.fold.*`, game-state.md). Guild includes
  officer chat; System holds server lines, NPC lines (`[NPC] Name: text`, their
  own kind for the dialogue box of #179) and every folded line. The closed chat shows the selected tab too. **Tab switches
  channel** (**on** by default since round 4, Marc): on Hypixel, a click on All or Chat, or
  Guild also sends `/chat a` or `/chat g`, only on that click.

### 9.8 Tab list

**The sheet:**
- While the key is held, one `hud_background` sheet, `radius_large`, centred, 8 gp from the top.
- It is padded 8, with the `hud_border` edge under the glass tint, the 10 % highlight and 3 % grain
  (as a HUD card, 9.11). No shadow, no motion. Rows are Inter (names Body, values Numeric).

**Content:**
- **Round 15 (Marc, "Clean now"): two halves.** Hypixel's usual SkyBlock list is sorted (`TabSheet`):
  players left; right a strip (place and server, profile with level and bank, pet) and the groups,
  this place first, then skills and stats, then events. Each group has its colour down the side and on
  its name; the panel is 80 %. Every line keeps a place, a widget we do not know counts as part of
  this place. Dungeon lists, lists that do not fit and lists with Hypixel's header on use the sheet below.
- **Round 17: `appearance.game_ui.tab_design`.** `halves` is the default. `strip`: a strip at the left edge,
  sliding in from it. `numbers`: up to three large numbers (`TabFigures` picks
  them from the groups) over the rest. Both fall back to the two halves when the screen has no room.
- **Round 18: the strip names everybody** (Marc: "player heads aren't as useful as usernames"). Place and server, profile and pet, the
  groups packed into one to four columns, and under them the names in columns as wide as their names: small head, name in its rank's
  colour, level. You and your party come first, on a faint ground, then players you marked. The strip is as tall as what it says. `TabStrip`
  tries every number of columns, row height and width, and takes the one that shows everybody, stays off the bars at the bottom and covers the
  least; levels go first when room is short, then heads. Two other ways (`beside`, `flow`) exist only to compare pictures: `-Dsbu.tabNames=beside`.
- **Everybody counted is shown or counted as more.** Hypixel's number runs about a second ahead of its rows when somebody joins, and
  its two columns hold 38 names: "+5 more" says the rest, in every design.
- **Nothing of ours shows through the list, in any design.** World labels, bars and item marks that touch it are not drawn, the chat leaves when its
  lines would touch it, the crosshair leaves under it, and the bars around the hotbar leave together when it covers part of them. The world still shows through.
- Hypixel's columns and grouping are kept (no invented categories).
- Columns size to their content; the sheet may use the screen's width minus 8 gp on each side, and
  columns close up from 16 to 8 gp before the game's own list is used. A column holding only a
  heading is left out.
- Rows align on fixed columns: 8 gp head, name, value right-aligned. **8 gp between a label and
  its value, 16 gp (`gap_xl`) between Hypixel's columns**, so a right-aligned value never runs
  into the next column's label.
- Player levels lose their brackets and are `text_secondary`.
- Column headings use Section style (`text_muted`) with Hypixel's own words ("Info"), with 2 gp
  below them. Empty spacer lines collapse to 4 gp.

**Header and footer:** Hypixel's header and footer (ads, store links) are hidden by default, with a
setting to show them.

**Fallbacks and timing:**
- If our layout needs more room than vanilla's, vanilla's layout is used with our colours.
- Release hides the sheet instantly.

### 9.9 Scoreboard (sidebar)

**Card:**
- Drawn as a HUD card (9.11) on the right edge, vertically centred like vanilla.
- Hypixel's "SKYBLOCK" title is hidden by default (setting to show it, then in sentence case,
  `text_secondary`).

**Rows:**
- Rows that parse become label and value rows: Purse, Bits, Location, Objective.
- Labels are `text_secondary` and every parsed value is `text`, so the value column reads as one.
- Rows that do not parse keep their text and colours.

**Removed by default** (each with a setting):
- the `www.hypixel.net` line
- the lobby id
- blank spacer lines
- the red score numbers
- the date line, only while our SkyBlock clock card is on

**Opt-out.** **Vanilla scoreboard** turns the whole card off.

**Style (round 6).** Marc found the round 5 card "really ugly" and asked for more transparent or
smaller styles. The same rows are drawn in one of seven styles (setting **Scoreboard style**,
`appearance.game_ui.scoreboard_style`); **Look's own** (the default) gives Overhaul **Fade** (no
card: right-aligned at the screen edge on a soft dark fade) and Lite **Pixel** (square, game font,
indigo pixel frame). Study, sheet and reasons: [r6-scoreboard.md](r6-scoreboard.md).

**Round 7.** Marc picked **Glass** for Overhaul and asked for "text more 3D or lively" and the
time stacked with the date. Look's own is now Glass in Overhaul and the game's own scoreboard in
Lite (Marc: "should probably just be the Minecraft Hypixel one"). Glass, after three refinements
(the time and date on one line under the location; stacked beside it; stacked on a deeper glass):
- Header: the map symbol and the location in `accent_text` at the left; the time (Medium 9,
  `text`) stacked over the SkyBlock date (Caption 8, `text_secondary`) at the right, the location
  centred on the two. Under it an etched rule: a dark hairline over a lit one, both fading out.
- Surface: `hud_background` at 66 % to 78 % alpha, darkest at the foot; a soft ground shadow and a
  dark indigo hairline outside, so it holds over sky and glowstone; a faint accent glow pooled in
  the top left; a lit rim (top edge brightest, the sides fading down it).
- Text: every line has a soft two-step drop shadow, a crisp one-device-pixel dark outline
  (eight steps) and a top light: the upper five GUI pixel rows of each line 42, 34, 24, 12 and 4 %
  toward white. Purse stays gold and Bits aqua: the values carry the accent.

**Round 12 replaced everything below with the Receipt board** (`BoardLook`); this is kept as history.

**Round 8.** Marc: "a little too blue and purple, want it to look more like glass. It should say
Bits and Purse instead of Gold and Diamond, then Objective for your goal. Doesn't need the map
icon." This replaces round 7's surface and symbols:
- **Surface:** the world behind the card, really blurred (`FrostedGlass`: the finished frame shrunk
  to a quarter and an eighth, three small blur steps, 45 % of the colour drained so a blue sky does
  not make the glass blue), under a neutral smoke tint (`#0C0E10`, 42 → 56 %) and a breath of white
  (12 → 5 %) so the pane still shows in a cave. The game's own GUI blur works once a frame on the
  whole screen, so it cannot sit behind one card. If the hook or the blur fails, a denser neutral
  charcoal (63 → 75 %) is drawn instead.
- **Shape:** square corners, a 1 gp dark outline, a 1 gp rim lit from the top left (55 % top, 44 →
  16 % left, 14 to 19 % right and foot), and two diagonal reflections stepped pixel by pixel like
  the game's glass block. The header rule is a groove: a dark line over a lit one.
- **Words:** `Purse`, `Bits` and every other `Label: value` line keep the server's word at the left
  (`#D2D6DA`) and the value in the server's colour at the right. `Objective` and `Slayer Quest` head
  their lines, Hypixel's direction arrow at the right of the word. No symbols in any style.
- **Header:** the location in white without an icon; the garden's plot under it; the time over the
  date, the sun yellow and the moon aqua. Hypixel's blank lines become 3 gp of air.
- **Recipes compared** over sky, cave and snow: clear (22 to 38 % smoke: text weak over snow), smoked
  (41 to 56 %: the pane vanished in the cave), milky (47 % plus 20 → 7 % white and grain: cloudy,
  washed out). Kept: smoked plus a little of milky's white.
- **Test:** `gradlew :platform:runClientGameTest -PsbuScoreboard` runs only the scoreboard, over sky, cave and
  snow, with the lines of our live recordings.

### 9.10 Boss bar and action bar

**Boss bar:**
- It keeps vanilla's position and its **native 5 gp height**. We do not shrink it.
- The track is `bar_track`, `radius_small`. The fill is the bar's own colour mapped onto our
  palette:
  - pink, purple and blue use the `accent_start` → `accent_end` gradient with the 7.1 drift
    (flat `accent` until the gradient primitive exists), frozen in combat contexts;
  - red uses `danger` (status fills never drift or shimmer);
  - green uses `success`;
  - yellow uses `warning`;
  - white uses `text_secondary`.
- Segment notches become 1 gp `surface_sunken` gaps.
- The name sits above the bar in Inter Medium 9, `text`, with the 1 device-pixel shadow (3.3;
  it is over the world). Icon glyphs in it fall back to the game font.
- **Round 17: `appearance.game_ui.boss_bar_design`.** `above` is the default. `inside`: a bar 12 gp tall with the name on it, white on
  the fill and on the track, 16 gp from one bar to the next.

**Action bar:** *Round 3 (issue #174, built 2026-12-15):* centred in Inter Medium on a pill of
`hud_background` (radius half its 13 gp height, the HUD edge), fading with the message, without the
game shadow; Hypixel's five-space gaps between segments shrink to three. Setting **Action bar
backing** (on); off, or with the game font, the vanilla text below is used.
- Centred, shadowed text in the game font, as vanilla. Its colours go through the server colour table (2.7), so
  health, defence and mana stop being the loudest thing on the default HUD. **Original server
  colours** reverts them.
- Features may take health, mana and defence into a HUD card. They then hide only those segments,
  and only while that card is on.

**Health, mana and defence bars** (round 4, Marc: "remove the hunger bar, put a mana bar there;
health becomes a real health bar with its numbers; armor bar replaced by the defense number";
built 2026-12-15, setting **Stat bars**, on). In SkyBlock, while the action bar shows a stat
(read through `actionbar.health`, `actionbar.mana`, `actionbar.defense`; fresh for 3 s):
- the hearts become an 81 × 9 gp **health bar**: a sunken capsule, the fill `danger` lit from above
  (lighter top, darker bottom, a 1 gp sheen, a slow light sweep every 6 s), a light trail that
  lags behind a drop like a damage ghost, `warning` gold with a gold edge while health is over its
  maximum, and a breathing `danger` glow under 30 %; `current/max` in Medium 8, outlined, centred;
- the hunger row becomes the **mana bar** in `info`, the same build, with overflow mana as
  `+N` in `accent_text`;
- the armour row becomes the **defence** number on a small HUD pill with a 7 × 7 pixel shield in
  `success`;
- those segments leave the action bar text (what is left, such as a skill gain, stays on its
  pill; nothing left, nothing drawn). A stat not read, outside SkyBlock, with the setting off or
  after an error, keeps the game's own row. Hooks optional (`require = 0`).

*Round 5 (Marc: "Remove armor/defense entirely ... add a little animation and make the numbers
more visible"; first built as orbs, then corrected: "No not orb sorry i wanted a bar"; built
2026-12-16).* **Defence is gone:** its action bar segment is still taken out, nothing draws it, and
the armour row is hidden in SkyBlock. **Health and mana are bars**, the Sleek direction of
`mocks/r4-bars.html` (research/ui-overhaul/round4-mmo-bars.md). The orbs of the first round 5 build
and the **Health and mana style** setting are removed: one style, no choice to maintain.
- **Place:** where the hearts and hunger rows were, 81 x 11 gp each (2 gp taller than the vanilla
  rows, grown upward; bottom on the rows' bottom, 30 gp above the screen's bottom), health on the
  left, mana on the right.
- **Build:** a near-black bezel, a sunken well (`#07081A` to `#10122A`), a faint indigo inner rim.
  The fill is `danger` for health and `info` for mana, lit from above (38 % white at the top, 25 %
  black at the bottom) with a 1 gp sheen along its top, and a soft ground shadow under the capsule.
- **Motion** (all frozen by Reduce motion):
  - **damage trail:** a hit flashes the fill for 110 ms and leaves a warm trail (`#FFF6E8`, pale
    blue on mana) that holds 400 ms and then drains; **every new hit restarts the hold**
    (fighting-game rule), so a combo shows everything lost since the first hit;
  - **low health:** under 30 % the bar breathes a `danger` glow and a brighter fill once every
    1.2 s, its rim turns red and the number pale red;
  - **regen shimmer:** a rise sends one bright band across the fill (700 ms, stronger for a bigger
    heal);
  - **sheen:** a slow light sweep across the fill every 6 s.
  - Mana shows the trail and shimmer only for real spends and refills (over 8 % and 5 % of its
    maximum), so regen does not flicker.
- **Numbers:** `current/max` centred in Semibold 10 (Space Grotesk's heaviest cut), white, the
  `/max` at 85 %, with a **two-device-pixel dark outline and a drop shadow**, so they read on red,
  blue, gold, the trail and the empty well. Full numbers while they fit (`7,065/7,065`), else
  `12.4k`, `124k`, `1.2M`, else Semibold 9. In the game font: the game's outline.
- **Absorption** (health over its maximum): the bar's scale becomes the current value; red up to
  the maximum, a **gold band** past it with a light seam at the maximum, a gold rim, and the
  numbers in light gold (`8,000/7,065`).
- **Overflow mana:** a 2 gp line in the signature gradient (`accent_start` to `accent_end`) with a
  soft glow on top of the mana bar, as long as overflow over maximum, and `+N` in `accent_text`
  after the bar's right end, outlined like the numbers.
- **Lite and Classic** keep the vanilla hearts, hunger and armour rows (the Stat bars setting is
  off in both looks).

*Round 6 (Marc: "too bright and cartoony and aren't textured; the text can be smaller but needs to
be more visible with outlines or drop shadow; size is not the issue"; built 2026-12-17).* Four
builds were compared in the game test (glass capsule-lite, hatched, segmented, round capsule); the
**hatched** one was kept. Place, size, motion rules, absorption and overflow are unchanged. What
replaces the round 5 build and numbers above:
- **Shape:** nearly square corners (radius 1.5 gp), not the capsule.
- **Track:** a near-black bezel (`#05060D`, 95 %), a recessed track darkest at the top
  (`#05060C` to `#121427`) with 5 % grain, and a one-device-pixel rim (`#4A5088` at 44 %; gold past
  the maximum, a muted red pulse when low).
- **Fill:** its own deep, slightly desaturated colours instead of the pastel `danger` and `info`:
  health `#AE3A47` / `#86222F` / `#551420`, mana `#4C78C8` / `#2E539E` / `#1B3166`, absorption gold
  `#C9A04E` / `#A27A2E` / `#6B4C18` (top, middle at 45 %, bottom). On it: 10 % grain, a faint diagonal
  weave (one device pixel every 2.5 gp, black 14 %), a glassy highlight over the top half (white
  17 % fading out), a crisp light line along the top and a dark one along the bottom, and one
  device pixel of light at the fill's leading edge.
- **Motion, quieter:** the hit flash brightens 30 % (was 45 %), the trail is a pale muted ghost of
  the fill (`#D9B4A6`, `#AABDE4` on mana, about 70 %) instead of near-white, the shimmer peaks at
  35 % (was 63 %), the ambient sweep runs every 8 s at 11 %, the low-health glow is softer.
- **Numbers:** Semibold **8** (was 10), white with `/max` mixed 45 % toward `#8E93B8`, under a
  **crisp one-device-pixel dark outline** (eight directions, `#04050B`) and a **soft drop shadow**
  (two faint copies two and three device pixels down). `/max` is placed from the whole string's
  measured width, so no rounding gap opens before the slash.

*Round 7 (Marc: "Still ugly and flow out of their borders or something is going on above mana, and
the text also looks weirdly placed"; built 2026-12-17).* What was wrong, measured in the game test
at GUI scales 2, 3 and 4: the bezel was drawn one gp outside the 81 gp row, so both bars stuck out
past the hotbar's edges, and its bottom touched the XP bar; the "something above mana" was the
overflow mana line, a 2 gp gradient stroke floating 3 gp above the bar; the low-health glow spilled
red around the frame; the numbers sat about 1.25 gp below the bar's centre (the text top assumed
digits start 0.025 of the size below the line's top, they start 0.19 below) and filled nearly the
whole well; `+N` hung outside the column; the hatch read as cheap. Three builds were compared
zoomed in (a thin gauge with the numbers above, a 9 gp bar with the numbers inside, a 3 gp rail
notched every 10 %); the **thin gauge** was kept, in the spirit of the resource gauges of
FFXIV and Guild Wars 2, an original take:
- **Place:** each bar stays in its 81 gp half of the hotbar's column (health from the hotbar's left
  edge, mana to its right edge, 20 gp apart around the XP level). The bar is **4 gp** high, its
  bottom 1 gp above the vanilla rows' bottom, so 2 gp of air stay above the XP bar. Every edge is
  snapped to the device pixel grid; nothing is drawn outside the bar's box but a faint 1.5 gp
  ground shadow.
- **Frame:** a one-device-pixel near-black outline with its four corner pixels left out (a crisp
  chamfer, no anti-aliased radius), around a recessed indigo well (`#080914` to `#161A33`, 4 %
  grain) whose lower lip catches a faint indigo light (gold past the maximum).
- **Fill:** the round 6 colours, lit from above, with 8 % grain, a soft glassy top half, a crisp
  light line along the top and a dark one along the bottom; **no hatch** or other pattern. The
  leading edge keeps one device pixel of light.
- **Numbers above the bar:** Semibold 8, health from the bar's left edge, mana to its right edge,
  the digits' bottom 1.5 gp above the bar, placed from Space Grotesk's measured digit box (digits
  start 0.19 of the size below the line's top and are 0.66 of it tall); the one-device-pixel
  outline and one soft shadow copy two device pixels down.
- **Overflow mana:** no line above the bar any more; `+N` in `accent_text` before the mana
  numbers (`+780  858/858`), inside the column.
- **Low health:** the well itself breathes a muted red (no glow outside the bar) and the number
  turns pale red.
- **Absorption:** unchanged (gold band past a light seam at the maximum, numbers in light gold).
- **Test:** `gradlew :platform:runClientGameTest -PsbuBars` runs only the bars, every state at GUI
  scales 2, 3 and 4 (`sbu-bars-<state>-scale<n>.png`).

*2026-12-19 (Marc, with a screenshot: "here is an example of health and mana bars to use in the
mod"; built the same day).* **This replaces the round 7 look above** (place and data rules stay). Pixel bars
after his example, in our own pixel art:
- **Layout, in whole gp:** a 9 gp icon (heart, mana crystal), 1 gp of air, then a 71 x 7 gp pill; each
  half is still 81 gp, inside the hotbar's column. Near-black 1 gp outline with stepped corners.
- **Fill:** five flat rows from light to dark, no gradient or grain. Health red, mana cyan. Absorption
  is a gold part and overflow mana a violet part, both at the start of the bar, sized by their share.
- **Number:** only the current value (the bar shows the rest), Semibold 10, centred, its digits
  straddling the bar's top edge, in the bar's light colour with a solid black outline about 1 gp
  thick; gold with absorption, pale under 30 % health; overflow as `+N` in violet.
- **Motion:** the same rules, drawn in pixels: pale trail, flash, one band of light on a rise, and
  under 30 % the empty part turns dark red and breathes with the heart. Reduce motion freezes it.
- Defence stays gone; the XP bar followed in round 17 (below).

*2026-12-28 (round 17: "Matching", "Slab", hidden behind the death screen).* This replaces the meter and the card-like
strip described under "Vanilla status bars" below.
- **XP bar, "Matching"** (`appearance.game_ui.xp_bar`; Overhaul): the third of the family. 182 x 7 gp around the game's
  five rows, the same outline and five bands in green, the level in the same letters on the line of the health and mana
  numbers. Without our health and mana bars, or when the player moved one of them, the level straddles the bar's own top
  edge. The SkyBlock level inside the bar works as before. Locator and jump bars stay the game's. Lite and Vanilla keep
  the game's bar.
- **Hotbar, "Slab"** (`appearance.game_ui.hotbar`; Overhaul and Lite): one HUD card surface of 182 x 22 gp, nine sunken
  18 gp wells, and one bright slot: hover fill, 1 gp accent ring, 1 gp dark ring, bevel in lighter and darker accent.
  It follows card opacity and the accent. No slot moves: only the game's four pictures (bar, selection, both offhand
  slots) are replaced, so items, counts, durability, cooldowns, our marks, the attack indicator and other mods' drawing
  stay where they were. Spectators keep the game's bar.
- **Death screen** (every look, no setting): hotbar, held item name and crosshair are gone from the first frame of the
  screen until the player is alive again.

**Vanilla status bars on SkyBlock** (each with a setting):
- The hunger row becomes the mana bar (above); without mana it stays vanilla.
- The XP bar becomes a 2 gp meter on `bar_track` with the accent gradient across its fill and the
  7.1 drift (frozen in combat), 3 gp above the hotbar. Hearts and the level number sit 3 gp above it; the
  level number stays in the game font with its outline.
- The hotbar is drawn like a HUD card (`radius_hud` 4, the HUD edge and highlight) with sunken
  wells. Slots get no rarity marks; the selected-slot frame is the only mark there, and it is
  drawn **inside** the slot, never touching the strip's edge (outside, it made a double outline).

**A HUD of the server's own.** Outside SkyBlock some games of Hypixel (Ravengard, 2026-12-31) draw their HUD with a resource
pack: signs of a font of the pack in the scoreboard, boss bar names, action bar, player list and menu titles, and pictures of
their own for the hotbar, experience bar and boss bars. `ServerArt` finds those (another font than the game's, a sign that steps back, a
picture from a `server/` pack) and the game draws them untouched. Ordinary text outside SkyBlock keeps our look; on SkyBlock
nothing changes. Our letters on the GUI have a shader of their own (`core/ui_text`, `OwnTextPipeline`), because such a pack can replace the
game's text shader with one that turns them into red on black. Game test section `server_art`.

**Menus and items only on SkyBlock** (Marc, 2027-01-01, a Ravengard menu recolored with our slots over it). On a server, outside
SkyBlock, every menu, the inventory, their tooltips and sounds and the held item's name are the game's, whatever they look like.
`SkyblockMenus` is the one place that says so (`theirs(screen)`, `elsewhere()`); during a warp the last answer holds. The player's own world and our own
screens keep our look.

### 9.10a NPC dialogue box (#179; since 2026-12-30 small, one text, out of the way)

*Marc, 2026-12-30: "I find more often than not it is an annoyance rather than a benefit ... make it a cool feature without
being ever in the way or slowing down progress."* This replaces round 5's box over the hotbar (mock
`mocks/r5-npc-dialogue.html`; its frame, name plate and light stayed). `[NPC] Name: text` chat lines on SkyBlock become **one
text in one small box**: 270 gp wide, one to four rows, growing by a row as the NPC goes on; past four rows the text moves up.
- **Place:** over the hotbar, bars and action bar (76 gp above the bottom), at least 16 gp under the crosshair, and beside the
  chat (it starts where the hotbar does when the chat stands beside that). Where there is no room for that, it hangs from the
  top of the screen under the boss bars (GUI scale 4 on a 1080p screen, or a chat over the hotbar). Nothing is hidden, moved or darkened for it
  (`DialogueView.Place`).
- **When it shows:** only for what is said to you, only for lines you have **not read before** (`NpcHeard`, a local file of
  hashes; numbers do not count as news; *Also what you heard before* turns this off), never in a dungeon, Kuudra or slayer boss fight,
  and never for whoever takes commissions.
- **When it goes:** by itself, 1.8 s after the time to read it (25 characters a second). One press of Enter or Escape. **Any
  screen** opens (a menu, the inventory, the chat): it does not come back after it, and what the NPC says then stays in chat
  until the player speaks to somebody again. The same when the player is hit, hits a block or mob, or walks 16 blocks away.
- **Menus:** a first line waits 0.3 s for a menu, a phone call 2 s (recorded: Jotraeline's Drill Anvil opens 1.25 s after her
  first line). Words that only announced a menu never open the box again.
- **Answers** (Marc, 2026-12-30: "the ability to more easily click the option you want but we dont ever need these big pop
  ups"): when the game asks for an answer, the answers stand under the text, 13 gp a row, each with its key in an 11 gp cap,
  side by side when short. The text then has fewer rows, so the box stays under the crosshair. They stay until one is given or the player does
  something else; with the chat open they can be clicked. Where the text no longer fits, its last whole sentences stay (the question). Rules: [everyday.md](../../everyday.md#confirmation-prompts-422).
- **Sheet:** opaque `surface` with the float shadow, grain and the signature highlight, a soft
  accent light from the portrait's side, and a 1 gp **accent edge along the top** that fades out
  to the right (Hades).
- **Portrait:** a 46 gp raised frame (it was 64) that **breaks out above the sheet** at the left and stands still while the box grows, a lit
  accent rim and a sunken well. *Round 6, Marc: "instead of a head, render the NPC's skin: upper
  body and head."* The well (40 gp) shows the NPC's **3D player model as a bust**, head and upper
  body, drawn with the game's own entity-in-GUI rendering (as the inventory's player preview) and
  clipped to the well: 34 gp a block, the neck at the well's centre and the hair clear of its top. The model
  is the nearest loaded player of that name, or the nameless player standing at its name hologram
  (Hypixel NPCs), re-read every frame so its armour, held item and idle arm sway show. *Round 8, Marc: use the NPC
  skins from the wiki's list.* With no entity near, the bust wears the skin that NPC is known to wear
  (`core.dialogue.NpcSkins`, see [skins.md](../../progression/skins.md)), and only an unknown NPC, or
  one whose skin is still loading, a default skin chosen by the name. **Life (round 7, Marc: "30-40 idle animations ... so it
  doesn't get repetitive, without causing lag"):** the body rests turned 18° toward the text, the
  head a further 8°. On top, `core.dialogue.PortraitIdle`: a breath whose rate (4.8 to 6.2 s) and
  depth are set per NPC and drift, and one small motion at a time from **38**: glances (at the
  text, left, right, down, far away, quick side glances, look back), nods (single, slow, agreeing,
  small bow), tilts, shrug, sigh, deep and tired breaths, weight shifts, lean in and back, arm
  sways, ponder, proud chin, curious, listen, settle and more. Each is a few keyed poses over six
  channels (head yaw, pitch, body yaw, a lean of the whole bust, the arms' swing, the lift), eased
  with smoothstep, 1.2 to 6.6 s long, with 2 to 6.5 s of rest between. A random seeded by the
  NPC's name picks the next, never one of the last 8; a new line starts a reaction (toward the
  text, a nod, a lean in, a small bow), blended in over 450 ms from wherever the pose was. No
  allocation per frame, only a few sines; the time adds the time since the last tick, so it is
  smooth at any frame rate. Reduced motion holds the resting pose. *Round 8, Marc: "it should be very
  subtle."* Every offset is half of round 7's (table below), the bust is still about half the time,
  and the 11 motions that move the head most come up a quarter as often (about one in 13).

  | Largest offset | Round 7 | Round 8 |
  | --- | --- | --- |
  | Head turn | 20° | 10° |
  | Head tilt up or down | 14° | 7° |
  | Body turn | 9° | 4.5° |
  | Lean | 2.6° | 1.3° |
  | Arm swing | 8° | 4° |
  | Lift (shrug) | 0.030 blocks | 0.015 |
  | Breath | 0.010 to 0.014 blocks | 0.005 to 0.007 |

   **Light, per look:** Overhaul
  puts an accent glow behind the head (round 7, Marc: too faint; now a wide accent bloom and a
  lighter core just larger than the head, clipped to the well, so it rims even a dark skin)
  and a top-lit wash in the well, then fades the body into the well over the bottom 16 gp and
  lights the well's sides with a thin accent rim; Lite steps the same backdrop and fade in 2 gp
  bands with a 1 gp accent floor line (Minecraft's pixel look); the vanilla theme keeps the plain
  dark well of the inventory preview. Classic keeps NPC lines in chat, so no portrait.
- **Name plate:** on the top edge over the text column, 15 gp tall, filled with the drifting
  signature gradient, a lit top lip and a soft shadow; the name in caps, Card title weight, in
  `text_on_accent` (Persona's energy, kept to one element).
- **Text:** Body, 12 gp rhythm, typed at 120 characters a second: quicker than anybody reads. A line that ends without a full
  stop ends its row; the others run on.
- **Key:** one key cap on the top edge at the right, `[Enter] ×`.
- **Motion:** fades in over 120 ms while rising 6 gp into place, grows and moves its text softly; reduced motion: none of it.
- **Only for what is said to you (Marc, 2026-12-29):** the box opens for an NPC the player clicked, who answers a choice
  they made in chat, or whose call rings on their Abiphone, and stays with that NPC until they pause for 8 s. What an NPC calls to the
  whole lobby, party or island (Don Expresso, Jacob, Elle, Mort, Sirius) stays in chat. No list of names (`core.dialogue.NpcTalk`).
- **Keys (the key-safety rules on #179):** the rebindable *Close NPC dialogue* key (default Enter) and **Escape** (which
  then does not pause) close it; only a text too long for the box shows its next part first. No key is ever needed. *Space
  closes the box* is off by default and then works only with the box open, no movement key held, on the ground (not
  flying, swimming or riding), no damage in the last 5 s and without a slayer quest, and never for a Space held from before the
  box appeared.
- **Never:** keys are not read while any screen is open;
  nothing is sent to the server; the chat line always stays in chat. The *NPC dialogue* switch in
  Appearance turns the box off. If the key hook does not apply, Escape pauses and Space jumps as
  usual.

### 9.11 HUD cards

**Holiday edges (round 17; on by default since round 18):** `appearance.style.season` puts snow, pumpkins or eggs on the edges of cards and
of our scoreboard, by the PC's calendar (`Season`: 18 October to 1 November, December to New Year's Day, the week before
Easter to Easter Monday). They are a layer over finished cards (`SeasonEdge`): they take no room, keep to the
top three rows and the outer five columns inside a card, and stay off whatever stands above it.

**Anatomy:**
```text
Farming 42             61%      title (hud_label) · most useful live value (text)
XP/h                  412k      label (hud_label) · value (text), right-aligned
Session             1h 12m
▬▬▬▬▬▬▬▬▬▬▬────────────         3 gp meter, gradient across the fill, only for a known total
```

**Box:**
- `hud_background` (92 % by default, slider 30–100), `hud_border` 1 gp edge, `radius_hud` 4.
- Padding 6 × 4 (`hud_padding`, `hud_padding_v`). Lines are 9 tall with 3 gp gaps
  (`hud_row_gap`), and at least 8 gp (`hud_label_gap`) between a label and its value. At 4 × 3 and
  2 gp gaps, Inter (wider and taller-looking than the pixel font) sat on the frame and the rows ran
  together.
- Height = 8 + 9 × lines + 3 × (lines − 1), plus 4 + 3 for a meter. A one-line card is **17 gp**
  tall, a three-row card **41**, and this example (three rows and a meter) **48**.
- **Width:** a card sizes to its widest row, at least 40 gp (`hud_min_width`); there is no fixed
  target width (Inter 9 needs about 104 gp of text for "Jacob's contest  38m 5s", so the old 112
  did not fit). *Round 11:* only cards within 14 gp of the stack's widest take its width; the rest stay as wide as their text, in their own panel.
- There is no header bar, no rail, no shadow and no icon unless an icon replaces a word.
- *Round 3, joined stacks ("merge related cards"):* plain cards stacked straight on each other
  (one placed below another, same horizontal anchor, no sideways offset, same scale, no player
  style) draw as **one card**: one panel around the stack and a 1 gp `hud_border` hairline, inset by
  the card padding, centred in the gap between two members. When a member fades (When active),
  the panel's foot glides up with it. The default clock and skill cards are such a stack, so a
  Garden visit shows **2 cards**. The editor still moves each member on its own.
- *Round 17, docked (Marc's pick, `appearance.style.hud_rhythm`; `core/hud/Dock`):* the cards at their
  default spot at the top left, at the top right and at our scoreboard stand in **one column a side**, 8 gp from the edges. Cards that
  touch are **one panel**: no gap, one outline around the run, a 1 gp line across between two cards
  (`Surfaces.hudDivider`), also when only one card is there. The left column is 122 gp wide while every card fits, else
  142 (134 and 148 with the game's font), and a card that needs more widens it. The right side is 122 (134), and the
  scoreboard and the cards that hang right under it always have the same width. In a docked panel the badge's icon
  stands at the panel's corner without its block. A full column goes on beside it (on the right first over the
  scoreboard); a column goes around everything else. Only where a small screen has no room left it goes over the chat,
  then over the end of the bars, never over another card or the scoreboard. **What the player moved or sized stays where
  it is** and has its own panel; a default card under a moved one follows it, as before. Reset brings a card back.
  Comings and goings glide (160 ms), at once with Reduce motion. A panel that stands is recorded once and replayed.
  *Separate* is the HUD from before. Tiles and No panel dock too (round 18): one column of one width, without the shared
  panel behind it. A card the player styled keeps its own box in the column.
- *Round 18, No panel:* nothing at all behind the card. **Drop shadow** (`appearance.style.drop_shadow`, 0 to 100 %, 60 at
  first) darkens the world right around its letters, bars and pictures instead; the setup tour shows this slider in the
  place of Opacity. `core.ui.DropShadow` casts it from what the card draws.
- *Round 17, one size for all cards* (`appearance.style.card_size`, 50 to 200 %): the size of every card the player did
  not size by hand, set in Appearance or on top of the editor's card list. Pop-ups and the game's own parts keep theirs.
- *Round 3 surface:* grain on every HUD card (`grain_hud` 4 %, no minimum height), a 14 % top
  highlight, a 16 % top edge tint and the 1 gp bottom shade (black 25 %) that sheets have, so a
  card reads as a lit object. `hud_label` is `#C6CAF0` (was `#B8BDE6`; Marc found the text muted).
- *Round 2 surface:* the surface lighting gradient (alpha unchanged), the 10 % top highlight inset
  by the radius, the glass tint (12 % → 2 %) over `hud_border`, and 3 % grain on cards 24 gp tall or
  more. The optional contact ring is the "Card outline" setting (4.5.3). Still no drop shadow.
- *Round 2 type:* the title and labels in Label style in `hud_label`, values in Numeric style
  (Inter Medium 9, tabular, `text`), so a ticking value never shifts its row. The colour step
  between label and value carries the hierarchy; no second weight (a SemiBold key value was tried
  in the editor mock and not adopted: one more weight on the HUD for no gain).
- *Round 2 motion:* only the meter moves: the 10 s drift, and one 600 ms sweep when the value
  rises. Both freeze in combat and while a HUD alert shows. Values, labels, the card and any
  `warning` or `danger` value never animate.

**Rows:**
- At most 4 rows (default 1 or 2, see Density first). Further rows become one `+2 more` row in `hud_label`. They expand in the
  editor, or while the HUD cursor (the HUD hover key) is over the card. *Built (density pass,
  2026-12-15):* each card declares 1 or 2 HUD rows and drops the rest without a hint (a `warning`
  row is kept ahead of a quiet one); holding the **HUD details key** (Left Alt, rebindable)
  expands every card at once to 4 rows with `+n more` and shows idle cards. A per-card HUD
  cursor is not built.
- The title row is optional. Cards whose rows name themselves (the clock, an events list, the
  Garden context card) have no title. A title row always carries a value.
- Every row says what its value is: `Next visitor 3m 5s`, not `Garden 3m 5s`.
- **Meters:** a card gets a meter only when its main value is progress toward a known total (skill
  level, slayer quest). A card with a meter drops any row that only restates what is left
  (`Next 1.84M`).
- **Meter shape** (round 2 art pass): 3 gp tall (`hud_meter`; the XP bar stays 2), 4 gp below the
  last row, both ends rounded. The track is a small well with a 1 device-pixel shade along its top.
  The signature gradient spans the **fill**, not the track, so a 61 % bar shows blue to violet
  instead of only its blue end (2.3).

**Colour:**
- Labels, units and titles are `hud_label`; values are `text`. Never `text_muted` on the HUD.
- **Accent:** at most one value, the number the player came for, in `key_value` (section 5, round 17).
  A key number that is good, soon or bad shows that colour instead.
- **Several facts about several things** stand in columns that line up over the whole card
  (`Ui.columns`), not in one text with dots; quiet names stand above them (`Ui.columnNames`).
- **Lengths of time:** `6m` and `1h`, never `6m 0s` or `1h 0m`; a fight timer is `1m 23s`
  (`SkyblockCalendar.countdown`).
- **Status:**
  - A value turns `warning` only when its state is unusual, e.g. a timer under 30 s, which also
    gets a `!`.
  - Losses are `danger` with a `−` sign; gains are `success` with a `+`.
  - The colour changes instantly and does not pulse.

**Content rules:**
- **Empty cards disappear. Zero stays zero.** Unknown data shows `–`; the editor shows why.
- **Island cards** show only on their island, and **event cards** only during their event.

**Layout:**
- The default layout covers under **8 % of the screen** (Density first), at most 3 cards.
- Cards stay out of the centre third, and clear of the hotbar, chat, boss bar and subtitle areas.
- General cards stack at the top left. Context cards go below the sidebar, in a second stack on the
  right edge, vertically centred.
- Cards sit 8 gp (`hud_margin`) from the screen edge, with 4 gp (`hud_stack_gap`) between
  stacked cards. Cards are as wide as their content (round 11).
- The roomier padding makes cards taller; the default layout must still pass the 15 % budget,
  checked by the step 3 screenshots (section 13).

**Modes** (global or per card):
- **Compact:** no title, one line (`Pests 2 · 38/h`).
- **Text only:** no background, the 1 device-pixel text shadow (3.3). The setting shows "Hard to
  read over snow" under it.
- *Round 2, after Ghost of Tsushima and Returnal:* **Show** per card: *Always* (default only for
  the clock) or *When active* (the default for every other card, Marc 2026-12-15): the card fades to 0 over
  `duration_slow` after 10 s without a change and fades back in over `duration` when its value
  changes. Alerts and `warning` values always show. *Built:* the Show button on the editor's
  selection bar; a card wakes only on its activity values (not on countdowns that tick on their
  own). *Round 4 (Marc: "things should only appear if they are actually happening or set to
  appear by the user"):* every card defaults to *When active*, the clock included; a card may also
  carry a **happening** signal and then shows exactly while it is true: the Garden card while
  crops were broken in the last 20 s, pests are alive or a Jacob's contest the player farms in is
  running; the clock from 5 minutes before to 5 minutes after an event the player is reminded of
  (`everyday.event_timers.soon_minutes`); the mayor card for 5 minutes around an election moment
  (the booth opening or closing, a new mayor, a Jerry rotation; `everyday.mayor.soon_minutes`, 0 to
  show it only when pinned). Skill and coin cards show for 10 s after a gain. Joining
  an island fills cards in without showing them, so an idle player sees an **empty HUD**. Pinning
  (Show: Always) keeps any card. The editor's Widgets list marks each card: a green dot when it is
  on the HUD now, a dim dot while it waits, and *Pinned* or *Auto*. Default HUD: the clock card (the next event, round 3; more events, the date and time only
  with the details key, since the sidebar shows them) with a one-row skill card joined under it,
  and the island card; Coins, Cookie and
  Forge are off until added. A Garden visit covers 6.1 % at 480 × 270.
- A **hide-HUD key** hides all our cards at once. The vanilla F1 hides them too.

*Round 11 (Marc) replaces this: the slider runs 30–100 again, and the border fades with the panel.*
**Opacity below 80 % is not offered.** The old slider went 30–100. A saved value under 80 is
clamped to 80 on load, and a one-time notice says so.

### 9.12 Our settings screen (`/sbu settings`)

> **Round 7 (2026-12-17) replaces the sidebar** (Marc: "the main menu should have a list of all
> the titles of the things you can edit and then expands into what those things are and then those
> can expand into even more detail and customization"). One list, three levels opening in place:
> areas (name, chevron, `n of m on`), features (name, one-line description, switch), the feature's
> settings (indented, with a 1 gp accent guide line). The search field and close cross sit in a
> raised bar along the top; the area names and the `Results` label are the titles (round 6's
> removal of the path line went too far). Rows grow open over `duration_expand` (200 ms, ease out)
> in Overhaul; Lite and reduced motion open at once. The sheet sizes, the rows, the controls and
> the preview window below are unchanged; the sidebar and path line below are history. Built in
> `core.setting.SettingsPage`; since round 17 the bar is the shared frame (6.3), with the areas as tabs
> under it and the buttons at the bottom; [design-system.md](../../design-system.md#settings-screen).

> **Round 17: `appearance.style.setting_rows`.** `branch` (default) hangs the settings on lines under their feature. `block`: the
> feature's face and a darker well under it share one outline; 1 gp lines part the settings, and no branches are drawn.

> **Presets (2026-12-28):** the list begins with a row **Preset**: name and one muted line at the left, the segments Minimal, Balanced
> and Everything ending in the control column, and a button `Reset n` before them while the player changed something. An open
> area has the same row first, with Off, behind its guide line. Below 420 gp the segments go under the name. The row is 30 high
> (48 narrow) and never moves; nothing on it animates but the segments' own slide. Built in `core.setting.PresetPicker`.

**Geometry at 480 × 270:**
- A centred **448 × 238 sheet** (`surface`, `radius_large`, padding 8) with the 4.5 sheet
  treatment: lighting, bottom shade, glass edge, two-layer shadow, 3 % grain, the key light and
  the static signature-gradient top highlight (it is the frontmost sheet). The aurora (7.1) drifts
  in the visible margin around it. The sidebar gets the raised gradient and 2.5 % grain, and a 1 gp
  inner shade (`shade_sidebar`, black 18 %) along its right edge instead of a line; the list body
  never animates.
- **Left:** an **88 gp sidebar** in `surface_raised`, flush with the sheet's left edge and full
  height (the sheet's corners clip it). It is part of the sheet, not an inset panel, which would
  be a card inside a card.
- **Right:** a **344 gp content column** (448 − 88 − 8 − 8).

**There is no title bar, no header and no footer.** Apart from the path line (under Feature
rows), all of the chrome is these four elements:

| Element | Where | Behaviour |
| --- | --- | --- |
| Search field | Top of the sidebar, 20 tall | Focused only when opened with `/sbu settings <query>` (pre-filled) or by Ctrl+F or `/`. It is never auto-focused on return. It searches all areas, shows each area's name above its results, and highlights matches in `accent_text` without resizing the text. With no results: "No matches" and a quiet "Clear" button. The `/` hint is plain `text_disabled` text, with no keycap box |
| Areas | Below the search, 18-tall items, at most 9 | The area name only, no icon (outline icons do not survive GUI scale 2; if icons return, they are 16 gp item sprites). `text_secondary` at rest; the selected area is `text` Medium on `surface_selected` (14 % highlight) with the 2 gp signature-gradient bar (drifting, 7.1), inset 4 gp top and bottom |
| Close | Top right of the sheet, 20 × 20 target, 7 gp `×` glyph in `text_muted` | Esc does the same. There is no Done, Save or Cancel |
| Description line | Bottom of the content column, 12 tall, `text_muted` | The focused or hovered row's one-line description (or its disabled reason). Help never appears as a tooltip |

**Content:**
- Groups with Section labels (`text_muted`, sentence case). Only a group of 5 or more rows gets a
  master toggle at the right of its label, so a short group never shows a toggle above toggles.
- Rows follow 6.2; every in-row control is row-tall (4.2). There is a 2 gp gap between rows,
  12 gp above each Section label and 4 gp below it (3.3), and 12 gp between the path line and the
  first Section label.
- Segmented choices in the column share one fixed width (116 gp) and one left edge (6.2).
- The list scrolls by itself under the fixed sidebar. The list area is 182 gp tall
  (238 − 16 padding − 12 path line − 12 gap − 12 description − 4 gap). At 18 gp per row (16 + 2
  gap), that fits 10 plain rows. At 640 × 360 the list area is 216 gp, and 3 sections with 8 rows
  use 210 of it.

**Feature rows:**
- Clicking the name or the `›` chevron opens the feature's settings in place, one level deeper.
- A 12-tall path line at the top of the content column shows where you are (`Garden › Pest
  tracker`, `text_muted`, the last part in `text`). Clicking the area name goes back.
- The toggle at the right is its own target.

**Changes:**
- Changes apply live. A changed value shows the `↺` reset glyph.
- **Undo** stays available for the session. After the first change, a quiet `Undo` text button
  appears at the right of the description line and stays until the screen closes.
- A save that fails shows a persistent `danger` line in the description slot until it is fixed.

**Preview:**
- At **640 gp wide or more**, the sheet is about **544 × 276**, centred, so the blurred world
  shows on every side; it does not grow to fill the screen. It adds a **150 gp preview column**
  when the content column keeps at least 280.
- The preview is **one full-height window** (round 2 art pass), from the first Section label to
  the last row (about 150 × 204 gp): the world blurred about 6 gp, desaturated, under an indigo
  tint (`surface` at 38 % at the top to `surface_bottom` at 80 % at the bottom) with a soft inner
  vignette. The card sits at its real size 8 gp from the window's top-left corner, where a card
  sits on screen. No header and no caption. (Round 2 first sized the stage to the card and left
  the space below empty; that empty navy became the largest shape on the screen.)
- Narrower screens get a quiet **Preview** row that expands under the open feature on demand.
- The preview never moves while the pointer crosses unrelated rows.

**Narrow screens:**
- **Below 420 gp wide**, the sidebar becomes a 20-tall area picker at the top of the sheet. The
  content then uses the full width.
- At 320 × 240 the margins are 8.

**Memory.** Reopening the screen restores the last area, scroll position and focused control.

**Keyboard:**
- Tab and Shift+Tab move between search, areas and list.
- The arrow keys move within a list, and Enter or Space activates.
- Esc clears an active search, then closes an open feature, then closes the screen.

**The bug Marc hit.** The rebuild follows 6.1 exactly, and the game test in 6.1 is the gate.

### 9.13 HUD editor

> **Round 7 (2026-12-17), blocky** (Marc: "clear now but a little ugly. I also like how the
> blocky widgets look and want to use those instead in Lite and Overhaul"). Read as Lite's square
> card recipe: no corner radius, a 1 px bevel inside (light top and left, dark bottom and right),
> a 1 px dark outline. Overhaul's HUD cards take it (`hud_blocky`) and keep the smooth font, the
> lit fill and the grain; the editor's strip, selection bar, drawer and switches are drawn from
> `Themes.blocky(theme)`. Fewer layers on the selected card: no accent wash, no glow, one ring and
> the corner marks. The drawer has its `Widgets` title and shown / total count back, and ends a
> pad under its last whole row.
>
> **Round 8 (2026-12-19), calmer** (Marc: "Right" shape, "still ugly"). Wins over the list below where
> they differ: the world is dimmed to 58 %; the strip is 20 tall with 16 gp controls and takes the spot
> that covers no card, scoreboard or hotbar; one selection bar beside the card carries its name, so the
> name tag and the Preview pill are gone; the selection is one `accent_text` outline with heavy square
> corners; guides pass under the cards; controls fade back during a drag; other cards hold still until
> the drop, then glide; default spots never overlap (`CardFlow`); every count says what it counts
> (`3 of 31 on`).
>
> **Review of 2026-12-24.** The drawer's tab says **Widgets** while the drawer is away. The drawer is as tall
> as its rows and comes in at the height where it covers the fewest cards; the selected card stays in view
> while there is room, and the drawer holds still until it closes or turns to a card's page. A card's page
> replaces the selection bar (same controls). An opened activity scrolls to its cards. Rows say `Always` for
> a card that always shows (was `Pinned`). Health and mana bars stand in the editor where they will be, also
> before the action bar was read. The keys sheet takes two columns where one would not fit.

**Opening:**
- The editor shows `editor_scrim` over the live world, with no blur.
- *Round 3, organised canvas (Marc: "with everything expanded it should be far more organized"):*
  - The canvas shows a card exactly as the HUD does (its 1 or 2 rows), not every row.
  - Cards that show something on the HUD now are drawn in full with live values.
  - *Round 5 (Marc: "still confusing"):* **the canvas shows only real cards**: the ones on the
    HUD now. A card that is on but shows nothing right now (another island, no data yet) is no
    longer a collapsed name stub; it lives in the widget drawer, and picking it there shows its
    real preview on the canvas so it can be placed. The mod's own panels (data notices, the
    recording guide) are never listed or drawn: the editor never says "Mod notices".
  - *Round 3 (replaced):* idle cards were collapsed to their name.
  - **Hidden cards are not on the canvas** (they were 35 % ghosts piled on top of each other). They
    live in the widget list; picking one there selects it and shows it, with a dashed edge, so it
    can be placed.
  - No text in the editor is faded or in `text_muted`.
- A selected card that shows preview values gets the **Preview** pill 3 gp under it: 10 gp tall,
  padding 4, `surface` at 88 %, a 1 gp white 4 % edge, Caption style in `text_secondary`. Never
  shadowed text over the world (it looked dirty over the sky).
- *Round 2:* no aurora and no backdrop grain here (the player places cards over the real scene).
  The strip gets the raised lighting, glass edge and 32 % shadow; its buttons get the hover
  treatment of 7.1.
  A dragged card gets the 40 % drag shadow (4.5.5), the only shadow a HUD card ever shows.

**Top strip:**
- One compact strip, **24 tall with a 2 gp inner inset**, so every control keeps a 20 × 20 target
  and Done no longer touches the strip's edge. Centred at the top, on `surface_raised`,
  `radius_hud` 4, its buttons `radius_small` 2 (outer radius = inner radius + inset). It hugs its
  content: buttons have padding 6 and no minimum width.
- *Round 5:* the widgets moved off the strip into a **drawer that slides in from the left edge**
  (Marc: "maybe the bar on the left slides onto the screen, or a collapsible menu"). It is full
  height, 144 gp wide (160 for long names), with its **tab** (14 x 40, a stacked-cards glyph and a
  chevron that points where the drawer will go) riding on its right edge; while the drawer is away
  the tab waits at the screen's left edge, vertically centred so it clears the top-left cards. A
  click on the tab, or **Tab**, slides it in or out over `duration_slow` (enter and exit curves);
  Escape closes it first. It stays open while the player works (a click on the canvas no longer
  closes it) and opens the next time the way it was left. At the very first open it stays away
  and its tab breathes in the accent under a one-line hint, `Drag a card to move it · Tab:
  widgets`, which fades after 9 s or at the first drag and never shows again.
- *Round 6 (Marc: "unclear what the top buttons do"):* every strip control is an icon and a
  word (**Undo**, **Redo**, **Keys**, **Done**); the scope chip says `Garden only`; the
  coordinates moved to the card's tag while dragging; the selection bar's icons name themselves
  in a small tooltip-style label on hover. The rest of this list is the round 3 to 5 design.
- The controls form three groups (Undo, Redo | scope chip, coordinates | ?, Done; round 3 had
  Widgets first),
  separated by 1 gp `strip_divider` lines (white 7 %, 10 gp tall, 2 gp of air each side), after
  Figma's and Linear's toolbars.
- In order:
  - **Widgets**, a quiet button with its label in `text_secondary` (in `text_muted` it read as
    disabled);
  - **Undo** and **Redo** as icon buttons (10 gp glyphs, 20 × 20 targets); a glyph is
    `text_disabled` when there is nothing to undo or redo;
  - the scope chip when editing a context layout (`Garden`), a quiet tint chip (`chip_quiet`,
    white 6 % over the strip, `text_secondary`, no inner shadow; as a `surface_sunken` well it
    read as a black hole). Editing a layout is normal, so it is never `warning`; `warning` is
    kept for overlap;
  - the coordinates (`512, 180`, `text_muted`), only while dragging, in a fixed-width slot so the
    strip never changes width;
  - a `?` icon button that opens the shortcut sheet (its help line names F1);
  - **Done**, the one primary button, flush at the right end.
- When a drag would cover the strip, the strip moves to the bottom edge before the drag starts,
  then stays put during the drag.

**Widget list.** **Widgets** opens a 120 gp list docked to the left edge, on `surface`, with the
frontmost panel's signature highlight and a title row ("Widgets", `accent_text`, and the shown /
total count). *Round 3:* the cards are **grouped by area** (Everyday, Garden, Mining, ...): a
header row per area in Medium `text_secondary` with a chevron, groups with a card on the HUD
now (or the selected card) first and open, the others collapsed with their shown / total count.
A row is the card's name (a `success` dot when it is on the HUD now) and its toggle at the right:
the toggle shows or hides the card, the name selects it. The selected card's row has the
`surface_selected` fill and a 2 gp accent bar. A click outside the list closes it. *Not built
yet:* the search field and dragging a card out of the list.

**Cards:**

| State | Look |
| --- | --- |
| Hover | *Round 6:* four small L corner marks (5 gp, 1 gp thick) in `text_secondary`, no outline (was a 1 gp outline at 50 %) |
| Selected | *Round 6:* the handles are gone: a faint `accent_text` ring and four 7 gp, 2 gp thick `accent_text` corner marks (the 16 × 16 corner hit targets stay). Before: *Round 3:* a 10 % `accent` wash over the card and the soft `glow` (6 gp falloff) around it, in the purple-blue family. 1 gp `focus_gap` + 1 gp `accent_text` outline (`focus_ring` is for keyboard focus only; ice white made the selection louder than Done). Four 4 × 4 handles, white with a 1 gp `accent_text` border and radius 1 (16 × 16 hit targets), shown only when not dragging. A name tag above in Body style (`text`) on `surface_raised` only when the card has no title row |
| Selection bar | After a drop (never while dragging): a 20 gp `surface_raised` strip 4 gp under the selected card (above it when there is no room) with scale `−` 100% `+`, a lock glyph and a hide glyph, each a 20 × 20 icon button. There is no inspector panel; card opacity stays a global setting in `/sbu settings` |
| Small card | When the handles would overlap, scale only through the selection bar |
| Locked | A lock glyph shows; the card is still selectable |
| Hidden | Shown only with **Show hidden**: 35 % alpha, with an opaque name label |

**Dragging:**
- The card follows the pointer exactly. There is no spring and no lag.
- The strip shows the coordinates.
- Snap guides are 1 gp `guide` segments (`#A69BFF` at 85 %) over a 1 device-pixel `focus_gap`
  underlay at 25 % (flat `accent` at 60 % vanished into the sky), drawn only between the aligned
  objects (card edge to card edge, or card to screen edge). Only the screen centre line runs full
  length. They appear only while dragging, within 3 gp of a screen edge, a centre line or another
  card's edge.
- Overlap shows a `warning` tint over the intersecting area only.
- Alt bypasses snapping.

**One size for all (round 17):** the first row of the card list reads *Size of all* with minus, the percent and plus, 10 %
a click; a click on the percent goes back to 100. Undo works. A card's own page has *Reset* beside *All settings*: its
place, its size and its switches go back, and it follows the size of all cards again.

**Keys:**
- Ctrl+click adds to the selection.
- The arrow keys nudge 1 gp; Shift+arrow nudges 4.
- Escape cancels a drag, then deselects, then closes.
- One drag is one undo step. Ctrl+Z and Ctrl+Y undo and redo.
- Delete hides the selected card.
- F1 or the `?` button opens the shortcut sheet. There is no permanent legend.

**Done** returns to the previous screen with the placement saved.

---

### 9.14 Marks in the world

- **Guide line, dots.** One flat square a block, on top of the ground and never over a mob. *Filled* is ground the player walked.
  *Hollow* (an edge, a faint middle) is a ready-made way or one worked out from the blocks: the shape says it, not the colour, so it also
  holds for colour-blind players. A *thin faint line* is a stretch nobody knows. Dots have a dark rim up to 22 blocks and grow with distance, so
  that far ones stay a dot. They fade in just ahead of the feet and keep their place in the world. Blocks hide them as they hide the line.
- **Beam.** A core of 40 % of its width in a wider, weaker light, turned to the camera, 0.2 blocks wide and at least 3 px. It fades upwards over 60
  blocks. Height, opacity and width of the waypoint look still apply.
- **Names.** In Overhaul the labels we draw use our letters, at the reading size they had. Name tags of players and mobs stay the game's, and
  so do our labels in Lite and Classic, with the smooth font off, or where the hook is missing (`/sbu status`).
- **You on a map** (`Pointers.you`). A 3 px white dot with a dark rim and a fading view, in 16 directions. No map draws its own arrow.
- **Under the crosshair** stands only the next step of a dungeon, 15 px below, outlined and without a panel. Words rest after five seconds.

## 10. What we remove

1. Every stone or grey bevelled button, slider, field and scrollbar (vanilla and ours), and the
   dirt or dark-list backgrounds.
2. See-through glass panels that need the world behind them. *Round 2 brings back, in measured
   places only:* the lit edge and top highlight (4.5.2, 4.5.3), drop shadows on screens (4.5.5),
   one static key light per screen (4.5.6) and the hover glow on buttons (7.1). Still never on the
   HUD: drop shadows, key light and glow.
3. Accent gradients everywhere except the places listed for `accent_start` / `accent_end` (2.3).
   Specifically: none on sliders, toggles, buttons, text, panels or card rails.
4. Borders inside panels and header bars on cards. The only edges are the four in 4.3.
5. Text shadow on our surfaces.
6. *Round 2:* the pixel font in our own UI (section 3). Unicode small caps, scaled or tweened
   text, and number tweens. (Letter spacing is now baked into the font, 3.1, so it is no longer
   "synthetic".)
7. Filler glass panes on menus the data repo confirms.
8. Vanilla's white hover square over items, full-square rarity backgrounds, rarity underlines
   (they read as durability bars; the tinted well floor replaces them), rarity marks on the
   hotbar, and wells under the buttons of confirmed `buttons` menus.
9. Splash text and the Realms button (each with a setting).
10. Advancements, Statistics, LAN, Feedback, Bug report and Player reporting from the pause
    menu's first view. They move under **More**; none of them is deleted.
11. The `www.hypixel.net` line, lobby id, blank lines, red numbers and "SKYBLOCK" title on the
    scoreboard, the tab list's header and footer ads, and the hunger row on SkyBlock (each with a
    setting).
12. Save, Cancel, Done, title bars and footers in our settings, tooltips used as help there,
    automatic search focus on return, area icons, the keycap box on the search hint (keycaps stay
    where they name a key, as in the tooltip's `Shift` hint) and font-glyph arrows; the HUD
    editor's inspector panel and full-screen snap lines.
13. Always-visible scrollbars and reserved scrollbar gutters.
14. HUD card rails, HUD bare-by-default, `text_muted` on the HUD, more than 4 rows by default,
    cards that show on every island, and HUD opacity below 80 %.
15. Colons, "Enable" prefixes, labels over 2 words (or 16 characters), and duplicated rarity
    (chips that repeat the lore).
16. Menu zoom, springs, pulses, idle animation other than the 7.1 colour loops, chat slide-in and
    first-open chest fades.

**We deliberately keep:**
- the Minecraft logo;
- Singleplayer and Multiplayer as separate buttons;
- every native action (reachable);
- the boss bar's height;
- what chat's colours mean (the values are tuned, 2.7; **Original server colours** restores them);
- unknown menus as sent;
- the navigation items in their real slots.

---

## 11. Compatibility and rules

- **Visual only.** Nothing clicks, pages, moves items, solves puzzles or reveals hidden data
  ([hypixel-rules.md](../../research/hypixel-rules.md)).
- **Platform owns Minecraft.** Minecraft code stays in `platform/`. Features only use `api.ui`
  tokens and `Tone`s.
- **Every restyle is optional:**
  - each is a separate switch;
  - each falls back to vanilla when its hook fails;
  - each is listed in `/sbu status`;
  - the built-in resource pack can be turned off.
- **Must work on today's renderer.** Everything must work with plain fills, today's
  `RoundedRect` and the game's own font loader, with no shader and no new render pipeline. Round 2
  asks for these Painter primitives, all on the vanilla GUI path:
  - **vertical gradient fill**, also per `RoundedRect` row (each row coloured at its y), and as a
    gradient stroke for the glass edge (confirm the 26.4 name of the old `fillGradient` on
    `GuiGraphicsExtractor`);
  - **horizontal gradient fill** (the vertical one under a 90° pose, or two quads) for meters,
    the drifting midpoint and the highlight fade;
  - **tiled sprite at one texel per screen pixel** for grain (`tile` GUI sprite in the
    `skyblockultimate` namespace, drawn under a `1 / GUI scale` pose);
  - **nine-slice sprite** for the drop shadow, and one tinted radial sprite for the aurora;
  - **colour ops with a phase input** in the cached draw list (7.1);
  - **text by `TextStyle`** through the generated Inter font ids (3.2).
  Until a primitive exists, its place draws the round 1 flat look (flat `accent`, flat fill, flat
  `border`). All of it sits in our own namespace, so a server resource pack cannot override it,
  and none of it touches Sodium's world rendering.
- **Test matrix:**
  - Sodium, Iris with a shader pack on, ImmediatelyFast (HUD batching on and off), Mod Menu and
    FancyMenu;
  - Furfsky and Hypixel+ above our pack, and Hypixel's own server pack (it adds icon glyphs to
    `minecraft:default`, which our fallback must show);
  - the Vulkan backend and macOS (text and sprites); window resize is checked separately first,
    because it crashed the Vulkan game test once (`VK_ERROR_DEVICE_LOST`);
  - forced-Unicode font, long translations, GUI scales 1 to 6 for text, 2, 3 and 4 for layout,
    and 320 × 240.
- **Render budget:** our whole UI under 0.3 ms per frame. Draw lists are cached, and only animating
  elements rebuild.
- **Reference material.** No code is copied from other mods, and the Essential mod's source is
  never opened. Visual references are only praised game UIs and premium apps (see the top of this
  doc); mods are read only for technical how-to.
- **Fonts and licences.** Inter ships under the OFL with `OFL.txt` beside it. A font we modify
  must have no Reserved Font Name (Inter has none). Satoshi (ITF licence) and IBM Plex (reserved
  name "Plex") are ruled out.

---

## 12. Reviewer checklist (the PR gate for any screen)

- The 6.1 click test passes, mouse and keyboard.
- The contrast test passes.
- Screenshots at GUI scale 2, 3 and 4, plus 320 × 240, are attached to the PR.
- Our text is Inter through the generated font ids at the current GUI scale, on whole device
  pixels, never under a pose scale, with no small caps; game-font text only where 3.2 says.
- Every surface follows the 4.4 table (gradient, highlight, edge, shadow, grain); grain is at one
  texel per screen pixel.
- The accent covers under 5 % of a card and under 10 % of a screen. There is one title and at most
  one primary button.
- HUD cards have at most 4 rows, no `text_muted`, and no rail.
- Status always has a word, symbol or sign.
- No borders, shadows, glow or gradients beyond sections 2.3, 4.3 and 4.5.
- Nothing animates while idle except the 7.1 loops in their listed places; nothing that signals a
  state animates; no value tweens. With Reduce motion on, the screen is fully still.
- Labels are at most 2 words, with no colons, and align with their column (left column, left
  labels).
- Every row in a list is the same height; in-row controls are row-tall.
- The screen shows only what the player needs now: no demo states, no captions that repeat a
  header, no row that restates another.
- The screen falls back to vanilla when its hook fails.
- The PR names what beats SkyHanni, Skyblocker and SBO, and updates
  [better-than.md](../../better-than.md).

---

## 13. Implementation order (biggest visible win first)

**1. Tokens, contrast test and two screenshots.**
- Put the 2.8 block into `Themes.java`, add the new token names to `vanilla`, and add the 2.9 test.
- Re-map the Appearance settings:
  - the accent becomes indigo, blue or violet;
  - card opacity becomes 80–100, default 92;
  - reduce motion means zero.
- Render the pause menu at GUI scale 2 and 4 over snow and over lava, once with blur + `scrim` and
  once with `scrim_opaque`, and show Marc. *Effect: every existing HUD card and our settings turn
  purple-blue at once.*

**1b. Font and surfaces (round 2; Marc's two biggest complaints).**
- Inter through the game's TrueType loader (3.2): generated `inter_<w><size>_x<scale>`
  definitions for scales 1 to 6, `TextStyle` in `TextMeasurer` and `Painter`, the *Font* setting
  with its automatic fallback, and the text path in `/sbu status`. Start from the prototype on
  `claude/font-prototype`.
- `tools/fonts/`: bake `tnum`, `cv05`, `cv08` and the +0.016 em spacing, subset, keep `OFL.txt`.
- The surface primitives of section 11 (vertical and horizontal gradients, gradient stroke,
  device-pixel grain, nine-slice shadow) and the 4.5 tokens, applied first to HUD cards and the
  settings sheet.
- Game test screenshots at GUI scale 2, 3 and 4, round 1 against round 2 side by side, to settle
  the grain, highlight and shadow numbers within their ranges. *Effect: the pixel font is gone and
  every panel looks lit.*

**2. Settings screen rebuild (Marc's bug).**
- The input contract (6.1) in the `core.ui` interactive layer, and the 9.12 layout.
- The click-every-control game test as its gate. *Effect: the screen Marc called tacky and broken
  is the first one he sees fixed.*

**3. HUD cards and HUD editor.**
- The 9.11 anatomy: 6 × 4 padding, 3 gp row gaps, cards sized to their widest row, no header,
  4 rows, compact and text-only modes, the opacity floor, empty cards hidden. Screenshot the
  default layout to confirm it stays under 15 % of the screen.
- The 9.13 editor: top strip, snapping, handles.

**4. Built-in resource pack.**
- Built with `ResourceLoader.registerBuiltinPack` and switchable.
- It covers buttons, sliders, fields, tabs, scrollers, the tooltip background and frame, and the
  container and `generic_54` backgrounds.
- Add the text-colour hook. *Effect: every vanilla screen at once (options, inventory,
  containers), with little code.*

**5. Tooltips.**
- 2 gp rarity top edge, opaque box, our additions block with Shift.
- Slot anchoring, the server colour table, the lit slot hover well behind the item, rarity well
  floors and `slot_empty`; the footer tray for our additions.

**6. SkyBlock chest menus.**
- Data-repo filler entries for the 20 most-opened menus (SkyBlock Menu, Bazaar, AH, Storage,
  Pets, Wardrobe, Collections, Skills and so on).
- Hiding confirmed filler, navigation restyled in place, the title row, Ctrl+F search with `dim`,
  and the **Use pack menus** and **Show filler panes** switches.

**7. Title and pause layouts.** Built with `ScreenEvents.AFTER_INIT` and `Screens.getButtons`,
with the More expander, "vanilla layout" fallbacks, and the injected-button rule.

**8. Chat, tab list, scoreboard, boss bar, action bar and the vanilla status bars.** Through
`HudElementRegistry.replaceElement`, each switchable.

**9. Ambient colour (7.1).** Phase-driven colour ops in the draw list, the shared 10 s drift on
meters, the XP bar, the boss bar, the tab underline and the selection bar; shimmer, rise sweep,
hover glow, the hero halo and the aurora; the combat freeze, the pauses and the **Ambient
motion** toggle. Each one checked against Reduce motion. (The horizontal gradient primitive
itself already landed in step 1b.)

**10. Compatibility pass (section 11 matrix) and the benchmark screenshot.**
- The benchmark is a busy SkyBlock chest with a long item tooltip open, four HUD cards and a
  bright world behind them.
- If that still looks clean and unmistakably ours, the overhaul is done.

No custom shader is on this list. The MTSDF text pipeline (3.2, "Later") comes after it, only if
kerning or smooth text scaling turns out to matter.

---

## 14. Decisions this supersedes (once Marc approves)

| Today (design-system.md, decisions.md, `Themes.MODERN`) | New |
| --- | --- |
| Accent blue `#69ADFF` (choices `bright` `#69ADFF`, `soft` `#7AA2F7`, `deep` `#4C8DFF`); accent used for titles and meters | One indigo-violet accent `#7C74FF` (choices `indigo` / `blue` `#6E8BFF` / `violet` `#9472FF`). The accent is for shapes only; titles use `accent_text` `#B7B4FF`; meters use the `#5B8CFF` → `#A66BFF` gradient |
| Navy surfaces `#0D1524` / `#17243A` / `#1F3150`, border `#30435E` | Indigo steps `#0B0C1D` / `#111328` / `#1A1D3A` / `#23274C` / `#2D325E`, edge `#2A2E55` only on floating sheets |
| Card opacity 30–100 %, default 85 % (`hud_background` `0xD90B1322`), `hud_border` 25 % | 80–100 %, default 92 % (`0xEB111328`), `hud_border` `#2C3260` opaque under a glass tint, plus a separate Text only mode |
| `hud_padding` 5, cards with a header (12 px icon + accent title + chip) | 6 × 4 padding, no header bar; an optional plain title in `hud_label`; at most 4 rows |
| Radius 2 / 4 / 6 | 2 / 3 / 5, plus 4 for HUD cards and 5 (a pill) for toggles |
| Motion 100 / 180 / 240 ms; a widget fades in and rises 4 px, sinks 2 px when leaving, glides 240 ms; the editor fades in | 80 / 120 / 160 ms, exit 80. No rise or sink, a 2 gp move only on screen open, no number tweens, chests instant. Reduce motion = every duration 0 |
| Shadow `0x50000000` on popovers and bars | *Round 2:* a soft nine-slice drop shadow on screens only (sheets 45 %, popovers and tooltips 32 %), inner shadow in deep wells, none on the HUD (4.5.5) |
| Minecraft's bitmap font everywhere; flat fills | *Round 2:* Inter (Regular, Medium, SemiBold) rasterised at the GUI scale for our UI, game font for chat and server text over the world (3); top-lit gradient surfaces with highlight, glass edge and grain (4.5) |
| Nothing loops | *Round 2:* slow colour loops on accent elements only, one shared clock, off with Reduce motion or Ambient motion (7.1) |
| `focus_ring` `#91C8FF` | `#DEF5FF` with a `#0A0B19` gap |
| Scrim `0x85050B16` | Blur + `0x8C0A0B1E`, or `0xC70A0B1E` at blur 0 |
| decisions-for-marc-2 items 5.1–5.3 (look and feel; defaults kept until Marc answers) | This doc is the proposed answer. The defaults above change only after Marc approves the step 1 screenshots |

---

## 15. Judge problems and how this doc resolves them

| Problem raised | Resolution |
| --- | --- |
| Solid replaced the Minecraft logo and merged Singleplayer/Multiplayer into Play | Logo and both buttons kept (9.1) |
| Rarity said three or four times in tooltips | Name colour + 2 gp top edge only; Hypixel's own line unchanged (9.6) |
| Small caps missing a glyph and uneven | Sentence-case `text_muted` labels (3) |
| A second scrim for popovers | Dropped; popover = raised + edge (4.4) |
| Surface steps too close | Widened, luminance roughly doubles per step (2.1) |
| Too dead without blur / glass too muddy | Vanilla blur + a 55 % tint, opaque panels; settled by screenshots (8, 13.1) |
| Radius 4 boxy / 6 pill-like | 2 / 3 / 5, checked in step 1 screenshots (4.3) |
| HUD gradient rail, borders everywhere, glow pulse | No rail, edges only in three places, no pulse (4.3, 7) |
| `text_secondary` fails at 72 % over white | `#C3C7EE` and an 80 % floor: 6.0 : 1 (2.5) |
| Card invisible over a dark cave | `hud_border` edge under the glass tint, 2.3 : 1 against a cave at the top and 1.7 at the bottom; "Card outline" for more (2.5) |
| 2 gp boss bar | Native 5 gp height kept (9.10) |
| Bare mode undoing readability | Text only is a labelled opt-in with a warning (9.11) |
| Three-column settings don't fit; header and footer chrome | 448 × 238 sheet, 88 + 344 columns, no header or footer, preview only at ≥ 640 (9.12) |
| Relocated nav icons = invisible targets and mixin conflicts | Navigation stays in its real slot, restyled in place (9.5) |
| Blank-name filler rule unsafe | Data repo confirmation only (9.5) |
| Meridian's filler kept, clutter kept | Filler hidden on confirmed menus; splash, Realms, ads and scoreboard clutter hidden by setting (9, 10) |
| Two accent hues (location vs action) | One accent (2.3) |
| `control_edge` outlines, reserved scroll gutter | Neither (6.2, 10) |
| Gradients on tiny elements look stepped | Signature gradient only on runs of 8 gp or more; shorter runs are flat (2.3) |
| Scale-in and number tweens shimmer bitmap text | No scaling, no tweens (7). Still true for Inter: mid-scale strokes alternate between 1 and 2 device pixels (3.2) |
| *Round 2 (Marc):* pixel font not clean or professional | Inter at the exact screen size for our UI, game font only where it must stay (3) |
| *Round 2 (Marc):* needs more shading and texture | Top-lit gradients, inner highlight, glass edge, shadows on screens, faint device-pixel grain (4.5) |
| *Round 2 (Marc):* slight gradient animation | One slow shared drift on accent lines, menu-meter shimmer, button hover glow, one hero halo, aurora on two screens; never on text, data or state (7.1) |
| *Round 2 art pass:* the shading still could not be seen; grain read as dust | Light about 6 % each way, stronger highlights, a key light on the frontmost sheet, two-layer shadows, grain at 2.5 to 4 % peak, high-passed (4.5) |
| Unrequested Hypixel / Play SkyBlock buttons | Off-by-default setting pending Marc (9.1) |
| Auto-focused search interrupts a second edit | Focus only on command query or Ctrl+F (9.12) |
| Colour-only status | Always with a word, symbol or sign (2.4) |
| Closed chat bare over snow | Continuous backing (9.7) |
| `_soft` fills unchecked | All checked, ≥ 6.1 : 1 (2.4) |
| Inconsistent heights (16 field vs 20 controls) | Rows 16 with row-tall controls inside them; standalone controls 20 (4.2) |

## 16. Still for Marc

- Blur + scrim or opaque scrim, from the step 1 screenshots.
- Whether a Hypixel quick-join button goes on the title screen.
- Whether the pause menu's **More** should start expanded for players outside Hypixel.
- The accent default: `indigo` `#7C74FF` (proposed), `blue` or `violet`.
- *Round 2:* Inter everywhere (proposed), or Geist for titles only for a sharper "tech" look.
- *Round 2:* the grain, highlight and shadow strengths, from the round 1 against round 2
  screenshots (proposed: the 4.5 values).
- ~~*Round 2:* whether HUD cards default to *When active* or *Always*~~ Answered 2026-12-15: *When active*
  by default (Density first).
- *Round 2:* whether item tooltips get a condensed Destiny 2 view (name, type, 3 to 5 key stats)
  with the full lore behind a key. Not in this doc yet; it changes how lore is shown.
- *Round 2:* whether lore in our tooltips uses Inter (proposed) or keeps the game font.
- *Round 2 art pass:* whether the chest sheet's 1 gp signature top highlight drifts on the 7.1
  clock (frozen with Ambient motion off, Reduce motion and in combat). It would be the only motion
  on a chest menu. The chest mock proposes it, Codex recommends against it; proposed: static until
  Marc has seen it move.
- *Round 2 art pass:* whether we draw item counts ourselves in Inter. They are the last pixel text
  in a chest menu, but 9.4 keeps vanilla's count layer untouched for compatibility (proposed:
  keep vanilla's).
- *Round 2 art pass:* the key light strength (4.5.6), from 5 % lavender to 16 % accent (proposed:
  10 % accent).

---

## 17. Changelog

**2026-12-28, round 17, the setup tour.** Every design with more than one version is a choice in the tour, drawn by its
own painter: accents, XP bar, hotbar, tab list, boss bars, notices, new level, best hit, title screen, settings rows,
guide line, the dungeon step and holiday edges. Color-blind colors are its last part, and a new player is asked how much
to show. Details: [style-builder.md](../../style-builder.md) section 0.

**2026-12-28, round 17: bars and moments** ([feedback-round17.md](feedback-round17.md)).

- **XP bar "Matching"** and **hotbar "Slab"** (9.10), both choices with the game's own as the other value.
- **Level up "Lift"** (`everyday.level_moment`): a green box rises 34 gp out of the XP bar, a ring runs off it, the old
  number turns into the new one, the skill's name fades in below. **Best hit "Heavy"** (`combat.best_hit`): the number
  slams down from 2.4 times its size right of the crosshair and sheds 16 pixels. Both 2.95 s, no sound, no input, never
  within 16 gp of the crosshair, chat untouched; still with Reduce motion. On in Overhaul and Lite, off in Vanilla
  (the setting `look` of each).
  Since round 18 a level has three designs of its own (`LevelScene`) in place of the box: **Track** (every level of the
  skill as a block, the new one drops in), **Band** (the number between two lines that run out, a mark for each ten) and
  **Crest** (a shield with a pair of wings for each ten, small lights for the levels since, a crown at the top). Each grows
  with the level (`LevelGrowth`): green, cyan, purple, gold, 2.6 to 4.1 s, and a finale of 5 s for the highest that counts
  the whole way up. All of it stays on the box's side of the crosshair (`MomentPlace.around`).
- **Death screen** without hotbar and crosshair.

**2026-12-28, round 17: Lite in pixels, three color sets.**

- **Lite (9.3, 9.4):** title, Options, lists, sliders, inventory and plain chests get our skin with hard
  edges and the game's font (`vanilla_menus` and `surface.containers` on). Cards at 73 % instead of 85 %:
  over snow `text` keeps at least 6.2 : 1 and `hud_label` 4.5 : 1; the outline carries `text_secondary` (4.4 : 1).
  Who already wore Lite gets each of the three where it was still Lite's old value.
- **Color sets (2.3):** Tide, Moss and Graphite, which turn the panels too. Moss leans to yellow, away from `success`.

**2026-12-28, round 17: second designs** ([feedback-round17.md](feedback-round17.md)).

- Choices beside today's design, which stays the default: tab list (9.8), boss bar (9.10), settings rows (9.12), title buttons (9.1).
- Small notices are off by default in every look and go to chat as one gray line; they can also unroll from the edge (section 6).

**2026-12-28, round 17: presets.** The settings begin with Minimal, Balanced and Everything, and each area can go its own way
(9.12, [settings-presets.md](../../settings-presets.md)). A new player starts on Everything.

**2026-12-28, round 17: one frame, one light** ([feedback-round17.md](feedback-round17.md)).

- **Frame (6.3):** every full screen of ours has the same bar (title, count, search, cross), tabs under it
  and actions at the bottom. Settings has a title now, and its areas as tabs.
- **Spotlight (8):** cards leave behind a sheet, light from above, a deeper shadow, dark corners.

**2026-12-28, round 17: the world** ([feedback-round17.md](feedback-round17.md)). How it looks now: [9.14](#914-marks-in-the-world).

- **Guide line:** dots on the ground, filled where you walked, hollow where only we know the way. `appearance.style.guide_line`
  has the drawn line and dots to pick up (small round pixel dots in the air, with a sound) as its other values.
- **Beams** are a soft light instead of the game's beacon, in all looks.
- **Names we draw** use our letters in Overhaul.
- **You** are the same white dot with a view on every map of ours.
- **Next step in a dungeon:** a waypoint, an arrow under the crosshair while it is out of view, a ladder at the top. Role strip, arrow block
  and card are the other choices of `dungeons.copilot.style`.

**2026-12-29, round 18: Marc's notes from the setup tour.** What changed and why: [feedback-round18.md](feedback-round18.md).

**2026-12-28, round 17: three moments.** Holiday edges on cards (9.11), a new drop falls into its slot of the log, and
blocks in the island's colour between two islands (7). Overhaul and Lite; Classic keeps its card and loading screen.

**2026-12-28, round 17: one number** ([feedback-round17.md](feedback-round17.md)).

- **Colour (5, 9.11):** values are plain, colour is for good, soon and bad, and one number a card has the
  new token `key_value`. Classic keeps every value plain.
- **Columns (9.11):** `Ui.columns` and `Ui.columnNames` for Splits, Team and other lists.
- **Times:** `6m` and `1h` without a zero part, from one formatter.
- **Panels:** Crop Milestones shows only the time, Heart of the Mountain and Forest only the next cost;
  the rest is a card over the line (or over the reset button).

**2026-12-28, round 17: docked HUD** ([feedback-round17.md](feedback-round17.md)).

- **HUD (9.11):** one column a side, touching cards in one panel, one width for the scoreboard and what hangs under it.
- **Chat (9.7):** the closed chat at the cards' margin with a card's edge.
- **HUD editor (9.13):** one size for all cards, and Reset on a card's page.

**2026-12-19, round 8 mocks** ([feedback-round8.md](feedback-round8.md); [mocks/r8-notes.md](mocks/r8-notes.md)).

- **Coin:** Hypixel's own texture in both looks, nearest neighbour, read from the loaded server pack;
  our pixel coin when it is absent. The Overhaul redraw from round 7 is dropped.
- **Money rows:** "Purse" with the coin, "Bank" with the bank head from the SkyBlock menu.
- **Open for Marc:** level display (eight ideas), font (six), motion personality (six).
- **Logo:** direction A, Island Block.

**2026-12-19, round 8: blocky everywhere, menus that move.**

- **Shape (4.3):** square, bevelled and outlined surfaces in Overhaul too: buttons, fields, switches,
  sliders, tabs, chest menus, chat, boss bars, the NPC box, the tour and settings. Our own screens
  are blocky in Classic as well.
- **Settings (9.12):** one layout in all three looks, areas as raised bars, two-line rows on levels
  2 and 3, no strip at the bottom.
- **Motion (7):** a shared kit (`Motion`, `Mover`, `Feel`), filmed into contact sheets by the game test.
- **The mod's name** is off the title screen and the tour.

**2026-12-17, round 7: titles, settings levels, blocky editor** ([feedback-round7.md](feedback-round7.md)).

- **Titles back where they orient:** settings area names and `Results`, the editor drawer's
  `Widgets` with its count, the Connection card header, and the plain
  chest titles (`Chest`, `Large Chest`, ...). The mod's name stays off.
- **Settings (9.12):** three levels in one list, opening in place with a grow animation. One
  control column down the whole tree (a setting's control ends where the feature switches end),
  slider value columns at least three digits wide so stacked tracks match, the list fades out at
  its bottom edge while more rows wait, and no hairline peeks above the open area.
- **HUD editor (9.13):** blocky cards and chrome in Overhaul as in Lite; selection without wash
  or glow.

**2026-12-17, round 7 mocks** ([feedback-round7.md](feedback-round7.md); mocks `r7-pause`,
`r7-tooltips`, `r7-logo`).

- **Coin:** Hypixel's own SkyBlock coin replaces our coin studies everywhere: the texture itself
  in Lite (whole-number scale, nearest neighbour), a faceted trace in its six colours in Overhaul
  (`mocks/r7-symbols.js`). Level emblem: B Hex.
- **Tooltips (9.6):** stat value 16 and name 14 (lead stat 20 / 14), the name a step brighter;
  no hatch lines in the header band; max-level enchants scroll a smooth chroma rainbow (equal
  lightness hues, 4 s, each line a step along), the ultimate keeps its foil; auction items show
  **Est. value** ([estimated-value.md](estimated-value.md)) and Shift shows its breakdown in place
  of the lore.
- **Logo:** a placeholder mark from the quick-join island symbol's geometry; the brief for the
  artist is [logo-brief.md](logo-brief.md).
- **Polish pass:** the Overhaul coin is a shaded rendition of Hypixel's coin (hairline edge, no
  keyline), the bank a short pile of it; Lite redraws every vector symbol on the GUI pixel grid;
  the Shift breakdown gets even rows; logo concepts get hand-placed 16 px marks.

**2026-12-15, round 4: chat and action bar** ([feedback-round4.md](feedback-round4.md)).

- **Chat (9.7):** lines in Inter Medium; more folds by default (sack updates, warps and visits,
  joins and leaves, ability damage, co-op profile lines, Lottery); a **Chat** tab with people only;
  tab click switches the typing channel by default (Hypixel only); tabs in a sunken track with a
  glowing sliding pill, labels that change colour under it, hover fades and crisp unread dots.
- **Action bar (9.10):** health, mana and defence become bars in place of hearts, hunger and
  armour, and leave the action bar text.

**2026-12-15, round 3: chat and action bar** (issue #174, Marc's walkthrough: "clean up chat a lot
by default", next priority chat and action bar).

- **Chat (9.7):** lines wrapped and drawn in Inter on the indigo backing, 11 gp per line; folds for
  separators (also inside a message), lobby chatter, ability spam, public ads and Sky Mall, each a
  setting and all still listed in the System tab; repeats within 10 s merge into one line with a
  `×N` chip; channel tabs All, Chat, Guild, System (round 5) with unread dots and a sliding accent
  pill; the open chat is one sheet with a sunken input well. NPC lines (`[NPC] Name: text`) are
  their own kind, shown under System, ready for the dialogue box (#179). Never hidden: DMs, invites,
  trade requests, rare drops, warnings.
- **Action bar (9.10):** Inter Medium on a `hud_background` pill, gaps between segments calmed.

**2026-12-15, round 3: HUD and HUD editor** (Marc's walkthrough, [feedback-round3.md](feedback-round3.md):
HUD "too much", editor "confusing", text "muted and pixelated").

- **HUD (9.11):** the clock shows one row by default; plain stacked cards join into one card with
  a hairline between members, so the Garden default is 2 cards; more shading and texture on
  every HUD card (grain on all, stronger highlight and edge, bottom shade); `hud_label` lifted to
  `#C6CAF0`.
- **Editor (9.13):** the canvas shows cards as the HUD does; cards with nothing to show are
  collapsed to their name; hidden cards are only in the widget list, which is grouped by area
  with collapsible groups; the selected card gets an accent wash and glow; no faded or muted text.
- **Text (3.2):** under a card or HUD scale that is not a whole multiple, text uses the generated
  size and raster whose pixels land closest to device pixels (Inter 9 at 110 % and GUI scale 2 is
  the 10 gp font at oversample 2), instead of stretching the 9 gp raster, which looked pixelated.

**2026-12-15, round 2 art pass** (six mock reviews, each with an independent Codex critique, 6.5 to
7.5 / 10; details in [mocks/](mocks/)`*-notes.md` under "Round 2"). Every reviewer agreed that
Inter solved the font. The rest fell short of Marc's ask: the 3 to 4 % light could not be seen, the
5 to 6 % grain read as dust, the HUD text sat on its frame, and motion was mostly invisible or
read as RGB lighting. The palette stays.

- **Light (4.5.1):** one continuous three-stop gradient with the flat colour at 45 %, about 6 %
  lightness each way; new `_top` / `_bottom` values for every level, `slot_hover_top` /
  `_bottom`; `accent_top` `#8B84FF`, `accent_bottom` `#7068F4` (the only pair that keeps both
  ink ≥ 4.5 and the white knob ≥ 3). HUD cards use the surface stops and tooltips the raised stops;
  the separate HUD and tooltip pairs the mocks proposed were within a level or two, so no new
  tokens.
- **Highlights and edges (4.5.2, 4.5.3):** raised 12 %, hover and selected 14 %, accent 26 %,
  HUD 10 %, tooltip 9 % under the rarity edge, hovered list row 7 %; the frontmost sheet's
  signature highlight 65 / 72 / 62 % (was 35 %); a 1 gp bottom shade in sheets; glass edge 12 % →
  4 % by 35 % of the height; HUD tint 12 % → 2 % over a darker `hud_border` `#2C3260`; buttons
  over the world get an 8 % → 2 % edge and a 28 % contact shadow.
- **Grain (4.5.4):** blue noise that must be high-passed; values are peak alpha; backdrop 4 %,
  sheets, wells and HUD 3 %, raised and tooltips 2.5 %, accent 2 %; range 2 to 5 % (tokens now in
  tenths of a percent).
- **Shadow (4.5.5) and the new key light (4.5.6):** sheets get a contact plus an ambient layer;
  supporting panels are a step darker with lighter shadows; one static accent key light on the
  frontmost sheet. "Where none of this goes" moves to 4.5.7.
- **Tokens (2):** new `hud_label` `#B8BDE6`, `guide`, `chip_quiet`, `strip_divider`, `key_light`,
  `shade_bottom`, `shade_sidebar`, HUD and button edge pairs, `radius_hud` 4, `radius_toggle` 5,
  `hud_row_gap`, `hud_label_gap`, `hud_min_width`, `hud_meter`, `segmented_width`, halo tokens;
  `glow` 22 %; `aurora_a` / `_b` 12 / 10 % additive; `drift_amplitude` 10; `mc_dark_blue` lifted
  to `#7686FF`; `slot_hover_edge` `#7F86CC`; `focus_ring` is keyboard focus only.
  `hero_border_period` is removed. Contrast test (2.9) remeasured on the new stops; the tightest
  passes are `text_muted` 4.55 on `surface_hover_top` and `mc_dark_blue` 4.5 on the tooltip top.
- **Type (3):** server bold draws in Medium, so SemiBold is only for titles and the item name;
  Section labels get 12 gp above and 4 below; chest titles follow the 14 gp width rule.
- **Components (6.2):** pill toggles with a round knob; segmented choices at a fixed width with
  equal segments and a Medium chosen label; the lit slot hover well; Medium dropdown value.
- **Motion (7.1):** drift ±10 %; the hover treatment is fill + accent edge + 22 % glow with 3 gp
  falloff; the rotating hero border becomes a hero halo on the shared sine clock; the aurora is
  additive, in the visible margin, with full-cycle periods.
- **Areas (9):** pause context line and More chevron; rarity as a tinted well floor instead of an
  underline; the player inventory as a supporting panel; tooltip padding 7, 16 % header band that
  also fades right, footer tray for our additions, `Shift` keycap, balanced lore wrapping; hotbar
  frame inside the slot; HUD cards 6 × 4 with 3 gp rows, sized to content in straight stacks,
  `hud_label` labels, a 3 gp meter with the gradient across the fill; settings with a full-height
  preview window, Medium selected area and a shaded sidebar edge; HUD editor with a 24 gp inset
  strip, group dividers, quiet scope chip, `accent_text` selection, handles hidden while dragging,
  brighter snap guides and a Preview pill.
- **For Marc (16):** a drift on the chest sheet's highlight, drawn item counts, the key light
  strength.
- **Not adopted:** a global `text_secondary` `#B3B8E2` and `text` `#F1F2FF` (the HUD-only
  `hud_label` gives the same hierarchy without touching screens); a SemiBold "key value" on HUD
  cards; a weaker HUD edge tint over the old `hud_border` (the HUD mock's softer border with a
  lighter tint was chosen); a 1 gp tooltip rarity edge, an 11 % band and 8 gp padding from the
  chest mock (the tooltip mock's 2 gp edge, 16 % band and 7 gp padding keep the item's identity;
  the band now also fades right, which answers the "too orange" point); the chest mock's diagonal
  hover well (the vertical one fits the gradient primitive); taller title buttons and moved
  columns (vanilla geometry stays for other mods' buttons); a near-white chest title with an accent
  dash; grain under 2 %; a narrower settings sheet; a gradient frame on the selected hotbar slot.

**2026-12-15, round 2, after Marc's review of the round 1 mocks.** Marc: "It looks closer but I
don't like the pixely Minecraft-looking font. I want something looking very clean and
professional. Also more shading and texture, and maybe even slight gradient animation." The
palette stays. Research in `docs/research/ui-overhaul/round2-*.md`; in-game font prototype on
`claude/font-prototype` with screenshots in [round2/](round2/).

- **Reference rule (top of doc, 11):** visual references only from praised game UIs (Destiny 2,
  NieR: Automata, Returnal, Death Stranding, Ghost of Tsushima, The Last of Us Part II) and
  premium apps (visionOS, Linear, Raycast). Mods only for technical how-to.
- **Idea (1):** point 2 now lets the signature gradient breathe and adds the tab underline and
  selection bar; point 5 "Pixel-true" becomes "Sharp, smooth, lit".
- **Type (3, rewritten):** Inter Regular, Medium and SemiBold through the game's TrueType loader
  at oversample = GUI scale (`inter_<w><size>_x<scale>`, generated); sizes 8 / 9 / 10 / 12 / 14 /
  20 gp; tabular figures, `cv05`, `cv08` and +0.016 em baked in by `tools/fonts/`; measuring by
  `TextStyle` with the drawing font id; per-character fallback to `minecraft:default`; game font
  kept for chat, action bar, titles, signs, counts and slot text; *Font* setting and automatic
  fallback; text never scaled; 1 device-pixel shadow for Inter over the world. MTSDF moved to
  "later".
- **Surfaces (new 4.5, 4.4 rewritten):** top-lit gradients for every level (`_top` / `_bottom`
  tokens), 1 gp top highlight (7 / 9 / 11 / 22 %), sunken lip, glass edge (10 % → 3 %) instead of
  the flat `border`, optional HUD contact ring, two-sided grain at one texel per screen pixel
  (2 to 6 %), drop shadows on screens only (45 / 32 / 40 %), inner shadow in deep wells. The
  "no shadow" elevation table is replaced. High contrast turns grain, aurora and glow off.
- **Tokens (2):** `shadow` and `glow` switched on; lighting, highlight, edge, grain, shadow,
  aurora, type and motion tokens added; `accent_bottom` lifted to `#746CEE` so ink on the primary
  button keeps 4.5 : 1 (it measured 4.47). Contrast test gains the `_top` stops and both accent
  stops.
- **Motion (7, new 7.1):** "nothing loops" is replaced by a short list of colour loops on one
  shared clock: 10 s ±15 % gradient drift, menu-meter shimmer (1.6 s sweep, 3.4 s rest, 12 %),
  a one-shot 600 ms HUD meter sweep, button hover glow (24 %, 120 / 200 ms), one hero border per
  screen (8 s), aurora behind the title and settings screens (23 s / 31 s). Never on text, data,
  slots, menus, tooltips or state signals. Frozen in combat and during alerts, paused when
  unfocused or under 30 fps, off with Reduce motion or the new **Ambient motion** toggle.
- **Areas (9):** title screen aurora and hero border; Inter titles and labels on options,
  containers and chest menus; deep-well slots; chest menus stay motion-free; tooltips lit with a
  shadow, Inter lore and a static rarity header band; chat backing lit but plain; tab list and
  HUD cards with highlight, glass tint and grain; HUD meter drift and rise sweep; a per-card
  *When active* option; settings sheet with the accent-gradient highlight and drifting selection
  bar; HUD editor drag shadow.
- **Removed or changed rules (10, 11, 12, 13, 14):** "no glow, drop shadows or top highlights"
  and "gradient only on meters" relaxed to the listed places; the renderer rule lists the new
  vanilla-path primitives; the test matrix adds Iris with shaders, Hypixel's server pack, Vulkan,
  macOS and GUI scales 1 to 6; the checklist checks font path, surfaces and loops; new step 1b
  (font and surfaces) and step 9 (ambient colour).
- **Not adopted:** the focus-ring "breath" (a moving ring reads as a state); animated grain; glass
  you can see the world through; a custom text shader for round 2; Persona 5, Hades and Forza
  Horizon 5 as references (praised for style, or split reviews, not for clean UI).

**2026-12-15, after the mock reviews** (six art-direction passes; details in
[mocks/](mocks/)`*-notes.md`). The theme stays; the changes cut clutter and fix rules that could
not all hold at once.

- **Tokens:** new `scrim_rail`, `knob_on`, `slot_empty`, `mc_dark_blue`, `mc_dark_green`,
  `mc_dark_aqua`, `mc_yellow`; `pad_sheet` 12 → 8; new `hud_margin` 8 and `hud_stack_gap` 4.
  Contrast test gains `knob_on`, the server colours and `text_muted` over `scrim_rail`.
- **Gradient:** off sliders; on the XP bar. Backdrop fades are allowed (1.2, 8).
- **Controls:** toggle knob on is white (`knob_on`; the proposed `text` failed 3 : 1 on the blue
  and violet accents); off tracks use `surface_selected`; controls inside list rows are row-tall
  (16); dropdown arrow is a drawn chevron; neutral chip on a raised strip uses `surface_sunken`.
- **Type:** 12 gp after a title; coin prices in tooltips have no unit.
- **Server colours:** one 16-code table, on by default for tooltips, chat and the action bar;
  **Original server colours** replaces "Harmonise chat colours". Chosen over the chest-menu
  proposal's two loose greys so lore greys are theme tokens.
- **Title and pause:** icons either side of the column, mod name on the version line, footer
  fade, `scrim_rail` behind the pause column, left-aligned pause labels.
- **Slots and menus:** 1 gp inset rarity underline, none on the hotbar; `slot_empty`; no wells on
  `buttons` menus; item tooltips anchored to the slot.
- **Tab list, scoreboard, bars:** 8 / 16 gp gaps, no level brackets; scoreboard title hidden and
  all values `text`; hunger hidden on SkyBlock; XP bar as a 2 gp meter.
- **HUD cards:** meter only for a known total, rows that name their value, 8 gp edge and 4 gp
  stack spacing.
- **Settings:** 88 gp flush sidebar without icons, 544 × 276 sheet at 640 wide, preview sized to
  the card, master toggles only for 5+ rows, no keycap in search.
- **HUD editor:** compact strip with icon Undo/Redo, neutral scope chip, coordinate slot and `?`;
  selection bar instead of an inspector; name tag only for untitled cards; snap segments.
- **Not adopted:** "one stand-in font for all mocks" is about the mocks, not the game, so it lives
  in [README.md](README.md). The pause rail is defined by the column (to 16 gp past it), not as a
  fixed 120 gp, which would not cover a 160 gp column at x = 24.
