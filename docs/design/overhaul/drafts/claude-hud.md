# Design language draft: "HUD-first" (Claude)

Draft, 2026-12-15. One of several competing drafts for the visual overhaul (Marc: "really clean,
minimalistic menus", "less is more", purple-blue, futuristic, the best-looking UI in Minecraft
mods). Built on the eight research notes in [docs/research/ui-overhaul/](../../../research/ui-overhaul/).
Nothing here is built yet. Numbers are in GUI pixels (gp); designed first for **480×270 gp**
(1080p at GUI scale 4), checked at scales 2, 3 and 4.

**The angle.** Most of a SkyBlock session is spent looking at the world, at HUD cards, at item
tooltips and at chest menus, not at a settings screen. So the system is designed from the
smallest, hardest surface outward: a card that has to read over snow, lava and a cave in under a
second. Everything else (menus, settings, title screen) is that same card, scaled up and given a
pointer. If a rule does not help a HUD card, it probably is not needed on a menu either.

---

## 1. Principles (six)

1. **Data first, chrome last.** Every pixel either shows a value, says what a value is, or lets
   you act on it. Frames, dividers, icons and labels are cut until removing one more would make
   the value ambiguous.
2. **One surface, three depths.** Every panel in the game (HUD card, tooltip, chest menu, button,
   settings screen) is the same flat violet-navy fill with a 1 px hairline. Depth comes from three
   lightness steps, never from shadows, bevels or textures.
3. **Light means attention.** Brightness carries hierarchy: bright values, dimmer labels, faint
   hints. The accent (blue to violet) marks only what is selected, focused, on, or the one number
   that matters. Status colours are small (a dot, a bar, a chip), never a fill.
4. **Pixel-true.** Minecraft's bitmap font at 1× or 2× only, everything on the 2 px grid,
   positions snapped to whole screen pixels. Crisp beats smooth.
5. **Calm by default, alive on change.** Nothing moves while idle. Opening, hovering, toggling and
   a value crossing a threshold get one short, meaningful motion. Reduce motion turns all of it off.
6. **Restyle, never replace.** We repaint vanilla and Hypixel screens around their real widgets
   and slots, so other mods, resource packs and every click keep working. Any screen we cannot
   style falls back to vanilla, and every restyle has an off switch.

---

## 2. Palette: "Nebula" (the new `modern` theme)

Base: palette A from [palette.md](../../../research/ui-overhaul/palette.md), cool near-black with
a violet tint (hue about 275). Contrast ratios there were computed with the WCAG formula.

### 2.1 Tokens already in `Themes.java` (new values)

| Token | Now | New | Use |
| --- | --- | --- | --- |
| `text` | `#F1F6FF` | `#ECEEFF` | Values, primary content (15.9:1 on surface) |
| `text_secondary` | `#BBCBE1` | `#B4B9DE` | Labels (9.5:1) |
| `text_muted` | `#8197B5` | `#8A92C4` | Units, hints, disabled (6.1:1; never on HUD over the world, see 2.4) |
| `text_on_accent` | `#0B1322` | `#0B0A1A` | Text on an accent fill (5.0:1 on `#7C6BFF`; never white) |
| `accent` | `#69ADFF` | `#7C6BFF` | Shapes only: toggles on, selected underline, meter fill fallback (4.7:1, not for text) |
| `accent_soft` | `#1C3657` | `#262A5C` | Selected row fill, accent chip fill |
| `success` / `success_soft` | `#52D9A3` / `#153A33` | `#4FD6A8` / `#1C363E` | Done, gains |
| `warning` / `warning_soft` | `#FFC466` / `#3E3220` | `#FFC870` / `#3C3434` | Soon, check this |
| `danger` / `danger_soft` | `#FF7587` / `#43202A` | `#FF6B8B` / `#3C2339` | Lost, failed, boss |
| `surface` | `#0D1524` | `#111327` | Panels, menu cards, tooltips |
| `surface_raised` | `#17243A` | `#181B33` | Rows, fields, slots, header strip |
| `surface_hover` | `#1F3150` | `#212544` | Hover; pressed is `surface_pressed` |
| `border` | `#30435E` | `#2E3358` | The one 1 px hairline |
| `focus_ring` | `#91C8FF` | `#C8D0FF` | Keyboard focus, HUD editor selection (12.2:1) |
| `scrim` | `#050B16` @ 52 % | `#0A0920` @ 50 % (`0x800A0920`) | Tinted dim over the vanilla blur |
| `shadow` | black @ 31 % | `#05040F` @ 0 % (`0x0005040F`) | Off. Kept as a token so the SDF shader can turn on a 12 gp, 20 % shadow for popovers only |
| `hud_background` | `#0B1322` @ 85 % | `#111327` @ 87 % (`0xDE111327`) | HUD cards |
| `hud_border` | `#486A96` @ 25 % | `#2E3358` @ 60 % (`0x992E3358`) | HUD card hairline |
| `bar_track` | `#263953` | `#22264A` | Empty part of a meter |

