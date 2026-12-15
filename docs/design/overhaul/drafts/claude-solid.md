# Design language draft: "Solid and quiet"

Draft by Claude for the visual overhaul (Marc, 2026-12-15: "really clean, minimalistic menus",
"less is more", one purple-blue theme, futuristic). One of several competing drafts; nothing here
is decided. Sources: the eight research notes in [docs/research/ui-overhaul/](../../../research/ui-overhaul/).
Contrast ratios below were computed with the WCAG 2.2 formula from the hex values in this file.

**The angle in one paragraph.** Futuristic through restraint, not effects. Deep indigo surfaces
that are near-opaque, so every screen reads the same over a bright sky, a cave or a lava lake. No
blur, no glass, no glow, almost no borders. Areas are separated by lightness steps and by space.
One blue-violet accent, used only for "this is selected / on / focused" and for one title per
screen. Hierarchy comes from spacing and three text tones, not from boxes. The result should look
like a well-made desktop app (Linear, Raycast) that happens to live inside Minecraft.

---

## 1. Principles (six)

1. **Solid surfaces.** Panels are opaque or nearly so (92-100 %). We never depend on what is behind
   a panel to make it readable, so we never need blur. Contrast is designed once and holds
   everywhere.
2. **Lightness, not lines.** Five surface steps from sunken to selected do the work that borders,
   bevels and shadows do in other mods. A 1 px hairline is allowed only where two equal surfaces
   touch and lightness cannot separate them (scroll edges, list dividers in dense tables).
3. **One accent, one meaning.** Blue-violet `#7C7CFF` means "selected, on, focused or active".
   Nothing decorative is accent-coloured except one title per screen. If more than about 8 % of a
   screen is accent, something is wrong.
4. **Space before boxes.** Group with gaps (8, 12, 16 px) before reaching for a card. A card inside
   a card is never allowed. Most screens have exactly two surfaces: the screen and one panel.
5. **Say it once, say it short.** Labels of at most two words, no colons, no "Enable X" (the toggle
   already says enable). One line of description per setting, shown only for the focused row.
6. **Calm in motion.** Things move only when their state changes, quickly (80-180 ms), ease-out,
   and never loop. Reduce motion turns every move into an 80 ms fade or nothing.

---

## 2. Palette

### 2.1 Surfaces (indigo, hue about 235-240)

| Token | Hex (ARGB) | Use |
| --- | --- | --- |
| `surface_sunken` *(new)* | `#0B0C1C` (`0xFF0B0C1C`) | Wells: slots, text fields, meter tracks, the HUD editor canvas outline |
| `surface` | `#101127` (`0xFF101127`) | Screen panels, settings screen, menu cards |
| `surface_raised` | `#171A35` (`0xFF171A35`) | Rows that are interactive, sidebar, chips, tooltips, popovers |
| `surface_hover` | `#1F2245` (`0xFF1F2245`) | Anything under the pointer |
| `surface_selected` *(new)* | `#282C57` (`0xFF282C57`) | Selected row, pressed button, active tab |
| `border` | `#232648` (`0xFF232648`) | The rare hairline (see principle 2). Never a frame around a panel |
| `scrim` | `#07081A` at 78 % (`0xC707081A`) | Behind every screen we draw, instead of blur |
| `shadow` | `0x00000000` | Off. Elevation is lightness (section 5). Kept as a token so a later theme can turn it on |

`surface_selected` is deliberately a step of the same indigo, not an accent fill: a selected row
gets `surface_selected` plus a 2 px accent bar on its left edge, never a coloured background.

### 2.2 Text

| Token | Hex | On `surface` | On `surface_hover` | Use |
| --- | --- | --- | --- | --- |
| `text` | `#ECEDFF` | 16.0 : 1 | 13.2 : 1 | Values, names, primary content |
| `text_secondary` | `#B0B4DC` | 9.2 : 1 | 7.6 : 1 | Labels, row titles when not focused |
| `text_muted` | `#8489BE` | 5.6 : 1 | 4.6 : 1 | Units, hints, section labels, disabled. Never on HUD cards over the world |
| `text_on_accent` | `#0A0A1C` | 5.8 : 1 on `accent` | | The one filled primary button. White on the accent is only 3.4 : 1, so never white |

