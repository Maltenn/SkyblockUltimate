# Design language draft: "Glass and light"

Draft by Claude, 2026-12-15, for the visual overhaul (Marc: "really clean, minimalistic menus",
one purple-blue theme, futuristic, less is more). Not decided; one of several drafts to compare.
Built on the research in [docs/research/ui-overhaul/](../../../research/ui-overhaul/), mainly
palette.md (colours and contrast), typography-density.md (font facts, sizes), motion-effects.md
(what the 26.4 renderer can do) and vanilla-screens.md (how to reach each screen).

**The idea in one line:** every surface is a pane of dark, violet-tinted glass over a blurred
world; edges are drawn with light (one hairline and a faint top highlight), never with paint; the
blue-to-violet gradient appears only where something is selected, on, or in focus.

**What "glass" means in a block game, honestly:** Minecraft 26.4 can blur once per frame
(`blurBeforeThisStratum`, six full-screen passes), and never behind HUD widgets without paying that
cost every frame. So there are two kinds of glass:

- **Clear glass** (menus, screens): see-through panes over vanilla's blur plus a violet tint.
- **Smoked glass** (HUD, chat, tab list, anything drawn during play): no blur, so the pane is
  near-opaque (86 %) and reads the same over snow, sky and caves. It keeps the hairline and top
  light, so it still looks like the same material.

When the player's blur slider is 0, clear glass falls back to smoked glass automatically.

---

## 1. Principles (six)

1. **Content is the light.** Text, numbers and items are the brightest things on screen. Surfaces
   are dark and quiet; nothing decorative is brighter than the data.
2. **Edges are light, not lines.** A pane is a fill, one 1 px hairline at low alpha and a 1 px
   top highlight. No thick borders, no outlines around rows, no boxes inside boxes.
3. **One accent, earned.** The gradient marks exactly one thing per region: the selected tab,
   the toggle that is on, the focused field, the active value. Under 10 % of any screen.
4. **Less on screen.** If an element has no data and no action, it goes. Labels are at most two
   words. Help is one line, or nothing. Default HUD covers under 15 % of the screen.
5. **Same glass everywhere.** Title screen, chest menu, tooltip and HUD card are the same material
   with the same radii, so the game feels like one product. Unstyled screens fall back to vanilla,
   never to something half-styled.
6. **Motion explains, then stops.** Things fade and settle in when they appear and when state
   changes; nothing loops or moves while idle; input is never delayed by an animation.

---

## 2. Palette

All values ARGB. Base is palette A "Nebula" from palette.md, retuned for glass (alphas below are
what is drawn; contrast figures are against the opaque colour over a dark blurred world and were
computed in palette.md for the opaque values).

### 2.1 Existing tokens in `Themes.MODERN` (new values)

| Token | Value | Use |
| --- | --- | --- |
| `text` | `0xFFECEEFF` | Values, titles, primary labels (15.9:1) |
| `text_secondary` | `0xFFB4B9DE` | Labels, descriptions (9.5:1) |
| `text_muted` | `0xFF8A92C4` | Hints, units, disabled. Never on in-world HUD (6.1:1, drops over sky) |
| `text_on_accent` | `0xFF0B0A1A` | Text on a gradient fill (never white: 3.9:1) |
| `accent` | `0xFF7C6BFF` | Solid accent for shapes (middle of the gradient). Not for text |
| `accent_soft` | `0xFF262350` | Selected-row fill, chip fill |
| `success` | `0xFF4FD6A8` | Mint. Dots, bars, short words only |
| `success_soft` | `0xFF15302E` | |
| `warning` | `0xFFFFC870` | Amber |
| `warning_soft` | `0xFF332A1F` | |
| `danger` | `0xFFFF6B8B` | Rose |
| `danger_soft` | `0xFF35192A` | |
| `surface` | `0xB8111327` | Clear-glass panel (72 % alpha over the tinted blur) |
| `surface_raised` | `0xC8181B33` | Pane on a pane: popovers, the detail column, dropdowns |
| `surface_hover` | `0xD0212544` | Hovered row or button |
| `border` | `0x33B4B9FF` | The hairline: 1 px, 20 % of a lavender white |
| `focus_ring` | `0xFFC8D0FF` | Keyboard focus and HUD editor selection (12:1) |
| `scrim` | `0x7A0A0B1C` | Violet-black tint over the blurred world (48 %) |
| `shadow` | `0x47000000` | Soft shadow under floating panes only (28 %) |
| `hud_background` | `0xDB0E1022` | Smoked glass for HUD cards (86 %) |
| `hud_border` | `0x29B4B9FF` | HUD hairline (16 %) |
| `bar_track` | `0x40B4B9FF` | Empty part of meters, slider tracks (25 %) |