### 2.2 New tokens

| Token | Value | Use |
| --- | --- | --- |
| `accent_text` | `#A9B4FF` | Accent-coloured text: titles, selected labels, links (7.6:1 on hover, 9.3:1 on surface) |
| `accent_from` / `accent_mid` / `accent_to` | `#5B8CFF` / `#7C6BFF` / `#A66BFF` | The accent gradient, left to right. Meter fills, the active tab underline, the toggle track when on, the 1 px selection rail. Never a background |
| `accent_glow` | `#7C6BFF` @ 30 % (`0x4D7C6BFF`) | 4–6 gp soft glow around the focused or selected element only (SDF shader; fallback: none) |
| `info` / `info_soft` | `#6CCBFF` / `#21344E` | Neutral notices, "new" chips |
| `surface_sunken` | `#0C0D1E` | Slot wells, text field interiors, meter tracks inside raised rows |
| `surface_pressed` | `#2A2F56` | Pressed control (80 ms) |
| `hairline_strong` | `#3A4070` | Divider under a screen's header, the only place a stronger line is allowed |
| `text_disabled` | `#5A6090` | Disabled control labels (decorative, not required to pass contrast) |
| `tooltip_background` | `#111327` @ 96 % (`0xF5111327`) | Tooltips (near-opaque: lore must read over anything) |
| `menu_background` | `#111327` @ 92 % (`0xEB111327`) | Chest menu and inventory cards |

### 2.3 Rarity (harmonised; from palette.md section 5)

Same hue as Hypixel's colours so players still read them instantly, lifted to pass contrast on our
surfaces. Used on slot rarity marks, tooltip edges, item names in our own lists. Chat keeps vanilla
colours unless the player turns on "Harmonise chat colours".

| Rarity (code) | Token | Vanilla | Ours |
| --- | --- | --- | --- |
| Common (`§f`) | `rarity_common` | `#FFFFFF` | `#E8EAF6` |
| Uncommon (`§a`) | `rarity_uncommon` | `#55FF55` | `#5EE08A` |
| Rare (`§9`) | `rarity_rare` | `#5555FF` | `#6E94FF` |
| Epic (`§5`) | `rarity_epic` | `#AA00AA` | `#B57BFF` |
| Legendary (`§6`) | `rarity_legendary` | `#FFAA00` | `#FFB547` |
| Mythic (`§d`) | `rarity_mythic` | `#FF55FF` | `#FF73D9` |
| Divine (`§b`) | `rarity_divine` | `#55FFFF` | `#5EE3FF` |
| Special / Very Special (`§c`) | `rarity_special` | `#FF5555` | `#FF7A8A` |
| Ultimate / Admin (`§4`) | `rarity_ultimate` | `#AA0000` | `#F2566C` |

Epic sits next to the violet end of the accent. Rule: rarity colour never appears on a control,
and the accent never appears on an item name.

### 2.4 HUD contrast rule

