# Design system

Written 2026-12-14, updated 2026-12-15 for the visual overhaul round 2 (#160). The in-game look
of Skyblock Ultimate: tokens, type, surfaces, components, motion, the HUD and the HUD editor. Code:
`api.ui` (`ThemeTokens`, `Tone`, `Ui`, `BoxStyle`), `core.ui` (`Themes`, `TextStyle`, `Surfaces`,
`ElementLayout`, `AlphaPainter`), `core.ui.anim` (`AmbientClock`), `core.hud` (`HudRuntime`
motion), `core.hud.editor` (`HudEditorView`, `EditorChrome`), `platform/ui` (`MinecraftPainter`,
`UiFonts`, `Appearance`). The target look is
[design/overhaul/design-language.md](design/overhaul/design-language.md); this page says what is
built. How the toolkit works underneath: [ui-toolkit.md](ui-toolkit.md).

**Goal (Marc, 2026-12-14):** clearly beat SkyHanni, Skyblocker and SBO on looks. Really clean,
smooth, minimal wording, responsive, blue. The bar is restraint: in play you see your numbers, in
the editor you see what you control, and nothing else.

![The default HUD on a Garden visit: the clock card, the skill card and the Garden card](images/design-hud.png)

## Principles

1. **One anatomy for every widget.** A card of label and value rows (an optional header exists,
   but no built-in card uses one: density first), meters and hints. Players learn it once.
   **Density first** (design-language.md, Marc): by default at most 3 cards on screen, 1 or 2
   rows each, under 8 % of the screen; the rest of a card shows while the details key is held.
2. **Colour means something or nothing.** The indigo accent is "on, selected or current".
   Green is done or good, amber is soon or check this, red is lost or failed. Everything else is
   three greys of text. Features pick a `Tone`, never a colour.
3. **Words are labels, not sentences.** "Pests", not "Pests alive:". No colons. Units after the
   number, in the muted tone ("38/h"). Commands and help live in the shortcuts card, not on screen.
   Every number has a word that says what it is ("Words on cards", below).
4. **Readable over anything.** Cards are 92 % opaque deep indigo with a lit glass edge and no
   shadow, so they read the same against a bright sky and a dark cave (a test proves it at the
   80 % floor, at the card's lightest point). Text on cards is flat (no shadow); text straight over
   the world keeps a shadow.
5. **Sharp, smooth, lit.** Our text is Inter, rasterised at the exact screen size, never the pixel
   font and never scaled. Surfaces are lit from above with a fine highlight, a glass edge and
   grain too faint to point at. Only colour moves while idle, on one shared clock.
6. **Nothing jumps.** Widgets fade in and out in place, and glide when a neighbour
   disappears. Values change instantly (numbers you read must be current).
7. **Cheap.** Motion replays the cached draw lists through an `AlphaPainter`; a drifting gradient
   is one recorded operation evaluated on replay; shadows and grain are one sprite each; rounded
   corners are rectangles. A frame with nothing changing still allocates nothing.

## Tokens (theme `modern`, the default)

Since the visual overhaul (#160, steps 1 and 1b) the `modern` theme is the token set of
[design/overhaul/design-language.md](design/overhaul/design-language.md) section 2.8: deep indigo
surfaces that separate by lightness and are lit from above, one indigo-violet accent, rarity and
tuned server colours, and the numbers for type, light, grain, shadow and motion.
That doc is the full reference; the names are constants in `api.ui.ThemeTokens` and the values in
`core.ui.Themes`. The ones widgets use most:

| Token | Value | Use |
| --- | --- | --- |
| `surface_sunken` | `#0B0C1D` | Wells: fields, tracks, slots |
| `surface` / `surface_raised` | `#111328` / `#1A1D3A` | Sheets / buttons, sidebar, chips |
| `surface_hover` / `surface_selected` | `#23274C` / `#2D325E` | Under the pointer / selected row, pressed button, toggle track off |
| `text` / `text_secondary` / `text_muted` / `text_disabled` | `#EDEEFF` / `#C3C7EE` / `#9196C8` / `#6A6F9E` | Values / labels / hints (never on the HUD) / disabled |
| `accent` | `#7C74FF` (indigo) | Shapes only: toggle on, slider fill, primary button, caret, selection bar |
| `accent_text` | `#B7B4FF` | Accent-coloured text: titles, chip text, the Choice value |
| `accent_hover` / `accent_pressed` / `knob_on` | `#8E87FF` / `#7068FA` / white | Primary button states, the knob of a switch that is on |
| `accent_start` → `accent_end` | `#5B8CFF` → `#A66BFF` | The signature gradient, drifting: HUD meters now; the XP bar, boss bar, tab underline and selection bar as those areas are built |
| `focus_ring` / `focus_gap` | `#DEF5FF` / `#0A0B19` | Keyboard focus: a dark gap line, then the ice-white ring |
| `success` `warning` `danger` `info` (+ `_soft`) | `#4FD6A8` `#FFC870` `#FF7A92` `#6CCBFF` | Status text, meters, chips (`Tone`) |
| `hud_background` / `hud_border` / `hud_label` / `bar_track` | `#111328` at 92 % / `#2C3260` / `#B8BDE6` / `#22264A` | HUD cards; `Ui.row` labels and `Ui.hint` use `hud_label` |
| `scrim` / `scrim_opaque` / `scrim_rail` / `editor_scrim` | 55 / 78 / 85 / 58 % of `#0A0B1E` | Behind screens, without blur, behind the pause column, behind the HUD editor |
| `tooltip_background`, `menu_background`, `divider`, `slot_*`, `dim` | see design-language.md 2.1 and 2.6 | For the tooltip, container and slot steps |
| `rarity_*` (12), `mc_dark_blue` `mc_dark_green` `mc_dark_aqua` `mc_yellow` | see design-language.md 2.7 | Item names and edges; tuned `§` colours. `mc_dark_blue` is `#7787FF`, one step above the spec, because the 97 % tooltip over snow measured 4.49 : 1 |
| `<level>_top` / `<level>_bottom` | `surface_sunken`, `surface`, `surface_raised`, `surface_hover`, `surface_selected`, `accent`, `slot_hover` | The lighting stops of each level (below) |
| `highlight_*`, `shade_bottom`, `shade_sidebar`, `lip_sunken`, `inner_shadow` | white 4 to 26 %, black 18 to 40 % | Top highlights and shades |
| `edge_top`/`edge_bottom`, `hud_edge_*`, `button_edge_*` | white 12 → 4 %, 12 → 2 %, 8 → 2 % | Glass edges |
| `shadow` / `glow` / `key_light` | black / accent 22 % / accent 10 % | Drop shadows on screens (never the HUD); hover glow and key light (later steps) |
| `guide`, `chip_quiet`, `strip_divider`, `contact_ring`, `aurora_a`/`aurora_b` | see design-language.md 2.8 | Editor guides and strip, the optional card outline, the aurora (later) |

Numbers (all of section 2.8, names in `ThemeTokens`): `radius_small` 2, `radius` 3, `radius_hud` 4,
`radius_large` 5, `radius_toggle` 5; `gap_xs`…`gap_xl` 2/4/8/12/16; `pad_control` 6, `pad_panel`
8, `pad_sheet` 8; `row_height` 16, `control_height` 20, `hud_row` 9, `hud_row_gap` 3;
`hud_padding` 6 × `hud_padding_v` 4, `hud_label_gap` 8, `hud_min_width` 96, `hud_meter` 3 (the
HUD card anatomy that reads these lands with step 3); `hud_opacity_min` 80;
`surface_text_shadow` 0; `light_mid_stop` 45; grain peaks `grain_*` (tenths of a percent);
shadow alphas `shadow_*` (percent); text sizes `text_caption` 8 … `text_display` 20; durations
`duration_fast` 80, `duration` 120, `duration_slow` 160, `duration_exit` 80 ms, `help_delay` 350,
`notice_hold` 2600; ambient `drift_period` 10000, `drift_amplitude` 10 and the shimmer, halo and
aurora numbers for later steps.

**Contrast test (fails the build).** `core/src/test/.../ThemeContrastTest` runs the table of
design-language.md 2.9 for every built-in theme with every accent choice (WCAG 2.2 ratios through
`core.ui.Contrast`): text on every surface, accent text, ink on the accent, the knob, every status,
rarity and server colour, and HUD text on a card at the 80 % floor over snow, sky, lava and a
cave. A translucent screen surface is measured over the theme's opaque scrim over snow, the
hardest backdrop. Round 2: every row is measured against the flat colour **and both lighting
stops** of the surface (the top stop is the worst case for light text; the accent's top and
bottom stops for the ink and the white knob, per accent choice), and HUD text also on the card's
`surface_top` stop. A new token value that is hard to read cannot be merged.

## Type (round 2; font since round 5)

Our UI text is **Oxanium** (OFL; Marc's round 8 pick; before it Space Grotesk, his round 5 pick, option A of
[font-candidates.md](design/overhaul/font-candidates.md)), drawn through the game's own TrueType
font loader at the exact screen size (design-language.md section 3). *Round 5:* the files are
`font/oxanium/` Medium and SemiBold (`tools/fonts/bake.py oxanium`: tabular figures,
subset); the font ids are `skyblockultimate:ui_<r|m|sb><size>_x<oversample>` and each weight draws
one cut heavier (Regular text in Medium); text on our surfaces gets a soft indigo edge one device
pixel down-right (`UiFonts.edge`). The Inter notes below are history:

- **Files:** `platform/src/main/resources/assets/skyblockultimate/font/inter/` holds Regular,
  Medium and SemiBold, baked by `tools/fonts/bake.py` (fontTools) from the official Inter 4.1
  release: tabular figures (`tnum`), the tailed `l` (`cv05`) and serifed `I` (`cv08`) frozen into
  the default glyphs, +0.016 em on every advance, subset to Latin plus our symbols (57 KB each
  instead of 410 KB), hinting kept, `ofl.txt` beside them.
- **Definitions:** the Gradle task `generateFontDefinitions` writes
  `skyblockultimate:inter_<r|m|sb><size>_x<oversample>` for sizes 8, 9, 10, 12, 14, 18, 20 and
  oversample 1 to 8: a `ttf` provider at that size followed by a `reference` to
  `minecraft:default`, so characters Inter lacks (Hypixel's icons, `❤`) come from the game font in
  the same line.
- **`TextStyle`** (`core.ui`): weight and size in GUI pixels. `Painter.text(text, x, y, style, …)`
  and `TextMeasurer.width(text, style)` take the same style, so drawing and measuring use the same
  font id. The older `(scale, bold)` forms map to it (`TextStyle.of`): bold is Medium, scale is
  size. Named styles: `BODY` (Regular 9), `MEDIUM` (Medium 9), `CAPTION`, `CHIP`, `CARD_TITLE`,
  `TITLE`, `TITLE_LARGE`, `DISPLAY`.
- **Drawing** (`MinecraftPainter`, `platform/ui/UiFonts`): the font rasterised for the current
  device pixels per GUI pixel (GUI scale × any HUD scale), its origin snapped to a whole device
  pixel, never under a pose scale. Text over the world gets a 1 device-pixel shadow at 60 %.
  Widths differ by a pixel between scales, so the HUD re-measures every widget on a GUI scale
  change.
- **Appearance › Font:** *Smooth* (Inter, default) or *Game font* (the bitmap font at the round 1
  metrics). The game font is also used automatically when the Inter definitions did not load
  (checked every 2 s); `/sbu status` shows "UI text: …".

## Blocky shapes (round 8)

Marc, round 7: "I like the blocky buttons more for everything than I do the smooth edges ones".
Every surface we draw in Overhaul and Lite, and our own screens in Classic, has **square corners, a
1 px bevel (light top and left, dark bottom and right) and a dark outline**. What separates the
looks is the finish: Overhaul keeps Oxanium, lighting gradients and grain; Lite is flat with
the game font.

- `Surfaces.blocky(theme)` says whether a theme is blocky (token `blocky`); `Surfaces.pixel(theme)`
  whether it is also flat (Lite, Classic). Use `blocky` for shape, `pixel` for finish.
- `Surfaces.round(theme, r)` is 0 in a blocky theme: never pass a radius to a painter directly.
- `Surfaces.control(...)` draws anything that can be pressed: outline, a 2 px dark base, the lit
  face on it. Its `offset` moves the face (+1 sunk, -1 raised) and a sunk face flips its bevel. It
  returns the face's top, so the label moves with it.
- `Themes.blocky(theme)` gives the blocky version of a theme (Classic's for our own screens).
- Chest menus, chat, boss bars, the NPC box, the tour and the game's own buttons, sliders, tabs and
  fields read the same tokens (`bevel_light`, `bevel_dark`, `pixel_outline`).

## Surfaces (round 2)

`core.ui.Surfaces` builds every surface from the `Painter` shading primitives (design-language.md
4.5); painters without a primitive draw the flat round 1 look:

| Primitive | `Painter` method | In the game (`MinecraftPainter`) |
| --- | --- | --- |
| Vertical gradient, three stops | `fillGradient` | The game's gradient fill per row of the rounded shape, split at the middle stop |
| Horizontal gradient | `fillHorizontalGradient` | The same, turned a quarter |
| Gradient outline | `strokeGradient` | Per piece of the rounded outline |
| Grain | `grain` | `skyblockultimate:grain` tile sprite (128 × 128 two-sided high-passed noise from `tools/ui/textures.py`) at one texel per screen pixel |
| Drop shadow | `shadow` | `skyblockultimate:shadow` nine-slice (48 × 48, Gaussian), scaled so the falloff spreads past the edge; four rounded layers if the sprite fails |
| Drifting signature gradient | `driftGradient` | Recorded once; its midpoint moves on replay with `ambientDrift()` |
| Radial light | `radialLight` | `skyblockultimate:light` sprite (64 × 64 soft white disc from `tools/ui/textures.py`) stretched over the ellipse and tinted; nothing if the sprite fails |

Recipes, all from tokens: `Surfaces.fill(kind, …)` (lighting gradient through the flat colour at
45 %, grain, the 1 px top highlight inset by the radius with fading ends; sunken wells get the
bottom lip and, from 12 px tall, the inner shadow), `glassEdge` (the flat `border` in themes
without it), `hudEdge` (`hud_border` plus the glass tint), `sheet` (two-layer shadow, fill, the
static signature-gradient highlight when frontmost, bottom shade, glass edge), `floating`,
`floatShadow`, `dragShadow`, `signatureFill`. `ElementLayout` draws a `Box` by its background
token (`hud_background` is a HUD card: lit, 10 % highlight, grain only from 24 px tall, glass tint
over `hud_border`, never a shadow), and the default accent meter with `signatureFill`. The key
light is built for container panels (`ContainerLook.keyLight`, below). Not built yet: the hover
glow, the hero halo and the aurora (later steps).

### Containers and chest menus (sections 9.4 and 9.5)

`core.ui.ContainerLook` draws the container recipes; `core.item.MenuLook` decides per slot;
`platform/ui/ContainerStyle` gathers the slots and calls both from four optional mixins.

![SkyBlock Menu with the menu look](images/design-menu-skyblock.png)

- **Panel** where the vanilla texture was, at exactly the vanilla frame (so the area that counts as
  "outside" for a click is unchanged). The chest is the frontmost sheet: `menu_background` lit from
  above, two-layer shadow, grain, the signature top highlight, bottom shade, glass edge and the
  **key light** (`key_light`, accent 10 %, centred 30 % across the top edge, clipped inside the
  rounded corners). In a SkyBlock menu the player inventory under the chest is a **supporting panel** 4 px below it:
  one step darker (`surface` to `surface_sunken`), 26 % / 36 % shadows, highlight at
  `support_highlight` 60 %, and a centred white `sheen` 3 % instead of the key light. The player
  vanilla chest stays one panel (9.4). The player inventory on its own is one frontmost panel with a sunken recess (`radius` 3) behind the player
  model and a drawn arrow where the crafting arrow was.
- **Wells** 17 × 17 centred in each 18 px cell (`radius_small`), so a hairline of panel separates
  neighbours: filled slots get the deep sunken well (inverted gradient, inner shadow, lip, grain);
  empty ones `slot_empty` with the gradient only, so items lead; Close, Go Back, the page arrows,
  Confirm and Cancel a raised `surface_raised` well; buttons on a confirmed `buttons` menu no well.
- **Hover** is the lit `slot_hover` well (11 % highlight, accent 14 % light inside its top
  (`slot_hover_light`), 1 px `slot_hover_edge` inset) drawn behind the item in place of vanilla's
  white squares. Instant, no glow.
- **Rarity tint** for items with a known tier: the tier colour rising from 0 at 40 % of the well to
  `rarity_floor` 16 % at its foot, plus a 1 px line at `rarity_floor_line` 45 %, inset 4 px with
  fading ends. Setting **Rarity color in slots**, on by default.
- **Titles**: a SkyBlock menu title in Title style `accent_text` (SemiBold 12, 14 on screens 640 px
  wide and up; the game font at its own size when Inter is off), a trailing `(2/5)` becomes a
  `text_muted` page indicator at the right, and a title too long for the row ends in "…"; a vanilla
  container title in the label style (Regular 9, `text_secondary`); the "Inventory" label is
  removed, and so is the player inventory's "Crafting" label (density first: the grid and its
  arrow say it), so that screen has no text. Every title shares the vanilla title's baseline (7 px below y 6), so a larger size grows
  up into the 17 px header strip and never crosses the panel edge or reaches the slots.
- **Menu search** (`MenuExtras`) lines its outline and dim up with the item, 1 px inside each slot
  widget, and skips hidden filler slots.
- **Filler** is hidden only when the data repository's `menus` data set lists the menu type and the
  slot, and the slot really holds a blank-named glass pane: no well, no item, no highlight, no
  tooltip; the click still goes to the server. Without that data (today) filler stays visible.
- Settings (Appearance): **Our look in SkyBlock menus** (off = "Use pack menus", the vanilla or resource-pack
  textures), **Glass panes in menus**, **Rarity color in slots**. The look is off with the `vanilla` theme.
- Nothing in a container animates, and nothing moves: slot positions, clicks, keys, tooltips,
  counts, durability, glint and the carried stack are vanilla's.


### Appearance settings

`/sbu settings appearance` (module "Appearance", feature "Custom look", `platform/ui/Appearance.java`)
changes the HUD live, without a restart: **Look** (Overhaul, Lite or Classic, below), **Theme**
(`modern`, `lite` or `vanilla`), **Main color**
(`indigo` `#7C74FF`, the default; `blue` `#6E8BFF`; `violet` `#9472FF`; `tide`, `moss` and
`graphite`, which turn the panels too; each sets `accent`,
`accent_hover`, `accent_pressed`, its lighting stops `accent_top`/`accent_bottom` (tuned per choice
so the white knob keeps 3 : 1 and the ink 4.5 : 1), `glow` and `key_light`; list in
`Themes.ACCENTS`), **Card opacity, %** (80 to 100, default 92; 80 is the floor the contrast test
measures), **Text only** (no card or edge, HUD text straight over the world with a shadow; harder
to read over snow), **Font** (*smooth* Inter or the *game* font), **Ambient motion** (the colour
loops of section 7.1; on by default) and **Reduce motion** (every duration 0 and the loops frozen
at phase 0; off by default) and **Color-blind safe colors** ([accessibility.md](accessibility.md); off by default).
Switching "Custom look" off returns to the built-in `modern`; those last two still count then.
The settings screen follows a change at once.

**Looks** (issue #191, [themes.md](themes.md)): one choice over these settings. Choosing a look
applies its preset from `assets/skyblockultimate/presets/appearance.json` (`platform/ui/Looks`,
`core.setting.LookPreset`) as one change, so the HUD re-themes once. Overhaul is the defaults;
**Lite** is the `lite` theme (`Themes.LITE`, round 6: the pixel version of `modern`'s indigo
palette, drawn the way the game draws its own GUI: the game font with its text shadow, square
corners, flat fills with no grain, key light, glow or soft shadow, a 1 px bevel inside every
raised surface (`bevel_light` top and left, `bevel_dark` bottom and right) and a pressed-in one on
wells, a 1 px `pixel_outline` outside panels, cards and tooltips, and pixel switches and sliders;
the theme number `pixel` turns the recipe on in `Surfaces`, `Toggle` and `Slider`) with Minecraft's own screens and inventory in the same skin (round 17), hearts and hunger, action bar and boss bar
left vanilla, and darker flat slot wells so empty slots still read; **Classic** is the `vanilla` theme, the
game font and every vanilla surface. Two new per-surface switches: **Inventory look**
(`appearance.surface.containers`: off keeps the inventory and plain chests vanilla while SkyBlock
menus stay ours) and **NPC dialogue box** (`appearance.surface.npc_dialogue`). The first-launch
tour (`platform/ui/WelcomeScreen`) asks for the look with a live preview; Settings ›
Appearance › **Tour** and `/sbu tour` open it again.

The `vanilla` theme defines every token with game-like values (square, no shadow, game text
shadow, the game's aqua accent), for players who want the HUD to look like Minecraft. It shares
the tuned rarity and server colours. Tests check that both themes define every token and pass the
contrast table; `lite` is tested the same way, with each accent drawn flat.

### Widgets

The interactive widgets in `core.ui.widget` paint with the state colours of design-language.md
6.2 and the round 2 surfaces: **Button** a lit `surface_raised` with a `text_secondary` label,
lit `surface_hover` and `text` under the pointer, `surface_selected` pressed, no border;
**Toggle** an 18 × 10 pill (`radius_toggle`): off is a `surface_selected` track with a faint inner
shade and a `text_muted` knob, on is the lit accent track with the round `knob_on` knob and its
1 px soft drop; **Slider** (round 6: smooth in Overhaul, pixel in Lite) a 4 gp pill track in
`surface_selected` with a flat `accent` fill and a round white knob (10 gp, 11 when hot) with a
soft shadow and an accent dot; in Lite a pressed-in 4 gp well with the accent in it and a square
bevelled 6 × 12 handle that moves in whole pixels, like the game's option sliders; **TextField** a deep `surface_sunken` well (inverted light, inner shadow, bottom
lip) with an `accent` line along the bottom and an `accent` caret when focused; **Choice** its
value in `accent_text`; **Panel** lit by its background token; the settings sheet
(`FillColumn`) is a full `Surfaces.sheet`. Disabled controls use `text_disabled` and sunken
tracks. Focus is a `focus_gap` line then a `focus_ring` line around the control. In the settings screen
every in-row control is row-tall (16 gp; see Settings screen below).

### Game UI (tooltips, chat, tab list, scoreboard, boss bar)

Feature "Game UI" (`appearance.game_ui`, module "Appearance", code in `platform/ui/vanilla/`)
restyles the parts of the screen the game draws itself, per design-language.md 9.6 to 9.10 and
the `tooltip-chat` mock. Every part has its own switch under `/sbu settings appearance`, and the
whole feature is off when the theme is `vanilla`. Every hook is an optional mixin
(`require = 0`): if one does not apply, or a part throws once, that part goes back to the game's
own drawing for the session and `/sbu status` and the game test report it.

- **Server colours** (`core.ui.ServerColors`, design-language.md 2.7): the sixteen `§` colours
  map to theme tokens (rarity colours for `§6 §5 §9 §a §d §c §b`, `text` for `§f`, and so on);
  `§8` is `text_muted` in tooltips, `hud_label` on HUD cards and `text_secondary` in chat. Hex
  colours are kept. Every code reaches 4.5 : 1 on `tooltip_background` (tested). Setting
  **Original server colours** (off) turns the remap off everywhere.
- **Tooltips** (on): `tooltip_background` lit like a floating surface, `float` shadow and glass
  edge, a 2 gp top edge in the item's rarity colour (read from the rarity line) and a header band
  of that colour at 16 % fading out. The name is Inter SemiBold in the rarity colour, lore Inter
  Regular (server bold becomes Medium), empty lore lines are 4 gp gaps. Lines that come from our
  own features (prices and the like, marked with the tray insertion) go to a footer tray with
  labels left and values right in Medium; more than three rows show two plus a `Shift` keycap
  and "N more", and holding Shift shows them all. Lines are split at the width that comes to
  200 gp of Inter (`TooltipMixin`); a line still wider is wrapped again in Inter, balanced so a
  wrapped last line never holds a single word. Item tooltips attach 12 gp right of the hovered
  slot (left when there is no room); keyboard-focus tooltips keep the game's positioner. Very
  tall lore drops the tray first, then closes lines up to 10 gp.
- **F3** (Clean): one board in the scoreboard's style, everything on Shift ([f3.md](design/f3.md)).
- **Panel behind chat** (on): one `hud_background` rect, radius 3, lit only, behind the visible lines
  and as wide as the longest of them, at the player's chat background opacity, instead of a black
  bar per line. The plain grey "System" tag bar that every Hypixel line carries is not drawn (it
  cut the backing's edge); the not-secure, modified and error tags still are. Chat text stays in the game font; its colours go through the table.
- **Our player list** (on): the tab list becomes a HUD sheet 8 gp from the top, `radius_large`, nearly
  opaque (97 %, so boss bars never show through), 11 gp rows (9 gp when a full column would not
  fit the screen), with
  Hypixel's columns kept (headings such as "Players (4)" in Medium `text_muted`, player rows with
  their face, name and level right-aligned, `Label: value` rows split into label and value). The
  ads above and below are hidden unless **Ads in the player list** is on. Our HUD layer draws under the tab list.
  A list objective, a list without Hypixel's layout (a plain server list keeps its pings), or a
  list too large for the screen falls back to the game's drawing.
- **Our scoreboard** (on): the sidebar becomes a HUD card at the vanilla place: blank lines,
  the website and the date and lobby id line are dropped (**Date and server on it** shows them again;
  Density first: the real date is nothing a player reads there), the SkyBlock date and time lines
  are dropped while our clock card is live on the HUD, the title only with **Scoreboard title**,
  `Label: value` lines and the location become rows. *Round 5 (Marc: "clean up a lot, far
  fancier"):* in Overhaul the card is lit with its float shadow and the signature highlight along
  the top; a header carries the location after a map symbol in `accent_text` Medium, the SkyBlock
  time on the right and the date under it in `hud_label`, then a hairline; Purse (or Piggy) after a
  coin in the server's gold, Bits after a diamond in aqua, and the objective (the line after
  "Objective") after a target, symbols instead of words; other `Label: value` lines stay label and
  value. Lite keeps the plain label and value card; Classic draws the game's scoreboard.
  *Round 8:* Glass is neutral frosted glass (`FrostedGlass.draw` puts the blurred world behind any
  unrotated rectangle), square, with words instead of symbols.
  *Round 12 (now):* every look uses **Receipt**; Cleaned Hypixel, Ledger, Place header, Tiles and
  Header receipt are the other choices (`core.ui.board.BoardLook`). Glass, Frame and the rest are gone,
  and `FrostedGlass` with them.
  *Round 10:* Overhaul's own style is **Frame** (`SidebarStyle.Style.FRAME`); Glass stays a choice.
  *Round 7:* Overhaul's own style was **Glass** (stacked time and date, outlined top-lit text;
  design-language.md 9.9), and Lite draws the game's own scoreboard like Classic unless the
  player picks a style.
- **Potion effects** (off, round 5: "never displayed"): the effect icons at the top right and the
  effect boxes beside the inventory are not drawn, in every look, and take no room in the HUD
  placement. **Potion effects** under Game UI brings them back (`HudMixin.extractEffects`,
  `EffectsInInventoryMixin`, both optional).
- **Boss bar** (on): a `bar_track` with a fill in our palette (pink, purple and blue use the
  signature gradient; red, green, yellow and white use danger, success, warning and
  `text_secondary`), 1 gp notches, the name in Inter Medium with a shadow. The action bar keeps
  the game font with its colours remapped.

Not built yet: the duplicate-message ×N chip, timestamps and the open-chat panel and input
field (9.7), the scroll for very tall lore (9.6), the hotbar, XP and hunger restyle (9.10), and
the keycap letter spacing. HUD widgets anchored to the sidebar still measure the vanilla size.

![Tooltip with the footer tray folded](design/overhaul/game-ui/tooltip.png)
![Tab list sheet](design/overhaul/game-ui/tablist.png)
![Chat backing, scoreboard card and boss bars](design/overhaul/game-ui/hud.png)

## Components (`api.ui.Ui`)

| Component | Anatomy | Example |
| --- | --- | --- |
| `card(title, rows…)` / `card(header, rows)` | `hud_background` panel, 6 × 4 padding (the 1 px `hud_border` edge inside it), `radius_hud` 4, at least 96 wide, no elevation, no header bar; rows 3 px apart and stretched to the widest | every widget |
| `header(itemId, title, trailing)` | Optional plain title: 12 px item icon, title in `hud_label`, a value or chip pushed to the right, one row gap above the rows | `Farming 42` + `61%` |
| `row(label, value[, tone])` | `text_secondary` label left, Medium value right-aligned, at least 8 px apart | `Copper    12,480` |
| `value(text[, tone])` | A Medium value, for a header's right side | `61%` |
| `row(label, Span…)` | Value made of spans, for muted units | `38` + `/h` |
| `itemRow(itemId, label, value[, tone])` | 9 px icon, label, right-aligned value. The icon never stands alone (round 8; it replaced round 5's icon-only `symbolRow`). Pass `item.iconId()` for an item, so a pet shows its own picture | `Pests  4`, `Wheat/h  77k` |
| `symbolRow(label, value[, tone])` | A currency: the symbol Hypixel or the wiki gives it (from `Symbols`), its word, the value. With "Symbols without words" on, the word goes | `✿ Sowdust 287,461` |
| `costRow(label, amount, currency, tone)` | A price in a currency other than coins, with that currency's symbol at the amount | `Upgrade  ✿ 5,000` |
| `worn(pieces)` | The player's own model in four pieces of armor (helmet to boots), 40 x 72 in a sunken well; icons where it cannot be drawn. **One per frame**: put it in a hover card, never in a list | the hover card of the [Wardrobe overview](prices.md#wardrobe-overview-itemswardrobe) |
| `itemRow(itemId, label, Span…)` | The same with a value of spans | coin + `Profit/h` + `462k` |
| `choices(options, chosen)` | Round 5: a strip of short options, the chosen one on `accent_soft` in `accent_text` Medium, the rest quiet labels | `Insta · Order · NPC` |
| `meter(progress[, tone])` | 3 px pill across the card, 4 px under the last row, the signature gradient (drifting) for the accent, a 0.5 px top shade | skill, RNG, contest |
| `chip(text, tone)` | Soft tone fill, tone text (Tone.text(): `accent_text` for the accent), radius 2, 3 × 1 padding | `Boss`, `+412k/h` |
| `line(text)` / `hint(text)` | A sentence in text / muted colour | notices, "+3 more" |

### Words on cards (round 8, Marc: "use words to help label what things are")

A player who has never opened the settings must know what every number is from the card alone.
A `Ui.row` takes the whole width: never put a chip beside one in the same `Element.row`, it lands outside
the panel. A guess is `~12`, a lower bound `12+` (the HUD font has no `≈` or `≥`), a distance `12 m`.
Every widget needs preview values, and a card that shares its default place with others uses `takesTurns`.
`HudCardsTest` (project `testkit`) builds every card with its preview values and fails when a row with
a number has no word, a length of time does not say which way it runs, a rate does not name what it
counts, or a card has no panel (`Ui.card`). It also writes `testkit/build/hud-cards.txt`, every row of
every card as text: read it when you add or change a card, the rest of these rules is for your eyes.
`./gradlew :platform:runClientGameTest -PsbuCards` takes pictures of every card in about a minute.

1. **Every number has a word on its row.** Either its label ("Profit/h  1.2M") or a unit word next to
   it ("3 spots", "42 HP"). An item icon is decoration beside the word, never instead of it. The one exception is the
   player's own choice "Symbols without words" (`appearance.game_ui.symbols_only`), for currencies only.
2. **A row is one label and one number.** A second number after ` · ` is fine only when it carries its
   own word or unit ("148 · 412/h", "12 of 20 · 8 to cap"). Otherwise it gets its own row.
3. **Money, XP, health and damage are named.** A large number (`k`, `M`) next to a thing's name says
   what it is: `Hyperion  18.2M coins`, `Thunder  8M HP`, `Session XP  +2.1M`. Names of things
   (an item, a mob, a player) never count as a label for a number.
4. **Times say which way they run.** Countdown: `in 4m 10s` (something will happen) or `42s left`
   (something will end). Past: `3m ago`. Duration: a label with "time", "avg" or "best" in it. Never
   a bare `4m 10s`.
   Numbers are written one way (tested): `3/4`, `40s`, `14 m` for metres, `2.3M` for millions, `×12` for
   a count. A badge (`Ui.chip`) starts with a capital and is as wide as its words.
5. **One word per idea,** the same on every card:

| Idea | Words | Not |
| --- | --- | --- |
| Earned minus spent | `Profit`, `Profit/h`, `Profit/run` | Coins, Total, Money, /h |
| What items would sell for | `Value` (`Value/h`) or a `coins` unit | Worth, a bare 251.4k |
| Spent | `Cost` | Costs, Spent |
| Since the counter was reset | `This session` as label, or `Session` before the noun (`Session XP`, `Session profit`) | Total, Run |
| All time | `All time`, or `Best …` for a record (`Best hit`, `Best time`) | Best alone, PB, Max, Record |
| Mean | `Avg …` with the noun (`Avg kill time`) | avg alone |
| Per hour | the noun with `/h` as label (`Kills/h`), or the unit on a second number (`148 · 412/h`) | Pace, Rate, Speed, a row called "/h" |
| Until the next one | `To level 43`, `To tier 10` + what is missing (`3,250 crops`) | Next, Left alone |
| Time until something | `Next … in`, `Ready in`, `Full in`, or the thing's name + `in 4m` | a bare time |
| Time until something ends | `Time left`, or `42s left` | Remaining, Left |
| Since the last rare one | `Since last <drop>` + `312 kills` | Dry, Drought, Since |
| Distance | `12 m` with a space (`12m` is twelve minutes), `away` or an arrow when the row does not say it is a distance | 12m, blocks |
| Share of a whole | `62% of reels`, `To level 43  62%` | a bare second % |

6. **Short.** Labels one to three words, no colon, sentence case, the number as short as it stays
   true (`1.2M`). A row stays under about 34 characters. A longer row becomes two. The two most useful
   rows come first (the HUD shows two), and both must make sense without the rows under them.
7. Labels are quiet (`hud_label`), values bright; a unit word after the number is quiet too.

A card whose rows are all empty and that has no header is `Element.EMPTY`, so the widget hides
and the stack under it closes the gap (with a glide). **Density first (spec, 9.11):** the live HUD
shows a card's first `HudWidget.rows()` lines (1 or 2, `Ui.DEFAULT_ROWS` = 2) and drops the rest
without a word; a line with a `warning` value is kept ahead of a quiet one, and a meter stays with
its line. While the **HUD details key** (Left Alt, rebindable, held) is down, every card shows up to
four lines and folds the rest into `+N more`. The editor shows a card as the HUD does. A one-line card is
17 px high, two lines 29, three 41. Cards stacked with
`Placement.below` share the widest card's width, with the same gap between all of them; a hidden card in
between does not split the stack. Cards still at their default spot never overlap: `CardFlow` moves the
later one down, then into the next column (a card the player placed never moves). Opacity (80 to 100 %) and Text only come from the
Appearance settings (above).

**Hover in the open chat (round 5).** While the chat is open the pointer can rest on a card: the
card opens like the details key (up to four lines), gets a hairline in the accent, and its content reads
`HudWidget.HOVERED` as true, so it can show a control (the Garden card's price source strip). A
widget built with `.onClick(…)` also shows a small tab with a chevron under its foot ("it opens
further") and a left click runs the action: client-side only, never a message to the server. The
Garden card's click cycles the price its `Profit/h` counts at: Bazaar insta-sell (default; NPC on
Ironman), Bazaar sell order, NPC (`garden.farming.price_source`).

![Round 5: the Garden card hovered in the open chat, Sell order chosen](design/overhaul/round5/hud-hover.png)
![Round 6: the scoreboard styles, Overhaul picks Fade and Lite picks Pixel](design/overhaul/round6/scoreboard-styles.png)

## When active

Every card except the clock shows **When active** (design-language.md 9.11, "Show"): it fades out
over `duration_slow` after 10 s (`HudWidget.IDLE_SECONDS`) without a change of one of its
activity values, and fades back in over `duration` when one changes. A card with a `warning`
value, and every card while the details key is held, always shows. The player switches a card
to **Always** with the Show button on the editor's selection bar; the choice is saved per card
(and per island scope) in `hud_layout.json` as `"show"`.

Defaults today: the clock card (`everyday.event_timers`, the next two events; the date and time
only with the details key, since the sidebar shows them) is Always; the skill card (one row,
`Farming 1.2M/h`) and the island card (Garden, Mining, Dungeon, Slayer or Fishing, two rows) are
When active; Coins, Cookie and Forge are off until the player adds them in the editor. A Garden
visit shows 3 cards covering 7.7 % of the game-test window (6.1 % at 480 × 270).

![Holding the details key](images/design-hud-details.png)
![After 10 s idle: the clock stays, and the Garden card because Pests 4 is a warning](images/design-hud-idle.png)

## Motion

| What | Duration | Curve (CSS cubic-bezier) | Effect |
| --- | --- | --- | --- |
| Widget appears | `duration` 120 ms | .2, .8, .2, 1 | Fades in while it slides its last `SLIDE_CARD` 12 px from its side of the screen (from below in the middle), 200 ms |
| Widget disappears | `duration_exit` 80 ms | .4, 0, 1, 1 | Fades out towards that side (old content kept for the fade); a card that takes its exact place cross-fades instead |
| Widget gains or loses a line | `CARD_MS` 200 ms | ease-out | Unrolls or closes to its new size (`SizePainter`) |
| Value changes after 2.5 s or more | `RISE_MS` 220 ms | ease-out | The new value rises 3 px into place (`ListChange`); countdowns stay still |
| Meter | 160 ms | ease-out | The fill travels from the length on screen |
| World mark or guide line | 160 ms in, 120 ms out | linear | Fades (`MarkFades`); one that moves or is handed on never flickers |
| Widget moves (stack reflow, context change) | `duration_slow` 160 ms | .2, .8, .2, 1 | Glides to the new place |
| Editor opens | `duration` 120 ms | enter curve | Chrome and canvas fade in, `editor_scrim` tints in |
| Status toast | 2.6 s, last 0.4 s fading | linear | Under the editor bar |
| Drag | none | | Follows the pointer exactly |

Time comes from `AnimationClock` (steps clamped to 100 ms). Reduced motion, or a theme with
durations of 0, makes everything instant. Item icons cannot be faded, so they appear once a fade
passes 60 %. Hit boxes and layout are at the final place from the first frame; only the picture moves.

**Menus move (round 8).** Smoothness comes from movement now, not from shapes. The kit is
`core.ui.anim.Motion` (durations and curves), `Mover` (a spring in closed form: it can be
retargeted mid-way and keeps its speed) and `core.ui.widget.Feel` (press and hover of one control).

| What | Constant | Movement |
| --- | --- | --- |
| Button, row, tab pressed | at once | The face sinks 1 px and its bevel flips in the same frame |
| Button released | `RELEASE_MS` 180 | Springs back past rest and settles |
| Hover | `HOVER_MS` 110 | The face rises 1 px and lights up |
| Switch, sliding tab pill | `SWITCH_MS` 220 | Travels with a slight overshoot (`SNAP`), the knob stretched while fast |
| Menu opens | `OPEN_MS` 240 in all | The sheet rises, rows and buttons follow in a short stagger (`Motion.assemble`) |
| List opens or closes | `duration_expand` 220 (Lite 180) | Rows unroll with a spring, the name first; a second click turns them around where they are |
| Page changes (tour) | `PAGE_MS` 200 | The new page slides in from the side it is on |
| Chest menu, dropdown | `POP_MS` 140 | Slides 12 px; unrolls. The search box and buttons beside a menu move with it |
| Panel beside a menu | `PAGE_MS` 200 | Slides 12 px in from its side; glides when it changes place or size |
| Tab list | `POP_MS` 140 | Comes down its last 12 px; the HUD fades back when it closes |
| Wheel scroll, page keys | about 100 ms | The list is scrolled at once, its picture follows (`Glide`) |
| Command wheel | `PAGE_MS` 200 | Tiles open out from the middle; the chosen one leans out 3 px |

Rules: input acts on the first frame, always, and hit boxes never move with the drawing; every
movement can be interrupted; pass every offset through `Motion.px(value, pixel)`, which gives whole
pixels in Lite and Classic and quarter pixels in Overhaul; reduced motion makes all of it instant;
no allocation per frame. `gradlew :platform:runClientGameTest -PsbuMotion` films each of them on a
held clock into contact sheets (`screenshots/sbu-r8-motion-*.png`): judge new motion from one.

**Five styles of motion (round 18, Marc's pick from the round 8 lab).** The tables above are **Slide**, the default.
`appearance.style.motion` swaps the character of all of it; `core.ui.anim.MotionStyle` is the one place that knows how,
as plain arithmetic, and `AnimationClock.style()` hands it to whatever moves.

| Style | Menus and pages | Rows and parts | HUD cards | Switches, buttons | Chest menus (a nudge) |
| --- | --- | --- | --- | --- | --- |
| `slide` | Glide in from the left, fading | One after the other from the left | From their side | Slight overshoot | 12 px from the left |
| `snap` | Cut open from the middle line, two lit edges, no fade | A short hop | A short hop from their side | Stop dead | 5 px from the left |
| `spring` | Jump up from below, past their place, and swing back | The same, staggered | From their side, past it and back | Swing | 8 px from below |
| `drop` | Fall from above and bounce once | Land from the bottom up | Fall, and fall on when they leave | Land with weight | 10 px from above |
| `page` | Uncovered from the edge, a shade and a light on the fold | Uncovered in turn | Uncovered from their side | Stop dead | 10 px from the right |

Every style starts at 0, ends exactly at rest, passes its rest by at most `MOST` (a fifth of the way) and takes 80 to 350 ms
for what the calm motion does in 110 to 240. New motion asks the style and never checks which one it is: `Mover` already
does, a sheet or a part of one is drawn between `Entrance.open` or `part` and `Entrance.end`, anything else uses `way`, `solid`,
`x` and `y`. A page of ours that closes to the game leaves in its style for 110 ms (`Leaving`): the screen itself is gone at
once, and the slide closes at once as it always did. A screen with a clock of its own follows the HUD's (`AnimationClock.follow`).
`-PsbuMotion` also films each style: `sbu-r8-motion-style-<id>-*.png`, and `styles-options.png` for the tiles of the tour.

**Ambient colour (round 2, section 7.1).** One `AmbientClock` (owned by `HudHost`, on
`AnimationClock` time, in 20 Hz steps) gives every loop the same phase; `MinecraftPainter`
exposes it as `ambientDrift()`, a sine from -1 to 1. Built now: the signature gradient on HUD
meters, whose midpoint drifts ±10 % over 10 s. It stops at phase 0 with Ambient motion off or
Reduce motion on, and holds while the window is unfocused. Shimmer, the rise sweep, the hover
glow, the hero halo, the aurora and the combat freeze come with step 9.

## HUD editor

![The HUD editor](images/design-editor.png)

Overhaul look (design-language.md 9.13, mock `docs/design/overhaul/mocks/hud-editor.png`):

- **World:** `editor_scrim` is 58 % in Overhaul and Lite and 50 % in Classic (round 8), so cards and
  controls are the brightest things on screen.
- **Strip** (round 8: 20 high, controls 16): Undo, Redo | scope chip (only when scoped) | Keys and the
  accent `Done`, each an icon and a word. It takes the spot along the top, then the bottom, that covers
  the least of the cards, the scoreboard, the boss bar and the hotbar, preferring the centre, and only
  moves when the new spot is clearly better. It never moves during a drag; the controls fade back
  while a card is held.
- **Selection bar:** one bar beside the selected card, on the first free side (below, above, right,
  left), with the card's **name**, − scale % +, Show, lock and hide. Icons name themselves on hover.
  Hidden while dragging.
- **Widget drawer:** slides in from the left edge behind a tab that says `Widgets` and takes a free spot
  on the edge. It is as tall as its rows and comes in where it covers the fewest cards. Area rows are raised, a
  green dot marks a card on the HUD now, off cards are quieter. Tab or a click toggles it; it remembers
  its state and scrolls with the wheel (a thumb in its own gutter). It never lists the mod's own panels
  (`HudWidget.Builder.system()`). The wheel over a control never rescales the selected card, and only
  the frontmost surface under the pointer takes a click.
- **Canvas order:** the selected card is drawn last, so it is never under another card; cards are
  hit-tested and checked for overlap where they are drawn (held on screen at the edge).
- **Shortcuts sheet** (`?` or F1): keycaps and every key, the only place long help text appears.
- **Blocky (round 7, Marc: "I like how the blocky widgets look and want to use those instead in
  Lite and Overhaul"):** HUD cards in Overhaul are square with a 1 px bevel inside (`hud_bevel_light`
  top and left, `hud_bevel_dark` bottom and right) and a 1 px `hud_outline` outside, keeping the
  smooth font, the lit fill and the grain (`hud_blocky` = 1). The editor draws its strip, selection
  bar, drawer and switches from `Themes.blocky(theme)`: the same theme with no corner radius and
  that bevel and outline on raised surfaces. Lite was blocky already; Classic is unchanged. The
  selected card has no accent wash or glow any more: its ring and corner marks are the selection.
  The drawer has its `Widgets` title back.
- **Canvas** (round 8: one mark at a time): no edge at rest; on hover four thin corner marks; the
  selection is one `accent_text` outline with heavy square corners (none on a locked card) that snap in.
  The only tag is the position, while dragging. The other cards hold still during a drag and glide to
  make room after the drop (`CanvasMotion`); a dragged card lifts with a drag shadow. Snap guides have
  square end caps, sit over a dark underlay and pass under the cards, so they never cross a value. Only
  cards on the HUD now are drawn (round 5); an idle or hidden card shows only while picked in the drawer.

## Settings screen

Overhaul look (design-language.md 9.12, mock `docs/design/overhaul/mocks/settings.png`; how it is
built: [ui-toolkit.md](ui-toolkit.md#settings-screen)):

![Settings screen](images/design-settings.png)

- **Sheet:** 448 × 238 centred at 480 × 270 (544 × 276 from 640 gp wide), the full
  `Surfaces.sheet` treatment, over the blurred world with the two drifting aurora glows in the
  margin. No title bar, header or footer: beside the search the bar holds `Tour`, `Widgets & rules`,
  `Keys`, `Sounds` and the close cross, the same in every area and search. Only a window too small for
  all of them shows each where it belongs.
- **Three levels in one list (round 7, Marc: "a list of all the titles of the things you can edit
  and then expands into what those things are and then those can expand into even more detail"):**
  no sidebar. The search field and the close cross sit in a raised bar along the top; under it the
  list opens on the **areas** (level 1: a raised bar each, name in `text` Medium, a drawn chevron, `n of m on` in
  `text_muted`). A click opens an area in place and closes the one before; its **features** follow
  (level 2: name, one-line description under it in `text_muted`, the switch on the right). A click
  on a feature row opens **its settings** under it (level 3), indented, with a 1 gp accent guide
  line down the left of each open level. An area of one feature opens it at once. Search lists the
  matches under a `Results` label (no count), grouped by area name; nothing found is only
  `No matches` with `Clear`.
- **Same in every look (round 8):** Overhaul, Lite and Classic share one layout, blocky in all
  three. Level 3 rows read like level 2 ones: name, one line under it, the control at the right.
  A description without room for one line takes two and its row grows by 9 gp; the control and the
  chevron stand in the middle of the row. A choice whose names would run into each other in the room
  beside its label is a dropdown instead of a strip.
- **Motion:** rows unroll with the list spring (`duration_expand`), the chevron turns, and the list
  scrolls the opened heading to the top when its block would not fit. Reduced motion opens at once.
- **Keyboard:** Up and Down move through rows, Right or Enter opens, Left closes (from a setting,
  it goes back to its feature), Escape clears the search, then closes the open feature, then the
  screen. `/` and Ctrl+F focus the search; Down from the search goes into the open area.
- **Rows:** every in-row control is row-tall (16 gp): switch, segmented choice (116 gp, one left
  edge), dropdown, slider with its value, text and colour fields. The whole row is a target.
  Changed values show the drawn `↺` reset mark. There is no strip at the bottom (round 8): the list
  runs to the sheet's foot, and the quiet `Undo` sits in the top bar after the first change.
- **Preview:** from 640 gp wide, a 150 gp window through the sheet with the open feature's HUD card
  at its real size. No card, no window (the rows keep the width).

### Every sheet of ours

- **One way out:** `CloseButton`, a 20 × 20 drawn cross at the top right, and Esc does the same. No
  Done and no Back. Steps are the exception: the tour (and the styles opened from it) has Back at the
  bottom left and its one primary button at the bottom right. The HUD editor keeps Done.
- **One backdrop:** `Backdrop` draws the game's blur, `scrim` over it (`scrim_opaque` at blur 0) and the
  grain; the aurora is for the settings only. The looks, the styles and the HUD editor show the HUD
  they change, so they keep the light `editor_scrim` without blur.
- **One title:** `TextStyle.TITLE` in `accent_text`, top left.
- **One search field:** `TextField.searchGlass()` with "Search" and the `/` hint, 20 gp tall.
- **Tabs:** names without boxes; the open one in `text` over a 2 gp line in the signature gradient as
  wide as its name.
- **A chosen option** is lit (`surface_selected`, `text`); the accent fill is for ON and for the one
  primary button, 20 gp tall, at most 26.

## Game menus (title, pause, options)

Built for design-language.md 9.1 to 9.3 in `platform/ui/VanillaMenus` (layouts) and
`platform/ui/VanillaSkin` (drawing), called from the optional mixins in `platform.mixin.skin`.
One switch, **Appearance → Game menus** (`appearance.style.vanilla_menus`, on), turns all of it
off; the `vanilla` theme also keeps the game's look. **Splash text** and **Realms button** are
separate switches, off by default.

- **Title screen:** the game's own buttons moved into one centred column 200 wide (Singleplayer,
  Multiplayer as the primary button with the hero halo, Options and Quit side by side, language and
  accessibility icons beside them); 35 % scrim, the two aurora glows, 4 % grain, a 24 gp footer
  fade, and one footer line `Minecraft 26.4 · Skyblock Ultimate` with the copyright on the right.
  Buttons from other mods are kept, styled, under the column.
- **Pause menu:** a context line (`Hypixel · Garden`, or the world name), then Back to game
  (primary), Options, Mod settings, a 12 gp gap and Disconnect / Save and quit, left-aligned at
  x = 24 over the darker `scrim_rail`. **More** expands in place (one second column when it would
  not fit) to every other native action and other mods' buttons; it is remembered for the session.
- **Every vanilla screen** in `net.minecraft.client.gui.screens` (not inventories, chat or
  advancements): buttons, sliders (2 gp track and thumb under the label), checkboxes, text
  fields, tabs, list backgrounds and selections, thin scroll bars, list separators as one
  `divider`, screen titles in Title style left on the list edge, list group headers and key bind
  names in Inter. Sodium's, Mod Menu's and every other mod's screen keep their own look.
- **Safety:** nothing is rebuilt: buttons are only moved and relabelled in English ("Options"
  for "Options..."), their actions stay the game's. Each hook that throws turns itself off for the
  session (the vanilla look returns) and shows in `/sbu status` under `game menus`.
- **Mouse buttons:** Minecraft 26.4 numbers the left button 1 (SDL). `platform/ui/MouseButtons`
  converts game buttons to toolkit buttons in every screen of ours.

![Title screen](images/design-title.png)
![Pause menu](images/design-pause.png)

## Where we stand

| Against | Before | Now |
| --- | --- | --- |
| SkyHanni (text lines, optional background) | level | ahead: cards, hierarchy, tones, motion |
| Skyblocker (fancy tab HUD, status bars) | behind | ahead on HUD widgets; their tab HUD is still richer than anything we draw from the tab list |
| SBO | level | ahead |

Checked in screenshots from the client game test (`gradlew :platform:runClientGameTest`,
`sbu-gametest-design.png`, `sbu-gametest-editor.png`, `sbu-gametest-settings.png`, and for round 2
`sbu-gametest-round2-hud-scale2/3.png`, `sbu-gametest-round2-settings-scale2/3.png` and the game
font fallback `sbu-gametest-round2-*-game-font.png`; for the HUD overhaul the editor with a real
mouse selection, drag, drop, scale, Show and widget list: `sbu-gametest-editor.png`,
`-editor-drag.png`, `-editor-dropped.png`, `-editor-scaled.png`, `-editor-show.png`,
`-editor-widgets.png`; for density first the real feature cards on a Garden visit:
`sbu-gametest-hud.png`, `-hud-details.png`, `-hud-idle.png`, with checks for 3 cards, 1 or 2 rows,
under 8 % of the screen, the details key and When active; for menus
`sbu-gametest-menu-*.png`, `sbu-gametest-chest.png` and `sbu-gametest-inventory.png`; for the game
menus `sbu-menus-title.png`, `-pause.png`, `-pause-more.png`, `-options.png`, `-video.png`,
`-keybinds.png`, with real clicks on Back to game, Options, Mod settings, More and an action under More). The test also checks that Inter loads, the
ambient clock moves and stops with both switches, and that a real click on the Font choice
switches the text path. The Game UI parts are in `sbu-gametest-ui-hud.png` (chat, scoreboard,
boss bars), `sbu-gametest-ui-tooltip.png` and `-tooltip-shift.png` (a SkyBlock-like sword hovered
with the real cursor, with and without Shift) and `sbu-gametest-ui-tablist.png` (80 tab entries in
Hypixel's four columns). The three looks are in `sbu-looks-<look>-hud.png`, `-tooltip.png`,
`-chest.png`, `-chat.png` and `-tour.png`, the tour's steps in `sbu-looks-tour-*.png`. Not yet seen
on Hypixel itself.

## Rules for new widgets

- Build with `Ui`. No `BoxStyle`, no raw colours, no `Element.panel` in features.
- No title row and no chip by default (density first): the rows name themselves. Put the one or
  two rows that matter most first; everything after them shows only with the details key.
- `HudWidget.Builder`: `.rows(1)` for a one-line card; `.activity(keys…)` names the values whose
  change wakes the card (leave out countdowns and decaying rates, or it never goes idle);
  `.show(Show.ALWAYS)` only for the clock (and for tools such as alerts and notices);
  `.hiddenByDefault()` when the default HUD would pass 3 cards. Nothing the sidebar already shows.
- Give realistic preview values so the editor shows a filled card.
- Default placement: general widgets stack in the left column (`Placement.below` the previous);
  island widgets share the slot under the sidebar, since only one island shows at a time.

**Short numbers** come from `api.text.ShortNumber`: `999`, `1.2k`, `52k`, `4.5B`, one decimal at most, halves up,
no trailing zero, and `1M` instead of `1000k`. Do not write another formatter, except where a number must round
one way only (what is left in a bottle, a boss's health bar).

## Icons and symbols (#1607)

- **An item shows its own picture.** Pass its SkyBlock id. Hypixel's item list draws it, and `core/item/Pictures`
  adds 1,135 things that list leaves out: essences, runes, dyes, shards, trophy fish, mobs, pests (`SKYBLOCK_PEST`), menu bags. Never pick a vanilla item that looks about right.
- **Forms of an icon id:** `minecraft:x`, a SkyBlock id, `PET:TYPE`, `glint:x` (enchanted), `A|B` (B while A cannot be drawn),
  `Ui.COIN`, `Ui.SOWDUST`.
- **Currencies** stand in one table, `api.ui.Symbols`: purse, bits, gems, brass (once copper), sowdust, motes, pelts, North Stars,
  medals and the rest. A new one is a line there, and the scoreboard and every `symbolRow` has it. Facts come from the wiki
  pages and our own recordings; no wiki file is shipped.
- **No icon beside a word that says the same**, except currencies and rows that are about one item.
- **Rebuild the pictures** with `tools/icons/build_pictures.py`: arguments are NotEnoughUpdates-REPO, SkyHanni-REPO (both MIT) and
  Hypixel's item list. The notices are in `pictures.LICENSE.txt` beside the table.
- Checked by `PicturesTest`, `BoardLookTest` and the game test (`-PsbuScoreboard`, every design with symbols only).