### 2.2 New tokens

| Token | Value | Use |
| --- | --- | --- |
| `accent_start` | `0xFF5B8CFF` | Gradient start (blue), left or top |
| `accent_mid` | `0xFF7C6BFF` | Gradient middle (indigo-violet); same as `accent` |
| `accent_end` | `0xFFA66BFF` | Gradient end (violet), right or bottom |
| `accent_text` | `0xFFA9B4FF` | Accent-coloured text: titles, links, the active tab label (>= 7.5:1) |
| `info` | `0xFF6CCBFF` | Sky. Neutral news, "new" |
| `info_soft` | `0xFF16283F` | |
| `highlight` | `0x1AFFFFFF` | 1 px top inner edge of every pane: the "light" in glass (10 %) |
| `glow` | `0x598B7CFF` | Focus/selection halo, max 6 px, falls off to 0 (35 %) |
| `scrim_strong` | `0xA00A0B1C` | Behind modal dialogs (63 %) |
| `slot` | `0x590A0B1C` | Inset slot well (35 %), no border |
| `slot_hover` | `0x33A9B4FF` | Slot under the cursor (20 %, replaces vanilla's white square) |
| `dim` | `0xA60A0B1C` | Laid over slots that do not match a search (65 %, so they show at 35 %) |
| `tooltip_background` | `0xEB0E1022` | Tooltips: smoked glass (92 %), they float over anything |
| `scrollbar` | `0x4DB4B9FF` | Thumb at rest (30 %); `accent_text` while dragged |
| `divider` | `0x14B4B9FF` | Rare in-pane separators (8 %); prefer spacing |

Rarity (harmonised, palette.md section 5). Used for item names in our own lists and tooltips, the
rarity bar in slots and the tooltip's top edge. Chat keeps vanilla colours unless the player turns
on "Harmonise chat colours".

| Token | Value | | Token | Value |
| --- | --- | --- | --- | --- |
| `rarity_common` | `0xFFE8EAF6` | | `rarity_mythic` | `0xFFFF73D9` |
| `rarity_uncommon` | `0xFF5EE08A` | | `rarity_divine` | `0xFF5EE3FF` |
| `rarity_rare` | `0xFF6E94FF` | | `rarity_special` | `0xFFFF7A8A` |
| `rarity_epic` | `0xFFB57BFF` | | `rarity_ultimate` | `0xFFF2566C` |
| `rarity_legendary` | `0xFFFFB547` | | | |

Rules:
- The gradient is always blue at the start, violet at the end, left to right or top to bottom.
  Never as a background for a whole pane, never on text (bitmap glyphs show banding).
- Epic `#B57BFF` sits near `accent_end`; the accent never touches item names.
- A contrast test in `core` checks every theme: `text` >= 7:1 and `text_muted` >= 4.5:1 on
  `surface`, `surface_raised` and `surface_hover` composited over a worst-case bright backdrop
  (`#C8D8FF`, sky) at the drawn alpha; `accent_text` >= 4.5:1.
- A "High contrast" option raises surface alphas to 0.94 and `border` to 40 %; no other change.

---

## 3. Type

Minecraft's bitmap font only (all ten digits are 6 px wide, so numbers align). Never replace
`minecraft:default`. A smooth display font may come later for 2x titles only.

| Style | Scale | Colour | Use |
| --- | --- | --- | --- |
| Display | 2x | `text` | Screen title on the title screen and our settings (one per screen) |
| Title | 1x | `accent_text` | Pane and card titles |
| Section | 1x small caps, +1 px tracking | `text_muted` | Group headers in lists ("ᴄᴏᴍʙᴀᴛ"); stored string stays normal |
| Body | 1x | `text` / `text_secondary` | Rows, labels, values |
| Value | 1x (2x for one hero number per card, optional) | `text` | Numbers, right-aligned in a column |
| Unit / hint | 1x | `text_muted` | "k", "/s", "3m 05s" units, key hints |

- Only whole scales; half-size text only at even GUI scales. All text on whole screen pixels.
- No text shadow on glass. Shadow only for bare text over the world (action bar, titles).
- Numbers: one formatter, at most 3 significant digits plus k/M/B; durations `3m 05s`; full value
  in the tooltip.
- Labels at most 2 words / 12 characters, no colons. Uppercase only through small caps.

---

## 4. Space, size and radius

4 px grid (GUI pixels). Tokens to add to `Themes`:

| Token | Value | | Token | Value |
| --- | --- | --- | --- | --- |
| `space_1` | 2 | | `row_height` | 16 (lists, settings rows) |
| `space_2` | 4 | | `control_height` | 20 (buttons, fields, tabs) |
| `space_3` | 8 | | `hud_row_height` | 10 |
| `space_4` | 12 | | `sidebar_width` | 96 |
| `space_5` | 16 | | `content_max_width` | 320 |
| `radius_small` | 2 (chips, slots, toggle knob) | | `hud_padding` | 4 horizontal, 3 vertical |
| `radius` | 4 (controls, cards) | | `pane_padding` | 8 |
| `radius_large` | 6 (screen panes) | | `icon` | 16 (items), 8 (UI glyphs) |

- Hit targets: whole row clickable, never under 14 px tall; buttons 20 px.
- Design first for 480x270 GUI px (1080p at auto scale 4), check at scale 2 and 3.
- Lists: at most 8 visible rows or 12 tiles before scrolling.

---

## 5. Elevation

Three levels; height is shown by more opacity and more light, not by heavier shadow.

| Level | Fill | Edge | Shadow | Used by |
| --- | --- | --- | --- | --- |
| 0 Ground | `scrim` over vanilla blur | none | none | Behind every screen |
| 1 Pane | `surface` | `border` + `highlight` top line | none | Screen panes, chest menu card, sidebar |
| 2 Raised | `surface_raised` | `border` + `highlight` | `shadow`, 8 px, y+2 | Popovers, dropdowns, detail column, dialogs |
| 3 Float | `tooltip_background` | rarity or `border` | `shadow`, 12 px, y+3 | Tooltips, drag ghost in HUD editor |

Smoked glass (`hud_background`) is level 1 drawn during play. Glow is not elevation: it marks focus
and selection only (`glow`, up to 6 px, only with the SDF panel shader; the fallback draws the
1 px `focus_ring` alone).

---

## 6. Components

All built from `api.ui.Ui`; platform restyles vanilla widgets to match (resource pack sprites
first, hooks second).

**Button.** 20 px tall, radius 4, `surface_raised` fill, `border` hairline, `text` label centred,
no icon unless it saves a word. Hover: `surface_hover` plus `highlight` brightens to 18 %. Press:
fill steps back to `surface`, 80 ms. Primary button (one per screen at most): gradient fill,
`text_on_accent` label. Disabled: 40 % opacity, no hover.

**Toggle.** 18x10 pill, radius 5. Off: `bar_track` fill, knob `text_secondary`. On: gradient fill,
knob `text` on the right, with the knob sliding 120 ms. The whole row toggles, not just the pill.

**Slider.** 2 px track in `bar_track`, filled part in the gradient, 8 px round knob in `text`
with a `glow` halo while dragged. Value shown right-aligned in the row, not on the knob. Arrow
keys step; Shift steps by 10.

**Choice (cycle / segmented).** Up to 4 options: a segmented control, one 20 px pill with the
selected segment filled `accent_soft` and its label in `accent_text`. More than 4: the row shows
the value with a small chevron; click opens a raised dropdown list.

**Text field.** 20 px, `slot` well (inset, no border at rest), placeholder `text_muted`, caret
`accent_text` blinking only while focused. Focus: 1 px `focus_ring` plus `glow`. Search fields
carry an 8 px magnifier glyph and a clear "x" when not empty.

**Tab bar.** Text tabs, no boxes. Inactive `text_secondary`; active `accent_text` with a 2 px
gradient underline that slides between tabs in 160 ms. Vertical variant (sidebar): active row gets
`accent_soft` fill and a 2 px gradient bar on its left edge.

**List row.** 16 px, full-width hit area, no border. Icon (8 or 16 px) left, label
`text`, optional one-line description `text_muted` underneath only in the detail column, control
right-aligned. Hover: `surface_hover`. Selected: `accent_soft` plus the left gradient bar. A reset
glyph appears only on rows that differ from their default.

**Card (HUD and in-pane).** Smoked or clear glass by context, radius 4, `hud_padding`. Title row
in `accent_text`, then up to 4 rows: label `text_secondary` left, value `text` right. Optional
2 px gradient line on the left edge for the card currently "live" (e.g. the active slayer quest),
otherwise none. No icon in the title unless it replaces the title.

**Chip.** 10 px tall, radius 2, `_soft` fill of its tone, label in the tone colour, 1x text.
Used for NEW, BETA, island names, rarity. At most one chip per row.

**Tooltip.** Level 3. Radius 4, padding 6x4. Title line in its rarity colour (or `text`), with a
2 px top edge in the rarity colour instead of vanilla's purple frame. Lore lines unchanged in
content and order; vanilla colour codes kept (or harmonised if the option is on). Our own
tooltips: one line, `text_secondary`, max 200 px wide.

**Slot.** 18x18 cell, 16x16 well in `slot`, radius 2, no bevel. Hover: `slot_hover` fill.
Rarity: a 2 px bar along the bottom of the well (not a full square). One slot text, bottom-right,
`text` with shadow (it sits over item art). Dimmed slots: `dim` overlay.

**Scrollbar.** 2 px wide, `scrollbar` thumb, no track. Visible only while hovering the list or
scrolling, fading out 600 ms after. Widens to 4 px under the cursor.

**Key hint.** In footers: key name in a 1 px `border` box, radius 2, then the action in
`text_muted` ("Esc close", "/ search").

---

## 7. Motion

| Token | Value | Use |
| --- | --- | --- |
| `duration_fast` | 80 ms | Press, slot hover |
| `duration` | 140 ms | Hover, toggle knob, tab underline |
| `duration_slow` | 200 ms | Value changes, cross-fades between areas |
| `duration_open` | 180 ms | Screen open: fade 0 to 1 plus scale 0.98 to 1.0, ease-out |
| `duration_close` | 110 ms | Screen close: fade only, ease-in |

- Easing: ease-out cubic in, ease-in quad out; one spring (stiff, no overshoot past 2 px) for
  dragging in the HUD editor.
- Numbers tween over `duration_slow`; a value crossing a threshold flashes its tone once (200 ms).
- New chat lines and HUD rows fade in 140 ms; nothing slides across the play area.
- Chest menus: only the first open animates; page changes and refreshes swap instantly.
- Reduce motion (default on when the vanilla blur slider is 0): no scale, no slides, fades at most
  80 ms, numbers jump.
- Budget: whole mod UI under 0.3 ms per frame; only animating elements rebuild.

---

## 8. How each area looks

### Title screen
Blurred panorama with the violet `scrim`. Centred: the Minecraft logo, below it one column of four
200x20 buttons: **Singleplayer**, **Multiplayer**, **Options**, **Quit**. Below that, one quiet
gradient primary button **Play SkyBlock** (joins `mc.hypixel.net` from the server list entry; it
only fills in the address, no automation). Mods appears as a small text link in the bottom-left
when Mod Menu is present; version and copyright in `text_muted` at the bottom edge. Removed by
default (each with a setting): splash text, Realms, accessibility and language icon buttons (moved
into Options), the "Minecraft Java Edition" edition art. A "Vanilla layout" switch keeps every
button where other mods expect it.

### Pause menu
No panorama: the world, blurred and tinted. One clear-glass pane, 220 px wide, centred, radius 6.
Buttons: **Back to game** (primary), **Options**, **SkyBlock Ultimate**, **Disconnect**. Below,
a single `text_muted` line with the current island and server ("Garden · mini12A"). Removed:
Advancements, Statistics, Give feedback, Report bugs, Player reporting, Open to LAN (all reachable
through a small "More" text button that expands the column).

### Options (vanilla)
Vanilla widgets and layout kept (other mods add to them), restyled through sprites: glass buttons and
sliders with the gradient fill. Vanilla's "ON/OFF" buttons stay buttons (turning them into toggles
would mean rebuilding vanilla screens, which we do not do). Header and footer bands become transparent; the list sits on one
`surface` pane with the title in `accent_text`. Scroll bar per section 6.