HUD cards use only `text` and `text_secondary` (6.4:1 or better over bright sky at 72 % opacity
and up); `text_muted` fails over snow at low opacity, so units on HUD use `text_secondary`. A unit
test in `core` checks every theme: text ≥ 7:1, secondary ≥ 4.5:1, on `surface`, `surface_raised`,
`surface_hover`, and on `hud_background` composited over white, `#78A7FF` sky and `#FF8A00` lava
at the player's minimum allowed card opacity (72 %).

### 2.5 Accent budget

The accent (any of the gradient tokens, `accent_text`, `accent_soft`) covers **under 5 % of any
HUD card and under 10 % of any screen**. Per card: the title *or* one highlighted value, never
both.

---

## 3. Type

The game's bitmap font only (all digits measured 6 px wide, so right-aligned numbers line up).
No custom font in this overhaul; an MSDF display font under our own id can come later for 2×
titles only, never replacing `minecraft:default`.

| Style | Scale | Colour | Where |
| --- | --- | --- | --- |
| `hero` | 2× (16 gp line) | `text` | One number per HUD card at most (opt-in "big value"), screen titles |
| `title` | 1× | `accent_text` | Card titles, screen section names |
| `value` | 1× | `text` | Values, button labels, list primary text |
| `label` | 1× | `text_secondary` | Row labels, secondary list text |
| `hint` | 1× | `text_muted` | Units on screens, descriptions, key hints (not on HUD) |
| `section` | 1×, small-caps glyphs, +1 px tracking | `text_muted` | Group headers on screens only: ᴄᴏᴍʙᴀᴛ. Stored strings stay normal |

Rules: line height 10 gp at 1×. Labels ≤ 2 words / 12 characters, sentence case, no colons.
Values ≤ 3 significant digits plus k/M/B; durations `3m 05s`; full value in the tooltip. Units
after the number in a dimmer tone (`38/h`). Text shadow off on every panel; on only for bare text
drawn over the world (chat without background, floating labels). Half-scale text only at even GUI
scales and never for anything you must read.

---

## 4. Space, radius, elevation

**Grid:** 2 gp base, layouts on multiples of 4.

| Token | Value | Use |
| --- | --- | --- |
| `space_1` | 2 | Row gap in HUD cards, icon to text |
| `space_2` | 4 | Gap between controls, card padding (HUD, vertical) |
| `space_3` | 8 | Panel padding (screens), gap between groups |
| `space_4` | 12 | Gap between panels |
| `space_5` | 16 | Screen margin |
| `hud_padding` | 4 × 3 (h × v) | HUD card inner padding (was 5) |
| `row_height` | 10 (HUD), 16 (lists), 20 (buttons, fields) | Hit rectangles ≥ 14 on any clickable row |
| `radius_small` | 2 | Chips, meters, slots, keycaps |
| `radius` | 3 | HUD cards, controls, tooltips |
| `radius_large` | 5 | Screen panels, chest menu card |

Corner radii stay small on purpose: at GUI scale 2 a 6 gp corner on a 40 gp card looks like a pill.

**Elevation** (by lightness, not shadow):

| Level | Fill | Edge | Examples |
| --- | --- | --- | --- |
| 0 world | vanilla blur + `scrim` | none | Behind every screen |
| 1 panel | `surface` (screens) / `hud_background` / `menu_background` | 1 px `border` | HUD card, chest menu, settings panel, tooltip |
| 2 raised | `surface_raised` | none | Rows, buttons, fields, slots' frame |
| 3 hover | `surface_hover` | none | Under the pointer |
| sunken | `surface_sunken` | none | Slot wells, field interiors, meter tracks |
| popover | `surface` + `accent_glow` off, `shadow` on (12 gp, 20 %) | 1 px `hairline_strong` | Dropdown, colour picker, context menu: the only shadowed thing in the mod |

---

## 5. Components

All built from `api.ui.Ui` with `Tone`s; the platform layer paints vanilla widgets with the same
tokens. Sizes at 1×.