### 2.3 Accent

| Token | Hex | Use |
| --- | --- | --- |
| `accent` | `#7C7CFF` | Shapes only: toggle-on track, selection bar, slider fill, focus underline, the primary button fill. 5.5 : 1 on `surface` |
| `accent_text` *(new)* | `#B4B6FF` | Accent-coloured text (screen title, active tab label, link). 9.8 : 1 on `surface` |
| `accent_soft` | `#24265A` | Chip fill for "on" chips, the matched-text highlight in search |
| `focus_ring` | `#CDD0FF` | Keyboard focus outline (1 px) and HUD editor selection. 12.4 : 1. Distinct from the accent so focus is never confused with "on" |
| `accent_start` / `accent_end` *(new)* | `#6E8BFF` / `#9070FF` | The only gradient, horizontal, used in exactly two places: meter fills on HUD cards and the 2 px line under the title-screen wordmark. Everything else uses flat `accent` |
| `glow` *(new)* | `0x00000000` | Off in this theme. A token so a louder theme can add one; "solid and quiet" has none |

### 2.4 Status (tuned to sit next to violet)

| Token | Hex | `_soft` (chip fill) | Contrast on `surface` |
| --- | --- | --- | --- |
| `success` | `#4FD6A8` | `#14302E` | 10.2 : 1 |
| `warning` | `#FFC870` | `#3A2F22` | 12.2 : 1 |
| `danger` | `#FF6B8B` | `#3D1B2C` | 6.8 : 1 |
| `info` *(new)* | `#6CCBFF` | `#162E45` | 10.3 : 1 |

Status colour appears as text, a 4 px dot or a meter fill. Never as a panel or button background
(the `_soft` fills are for chips only, which are small).

### 2.5 HUD

| Token | Value | Notes |
| --- | --- | --- |
| `hud_background` | `#0D0E20` at 92 % (`0xEB0D0E20`) | Near-opaque. Over bright sky `text` stays above 13 : 1 and `text_secondary` above 7 : 1 |
| `hud_border` | `0x00000000` | No outline. A card is a flat tile |
| `bar_track` | `#1C1F3D` | Empty part of a meter, one step above the card |

### 2.6 Rarity (harmonised, ours only)

Same hues as Hypixel, lifted so every one passes 4.5 : 1 on every surface we draw. Used for item
names in our tooltips, the 2 px rarity mark in slots, and lists. Chat keeps vanilla colours unless
the player turns on "Harmonise chat colours".

| Rarity (code) | Vanilla | Ours | On `surface` |
| --- | --- | --- | --- |
| Common `§f` | `#FFFFFF` | `#E8EAF6` | 15.3 |
| Uncommon `§a` | `#55FF55` | `#5EE08A` | 10.9 |
| Rare `§9` | `#5555FF` (3.6) | `#6E94FF` | 6.5 |
| Epic `§5` | `#AA00AA` (2.9) | `#B57BFF` | 6.4 |
| Legendary `§6` | `#FFAA00` | `#FFB547` | 10.4 |
| Mythic `§d` | `#FF55FF` | `#FF73D9` | 7.6 |
| Divine `§b` | `#55FFFF` | `#5EE3FF` | 12.1 |
| Special `§c` | `#FF5555` | `#FF7A8A` | 7.3 |
| Ultimate, Admin `§4` | `#AA0000` (2.4) | `#F2566C` | 5.6 |

New tokens `rarity_common` ... `rarity_ultimate` hold these. Epic sits near the accent's violet end,
so the accent never colours item text.

### 2.7 Complete `modern` token list (replacement for Themes.java)