### Inventory and containers
One clear-glass card per container instead of the grey textured box, radius 6: the container on
top, the player inventory as a second, quieter card (`surface` at 60 % of its alpha) 4 px below.
Slots per section 6. The title in `accent_text` at the top-left of the card, no "Inventory"
label above the player rows. Armour and offhand slots keep their silhouettes in `text_muted`.
Recipe book button becomes an 8 px glyph. All slot positions and click areas unchanged.

### SkyBlock chest menus
Same container card, plus: filler glass panes (black/grey stained glass with empty names) are not
drawn, so the menu reads as a few real buttons on glass. Navigation items (Go Back, Close, Next
Page, Previous Page) are drawn as small icon buttons in the card's top bar, still on their real
slots. Per-menu layout data (filler, navigation, groups) comes from the data repo. Menu title in
`accent_text`, with the page "2/5" as a chip. Search (Ctrl+F) dims non-matching slots with `dim`.
Replacement screens (storage, wardrobe, AH/BZ search) use the same card at a larger size; each has
an "Original menu" button. "Use pack GUI" switch keeps resource-pack menus untouched.

### Tooltips
Section 6. Width capped at 260 px with wrapping for our lines (Hypixel lore keeps its own breaks).
Our additions (price, upgrade audit) go in one block under the lore, separated by 4 px, in
`text_secondary` with values in `text`; no extra headers.