**Button.** 20 gp tall, padding 8 h, `radius` 3. Default: `surface_raised`, label `text`. Hover:
`surface_hover`. Pressed: `surface_pressed`. Primary (one per screen at most): accent gradient
fill, label `text_on_accent`. Disabled: label `text_disabled`, no hover. No border, no icon unless
the label would be ambiguous. Ghost variant (no fill until hover) for tertiary actions.

**Toggle.** 16 × 8 track, `radius` 4 (pill), knob 6 × 6. Off: track `surface_sunken` with 1 px
`border`, knob `text_secondary`. On: gradient track, knob `#FFFFFF`. Knob slides 120 ms. The
whole row is the hit target; the toggle sits right-aligned.

**Slider.** 2 gp track (`bar_track`), gradient fill up to the knob, knob 4 × 10 `text`. Value
shown right of the track in `value` style, editable by clicking it. Arrow keys step, Shift steps ×10.

**Choice (segmented).** Up to 4 options inline: one `surface_sunken` strip, the chosen option is a
`surface_hover` pill with `text`; others `text_secondary`. More than 4: a dropdown (popover list,
current value shown with a `▾`).

**Text field.** 16 gp tall, `surface_sunken` fill, 1 px `border`; focus: border becomes
`focus_ring`, plus `accent_glow`. Placeholder `text_muted`. Caret `accent_text`, blinks only
while focused (and not with reduce motion). Search field: a small outline magnifier glyph inside,
left.

**Tab bar.** Text only, `label` style, 8 gp apart. Active: `text` with a 1 gp gradient underline
the width of the label, sliding to the new tab in 150 ms. No tab boxes.

**List row.** 16 gp, full-width hit area. Icon (optional, 12 gp) · label (`value`) · trailing
control or value right-aligned. Hover: `surface_hover`. Selected: `accent_soft` fill plus a 1 gp
gradient rail on the left edge. Description, if any, on hover in the detail pane, not in the row.
Modified-from-default rows show a small reset glyph on hover only.

**Card (HUD).** See 7.10. **Card (screen).** `surface` with 1 px `border`, `radius_large`, padding 8.
No title bar; a `title` line and content.

**Chip.** 8 gp tall (text 1× with 1 gp vertical padding inside 10 gp, measured on text), padding 3 h,
`radius_small`. Fill: the tone's `_soft`; text: the tone's colour. Max one chip per row/card
header. Text ≤ 6 characters ("New", "Beta", "Garden", "3/5").

**Tooltip.** `tooltip_background`, 1 px edge in the item's rarity colour at 50 % (non-items:
`border`), `radius` 3, padding 4 × 3. First line (name) in rarity colour; lore unchanged below a
2 gp gap. A rarity chip replaces nothing; it is only added on our own (non-item) tooltips. Max
width 200 gp before wrapping. Our own help tooltips: one line, `label` style.

**Slot.** 18 gp cell, 16 gp item. Well: `surface_sunken`, `radius_small`. Hover: `surface_hover`
well plus `text` @ 12 % overlay over the item. Rarity mark (optional, default on): 2 gp bar along
the bottom of the well in the rarity colour at 80 %. Slot text (stack size, our slot text): bottom
right, 1×, `text`, with shadow (it sits on item art). One mark, one text, one highlight: never more.
Dimmed (search miss, "doesn't belong"): whole slot at 35 % alpha.

**Scrollbar.** 2 gp wide, `text_muted` @ 40 % thumb, no track. Shown only while hovering the list
or for 600 ms after scrolling; widens to 4 gp under the pointer.

**Meter.** 2 gp tall (was 3), `bar_track`, gradient fill (or the tone colour for status meters).
Fill eases to new values over 200 ms.

**Keycap.** For key hints: `surface_raised`, `radius_small`, 1× `label` text, 10 gp tall. Used
only in the bottom bar of screens and the HUD editor.

---

## 6. Motion