```java
.color("text",              0xFFECEDFF)
.color("text_secondary",    0xFFB0B4DC)
.color("text_muted",        0xFF8489BE)
.color("text_on_accent",    0xFF0A0A1C)
.color("accent",            0xFF7C7CFF)
.color("accent_soft",       0xFF24265A)
.color("accent_text",       0xFFB4B6FF)   // new
.color("accent_start",      0xFF6E8BFF)   // new
.color("accent_end",        0xFF9070FF)   // new
.color("glow",              0x00000000)   // new
.color("success",           0xFF4FD6A8)
.color("success_soft",      0xFF14302E)
.color("warning",           0xFFFFC870)
.color("warning_soft",      0xFF3A2F22)
.color("danger",            0xFFFF6B8B)
.color("danger_soft",       0xFF3D1B2C)
.color("info",              0xFF6CCBFF)   // new
.color("info_soft",         0xFF162E45)   // new
.color("surface_sunken",    0xFF0B0C1C)   // new
.color("surface",           0xFF101127)
.color("surface_raised",    0xFF171A35)
.color("surface_hover",     0xFF1F2245)
.color("surface_selected",  0xFF282C57)   // new
.color("border",            0xFF232648)
.color("focus_ring",        0xFFCDD0FF)
.color("scrim",             0xC707081A)
.color("shadow",            0x00000000)
.color("hud_background",    0xEB0D0E20)
.color("hud_border",        0x00000000)
.color("bar_track",         0xFF1C1F3D)
// rarity_common .. rarity_ultimate: section 2.6
.number("radius",           3)
.number("radius_small",     2)
.number("radius_large",     4)
.number("spacing",          4)
.number("gap_s",            4)    // new
.number("gap_m",            8)    // new
.number("gap_l",            12)   // new
.number("gap_xl",           16)   // new
.number("pad_control",      6)    // new
.number("pad_panel",        12)   // new
.number("row_height",       16)   // new
.number("control_height",   20)   // new
.number("border_width",     1)
.number("hud_padding",      4)
.number("surface_text_shadow", 0)
.number("duration_fast",    80)
.number("duration",         140)
.number("duration_slow",    180)
.number("duration_exit",    100)  // new
```

A unit test in `core` checks every theme: `text` >= 7 : 1, `text_secondary` >= 7 : 1 on
surface/raised, `text_muted` >= 4.5 : 1 on surface, raised and hover, `accent_text` >= 4.5 : 1
everywhere, every rarity >= 4.5 : 1 on surface and raised.

---

## 3. Type

Minecraft's bitmap font only. Never replace `minecraft:default`. Text scale is 1x or 2x, nothing
else (1.5x blurs at odd GUI scales). Text and icons snap to whole screen pixels. Text shadow is
off on our surfaces; it stays on only for bare text drawn straight over the world.

| Role | Scale | Colour | Rules |
| --- | --- | --- | --- |
| Display | 2x | `text` | Title screen wordmark, empty-state numbers. One per screen at most |
| Title | 1x | `accent_text` | Screen or panel title. One per screen |
| Body | 1x | `text` | Values, item names, row content when focused |
| Label | 1x | `text_secondary` | Row titles, field labels |
| Section | 1x small caps (ᴄᴏᴍʙᴀᴛ), +1 px tracking | `text_muted` | Group headers in lists and sidebars. Stored as normal text; drawn as small caps |
| Hint | 1x | `text_muted` | Units, key hints, the single description line |
| Numeric | 1x, right-aligned | `text` | Digits are 6 px wide in the font, so columns align. Units follow in `text_muted` |

Line height 9 px for 1x text in lists, 10 px in paragraphs. One number formatter everywhere: at
most three significant digits plus k/M/B (`1.24M`), durations as `3m 05s`, the full value in the
tooltip.

---

## 4. Spacing, sizes, radius

4 px grid, with 2 px allowed only inside controls.

- **Gaps:** 4 (inside a group), 8 (between rows of different kinds), 12 (between groups), 16
  (between panel and screen edge, between columns).
- **Padding:** controls 6 px horizontal; panels 12 px; HUD cards 4 px horizontal, 3 px vertical.
- **Heights:** list row 16, control 20, tab 20, sidebar item 18, title bar 24. Every click target
  is at least 16 px tall and the whole row is the target.