### Chat
No black box behind each line. When chat is closed: lines are bare text with shadow over the world,
fading after 10 s as vanilla does. When chat is open: one smoked-glass pane behind the history,
radius 4, the input as a text field (section 6) at the bottom. New lines fade in. Timestamps off
by default; on, they are `text_muted`. Compacted duplicate messages get a `x3` chip.

### Tab list and scoreboard
Tab list: one smoked-glass pane, centred, radius 6, columns as list rows without the grey cell
fills; Hypixel's widget columns (Skills, Stats, ...) get small-caps section headers. Player heads
8 px. Header and footer text kept, in `text_secondary`.
Scoreboard (sidebar): smoked glass, radius 4, padding 4x3, title in `accent_text`, red score
numbers removed, the "www.hypixel.net" footer line removed by default. Optional: replace with our
own SkyBlock card (purse, bits, location, objective) built from the same readers.

### Our settings screen (`/sbu settings`)
Full-screen clear glass over the tinted blur, three columns inside one pane (max 560 px wide):
- **Sidebar** (96 px): search field on top, focused on open; then areas as 8 px glyph plus one
  word (Everyday, Items, Combat, Fishing, Garden, Dungeons, Mining, World, Performance, Look).
  Active area: `accent_soft` plus gradient bar.
- **List** (up to 240 px): small-caps group headers, each with its master toggle; rows per
  section 6. Search filters across all areas and shows the area as a chip.