| Token | Duration | Easing | Use |
| --- | --- | --- | --- |
| `duration_press` | 80 ms | ease-out | Press colour |
| `duration_fast` | 120 ms | ease-out | Hover, toggle knob, focus ring |
| `duration` | 180 ms | ease-out (in: ease-in, 110 ms) | Screen open/close, HUD card show/hide, panel cross-fade |
| `duration_slow` | 220 ms | ease-out | Meter fill, tab underline, number tween |
| `spring` | k=400, d=30 | critically damped | Dragging in the HUD editor |

- Screen open: blur fades in, panel goes from 97 % scale and 0 alpha to 100 % in 180 ms. Close
  110 ms ease-in, no scale.
- HUD card: appears by fading in and rising 2 gp; disappears by fading. Neighbours glide.
- Values: numbers tween over 220 ms only when the change is small and continuous (coins/h, XP);
  counters that you act on (pests, timers) change instantly. A value crossing a threshold gets one
  `accent_glow` (or tone-coloured) pulse, 400 ms, once.
- Chest menus: animate only the first open of a menu; page changes and refreshes swap instantly.
  No animation ever delays or blocks input.
- Nothing loops, ever. No shimmer, no idle pulse, no animated gradients.
- **Reduce motion** (setting; defaults on when vanilla's blur slider is 0): no movement or scale,
  fades ≤ 80 ms, no tweens, no pulses.
- Budget: the whole mod UI under 0.3 ms per frame; only animating elements rebuild.

---

## 7. Each area

### 7.1 Title screen
- Vanilla blurred panorama + `scrim`. Logo centred at 1/3 height. Splash text off.
- One centred column, 160 gp wide, of four buttons: **Singleplayer**, **Multiplayer**,
  **Options**, **Quit**, plus a compact row of icon-only buttons underneath for Mods (if Mod Menu)
  and Language/Accessibility. Hypixel quick-join chip ("Hypixel ›") above the column when the
  server is in the list; it fills the address and connects only when clicked.
- Hidden by default (each with a setting): Realms, the copyright line moves to a muted footer,
  edition string goes to `hint` in the bottom left.
- "Vanilla layout" option keeps every vanilla and other-mod button in its original place; only the
  skin changes.

### 7.2 Pause menu
- Blur + scrim; one column, 160 gp: **Resume** (primary), **Options**, **Skyblock Ultimate**,
  **Disconnect**. Advancements, Statistics, Open to LAN, Feedback, Report bugs, Player reporting:
  hidden by default (on Hypixel they are noise), one setting each. Other mods' buttons are kept and
  appended below in the same style.
- Bottom-left `hint`: server and island ("Hypixel · Garden").

### 7.3 Options (vanilla)
- Re-skinned in place, never rebuilt: same widget positions, our button/slider/toggle paint,
  `surface` panel behind the list, screen title as `title` top-left with a `hairline_strong`
  divider. Lists capped at 320 gp wide. Done button becomes primary.

### 7.4 Inventory and vanilla containers
- Background texture replaced by our container card (built-in resource pack sprites for
  `generic_54`, inventory, crafting etc., plus a drawn card where sprites cannot do it):
  `menu_background`, 1 px `border`, `radius_large`, slots as wells.
- Container title as `title` top-left inside the card; "Inventory" label removed (the second card
  makes it obvious).
- Player inventory: a second, quieter card (same fill, no title, 4 gp gap from the container).
- Player model panel in the survival inventory kept, on a `surface_sunken` well; recipe book
  button becomes an icon-only ghost button.

### 7.5 SkyBlock chest menus (the main event)
- Same container card as 7.4, slot positions untouched, clicks untouched.
- **Filler glass panes are not drawn** (neither item nor well): the menu becomes a card with only
  its real buttons. Navigation items (Close, Go Back, next/previous page) become small 12 gp
  icon buttons in a footer strip, still the real slots underneath. Per-menu filler/navigation data
  lives in the data repo, keyed by our menu types; unknown menus fall back to "draw every slot".
- Title: Hypixel's menu title in `title`, page as a chip ("2/5").
- Rarity mark per slot (bottom bar), slot text from features, search (Ctrl+F) dims misses to 35 %.
- Decorations computed once per menu update and cached; no lore parsing per frame.
- Toggles: "Use resource pack menus" (Furfsky, Hypixel+ users keep their art), "Show filler
  panes". Replacement screens only for storage, wardrobe and AH/BZ search later, each with an
  "original menu" switch.

### 7.6 Tooltips
- Component spec in section 5. Our additions (price, "+N in sacks") go in a separate block under
  the lore, after a 1 px `border` line, as label/value rows; at most 3 rows, rest on Shift.
- Vanilla grey "Advanced tooltip" lines and empty trailing lines are trimmed.

### 7.7 Chat
- No background box per line. Bare text with shadow over the world while playing; when chat is
  open, one `surface` panel at 87 % behind the visible lines, `radius` 3, no border.
- New lines fade in (120 ms). Input field uses the text field style, full width minus margins.
- Timestamps off by default, `hint` style if on. Stacked duplicates show a `×3` chip instead of
  repeating. Hypixel's colours kept (harmonise optional, 2.3).

### 7.8 Tab list and scoreboard
- Tab list: one `hud_background` card, centred, columns of 1× rows; Hypixel's tab widgets become
  titled groups (`section` style headers), empty separator lines dropped, player heads 8 gp.
  Footer/ads lines hidden by default.
- Scoreboard (sidebar): a HUD card on the right edge: title "SkyBlock" in `title`, the server
  date line and lobby id removed by default, `www.hypixel.net` footer removed, rows as
  label/value where they parse (Purse, Bits, Location). Purse in `text`, everything else
  `text_secondary`.
- Boss bar: 2 gp gradient meter (tone colour for bosses: `danger`), name above in 1× `text`, no
  vanilla bar art. Action bar: kept centred, shadowed bare text; our features can take over
  health/mana into a HUD card and then hide those segments.

### 7.9 Our settings screen (`/sbu settings`)
- Three columns inside one `surface` panel (max 440 × 250 gp, centred): **sidebar** 96 gp (search
  field on top, focused on open; areas as icon + 1–2 word label), **list** (feature rows with
  toggle, grouped under `section` headers, groups have a master toggle), **detail** 140 gp (one
  line description, the feature's settings, and a live preview of its HUD card). At 480 gp wide
  or less the detail column becomes an in-place expansion of the row.
- No Save/Cancel: changes apply live; a chip "3 changes · Undo" fades after 5 s.
- Search filters everything across areas and highlights the matched letters in `accent_text`.
- Bottom bar (12 gp, `hint`): left "Skyblock Ultimate", right keycaps `Esc` close, `/` search,
  `Tab` next.
- Keyboard and mouse go through one focus model (fixes "clicking doesn't work"); every row's full
  width is clickable; a game test clicks the centre of every control and checks it reacts.

### 7.10 HUD cards (the core of this draft)
Anatomy, in order, everything optional except one value:

```
 ┃ Garden            [3/5]     ← title (accent_text) · one chip
 ┃ Pests         4             ← label (secondary) · value (text), right-aligned
 ┃ Speed       38/h            ← unit in secondary
 ┃ ▂▂▂▂▂▂▂▂▂▂▂▂▂               ← meter 2 gp, gradient
```

- `hud_background` 87 %, 1 px `hud_border`, `radius` 3, padding 4 × 3, row height 10, row gap 2,
  3 gp under the title. A 1 gp gradient rail on the left edge (`accent_from`→`accent_to`
  vertically) marks the card as ours; turned to the tone colour when the card is in a warning or
  danger state. No shadow.
- Default ≤ 4 rows; more behind "+N more" (expands in the editor, or on hover with the HUD
  cursor). A card is about 45 gp tall at 4 rows (was 64).
- **Compact mode** (per card or global): title hidden, single-line cards (`Pests 4 · 38/h`).
- **Bare mode**: no background, shadowed text, for players who want nothing.
- Opacity slider 72–100 %; below 72 % the theme falls back to text only.
- Default layout: all default cards together under 15 % of the screen, none in the centre third;
  island-specific cards only on their island, event cards only during the event.
- Hide-HUD key hides all our cards in one press.

### 7.11 HUD editor
- World stays visible with only a 30 % `scrim` (you place things over the real scene).
- Cards show their real or preview values. Hover: 1 px `border`→`text_secondary` outline.
  Selected: 1 px `focus_ring` outline plus `accent_glow`, 4 small square scale handles.
- Snapping to screen edges, centre lines and other cards' edges, with 1 px `accent_text` guide
  lines that appear only while dragging. Spring motion while dragging.
- Multi-select (Shift-click, marquee), arrow keys nudge 1 gp (Shift: 4), Ctrl+Z / Ctrl+Y, Delete
  hides.
- A docked 120 gp widget sidebar on the left (search, list of all cards with a toggle each; drag
  out to place). A one-line bottom bar of keycaps for shortcuts. No floating help text.
- Right Shift opens settings, Right Alt opens the editor (rebindable, conflicts shown red).

---

## 8. What we remove (less is more)

1. Minecraft's grey stone buttons, the dirt/options background, and the bevelled container art.
2. Filler glass panes in SkyBlock menus (not drawn at all).
3. Black 50 % boxes behind HUD text, chat lines and the scoreboard.
4. Text shadow on every panel.
5. Splash text, Realms, feedback/bug/report buttons, Open to LAN, Advancements and Statistics on
   Hypixel (each restorable).
6. The scoreboard's date, lobby id and `www.hypixel.net` line; tab list footer ads.
7. "Inventory" and other labels that state the obvious; colons after labels.
8. Save/Cancel buttons, "Done" on our screens (Esc closes, changes are live).
9. Always-visible scrollbars and scrollbar tracks.
10. Tooltips used as the only explanation; long descriptions (one line max, details in the detail pane).
11. Gradients as backgrounds, glow anywhere but focus/selection, drop shadows on anything but popovers.
12. Decorative icons, fake "tech" glyphs, corner brackets, scanlines, animated anything while idle.
13. More than one accent per card; status colours as fills.
14. Fractional font scales and half-pixel positions.
15. HUD cards that show on every island; more than 4 rows by default.

---

## 9. Implementation notes

- **Order:** (1) new tokens and Nebula values in `Themes.java` + contrast unit test; (2) HUD card
  re-tune (it is the reference); (3) settings screen rebuild with the focus model and click test;
  (4) built-in resource pack (`ResourceLoader.registerBuiltinPack`, player can switch it off) with
  nine-slice sprites for buttons, sliders, fields, tabs, scrollers, tooltip, menu background,
  `generic_54` and inventory; (5) `ScreenEvents.AFTER_INIT` layout trims for title and pause;
  (6) chest menu card, filler hiding, slot marks; (7) `HudElementRegistry.replaceElement` for
  chat, tab list, scoreboard, boss bar; (8) SDF panel shader through `GuiPipeline.of` with the
  current `RoundedRect` as fallback (needed for `accent_glow` and popover shadow; until then both
  are simply absent).
- Every hook optional with a vanilla fallback; `/sbu status` lists which restyles are active.
- Test matrix: Sodium, ImmediatelyFast (hud batching on/off), Iris, Mod Menu, FancyMenu; Furfsky
  and Hypixel+ above our pack; screenshots at GUI scale 2, 3, 4 in the client game test.
- All visual only: nothing clicks, pages or moves items for the player (Hypixel rules).
- When a feature ships with this look, say in the PR what beats SkyHanni, Skyblocker, SBO and
  Lunar, and list gaps in [docs/better-than.md](../../../better-than.md).

## 10. Reviewer checklist (per screen)

Two text scales only · no fractional positions · HUD card ≤ 4 rows · labels ≤ 2 words, no colons ·
one accent per card, accent < 10 % of a screen · status colour only as dot/bar/chip · no shadow
outside popovers · no idle motion · every clickable target ≥ 14 gp tall and fully clickable ·
contrast test passes · falls back to vanilla when the hook fails.