- **Widths:** settings content column at most 320 px; sidebar 96 px; tooltips at most 200 px.
- **Radius:** `radius_small` 2 (chips, meters, slots, scrollbar), `radius` 3 (controls, rows,
  HUD cards), `radius_large` 4 (screen panels, tooltips). Smaller than today: soft corners read
  as "built", big round corners read as "toy".
- **Design target:** 480 x 270 GUI px (1080p at GUI scale 4). Every screen must fit there without
  scrolling its chrome. Screenshots at GUI scale 2, 3 and 4 for every PR that touches a screen.

---

## 5. Elevation

No shadows, no blur. Elevation is the surface step:

| Level | Surface | Example |
| --- | --- | --- |
| -1 | `surface_sunken` | Slot, text field, meter track |
| 0 | `scrim` over the world | Behind any screen |
| 1 | `surface` | The screen panel |
| 2 | `surface_raised` | Sidebar, interactive row, tooltip, dropdown |
| 3 | `surface_hover` / `surface_selected` | State of a level-2 element |

A popover (dropdown, colour picker) is `surface_raised` over a panel that is dimmed with a second
`scrim` at 40 %, so it lifts by contrast, not by a shadow.

---

## 6. Components

All built from `api.ui.Ui`; vanilla widgets are re-skinned with the same values (section 8).

**Button.** 20 px tall, padding 6, `radius` 3. Default: `surface_raised` fill, `text_secondary`
label; hover `surface_hover` and label `text`; pressed `surface_selected`. Primary (one per screen
at most, e.g. "Done"): `accent` fill, `text_on_accent` label, hover lightens the fill by one step
(`#8C8CFF`). Disabled: no fill, `text_muted`. No border, no bevel, no icon unless the label is gone.

**Toggle.** 16 x 8 track, `radius_small`. Off: track `surface_sunken`, knob `text_muted`. On:
track `accent`, knob `text`. The knob slides in 80 ms. The whole row toggles; the switch sits at
the right edge.

**Slider.** 2 px track in `surface_sunken`, filled part `accent`, 6 x 10 knob in `text`. The value
is shown as text right of the slider in `text`, unit in `text_muted`. Arrow keys step, Shift steps
by ten.

**Choice (segmented).** Up to four options in one 20 px bar on `surface_sunken`. The chosen one is
a `surface_selected` pill with `text`; others `text_muted`. More than four options become a
dropdown (`surface_raised` list, check mark in `accent` on the chosen one).

**Text field.** 20 px, `surface_sunken`, no border. Focused: a 1 px `accent` underline across the
bottom, caret `text`. Placeholder in `text_muted`. A search field has a 7 px magnifier glyph in
`text_muted` and a clear "×" when not empty.

**Tab bar.** Labels in `text_muted` at 1x, 12 px apart, no boxes. The active tab: label `text` and
a 2 px `accent` line under it, which slides to the new tab in 140 ms. Hover brings a label to
`text_secondary`.

**List row.** 16 px, full width, `radius` 3. Rest: transparent on `surface` (rows are not boxes).
Hover: `surface_hover`. Selected: `surface_selected` plus a 2 px `accent` bar on the left edge.
Label left in `text_secondary` (`text` when hovered or focused), control or value right. A row that
differs from its default shows a small "↺" in `text_muted` before the control; nothing else.

**Card.** `surface` (screens) or `hud_background` (HUD), `radius` 3, padding 12 (screens) or 4x3
(HUD). No border, no header bar: the title is just the first line in `accent_text` (screens) or
`text_secondary` (HUD). Never nested.

**Chip.** 10 px tall, padding 3, `radius_small`, 1x text. Neutral: `surface_raised` + `text_secondary`.
Status: `<status>_soft` + `<status>`. "NEW": `accent_soft` + `accent_text`. At most one chip per
row.

**Tooltip.** `surface_raised` at 97 %, `radius_large`, padding 6, max width 200, no frame. The
item name in its harmonised rarity colour; the rarity itself becomes a chip on the name line
(`LEGENDARY` in small caps, rarity colour text on `surface_selected`). Lore lines keep Hypixel's
text and colours (harmonised), with 2 px extra space between lore blocks that Hypixel separates
with an empty line. No coloured border; a 2 px rarity bar on the left edge carries the colour.