- **Detail** (raised pane, 200 px): the hovered or focused row's name, a one-line description,
  a live preview of its HUD card when it has one, and "Reset" when changed.
Footer: "3 changes · Undo" chip on the left (fades after 5 s), key hints on the right. No Save or
Cancel: everything applies live. Every control works by mouse and keyboard through one focus model
(the fix for "clicking doesn't work"), checked by a game test that clicks every control's centre.

### HUD cards
Smoked glass, section 6. Default set small: at most 3 cards visible on any island, none in the
centre third, together under 15 % of the screen. Each card: title plus at most 4 rows; compact mode
drops the title. No muted text on HUD (unreadable over sky). One hero number allowed per card at 2x
(e.g. slayer XP to next level). Status colours only as a 4 px dot or a 2 px bar.

### HUD editor
The world, blurred lightly and tinted with `scrim` at half strength so cards stay readable. Cards
show as they are, plus a 1 px `border` box on hover and a `focus_ring` box plus `glow` when
selected. Snap guides: 1 px `accent_text` lines at 60 %, shown only while dragging. Docked raised
sidebar on the right (collapsible): widget list with toggles, then the selected card's options.
Bottom footer with key hints (arrows nudge, Shift x10, Ctrl+Z undo, Del hide, Esc done). Multi-select
by drag box (`accent_soft` at 30 % with `focus_ring` edge). Scale handle: one 6 px square at the
bottom-right corner of the selection.

