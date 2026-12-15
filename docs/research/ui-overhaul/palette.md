# Palette research: a purple-blue theme for the UI overhaul

Research for the visual overhaul (Marc, 2026-12-15: "consistent purpley blue colour theme",
"clean, minimalistic", "futuristic"). Every contrast number below is a real WCAG 2.x ratio,
computed from the hex values with the relative-luminance formula
([WCAG 2.2, contrast minimum](https://www.w3.org/TR/WCAG22/#contrast-minimum)). Targets: body
text >= 4.5:1, large text and UI shapes >= 3:1. Minecraft's bitmap font is thin (1 px strokes at
GUI scale 1), so we aim higher: **primary and secondary text >= 7:1, muted text >= 4.5:1 on every
surface it can sit on, including hover.**

## 1. What the references do

| Theme | Base / surface | Text | Blue / violet accent | Takeaway |
| --- | --- | --- | --- | --- |
| [Tokyo Night](https://github.com/folke/tokyonight.nvim) (night) | `#16161E` / `#1A1B26` | `#C0CAF5` | `#7AA2F7` / `#BB9AF7` | Navy-indigo base, blue-tinted text; blue and violet as equal partners. Closest to what Marc asked for. |
| [Catppuccin Mocha](https://catppuccin.com/palette/) | Crust `#11111B`, Mantle `#181825`, Base `#1E1E2E`, Surface0-2 `#313244` `#45475A` `#585B70` | `#CDD6F4`, Subtext `#BAC2DE` `#A6ADC8`, Overlay `#9399B2`...`#6C7086` | Blue `#89B4FA`, Lavender `#B4BEFE`, Mauve `#CBA6F7` | Best-documented *level* system: 3 backgrounds, 3 surfaces, 3 overlays, 3 text levels. Pastel accents are soft; too soft for a game HUD over lava. |
| [Dracula](https://draculatheme.com/contribute) | `#282A36`, line `#44475A` | `#F8F8F2`, comment `#6272A4` | Purple `#BD93F9`, Pink `#FF79C6` | Purple-grey base is warmer; high-saturation semantic colours (`#50FA7B`, `#FF5555`) read well on dark but feel "neon", not clean. |
| [Rosé Pine](https://rosepinetheme.com/palette/) | Base `#191724`, Surface `#1F1D2E`, Overlay `#26233A` | `#E0DEF4`, Subtle `#908CAA`, Muted `#6E6A86` | Iris `#C4A7E7`, Foam `#9CCFD8` | Violet-tinted near-black and violet-tinted greys: the whole UI feels "purple" without purple fills. Muted `#6E6A86` on base is only ~3.4:1, too low for us. |
| [Radix Colors](https://www.radix-ui.com/colors) dark ([values](https://github.com/radix-ui/colors/blob/main/src/dark.ts)) | violet 1-2 `#14121F` `#1B1525`; indigo 1-2 `#11131F` `#141726` | violet 12 `#E2DDFE`, indigo 12 `#D6E1FF` | violet 9 `#6E56CF`, 11 `#BAA7FF`; iris 9 `#5B5BD6`, 11 `#B1A9FF`; indigo 9 `#3E63DD`, 11 `#9EB1FF` | The 12-step rule is the useful part: 1-2 app backgrounds, 3-5 component fills (normal, hover, pressed), 6-8 borders, 9-10 solid accent, 11 low-contrast text, 12 high-contrast text ([scale usage](https://www.radix-ui.com/colors/docs/palette-composition/understanding-the-scale)). Step 9 solids are too dark for text on dark; use step 11 for accent-coloured text. |
| [Tailwind](https://tailwindcss.com/docs/colors) indigo / violet | slate/zinc 900-950 | 50-200 | indigo-500 `#6366F1`, violet-500 `#8B5CF6`, 400s `#818CF8` `#A78BFA` | The classic "blue-to-violet" gradient is indigo-500 -> violet-500; on dark, the 400s are the readable text tints. |

Patterns all of them share: (a) the base is never pure black or grey but a hue-tinted near-black;
(b) surfaces step up in lightness by ~3-5 % per level, never by colour; (c) accent text uses a
*light* tint of the accent, while the saturated accent is kept for fills, bars and focus.

## 2. Current `modern` theme (baseline)

From `core/.../ui/Themes.java`: surface `#0D1524`, raised `#17243A`, hover `#1F3150`,
border `#30435E`, text `#F1F6FF` / `#BBCBE1` / `#8197B5`, accent `#69ADFF`.
Contrast is fine (text 16.8, muted 6.1 on surface, 4.36 on hover), but it is single-hue sky-blue
with no violet, and `text_on_accent` uses dark text on a light accent, which reads "web form" more
than "futuristic". White on `#69ADFF` is only 2.33:1, so the accent can never carry white text.

## 3. Three candidate palettes

All three keep one structure (token names match `Themes.java` so a switch is a data change):
`scrim -> surface -> raised -> hover`, one hairline `border`, three text levels, an accent
*gradient* with a readable text tint, four semantic colours.

### A. "Nebula" (indigo base, blue -> violet gradient) - recommended

| Token | Hex | Notes |
| --- | --- | --- |
| scrim (behind screens) | `#07080F` @ 60 % | darkens the world, keeps it visible |
| surface | `#111327` | panels, cards |
| surface_raised | `#181B33` | rows, inputs, header strip |
| surface_hover | `#212544` | hover, selected row (pressed: `#2A2F56`) |
| border | `#2E3358` | 1 px hairline, 1.51:1 vs surface (subtle on purpose) |
| text | `#ECEEFF` | 15.9 surface / 14.7 raised / 12.9 hover |
| text_secondary | `#B4B9DE` | 9.5 / 8.8 / 7.7 |
| text_muted | `#8A92C4` | 6.1 / 5.6 / 4.95 |
| accent gradient | `#5B8CFF` -> `#7C6BFF` -> `#A66BFF` | blue, iris, violet; bars, active tab underline, toggles, title glow |
| accent (solid) | `#7C6BFF` | 4.7:1 on surface: shapes only, not text |
| accent_text | `#A9B4FF` | accent-coloured labels and titles: 9.3 / 8.6 / 7.6 |
| text_on_accent | `#0B0A1A` | 5.0 on `#7C6BFF`, 6.2 on `#5B8CFF`, 5.8 on `#A66BFF` (white on `#7C6BFF` is only 3.9) |
| accent_soft | `#262A5C` | chip / selected fill |
| focus_ring | `#C8D0FF` | 12.2:1 |
| success | `#4FD6A8` | mint, 10.1 on surface |
| warning | `#FFC870` | amber, 12.0 |
| danger | `#FF6B8B` | rose (not tomato red; sits with violet), 6.7 |
| info | `#6CCBFF` | 10.1 |

### B. "Twilight" (more violet, warmer)

surface `#15112A`, raised `#1E1838`, hover `#282149`, border `#3A3060`; text `#F1EDFF` /
`#C4BAEA` / `#8E84BC`; gradient `#6E8BFF` -> `#8B6CFF` -> `#B07CFF`, accent_text `#C2B0FF`;
success `#5EE0B4`, warning `#FFCB7A`, danger `#FF7A9C`, info `#7AD3FF`.
Contrast on surface / raised / hover: text 16.0 / 14.7 / 13.0, secondary 10.1 / 9.3 / 8.2,
muted 5.4 / 5.0 / **4.40** (bump muted to `#968CC4` if it is used on hover), accent_text 9.6 / 8.8 / 7.8,
danger 7.4 / 6.9 / 6.1. Feels richer and more "purple"; risk: Epic items (violet) blend into the chrome.

### C. "Graphite" (near-neutral base, accent carries all the colour)

surface `#121218`, raised `#1A1A24`, hover `#232331`, border `#34344A`; text `#EEEEF6` /
`#B8B8CC` / `#868AA6`; gradient `#4F7BFF` -> `#6E64FF` -> `#8F5BFF`, accent_text `#B3A6FF`.
Contrast: text 16.2 / 15.0 / 13.4, secondary 9.6 / 8.9 / 7.9, muted 5.5 / 5.1 / 4.6, accent_text 8.7 / 8.1 / 7.2.
The cleanest and calmest (closest to Linear / Radix mauve), but the least "purple-blue" in
large areas; good as a "minimal" alternative theme.

## 4. Reading over the world (HUD cards)

HUD cards are translucent. Text contrast depends on what is behind them, so we composited
palette A's surface at different opacities over the worst backdrops and measured again:

| Opacity | White sky / snow | Day sky `#78A7FF` | Lava `#FF8A00` | Cave |
| --- | --- | --- | --- | --- |
| 72 % | text 6.4, muted **2.2** | 9.4 / 3.2 | 9.7 / 3.3 | 16.1 / 5.4 |
| 80 % | text 8.6, muted **2.9** | 11.1 / 3.7 | 11.5 / 3.9 | 16.1 / 5.4 |
| 88 % | text 11.4, muted 3.8 | 13.1 / 4.4 | 13.4 / 4.5 | 16.0 / 5.4 |

(Palette B gives the same numbers within 0.1.) Result: **primary text survives any opacity
>= 72 %, muted text never reaches 4.5:1 over white below ~92 %.** So HUD cards should use
`text` and `text_secondary` only (no muted text), at about 85 % opacity; Minecraft's 1 px text
shadow adds a little more separation. Keep the current `hud_background` idea, retinted:
`#111327` @ `D9` (85 %).

## 5. Minecraft and SkyBlock rarity colours, harmonised

Vanilla formatting colours ([Minecraft Wiki](https://minecraft.wiki/w/Formatting_codes)) are
full-saturation EGA colours. On a dark indigo surface three of them fail outright: dark purple
`§5 #AA00AA` (Epic) 2.9:1, dark red `§4 #AA0000` (Ultimate/Admin) 2.4:1, blue `§9 #5555FF`
(Rare) 3.6:1. Retuned to sit with the palette while keeping each rarity's hue, so players still
recognise it at a glance (contrast on palette A surface / raised):

| Rarity (code) | Vanilla | Harmonised | Contrast |
| --- | --- | --- | --- |
| Common (`§f`) | `#FFFFFF` | `#E8EAF6` | 15.3 / 14.1 |
| Uncommon (`§a`) | `#55FF55` | `#5EE08A` | 10.9 / 10.1 |
| Rare (`§9`) | `#5555FF` (3.6) | `#6E94FF` | 6.4 / 5.9 |
| Epic (`§5`) | `#AA00AA` (2.9) | `#B57BFF` | 6.3 / 5.8 |
| Legendary (`§6`) | `#FFAA00` | `#FFB547` | 10.4 / 9.6 |
| Mythic (`§d`) | `#FF55FF` | `#FF73D9` | 7.6 / 7.0 |
| Divine (`§b`) | `#55FFFF` | `#5EE3FF` | 12.1 / 11.2 |
| Special, Very Special (`§c`) | `#FF5555` | `#FF7A8A` | 7.3 / 6.8 |
| Ultimate, Admin (`§4`) | `#AA0000` (2.4) | `#F2566C` | 5.5 / 5.1 |

Notes: Epic `#B57BFF` sits close to the violet end of the accent gradient; keep the accent off
item names and use rarity colour only for item text, slot borders and tooltip edges. Remap these
only inside our own UI and tooltips we draw (a client-side visual change, allowed:
[hypixel-rules.md](../hypixel-rules.md)); chat keeps a user toggle, because some players
read vanilla colours by habit.

## Recommendations for Skyblock Ultimate

1. **Adopt palette A "Nebula"** as the new `modern` theme: indigo-tinted near-black surfaces
   (`#111327` / `#181B33` / `#212544`), hairline border `#2E3358`, text `#ECEEFF` / `#B4B9DE` / `#8A92C4`.
   Ship C "Graphite" later as the optional "minimal" theme; B only if Marc wants more purple.
2. **Accent is a gradient, not a colour**: `#5B8CFF -> #7C6BFF -> #A66BFF` for bars, toggles,
   active indicators and title glows. Add `accent_start`, `accent_end` and `accent_text`
   tokens; the renderer needs a two-colour (vertical/horizontal) gradient rect, which works without a shader.
3. **Accent text uses the light tint `#A9B4FF`** (>= 7.5:1 everywhere); the solid accent
   (`#7C6BFF`, 4.7:1) is for shapes only. Text on accent fills is dark `#0B0A1A`, never white.
4. **Separate by lightness, not lines**: three surface steps plus one 1 px hairline; no thick
   borders, no drop shadows heavier than `#000` @ 30 %. This is the main fix for "tacky".
5. **Semantic colours tuned to violet**: mint `#4FD6A8`, amber `#FFC870`, rose `#FF6B8B`,
   sky `#6CCBFF`; each has a `_soft` fill at ~18 % mixed into the surface for chips.
6. **HUD cards: 85 % opaque, primary and secondary text only.** Muted text drops to 2.2:1 over
   bright sky at 72 %; no muted text on in-world HUD.
7. **Harmonised rarity colours** (table in section 5) in our tooltips, item lists and slot
   borders; Epic, Rare and Ultimate need the change most (2.4-3.6:1 today). Keep a toggle for chat.
8. **Contrast is tested, not eyeballed**: add a unit test in `core` that loads every theme and
   asserts text >= 7, muted >= 4.5 on surface, raised and hover, and accent_text >= 4.5, so
   a later palette tweak cannot regress it.
9. **One focus colour** `#C8D0FF` (12:1) for keyboard focus and the HUD editor selection, so the
   accent gradient stays decorative and the focus state is unmistakable.