**Slot.** 18 x 18, `surface_sunken`, `radius_small`, no bevel. Hover: `surface_hover` fill behind
the item. Rarity: a 2 px bar along the bottom edge in the rarity colour at 80 %. Search mismatch:
the item draws at 35 % alpha. One slot text at most (bottom-right, 1x, `text`).

**Scrollbar.** 2 px wide, `radius_small`, `text_muted` at 40 %, no track. It appears while scrolling
or when the pointer is over the list, and fades out 600 ms later. Grows to 4 px when hovered.

**Key cap** (HUD editor, key hints). `surface_raised`, `radius_small`, 1x `text_secondary`. A
conflicting key turns its text `danger`.

---

## 7. Motion

| Token | ms | Easing | For |
| --- | --- | --- | --- |
| `duration_fast` | 80 | ease-out | Press, toggle knob, hover colour |
| `duration` | 140 | ease-out | Tab underline, row expand, panel cross-fade |
| `duration_slow` | 180 | ease-out | Screen open: scrim fades in, panel fades in and moves up 4 px |
| `duration_exit` | 100 | ease-in | Screen close, popover close |

Rules: input is never delayed by an animation (a click during an open animation lands). Numbers on
HUD cards tween over 140 ms when they change by less than 2x; larger jumps snap. A HUD value that
crosses a threshold flashes its colour once (180 ms), never pulses. SkyBlock chest menus animate
only on the first open; page changes swap instantly. Nothing animates while idle. Reduce motion:
no movement, fades of 80 ms at most; it defaults to on when the vanilla blur slider is 0 and
"Reduce motion" in accessibility options is set.

---

## 8. Areas

### 8.1 Title screen

- World panorama stays (it is the one moment of spectacle), under the `scrim` at 60 %.
- Centre-left column, not centre: the wordmark "MINECRAFT" in vanilla's logo is replaced by a
  quiet 2x "Minecraft" in `text` with the 2 px gradient line under it, and "Skyblock Ultimate"
  in 1x `text_muted` below. Option "Vanilla logo" brings the original back.
- Four buttons, 160 x 20, 4 px apart: **Play**, **Hypixel** (direct connect, primary), **Options**,
  **Quit**. "Singleplayer" and "Multiplayer" fold into **Play** (opens a two-tab screen).