---

## 9. What we remove (less is more)

- Grey stone buttons, bevelled slots, the textured container background and its drop shadow.
- Vanilla's purple tooltip frame (replaced by a rarity top edge).
- Black boxes behind chat lines, scoreboard numbers, the scoreboard footer.
- Filler glass panes in SkyBlock menus.
- Splash text, Realms, feedback, bug report, player reporting, Open to LAN, edition art (behind
  settings, not deleted).
- Save / Cancel / Done buttons in our screens (live apply, Esc closes).
- Tooltips on settings rows (the detail column replaces them).
- Outlines around rows, boxes inside boxes, separator lines where spacing does the job.
- Gradients as backgrounds, glows at rest, "tech" glyphs, scan lines, animated borders.
- Scroll bars at rest, scroll arrows.
- Full-square rarity backgrounds in slots (a 2 px bar instead).
- Colons in labels, labels over two words, all-caps words.
- Text shadow on glass.
- Any idle animation.

---

## 10. Build notes (for whoever implements)

- Tokens go into `Themes.MODERN` (and a contrast test in `core`); `design-system.md` is updated
  from this doc once a direction is chosen.
- Renderer needs: a horizontal/vertical two-colour gradient rect (no shader), the 1 px `highlight`
  edge on rounded rects, and later the SDF panel shader through `GuiPipeline.of` for glow and soft
  shadow, with today's `RoundedRect` as the fallback.
- Vanilla screens: built-in resource pack (sprites for button, slider, text field, tab, scroller,
  tooltip, container backgrounds) registered with `ResourceLoader.registerBuiltinPack`, switchable;
  layout changes through `ScreenEvents.AFTER_INIT`; HUD elements through
  `HudElementRegistry.replaceElement`. Every hook optional, with vanilla as fallback, and listed
  in `/sbu status`.
- Test matrix: Sodium, Iris, ImmediatelyFast (batching on and off), Mod Menu, Furfsky and
  Hypixel+ packs above ours; screenshots at GUI scale 2, 3, 4 in the client game test.
- Hypixel rules: all of this is drawing only; menu replacements map clicks 1:1 to real slots and
  never click or page for the player.
