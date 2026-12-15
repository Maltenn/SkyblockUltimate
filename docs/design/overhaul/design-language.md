# Skyblock Ultimate visual language

**Status:** adopted 2026-12-15 (Marc's overhaul brief; decisions.md). Points in section 16 use the recommended option until Marc answers. Where this doc and
[docs/design-system.md](../../design-system.md) disagree, this doc describes the target and
design-system.md describes what is built today. Section 14 lists which earlier decisions it would
replace. Revised the same day after six art-direction passes on the mocks in [mocks/](mocks/);
section 17 lists what changed.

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

## 1. The idea in five lines

1. **Quiet surfaces, one colour.** Deep indigo panels separate by lightness, not lines. One
   indigo-violet accent means "on, selected or current". The world, the items and the numbers are
   the only loud things.
2. **The signature is the accent gradient, used sparingly.** A blue-to-violet run (`#5B8CFF` →
   `#A66BFF`) appears only on long, thin progress lines: HUD meters, the XP bar and the boss bar.
   It marks the mod without decorating anything else. (Dark backdrop fades from one scrim value to
   another, section 8, are not accent and do not count.)
3. **Less is more, measured.** A card shows at most 4 rows. The accent covers under 5 % of a card
   and under 10 % of a screen. Labels are at most 2 words, and there is never a card inside a card.
4. **The shape that lights up is the shape that responds.** The UI draws, hit-tests, clips and
   narrates every control from one layout (section 6.1). This fixes "clicking doesn't work", and
   every screen must pass the click test before it ships.
5. **Pixel-true.** Text is drawn only at Minecraft's bitmap font at 1× or 2×, on whole pixels.
   Text is never scaled, tweened, synthetically small-capped or blurred.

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
| `border` | `0xFF2A2E55` | Outer edge of floating sheets only (section 4.3). Never inside a panel |
| `divider` *(new)* | `0xFF22264A` | 1 gp break between groups when spacing alone is not enough (dense tables only) |
| `scrim` | `0x8C0A0B1E` (55 %) | Tint over the vanilla blur behind full screens |
| `scrim_opaque` *(new)* | `0xC70A0B1E` (78 %) | Used instead of `scrim` when the player's blur slider is 0 |
| `scrim_rail` *(new)* | `0xD90A0B1E` (85 %) | Pause menu: behind the button column, easing to `scrim` across the rest of the world (9.2). Free text on a flat 55 % scrim fails over snow |
| `editor_scrim` *(new)* | `0x660A0B1E` (40 %) | Behind the HUD editor, with no blur |
| `shadow` | `0x00000000` | Off. The token is kept for a future shader theme |
| `glow` *(new)* | `0x00000000` | Off. Same reason |

The surface steps are wider than in Solid's draft, so raised and hover can be told apart at GUI
scale 2 (judge 4). Luminance roughly doubles from step to step: sunken → surface → raised → hover
→ selected.

### 2.2 Text

| Token | ARGB | On `surface` | On `surface_hover` | Rules |
| --- | --- | --- | --- | --- |
| `text` | `0xFFEDEEFF` | 15.9 | 12.5 | Values, names, focused labels |
| `text_secondary` | `0xFFC3C7EE` | 11.1 | 8.7 | Labels, HUD units, HUD card titles. 6.0 : 1 over white at 80 % card opacity |
| `text_muted` | `0xFF9196C8` | 6.4 | 5.0 | Section labels, hints, the description line. **Never on the HUD, never on `surface_selected`** (4.3 there) |
| `text_disabled` *(new)* | `0xFF6A6F9E` | 3.7 | | Disabled labels only. A disabled row always shows its reason in the description line |
| `text_on_accent` | `0xFF0B0A1E` | 5.4 on `accent` | | Ink (text) on the primary button. Never white text (white on the accent is 3.6 : 1, under 4.5) |

### 2.3 Accent

| Token | ARGB | Use |
| --- | --- | --- |
| `accent` | `0xFF7C74FF` | **Shapes only:** toggle track when on, slider fill (always flat), the selection bar, the active tab underline, the primary button fill, the caret. 5.1 : 1 on `surface` |
| `knob_on` *(new)* | `0xFFFFFFFF` | Toggle knob when on. A shape, so it needs 3 : 1 against the track: 3.6 on `indigo`, 3.1 on `blue`, 3.4 on `violet`. A light knob is the switch everyone recognises; a dark one reads as a hole |
| `accent_hover` *(new)* | `0xFF8E87FF` | Primary button hover (ink 6.6 : 1) |
| `accent_pressed` *(new)* | `0xFF7068FA` | Primary button pressed (ink 4.7 : 1) |
| `accent_text` *(new)* | `0xFFB7B4FF` | Accent-coloured text: screen title, active tab label, search match highlight, a highlighted HUD value. 9.6 : 1 on `surface` |
| `accent_soft` | `0xFF272A60` | "New" chip fill. `accent_text` on it reads at 6.9 : 1 |
| `accent_start` / `accent_end` *(new)* | `0xFF5B8CFF` / `0xFFA66BFF` | The only accent gradient, horizontal (left to right). Used only on HUD meters, the XP bar and the boss bar fill. Never on sliders, toggles, buttons, underlines, rails or backgrounds, so it stays the mod's signature |
| `focus_ring` | `0xFFDEF5FF` | 1 gp keyboard-focus outline and the HUD editor selection. Ice white, so it is never mistaken for "on" |
| `focus_gap` *(new)* | `0xFF0A0B19` | The 1 gp dark line between a control and its focus ring, so the ring shows over bright fills and snow |

There is one accent hue. Location and action do not get separate colours (a judges' verdict
against Meridian). The flat accent sits in the middle of the gradient, so the gradient reads as
"the accent, moving".

**The "Accent" setting** keeps three choices. All of them pass the same contrast tests:
- `indigo`: `#7C74FF`, the default.
- `blue`: `#6E8BFF`. Ink 6.3 : 1, and 5.9 : 1 on `surface`.
- `violet`: `#9472FF`. Ink 5.7 : 1, and 5.3 : 1 on `surface`.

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
| `hud_background` | `0xEB111328` (92 %, the default) | HUD cards and closed-chat backing. The opacity slider runs 80–100 % |
| `hud_border` | `0xFF343A68` | 1 gp edge on HUD cards, so cards stay apart over dark caves (1.7 : 1 against a cave, where the card alone is 1.04 : 1) |
| `bar_track` | `0xFF22264A` | Empty part of a meter |

The floor is 80 % opacity because of the contrast test. At the floor, over the worst backdrops:

| Backdrop | `text` | `text_secondary` |
| --- | --- | --- |
| White | 8.6 : 1 | 6.0 : 1 |
| Sky `#78A7FF` | 11.1 : 1 | 7.7 : 1 |
| Lava `#FF8A00` | 11.5 : 1 | 8.0 : 1 |

At HUD-first's 72 % floor, `text_secondary` over white falls to 4.4 : 1 and fails, which is why
the floor is no longer 72 %. Players who want less card can switch to **Text only** (section
13.10), which shows a warning that it is hard to read over snow.

### 2.6 Slots and overlays

| Token | ARGB | Use |
| --- | --- | --- |
| `slot_hover` *(new)* | `0xFF2D325E` | Slot well under the pointer, drawn **behind** the item. It replaces vanilla's white square drawn over the item |
| `slot_hover_edge` *(new)* | `0xFF5A5FA0` | 1 gp inset edge of the hovered well |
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
| `§1` | `mc_dark_blue` `#6B7BFF` (lifted from `#0000AA`) | 4.9 |
| `§2` | `mc_dark_green` `#3FBF6F` | 7.4 |
| `§3` | `mc_dark_aqua` `#3FC6C6` | 8.5 |
| `§4` | `rarity_ultimate` `#F45F74` | 5.6 |
| `§5` | `rarity_epic` `#BC85FF` | 6.6 |
| `§6` | `rarity_legendary` `#FFB547` | 10.0 |
| `§7` | `text_secondary` `#C3C7EE` | 10.6 |
| `§8` | `text_muted` `#9196C8`; `text_secondary` on the HUD and the chat backing | 6.2 |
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
.color("editor_scrim",       0x660A0B1E)
.color("shadow",             0x00000000)
.color("glow",               0x00000000)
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
.color("hud_border",         0xFF343A68)
.color("bar_track",          0xFF22264A)
.color("slot_hover",         0xFF2D325E)
.color("slot_hover_edge",    0xFF5A5FA0)
.color("slot_empty",         0x990B0C1D)
.color("dim",                0xA60B0C1D)
// rarity_*: section 2.7
// server colours that have no other token (section 2.7)
.color("mc_dark_blue",  0xFF6B7BFF).color("mc_dark_green", 0xFF3FBF6F)
.color("mc_dark_aqua",  0xFF3FC6C6).color("mc_yellow",     0xFFFFE07A)
// geometry (section 4)
.number("radius_small", 2).number("radius", 3).number("radius_large", 5)
.number("spacing", 4)
.number("gap_xs", 2).number("gap_s", 4).number("gap_m", 8).number("gap_l", 12).number("gap_xl", 16)
.number("pad_control", 6).number("pad_panel", 8).number("pad_sheet", 8)
.number("row_height", 16).number("control_height", 20).number("hud_row", 9)
.number("hud_margin", 8).number("hud_stack_gap", 4)
.number("border_width", 1)
.number("hud_padding", 4).number("hud_padding_v", 3)
.number("hud_opacity_min", 80)
.number("surface_text_shadow", 0)
// motion (section 7)
.number("duration_fast", 80).number("duration", 120).number("duration_slow", 160)
.number("duration_exit", 80).number("help_delay", 350).number("notice_hold", 2600)
```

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
| `text` and `text_secondary` | 4.5 : 1 | `hud_background`, blended at `hud_opacity_min` over `#FFFFFF`, `#78A7FF` (sky), `#FF8A00` (lava) and `#101010` (cave) |

---

## 3. Type

- **Font:** Minecraft's active bitmap font and its fallbacks. We never replace
  `minecraft:default`, and we never use Unicode small caps or synthetic tracking.
- **Scale:** text is drawn at 1× or 2× only, at whole-pixel origins. Text is never drawn at a
  scale between those, and never animated in scale.
- **Shadow:** text drawn on our surfaces has no shadow (`surface_text_shadow` 0). Text drawn
  straight over the world keeps the game's shadow.

| Role | Scale | Line box | Colour | Use |
| --- | --- | --- | --- | --- |
| Display | 2× | 20 | `text` | Rare: empty-state numbers. At most one per screen. Never a replacement logo |
| Title | 1× | 12 | `accent_text` | One per screen: screen or menu title, sentence case, left-aligned. 12 gp below it before the first Section label, because colour alone barely separates it from one |
| Section | 1× | 12 | `text_muted` | Group labels in lists, sentence case ("Combat", not "ᴄᴏᴍʙᴀᴛ"); 8 gp above the label (12 after a title), 2 gp below |
| Body | 1× | 11 | `text` | Values, item names, focused or hovered row labels |
| Label | 1× | 11 | `text_secondary` | Row labels at rest, field labels, HUD card titles and units |
| Hint | 1× | 11 | `text_muted` | Description line, key hints, placeholders (only on opaque panels) |
| Numeric | 1× | 11 | `text` | Right-aligned in a column sized to the widest expected value (digits advance 6 gp). The unit goes in its own column in `text_secondary`; signs stay attached. Exception: coin prices in tooltips carry no unit, because the label ("Lowest BIN", "NPC sell") already says it is a price |

**Number format (one formatter everywhere):**
- At most 3 significant digits with k, M or B (`1.24M`). The exact value is shown where a decision
  depends on it: prices, costs, thresholds.
- Durations as `3m 05s`, `45s`, `2h 10m`. Rates as `12.4k/h`.
- Zero shows as `0`, and missing data as `–`.

**Words:**
- Labels are at most 2 words. A third word is allowed when clarity needs it, up to 16 characters.
- No colons, no "Enable" prefix, sentence case.
- The description is one line, at most 60 characters at 480 gp wide.

---

## 4. Space, size, radius, elevation

### 4.1 Spacing (4 gp grid; 2 gp only inside a control or HUD card)

| Token | gp | Use |
| --- | --- | --- |
| `gap_xs` | 2 | Row gap inside HUD cards, icon to text |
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
| HUD row | 9 line + 2 gap |
| Slot | 18 × 18 cell, 16 × 16 item (vanilla geometry, never changed) |
| Tooltip | Max width 200 (220 for our help tooltips) |
| Smallest click target | 16 tall and 16 wide. Every visible control's full drawn box is clickable |

### 4.3 Radius and edges

| Token | gp | Use |
| --- | --- | --- |
| `radius_small` | 2 | Chips, meters, slots, keycaps, scroll thumb, toggle track |
| `radius` | 3 | Buttons, fields, rows, HUD cards, tooltips |
| `radius_large` | 5 | Screen sheets, container and chest panels, popovers |

At GUI scale 2, a corner larger than 5 makes small cards look like pills. A radius is capped at
half the short side. Before we lock these, screenshots at scale 2 must confirm that 5 does not
look boxy on full sheets (an open point the judges raised).

**Edges.** Only three things get a 1 gp line:
- Floating sheets (settings sheet, tooltip, popover) get one `border` edge where they meet the
  scrim.
- HUD cards get one `hud_border` edge.
- In dense tables, groups are separated by one `divider` line.

Nothing inside a panel gets a border. Every other separation comes from lightness or space.

### 4.4 Elevation (lightness, no shadow)

| Level | Fill | Example |
| --- | --- | --- |
| −1 | `surface_sunken` | Slot, field, track |
| 0 | Vanilla blur + `scrim` (or `scrim_opaque` at blur 0) | Behind any full screen |
| 1 | `surface` / `menu_background` / `hud_background` | Sheet, panel, HUD card |
| 2 | `surface_raised` / `tooltip_background` | Sidebar, button, tooltip, popover |
| 3 | `surface_hover`, `surface_selected` | States of level 2 |

A popover is a `surface_raised` sheet with a `border` edge. It does not dim the screen a second
time (Solid's extra 40 % scrim is dropped).

**High contrast option** (one setting, taken from Glass):
- Every translucent surface becomes 100 % opaque.
- `border` becomes `#4A4F85`.
- The HUD opacity floor becomes 94 %.

Nothing else changes.

---

## 5. Accent budget (reviewable rule)

- Accent pixels cover **< 5 % of a HUD card** and **< 10 % of a screen**. The accent pixels are
  `accent`, `accent_text`, `accent_soft` and the gradient.
- A HUD card shows either its title in `accent_text` or one highlighted value. It never shows
  both, and by default it shows neither.
- Each screen has one title in `accent_text` and at most one filled primary button.
- On a selected row, the accent is a **2 gp bar** on the left edge. The row fill is
  `surface_selected`, not an accent colour.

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
colour and an instant change for pressed.

| Component | Idle | Hover | Pressed | Focused (keyboard) | Disabled |
| --- | --- | --- | --- | --- | --- |
| **Button (secondary)** 20 tall, padding 6, min width 44 (none in a toolbar strip, which hugs its content), `radius` 3 | `surface_raised`, label `text_secondary` | `surface_hover`, label `text` | `surface_selected`, label `text` | Idle look + `focus_gap` 1 gp + `focus_ring` 1 gp outside the box | No fill, label `text_disabled`, no hover |
| **Button (primary)** one per screen at most | `accent`, label `text_on_accent` | `accent_hover` | `accent_pressed` | + gap and ring | `surface_raised`, label `text_disabled` |
| **Button (quiet)** e.g. "More" | No fill, label `text_muted` | `surface_hover`, label `text` | `surface_selected` | + gap and ring | label `text_disabled` |
| **Toggle** 18 × 10 track, `radius_small` 2, 6 × 6 knob inset 2, at the row's right edge | Off: track `surface_selected`, knob `text_muted`. On: track `accent`, knob `knob_on` | Row gets `surface_hover`; off knob becomes `text_secondary` | Knob widens to 8 × 6 for the press | Ring around the track | Track `surface_sunken` in both states, knob `text_disabled` (at the right when on) |
| **Slider** 16-tall target in a row (20 standalone), track 2 tall, min 72 wide; thumb 4 × 10, `radius_small` | Track `surface_selected`, fill flat `accent` (never the gradient), thumb `text_secondary`; value at the right in `text`, unit `text_secondary` | Thumb `text` | Thumb `focus_ring`; follows the drag exactly | Ring around the thumb; ←/→ step, Shift ×10, Home and End | Track `surface_sunken`, fill `surface_selected`, thumb `text_disabled` |
| **Text field** 20 tall, padding 6, `radius` 3 | `surface_sunken`, no border; placeholder `text_muted` | Fill `surface_raised` | n/a | 1 gp `accent` line along the bottom inside the box, caret 1 gp `accent` (blinks 530 ms on/off; does not blink with reduce motion) | Text `text_disabled` |
| **Field error** | n/a | n/a | n/a | The bottom line becomes `danger`; the reason shows in the description line | n/a |
| **Segmented choice** (up to 4 options) 20 tall standalone, 16 in a row (pill 12), on `surface_sunken` | Options `text_muted` | Option `text_secondary` | n/a | Ring around the strip, arrows move | `text_disabled` |
| **Segmented choice (chosen option)** | `surface_selected` pill inset 2, `text` | n/a | n/a | n/a | n/a |
| **Dropdown** (more than 4 options) | Row shows the value in `text` and a drawn 5 × 3 gp chevron in `text_muted` (a shape, not the `▾` glyph, which the bitmap font may lack) | Row `surface_hover` | Opens a popover (`surface_raised`, `border` edge, `radius_large`) with 16-tall rows; the current value has a `✓` in `accent` | Ring | `text_disabled` |
| **Tab bar** labels 12 gp apart, 20 tall, no boxes | `text_muted` | `text_secondary` | `text` | Ring around the label | `text_disabled` |
| **Tab bar (active tab)** | `text` and a 2 gp flat `accent` underline the width of the label; it slides between tabs in `duration` 120 ms | n/a | n/a | n/a | n/a |
| **List row** 16 tall, full width, `radius` 3 | Transparent; label `text_secondary`, control or value at the right | `surface_hover`, label `text` | `surface_selected` (instant) | Ring inside the row's bounds | Label `text_disabled`; the reason shows in the description line |
| **List row (selected)** | `surface_selected` + 2 gp `accent` bar on the left edge, label `text` | n/a | n/a | n/a | n/a |
| **Changed from default** | A 7 gp `↺` in `text_muted` just left of the control, its own 12 × 16 target | Glyph `text` | Resets that value | Ring | Hidden |
| **Chip** 11 tall, `radius_small`, at most 6 characters, at most one per row or card | Neutral: `surface_raised` + `text_secondary` (`surface_sunken` when the chip sits on `surface_raised`). Status: `<tone>_soft` + `<tone>`. New: `accent_soft` + `accent_text` | Passive (no hover) unless it filters, then it becomes a 20-tall button | n/a | n/a | n/a |
| **Scrollbar** 2 wide, thumb only, min 16 long, `radius_small` | Hidden while the list is at rest | Shows while the pointer is over the list: `text_muted` at 40 %; a thumb under the pointer widens to 4 and becomes 70 % | Thumb `text_secondary`; the drag is captured | n/a | Hidden when everything fits |
| **Scrollbar (behaviour)** | Shows while scrolling and fades out 600 ms after the last scroll (80 ms fade). Its 8-wide hit strip is live whenever the thumb shows, and the strip overlays the content edge, so no gutter is reserved | n/a | n/a | n/a | n/a |
| **Keycap** 11 tall, padding 3, `radius_small` | `surface_raised`, label `text_secondary`; a conflicting key shows its label in `danger` | n/a | n/a | n/a | n/a |
| **Slot** 18 × 18 | Filled: `surface_sunken` well, `radius_small`. Empty storage slot: `slot_empty`. Menu-button slot on a confirmed menu (9.5): no well | Well becomes `slot_hover` with a 1 gp `slot_hover_edge` inset, **behind** the item; vanilla's white overlay is not drawn | n/a (vanilla carry and drag unchanged) | n/a | Search miss: `dim` over the whole slot |

**Focus ring geometry:** a 1 gp `focus_gap` around the control's box, then a 1 gp `focus_ring`
around that, with radius = the control's radius + 2. Layouts reserve those 2 gp so the ring is
never clipped. A selected row keeps its selection bar while it is focused.

### 6.3 Containers

- **Card (screen).** `surface`, `radius_large`, padding 8. It has no header bar; the title is its
  first line in `accent_text`. Cards are never nested, and an empty card takes no space.
- **Sheet.** A full-screen panel: `surface`, `radius_large`, padding 8 (`pad_sheet`), plus the
  `border` edge. A sheet is smaller than the screen, so the blurred world shows around it. A
  region that runs flush to the sheet's edge (the settings sidebar) is part of the sheet, not a
  card inside it.
- **Tooltip.** See section 9.6.
- **Notice (toast).** `surface_raised`, `radius` 3, padding 6 × 4, one line at the top right,
  16 gp from the edges.
  - It stays for `notice_hold` 2600 ms, then fades in 80 ms.
  - Errors stay until dismissed.
  - At most one notice shows at a time; others queue.

---

## 7. Motion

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
- **Values never tween.** Numbers snap. Only a meter's fill eases (160 ms).
- **SkyBlock chest menus:** even the first open is instant, and page changes are instant.
- **HUD cards:** a card appears with a 120 ms fade and no rise. It disappears with an 80 ms fade.
  Neighbours settle into the freed space over 160 ms.
- **No spring, no pulse, no glow, no shimmer.** Nothing moves while idle, and nothing loops. A
  threshold crossing changes the value's colour and adds its symbol instantly.
- Chat lines appear instantly; a new line never moves a link under the pointer.
- Every animation retargets from its current painted value when reversed, using the existing
  `AnimationClock`.
- **Reduce motion** sets every duration to 0, including fades and reflow, and finishes any running
  transition at once. It does not shorten the dwell and reading times (`help_delay`,
  `notice_hold`). It is off by default.

---

## 8. Blur and backdrop

We do not use glass or translucency over the world for readability.

**Behind full screens** (pause, options, our settings, inventory, chests):
- Draw vanilla's single blur pass at the player's blur setting, with `scrim` (55 %) over it.
- At blur 0, draw `scrim_opaque` (78 %) instead.
- We never add a second blur pass and never blur behind the HUD.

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
- **Logo:** the vanilla Minecraft logo stays, centred, at its vanilla position.
- **Buttons:** one centred column 200 wide, 20 tall, 4 apart:
  - Singleplayer
  - Multiplayer (the primary button)
  - Options and Quit, side by side, 98 wide each with a 4 gap
- **Language and accessibility:** 20 × 20 icon buttons in the panel style, language left of
  Options and accessibility right of Quit (as vanilla does), so the column stays centred.
- **Hidden by default, each with a setting:** splash text and Realms.
- **Bottom line:** two items in 1× `text_muted`. Left: the version with the mod name once,
  `Minecraft 26.4 · Skyblock Ultimate`. Right: the copyright line, which stays visible. A 24 gp
  fade (0 → 70 % scrim colour) sits under them, because the 35 % panorama scrim cannot keep
  `text_muted` readable over a bright panorama.
- **Not added:** no Hypixel or "Play SkyBlock" button, no gradient line, no replacement wordmark.
  A Hypixel quick-join exists only as an **off-by-default** setting until Marc approves it.
- **Buttons from other mods:** any button we do not recognise is kept, in our style, under our
  column. If the layout collides, the host layout is kept and only the styling applies.

### 9.2 Pause menu

- **Backdrop:** blur + `scrim_rail` behind the column, easing to `scrim` across the open world
  (section 8). No panorama. On a flat 55 % scrim, `text_muted` falls under 2 : 1 over snow; on
  `scrim_rail` it holds 4.6 : 1.
- **Context line:** at x = 24, vertically centred with the column. One 1× `text_muted` line:
  server · island (`Hypixel · Garden`; in singleplayer, the world name).
- **Buttons:** 8 gp below the context line, one column 160 wide, 20 tall, 4 apart, left-aligned at
  x = 24. Labels are left-aligned 6 gp in, on the same edge as the context line and More (a
  left-anchored column has left-aligned labels; a centred column, as on the title screen, keeps
  centred labels):
  - **Back to game** (primary)
  - **Options**
  - **Mod settings**
  - then a 12 gp gap and **Disconnect** (or **Save and quit**)
- **More:** a quiet text button under the column. It expands **in place**, in 0 ms, to show every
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
- **Title:** 1× `accent_text`, left-aligned to the list's left edge.
- **List:** the background becomes `surface`. The header and footer separators become one
  `divider` each.
- **Done** stays (it is the host's navigation), drawn as a secondary button.
- **Untouched:** Sodium's video settings screen and any screen we do not know.
- Key conflicts show the key label in `danger` with a `!`.

### 9.4 Inventory and vanilla containers

- **Panel:** one `menu_background` panel, `radius_large`, padding 8, where vanilla's texture is.
  Container backgrounds are whole textures, so the panel is drawn in the after-background hook and
  the vanilla texture is skipped.
- **Slots:** every slot is a section 6.2 well. Empty slots use `slot_empty`, so the items
  outweigh the grid. The hotbar is set off by its existing gap.
- **Player model:** a `surface_sunken` recess, `radius` 3.
- **Labels:**
  - The "Inventory" label is removed.
  - The container title is 1× `text_secondary`; `accent_text` only for SkyBlock menu titles
    (9.5).
- **Rarity mark:** a 1 gp underline in the rarity colour at 80 %, inset 3 gp from each side and
  1 gp up from the bottom of the well. It is a setting, default on, and is drawn only for items
  with a known tier, only in inventory and container slots: never on the HUD hotbar.
- **Untouched:** counts, durability, cooldown, enchant glint, carried stack, effects, the recipe
  book and its button, creative tabs and the offhand keep their vanilla layers and positions. Our
  panel follows the inventory when the recipe book shifts it.
- **Slot text:** at most one per slot, bottom right, 1× `text`, with shadow (it sits on item
  art).

### 9.5 SkyBlock chest menus

**Panel and grid.** Same panel as 9.4. The chest keeps its real row count and every slot
coordinate. **We only draw; we never click, page, move or intercept anything.**

**Title row.** Hypixel's title in 1× `accent_text`. A page indicator `2/5` in `text_muted` sits at
the right of the title row, when it is known.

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

**Player inventory.** A second, quieter panel under the chest, `menu_background`, 4 gp gap, with
no title.

**Search (Ctrl+F).**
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

**Box:**
- `tooltip_background`, `radius` 3, padding 6 × 5, `border` edge.
- Sized to its content, max width 200; then wrap at word boundaries.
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
- No rarity chip, no side bar and no coloured frame. Hypixel's own rarity line stays where the
  server puts it, unchanged.

**Lore:**
- Native lines in their original order, with colours through the server colour table (2.7).
  Empty lines become 4 gp gaps.
- Advanced tooltip lines (F3+H) stay, because the player chose them. Trailing empty lines are
  trimmed.

**Our additions** (price, sack count, compare):
- A block after a 6 gp gap (no line).
- At most 3 rows: label in `text_secondary`, exact value right-aligned in `text`. Coin prices
  have no unit (section 3).
- More rows behind **Shift**, shown as one `text_muted` hint row `Shift · 2 more`.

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
is no box per line and no bare text over snow.

**Open chat:**
- One `surface` panel at 92 % behind the history.
- The input is a section 6 text field, full width minus 4 gp margins.
- Command suggestions sit in a `surface_raised` popover above the input.

**Colours:** Hypixel's colour codes keep their meaning, with values from the server colour table
(2.7); on the chat backing `§8` becomes `text_secondary`. **Original server colours** restores
vanilla's values.

**Unchanged:**
- Ranks, links, hover events, history and the scrolled position.
- The player's chat width, scale, opacity, line spacing and fade timing.

**Duplicates** (optional, default on): an identical message within 10 s collapses into the earlier
line with a `×3` chip in `text_secondary` on `surface_raised`, 2 gp after the line's text.

**Timestamps** are off by default; when on, they are `text_muted`.

### 9.8 Tab list

**The sheet:**
- While the key is held, one `hud_background` sheet, `radius_large`, centred, 8 gp from the top.
- It is padded 8, with the `hud_border` edge.

**Content:**
- Hypixel's columns and grouping are kept (no invented categories).
- Columns size to their content; the sheet never exceeds the 480 gp design width.
- Rows align on fixed columns: 8 gp head, name, value right-aligned. **8 gp between a label and
  its value, 16 gp (`gap_xl`) between Hypixel's columns**, so a right-aligned value never runs
  into the next column's label.
- Player levels lose their brackets and are `text_secondary`.
- Column headings use Section style (`text_muted`) with Hypixel's own words ("Info"). Empty spacer
  lines collapse to 4 gp.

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

### 9.10 Boss bar and action bar

**Boss bar:**
- It keeps vanilla's position and its **native 5 gp height**. We do not shrink it.
- The track is `bar_track`, `radius_small`. The fill is the bar's own colour mapped onto our
  palette:
  - pink, purple and blue use the `accent_start` → `accent_end` gradient (flat `accent` until the
    gradient primitive exists);
  - red uses `danger`;
  - green uses `success`;
  - yellow uses `warning`;
  - white uses `text_secondary`.
- Segment notches become 1 gp `surface_sunken` gaps.
- The name sits above the bar in 1× `text`, with shadow (it is over the world).

**Action bar:**
- Centred, shadowed text, as vanilla. Its colours go through the server colour table (2.7), so
  health, defence and mana stop being the loudest thing on the default HUD. **Original server
  colours** reverts them.
- Features may take health, mana and defence into a HUD card. They then hide only those segments,
  and only while that card is on.

**Vanilla status bars on SkyBlock** (each with a setting):
- The hunger row is hidden by default; hunger never changes there.
- The XP bar becomes a 2 gp meter on `bar_track` with the accent gradient, 3 gp above the hotbar.
  Hearts and the level number sit 3 gp above it.
- Hotbar slots get no rarity marks; the selected-slot frame is the only mark there.

### 9.11 HUD cards

**Anatomy:**
```text
Farming 42             61%      title (text_secondary) · most useful live value (text)
XP/h                  412k      label (text_secondary) · value (text), right-aligned
Session             1h 12m
▬▬▬▬▬▬▬▬▬▬▬────────────         2 gp meter, gradient, only for a known total
```

**Box:**
- `hud_background` (92 % by default, slider 80–100), `hud_border` 1 gp edge, `radius` 3.
- Padding 4 × 3. Lines are 9 tall with 2 gp gaps. There is a 3 gp gap above the meter.
- This example is **42 gp tall**, with a target width of 112. A one-line card is **15 gp tall**.
- There is no header bar, no rail, no shadow and no icon unless an icon replaces a word.

**Rows:**
- At most 4 rows. Further rows become one `+2 more` row in `text_secondary`. They expand in the
  editor, or while the HUD cursor (the HUD hover key) is over the card.
- The title row is optional. Cards whose rows name themselves (the clock, an events list, the
  Garden context card) have no title. A title row always carries a value.
- Every row says what its value is: `Next visitor 3m 05s`, not `Garden 3m 05s`.
- **Meters:** a card gets a meter only when its main value is progress toward a known total (skill
  level, slayer quest). A card with a meter drops any row that only restates what is left
  (`Next 1.84M`).

**Colour:**
- Labels and units are `text_secondary`; values are `text`. Never `text_muted` on the HUD.
- **Accent:** by default none. A player may highlight one value in `accent_text`, or use the
  meter. Never both, and never alongside an accent title.
- **Status:**
  - A value turns `warning` only when its state is unusual, e.g. a timer under 30 s, which also
    gets a `!`.
  - Losses are `danger` with a `−` sign; gains are `success` with a `+`.
  - The colour changes instantly and does not pulse.

**Content rules:**
- **Empty cards disappear. Zero stays zero.** Unknown data shows `–`; the editor shows why.
- **Island cards** show only on their island, and **event cards** only during their event.

**Layout:**
- The default layout covers under **15 % of the screen**.
- Cards stay out of the centre third, and clear of the hotbar, chat, boss bar and subtitle areas.
- General cards stack at the top left. Context cards go below the sidebar.
- Cards sit 8 gp (`hud_margin`) from the screen edge, with 4 gp (`hud_stack_gap`) between
  stacked cards.

**Modes** (global or per card):
- **Compact:** no title, one line (`Pests 2 · 38/h`).
- **Text only:** no background, game text shadow. The setting shows "Hard to read over snow"
  under it.
- A **hide-HUD key** hides all our cards at once. The vanilla F1 hides them too.

**Opacity below 80 % is not offered.** The old slider went 30–100. A saved value under 80 is
clamped to 80 on load, and a one-time notice says so.

### 9.12 Our settings screen (`/sbu settings`)

**Geometry at 480 × 270:**
- A centred **448 × 238 sheet** (`surface`, `radius_large`, `border` edge, padding 8).
- **Left:** an **88 gp sidebar** in `surface_raised`, flush with the sheet's left edge and full
  height (the sheet's corners clip it). It is part of the sheet, not an inset panel, which would
  be a card inside a card.
- **Right:** a **344 gp content column** (448 − 88 − 8 − 8).

**There is no title bar, no header and no footer.** Apart from the path line (under Feature
rows), all of the chrome is these four elements:

| Element | Where | Behaviour |
| --- | --- | --- |
| Search field | Top of the sidebar, 20 tall | Focused only when opened with `/sbu settings <query>` (pre-filled) or by Ctrl+F or `/`. It is never auto-focused on return. It searches all areas, shows each area's name above its results, and highlights matches in `accent_text` without resizing the text. With no results: "No matches" and a quiet "Clear" button. The `/` hint is plain `text_disabled` text, with no keycap box |
| Areas | Below the search, 18-tall items, at most 9 | The area name only, no icon (outline icons do not survive GUI scale 2; if icons return, they are 16 gp item sprites). `text_secondary` at rest; the selected area is `text` on `surface_selected` with the 2 gp accent bar, inset 4 gp top and bottom |
| Close | Top right of the sheet, 20 × 20 target, 7 gp `×` glyph in `text_muted` | Esc does the same. There is no Done, Save or Cancel |
| Description line | Bottom of the content column, 12 tall, `text_muted` | The focused or hovered row's one-line description (or its disabled reason). Help never appears as a tooltip |

**Content:**
- Groups with Section labels (`text_muted`, sentence case). Only a group of 5 or more rows gets a
  master toggle at the right of its label, so a short group never shows a toggle above toggles.
- Rows follow 6.2; every in-row control is row-tall (4.2). There is a 2 gp gap between rows,
  8 gp above each Section label, and 12 gp between the path line and the first Section label.
- The list scrolls by itself under the fixed sidebar. The list area is 182 gp tall
  (238 − 16 padding − 12 path line − 12 gap − 12 description − 4 gap). At 18 gp per row (16 + 2
  gap), that fits 10 plain rows.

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
- The preview is one stage sized to the card: the card at its real size over a softly blurred
  scene, top-aligned, with no header and no caption. Calm space below it stays empty.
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

**Opening:**
- The editor shows `editor_scrim` over the live world, with no blur.
- Cards show live values. Inactive cards show realistic preview values, labelled "Preview" in
  `text_muted` under the card.

**Top strip:**
- One compact strip, 20 tall, centred at the top, on `surface_raised`, `radius` 3. It hugs its
  content (about 246 gp at 640 wide): buttons have padding 6 and no minimum width.
- In order:
  - **Widgets**, a quiet button;
  - **Undo** and **Redo** as icon buttons (10 gp glyphs, 20 × 20 targets); a glyph is
    `text_disabled` when there is nothing to undo or redo;
  - the scope chip when editing a context layout (`Garden`), a neutral chip (`surface_sunken` +
    `text_secondary`). Editing a layout is normal, so it is never `warning`; `warning` is kept
    for overlap;
  - the coordinates (`512, 180`, `text_muted`), only while dragging, in a fixed-width slot so the
    strip never changes width;
  - a `?` icon button that opens the shortcut sheet (its help line names F1);
  - **Done**, the one primary button, flush at the right end.
- When a drag would cover the strip, the strip moves to the bottom edge before the drag starts,
  then stays put during the drag.

**Widget list.** **Widgets** opens a 120 gp list docked to the left edge, on `surface`. It has a
search field and a toggle per card, and you drag a card out to place it. It closes when placement
starts.

**Cards:**

| State | Look |
| --- | --- |
| Hover | 1 gp `text_secondary` outline at 50 % |
| Selected | 1 gp `focus_gap` + 1 gp `focus_ring` outline, four 4 × 4 handles in `focus_ring` with a 1 gp dark outline so they show over bright backdrops (16 × 16 hit targets). A name tag above in 1× `text` on `surface_raised` only when the card has no title row |
| Selection bar | After a drop (never while dragging): a 20 gp `surface_raised` strip 4 gp under the selected card (above it when there is no room) with scale `−` 100% `+`, a lock glyph and a hide glyph, each a 20 × 20 icon button. There is no inspector panel; card opacity stays a global setting in `/sbu settings` |
| Small card | When the handles would overlap, scale only through the selection bar |
| Locked | A lock glyph shows; the card is still selectable |
| Hidden | Shown only with **Show hidden**: 35 % alpha, with an opaque name label |

**Dragging:**
- The card follows the pointer exactly. There is no spring and no lag.
- The strip shows the coordinates.
- Snap guides are 1 gp flat `accent` segments at 60 % alpha, drawn only between the aligned
  objects (card edge to card edge, or card to screen edge). Only the screen centre line runs full
  length. They appear only while dragging, within 3 gp of a screen edge, a centre line or another
  card's edge.
- Overlap shows a `warning` tint over the intersecting area only.
- Alt bypasses snapping.

**Keys:**
- Ctrl+click adds to the selection.
- The arrow keys nudge 1 gp; Shift+arrow nudges 4.
- Escape cancels a drag, then deselects, then closes.
- One drag is one undo step. Ctrl+Z and Ctrl+Y undo and redo.
- Delete hides the selected card.
- F1 or the `?` button opens the shortcut sheet. There is no permanent legend.

**Done** returns to the previous screen with the placement saved.

---

## 10. What we remove

1. Every stone or grey bevelled button, slider, field and scrollbar (vanilla and ours), and the
   dirt or dark-list backgrounds.
2. Glass, translucent panels that need the world behind them, glow, drop shadows and top
   highlights.
3. Accent gradients everywhere except HUD meters, the XP bar and the boss bar fill.
   Specifically: none on sliders, toggles, buttons, tab underlines, selection bars or card rails.
4. Borders inside panels and header bars on cards. The only edges are the three in 4.3.
5. Text shadow on our surfaces.
6. Unicode small caps, synthetic tracking, scaled or tweened text, and number tweens.
7. Filler glass panes on menus the data repo confirms.
8. Vanilla's white hover square over items, full-square rarity backgrounds, rarity marks on the
   hotbar, and wells under the buttons of confirmed `buttons` menus.
9. Splash text and the Realms button (each with a setting).
10. Advancements, Statistics, LAN, Feedback, Bug report and Player reporting from the pause
    menu's first view. They move under **More**; none of them is deleted.
11. The `www.hypixel.net` line, lobby id, blank lines, red numbers and "SKYBLOCK" title on the
    scoreboard, the tab list's header and footer ads, and the hunger row on SkyBlock (each with a
    setting).
12. Save, Cancel, Done, title bars and footers in our settings, tooltips used as help there,
    automatic search focus on return, area icons, keycap boxes and font-glyph arrows; the HUD
    editor's inspector panel and full-screen snap lines.
13. Always-visible scrollbars and reserved scrollbar gutters.
14. HUD card rails, HUD bare-by-default, `text_muted` on the HUD, more than 4 rows by default,
    cards that show on every island, and HUD opacity below 80 %.
15. Colons, "Enable" prefixes, labels over 2 words (or 16 characters), and duplicated rarity
    (chips that repeat the lore).
16. Menu zoom, springs, pulses, idle animation, chat slide-in and first-open chest fades.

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
- **Must work on today's renderer.** Everything must work with plain fills and today's
  `RoundedRect`, with no shader. The only new Painter primitive this doc asks for is a horizontal
  gradient fill (strips of vertical `fillGradient`, or a rotated quad). Until it exists, gradient
  places use flat `accent`.
- **Test matrix:**
  - Sodium, Iris, ImmediatelyFast (HUD batching on and off), Mod Menu and FancyMenu;
  - Furfsky and Hypixel+ above our pack;
  - uniform font, long translations, GUI scales 2, 3 and 4, and 320 × 240.
- **Render budget:** our whole UI under 0.3 ms per frame. Draw lists are cached, and only animating
  elements rebuild.
- **Reference material.** No code is copied from other mods, and the Essential mod's source is
  never opened.

---

## 12. Reviewer checklist (the PR gate for any screen)

- The 6.1 click test passes, mouse and keyboard.
- The contrast test passes.
- Screenshots at GUI scale 2, 3 and 4, plus 320 × 240, are attached to the PR.
- Text is 1× or 2× only, on whole pixels, with no small caps.
- The accent covers under 5 % of a card and under 10 % of a screen. There is one title and at most
  one primary button.
- HUD cards have at most 4 rows, no `text_muted`, and no rail.
- Status always has a word, symbol or sign.
- No new borders, shadows, glow or gradients beyond sections 4.3 and 2.3.
- Nothing animates while idle, and no value tweens.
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

**2. Settings screen rebuild (Marc's bug).**
- The input contract (6.1) in the `core.ui` interactive layer, and the 9.12 layout.
- The click-every-control game test as its gate. *Effect: the screen Marc called tacky and broken
  is the first one he sees fixed.*

**3. HUD cards and HUD editor.**
- The 9.11 anatomy: 4×3 padding, no header, 4 rows, compact and text-only modes, the opacity
  floor, empty cards hidden.
- The 9.13 editor: top strip, snapping, handles.

**4. Built-in resource pack.**
- Built with `ResourceLoader.registerBuiltinPack` and switchable.
- It covers buttons, sliders, fields, tabs, scrollers, the tooltip background and frame, and the
  container and `generic_54` backgrounds.
- Add the text-colour hook. *Effect: every vanilla screen at once (options, inventory,
  containers), with little code.*

**5. Tooltips.**
- 2 gp rarity top edge, opaque box, our additions block with Shift.
- Slot anchoring, the server colour table, slot hover behind the item, rarity underlines and
  `slot_empty`.

**6. SkyBlock chest menus.**
- Data-repo filler entries for the 20 most-opened menus (SkyBlock Menu, Bazaar, AH, Storage,
  Pets, Wardrobe, Collections, Skills and so on).
- Hiding confirmed filler, navigation restyled in place, the title row, Ctrl+F search with `dim`,
  and the **Use pack menus** and **Show filler panes** switches.

**7. Title and pause layouts.** Built with `ScreenEvents.AFTER_INIT` and `Screens.getButtons`,
with the More expander, "vanilla layout" fallbacks, and the injected-button rule.

**8. Chat, tab list, scoreboard, boss bar, action bar and the vanilla status bars.** Through
`HudElementRegistry.replaceElement`, each switchable.

**9. Horizontal gradient primitive in the Painter.** Swap flat `accent` for the gradient on meters,
the XP bar and the boss bar.

**10. Compatibility pass (section 11 matrix) and the benchmark screenshot.**
- The benchmark is a busy SkyBlock chest with a long item tooltip open, four HUD cards and a
  bright world behind them.
- If that still looks clean and unmistakably ours, the overhaul is done.

The SDF shader is **not** on this list. Nothing in this language needs it.

---

## 14. Decisions this supersedes (once Marc approves)

| Today (design-system.md, decisions.md, `Themes.MODERN`) | New |
| --- | --- |
| Accent blue `#69ADFF` (choices `bright` `#69ADFF`, `soft` `#7AA2F7`, `deep` `#4C8DFF`); accent used for titles and meters | One indigo-violet accent `#7C74FF` (choices `indigo` / `blue` `#6E8BFF` / `violet` `#9472FF`). The accent is for shapes only; titles use `accent_text` `#B7B4FF`; meters use the `#5B8CFF` → `#A66BFF` gradient |
| Navy surfaces `#0D1524` / `#17243A` / `#1F3150`, border `#30435E` | Indigo steps `#0B0C1D` / `#111328` / `#1A1D3A` / `#23274C` / `#2D325E`, edge `#2A2E55` only on floating sheets |
| Card opacity 30–100 %, default 85 % (`hud_background` `0xD90B1322`), `hud_border` 25 % | 80–100 %, default 92 % (`0xEB111328`), `hud_border` `#343A68` opaque, plus a separate Text only mode |
| `hud_padding` 5, cards with a header (12 px icon + accent title + chip) | 4 × 3 padding, no header bar; an optional plain title in `text_secondary`; at most 4 rows |
| Radius 2 / 4 / 6 | 2 / 3 / 5 |
| Motion 100 / 180 / 240 ms; a widget fades in and rises 4 px, sinks 2 px when leaving, glides 240 ms; the editor fades in | 80 / 120 / 160 ms, exit 80. No rise or sink, a 2 gp move only on screen open, no number tweens, chests instant. Reduce motion = every duration 0 |
| Shadow `0x50000000` on popovers and bars | No shadow anywhere (`0x00000000`) |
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
| Card invisible over a dark cave | `hud_border` edge, 1.7 : 1 against a cave (2.5) |
| 2 gp boss bar | Native 5 gp height kept (9.10) |
| Bare mode undoing readability | Text only is a labelled opt-in with a warning (9.11) |
| Three-column settings don't fit; header and footer chrome | 448 × 238 sheet, 88 + 344 columns, no header or footer, preview only at ≥ 640 (9.12) |
| Relocated nav icons = invisible targets and mixin conflicts | Navigation stays in its real slot, restyled in place (9.5) |
| Blank-name filler rule unsafe | Data repo confirmation only (9.5) |
| Meridian's filler kept, clutter kept | Filler hidden on confirmed menus; splash, Realms, ads and scoreboard clutter hidden by setting (9, 10) |
| Two accent hues (location vs action) | One accent (2.3) |
| `control_edge` outlines, reserved scroll gutter | Neither (6.2, 10) |
| Gradients on tiny elements look stepped | Gradient only on long runs (2.3) |
| Scale-in and number tweens shimmer bitmap text | No scaling, no tweens (7) |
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

---

## 17. Changelog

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