- Removed by default (each has a setting): Realms, splash text, accessibility and language icon
  buttons (moved into Options), copyright line (moved to a 1x `text_muted` line bottom-right,
  since Mojang's legal text must stay reachable: it stays visible, just small), version line.
- "Vanilla layout" option keeps every other mod's added buttons visible: any button we do not
  recognise is kept and placed after ours in the same style.

### 8.2 Pause menu

- No panorama; the world stays visible under the `scrim` at 78 % (no blur pass at all).
- One column of 160 x 20 buttons, left-aligned at x = 24: **Resume** (primary), **Options**,
  **Mod settings**, **Disconnect**. A 1x `text_muted` line above: server and island ("Hypixel ·
  Garden").
- Removed: Advancements, Statistics (on Hypixel they show nothing useful; each comes back with a
  setting), Open to LAN, Give Feedback, Report Bugs, Player Reporting (moved into Options >
  Online, never fully hidden, because reporting must stay available).

### 8.3 Options (vanilla options screens)

- Re-skinned, not rebuilt: vanilla widgets keep their positions and logic so other mods' entries
  keep working. Buttons, sliders, cycle buttons and edit boxes get the section 6 look through the
  built-in resource pack (nine-slice sprites) plus the platform hook for text colour.
- The dirt/grey list background becomes `surface`; the list's header/footer separators become one
  `border` hairline each.
- Screen titles in `accent_text`, 1x, left-aligned at the list's edge instead of centred.

### 8.4 Inventory and vanilla containers

- `generic_54`, inventory, crafting, furnace backgrounds: one `surface` panel, `radius_large`,
  slots as section 6 wells. The player model area in the inventory is a `surface_sunken` well.
- Recipe book button: icon only, `text_muted`, top-right of the panel.
- Labels ("Inventory", the container name) in 1x `text_muted` small caps, except the container
  title in `accent_text`.

### 8.5 SkyBlock chest menus

- Same container look as 8.4. Slot positions and clicks are untouched; we only draw.
- **Filler glass panes disappear**: the slot draws nothing (no well, no item), so a menu becomes a
  panel holding only real buttons. Which slots are filler comes from the data repo per menu type,
  with a fallback rule (black/grey stained glass pane with an empty name).
- Navigation items (Close barrier, Go Back arrow, page arrows) draw as small 1x icon buttons in
  the panel's title row instead of in the grid; the real slot stays where it is and receives the
  click (we draw the icon over the title row and map hover/click to the real slot 1:1). Optional
  per menu; default on for Close and Go Back.
- The player inventory is a second, quieter panel: `surface` at 92 % and no title.
- Rarity bars on slots (section 6). Slot text from features (prices, levels) obeys "one text per
  slot".
- Search (Ctrl+F): a text field slides into the title row; non-matching items drop to 35 %.
- Setting "Use resource pack GUI" turns all of this off for players with Furfsky, Hypixel+ or
  Dark UI packs.
- Full replacement screens only for storage, wardrobe and AH/BZ search, each with an "original
  menu" toggle and no automated clicks or paging.

### 8.6 Tooltips

Section 6 tooltip for every item tooltip, vanilla and SkyBlock. Sprites `tooltip/background` and
`tooltip/frame` in the built-in pack become the flat `surface_raised` box with no frame; a small
platform hook adds the 2 px rarity edge. Compare-to-equipped and price lines added by our features
sit at the bottom under a 6 px gap, values right-aligned.

### 8.7 Chat

- No background box per line. One `surface` panel at 70 % appears behind the chat only while the
  chat is open; closed chat is bare text with shadow (it is over the world).
- New lines fade in over 140 ms (off with reduce motion).
- Chat input: the section 6 text field, full width, 20 px.
- Timestamps optional, `text_muted`. Chat colours stay vanilla unless "Harmonise chat colours".

### 8.8 Tab list and scoreboard

- **Tab list:** one `surface` card at 92 %, `radius_large`, centred at the top. Hypixel's columns
  become our readers' widgets (Profile, Skills, Stats...) as sections with small-caps headers,
  rows with label left and value right. Player heads 8 px. Footer/header ads removed by default.
- **Scoreboard (sidebar):** a HUD card (8.10) titled with the island name in `text_secondary`.
  Removed: the "www.hypixel.net" line, the date line (our SkyBlock clock card covers it), blank
  spacer lines, red score numbers. Each removal is a setting.
- **Boss bar and action bar:** boss bar becomes a 2 px meter in its status colour with the name
  above in 1x `text`; the action bar values (health, mana, defence) can be split into HUD cards,
  and the action bar line hidden.

### 8.9 Our settings screen (`/sbu settings`)

- Fits 480 x 270. Layout: 96 px sidebar on `surface_raised`, content on `surface`. No title bar:
  the sidebar's top is the search field (focused on open; `/sbu settings <query>` pre-fills it).
- Sidebar: areas as 18 px rows with a 9 px outline icon and one-word label (`text_secondary`;
  selected `text` on `surface_selected` with the accent bar). At most nine areas.
- Content: groups with small-caps headers; each group header carries its master toggle at the
  right. Rows per section 6. The focused or hovered row's one-line description appears in a
  single fixed 12 px line at the bottom of the content area (`text_muted`), not as a tooltip.
- Widget settings show a live preview of the HUD card at the top of their group.
- Changes apply live. No Save or Cancel. A chip "3 changes · Undo" appears bottom-right for 4 s
  after a change.
- Keyboard: Tab / Shift+Tab between sidebar, list and search; arrows move; Enter or Space
  activates; Esc clears search, then closes. Mouse and keys share one focus model (the fix for
  "clicking doesn't work"); a client game test clicks the centre of every control and checks it
  reacts.

### 8.10 HUD cards

- `hud_background`, `radius` 3, padding 4 x 3, no border, no header bar.
- First line: the card's name in 1x `text_secondary` small caps, or no name at all when the value
  speaks for itself (a clock).
- Rows: label left in `text_secondary`, value right in `text`. No `text_muted` on cards (too faint
  over bright sky). Default three rows, four at most; the rest live in an expanded mode.
- One accent per card at most: either one value in `accent_text` or a meter in the gradient.
  Status colour only when the state is unusual (a timer under 30 s turns `warning`).
- Default layout covers under 15 % of a 480 x 270 screen and keeps out of the centre third.
- Compact mode (value only, no labels) and a hide-HUD key.

### 8.11 HUD editor

- The world stays visible under the `scrim` at 40 %. No grid until dragging; while dragging,
  snap guides appear as 1 px `accent` lines at 60 %.
- Selected widget: 1 px `focus_ring` outline and four 4 x 4 corner handles in `focus_ring`.
  Hovered widget: 1 px `text_muted` outline at 50 %.
- A 120 px side panel on `surface` (right edge, collapsible) lists widgets with toggles, and the
  selected widget's settings below. Key hints run along the bottom in key caps:
  `Arrows move`, `Shift fine`, `Ctrl+Z undo`, `Del hide`, `Esc done`.
- Multi-select, scale handles, undo/redo, arrow-key nudge, per-island layouts (as in the existing
  editor model).

---

## 9. What we remove (less is more)

1. Every stone/grey bevelled button, slider and text field in vanilla and our screens.
2. Blur behind our screens (replaced by an opaque scrim). The vanilla blur slider still works
   for screens we do not style.
3. Borders around panels, cards and HUD widgets; header bars on cards.
4. Drop shadows and glows of any kind.
5. Text shadow on any text that sits on our surfaces.
6. Gradients, except the one accent gradient on meters and the title-screen line.
7. Filler glass panes in SkyBlock menus.
8. Splash text, Realms button, version and copyright clutter on the title screen (legal line
   kept, smaller).
9. Open to LAN, Advancements, Statistics, Feedback, Bug report from the pause menu (moved, not
   deleted; reporting stays reachable in Options).
10. The "www.hypixel.net" line, date line, blank lines and red numbers from the sidebar; ads in
    the tab list header/footer.
11. Save and Cancel buttons in our settings; tooltips on settings (one fixed description line
    instead).
12. Colons, "Enable" prefixes and labels over two words.
13. Per-line chat backgrounds while chat is closed.
14. Coloured squares behind slots (rarity becomes a 2 px bar).
15. Any animation that loops or plays while idle.

---

## 10. Build order (suggested)

1. Tokens in `Themes.java` + contrast test (section 2.7). Everything else reads tokens.
2. Our own screens: settings screen (with the focus model fix), HUD cards, HUD editor.
3. Built-in resource pack (`ResourceLoader.registerBuiltinPack`, switchable): buttons, sliders,
   fields, tabs, scrollbars, tooltip, container backgrounds.
4. Platform hooks (`ScreenEvents.AFTER_INIT`, `Screens.getButtons`): title and pause screen
   layouts, with "vanilla layout" fallbacks; `/sbu status` lists active restyles.
5. Chest-menu restyle (filler removal, nav icons, rarity bars), then chat, tab list, scoreboard
   through `HudElementRegistry.replaceElement`.
6. Compatibility pass: Sodium, ImmediatelyFast (batching on/off), Iris, Mod Menu, FancyMenu,
   Furfsky and Hypixel+ above our pack; screenshots at GUI scale 2, 3, 4.

## 11. Open points

- The title-screen "Hypixel" button connects to `mc.hypixel.net`: a convenience, not automation,
  but Marc should approve it as a default.
- Hiding Advancements/Statistics by default is a judgement call; easy to flip.
- Without blur, the pause menu loses some "depth"; the bet is that a solid scrim looks more
  premium than a muddy blur. Compare both in screenshots before deciding.
- Small-caps section headers rely on the font's 25 small-cap letters; check the missing one
  (the doc in typography-density.md lists which) and fall back to normal caps for that letter.
