# Round 2: shading and texture

Marc's round 1 feedback: the mocks are closer, but he wants **more shading and texture, and maybe
a slight gradient animation on the colours**, still clean, minimal and "less is more". The
indigo-violet palette stays. Round 1's spec ([design-language.md](../../design/overhaul/design-language.md)
§4.4) is deliberately flat: "Elevation (lightness, no shadow)", the `shadow` token is off, and the
accent gradient is only on meters. This note is about how to add depth without making it look tacky.
It ends with recipes for our palette and how each one maps onto the 26.4 GUI renderer.

Visual references are only well-regarded game UIs and premium apps. No Minecraft mods or clients
are used as references.

Palette used below: surfaces `s0 #0B0C1D` (sunken), `s1 #111328` (surface), `s2 #1A1D3A` (raised),
`s3 #23274C` (hover), `s4 #2D325E` (selected); accent `#7C74FF`; gradient `#5B8CFF` → `#A66BFF`.

---

## 1. What the reference UIs actually do

| Reference | What gives it depth | What it avoids | Source |
| --- | --- | --- | --- |
| **Apple visionOS** | One glass material. Depth comes from **specular highlights on the edges** and soft shadows, which show a window's scale and position. **Darker material separates sections; lighter material marks what you can interact with.** Vibrancy (primary, secondary, tertiary) keeps text readable on glass. | Opaque blocks, hard borders, more than one material per window | [WWDC23 "Design for spatial user interfaces"](https://developer.apple.com/videos/play/wwdc2023/10076/), [HIG Materials](https://developer.apple.com/design/human-interface-guidelines/materials), [Create with Swift on legibility](https://www.createwithswift.com/ensuring-interface-legibility-and-contrast-in-visionos) |
| **Linear** (2024 redesign) | Elevations (background, panel, dialog, modal) are **generated in LCH**, so each step is a perceptually even lightness change. Early explorations used **opacities of white and black** for elevation. The chrome colour was reduced to look more neutral. Later refresh: softer borders, subtler separation in dark mode. | Saturated chrome, heavy borders | [How we redesigned the Linear UI](https://linear.app/now/how-we-redesigned-the-linear-ui), [Behind the latest design refresh](https://linear.app/now/behind-the-latest-design-refresh) |
| **Raycast** | Multi-layer shadows with **inset highlights** (borrowed from macOS window chrome). Card borders around `rgba(255,255,255,0.06)`. A double ring (outer 1 px light ring plus inner 1 px dark ring) for elevated cards. Keycaps get a tiny vertical gradient (`#121212` → `#0D0D0D`) plus inset shadow. *Values come from unofficial reverse-engineered write-ups, so treat them as approximate.* | Big gradients on surfaces; colour carries the brand, surfaces stay neutral | [Raycast: A fresh look and feel](https://www.raycast.com/blog/a-fresh-look-and-feel), [unofficial Raycast design notes](https://design.hagicode.com/designs/raycast/) |
| **Destiny 2** | Dark, mostly flat translucent panels over a blurred or dimmed scene; thin 1 px rules; slight scale on hover. Praised because the menus look good without slowing navigation. *The visual details here are from observation; no primary source on its materials was found.* | Textured frames and bevels (the original Destiny menus were reworked late in development for being cluttered) | [GamesRadar on Destiny 2's menus](https://gamesradar.com/destiny-2-menu), [GDC: Tenacious Design and the Interface of Destiny](https://gdcvault.com/play/1023107/Tenacious-Design-and-The-Interface) |
| **Valorant** (5.08 UI overhaul) | Riot "increased the screen's contrast, pushed colour values, and **simplified our shape language**". Motion design was added for flow. | Ornament; it is flat with high contrast | [Preview the future of VALORANT's interface](https://playvalorant.com/en-us/news/game-updates/preview-the-future-of-valorant-s-interface/) |
| **Ghost of Tsushima** | "Light HUD, yes. HUD-less, no." HUD elements appear only when they are relevant, and "all HUD serves a purpose". | Permanent clutter | [TechRadar interview](https://www.techradar.com/news/ghost-of-tsushima-interview-nature-sprawls-in-ps4s-epic-samurai-swan-song), [GamesBeat](https://gamesbeat.com/ghost-of-tsushima-how-u-s-dev-sucker-punch-is-making-the-ultimate-samurai-game/2) |
| **Death Stranding** | Minimal animation, one soft blue colour scheme, text-led layouts. The restraint is what makes it look distinct. | Typical "futuristic" glow and chrome | [TheGamer: games with stylish UIs](https://www.thegamer.com/games-with-stylish-great-user-interfaces-ui-hud-menus/) |
| **Forza Horizon 5** | Redesigned UI praised for being quicker to navigate. Large tiles with clear hierarchy. | FH4's menu depth (three layers to start driving) | [Windows Central review](https://www.windowscentral.com/forza-horizon-5-launch-time), [RacingGames.gg](https://racinggames.gg/article/forza-horizon-5-will-fix-these-frustrations-from-fh4) |
| **Halo Infinite** | One design language ("VISR OS") across menus, HUD, weapons and vehicles. Reception of the menus was mixed, so it is a reference for consistency only, not for look. | (Counter-example: players called the final menus flat and "beta-like") | [Halo Waypoint: Inside Infinite Oct 2021](https://www.halowaypoint.com/news/inside-infinite-october-2021), [Pure Xbox](https://www.purexbox.com/news/2022/07/bungie-designer-shows-off-awesome-halo-5-and-halo-infinite-ui-concepts) |
| **Returnal** (counterpoint) | A strict palette. The team avoided "fancy gradients, transitions or effects" on purpose. | Gradients altogether | [PlayStation Blog: Unpacking Returnal's UX design](https://blog.playstation.com/?p=348960) |

**What they have in common:**
1. Depth comes from **light**: an edge highlight and a lighter surface where you can interact. It
   does not come from texture or ornament. Shading is a **few percent** of lightness, not a visible
   ramp.
2. **One material per screen.** Hierarchy comes from stepping the lightness of that material
   (visionOS, Linear).
3. **Colour is kept for the brand and for state**; surfaces stay near-neutral (Linear, Raycast,
   Valorant).
4. **Motion is slow, sparse and purposeful.** Nothing shimmers for its own sake. Returnal and Death
   Stranding show that restraint is part of why they are praised.
5. Texture, where it is used, is **film grain at the edge of perception**. Its main job is to
   break up gradient banding on dark 8-bit surfaces, not to be seen.

## 2. Grain and banding (why texture is not just decoration)

A dark gradient on an 8-bit display has very few levels. For example, `s1`'s recipe below spans
about 6 to 10 levels per channel. Over a 200 px sheet that gives visible bands 20 to 30 px wide on
a good monitor. A grain layer dithers the bands away. Guidance from the web:

- Fix banding with the **smallest noise that removes it**. One tutorial steps noise up 1 to 2 % at
  a time until the bands disappear and warns that heavy grain makes a surface look like sand
  ([Envato Tuts+](https://photography.tutsplus.com/tutorials/how-to-add-noise-and-grain-in-after-effects--cms-41486)).
- Lowering grain opacity makes it less visible and also less effective against banding. Fine grain
  works better than coarse grain (fine noise, `baseFrequency ≈ 0.97`, in the
  [Frontend Masters "Grainy Gradients"](https://blog.master.dev/grainy-gradients/) article).
- Grain should be **static**. Animated grain makes small text shimmer.
- Unity's film grain is luminance-based and tied to the screen pixel, not to world texels
  ([Unity Grain](https://docs.unity3d.com/Packages/com.unity.postprocessing@3.4/manual/Grain.html)).

**Important for us:** the grain must be drawn at **one texel per screen pixel** (scale
`1 / guiScale`), not per GUI pixel. If each texel covers a 2×2, 3×3 or 4×4 block, it reads as
Minecraft pixels, which is exactly the "pixely" look Marc rejected.

## 3. Recipes for our palette

All alpha values are for the default theme. "White n %" means `#FFFFFF` at that alpha drawn over the
surface, and "black n %" means `#000000`. Every recipe is subtle by design: screenshot it and tune
it, but do not double the numbers.

### 3.1 Surface fill: vertical gradient, top lighter

Rule: **top = the level mixed 40 % toward the next level up; bottom = the level mixed 30 % toward
the level below.** That is roughly a 3 to 4 % lightness range across a panel, which reads as light
from above, not as a visible gradient.

| Level | Flat (round 1) | Top stop | Bottom stop |
| --- | --- | --- | --- |
| Sunken `s0` (slot, field, track): *inverted*, darker at top | `#0B0C1D` | `#090A17` | `#0D0E20` |
| Surface `s1` (sheet, panel, HUD card) | `#111328` | `#15172F` | `#0F1125` |
| Raised `s2` (sidebar, button, tooltip) | `#1A1D3A` | `#1E2141` | `#171A35` |
| Hover `s3` | `#23274C` | `#272B53` | `#202447` |
| Selected `s4` | `#2D325E` | `#313665` | `#2A2F59` |
| Accent fill (primary button, active toggle) | `#7C74FF` | `#867FFF` | `#7068E6` |

Keep the round 1 alpha values (`menu_background` 96 %, HUD 88 to 92 %, and so on). The gradient
changes only RGB.

### 3.2 Top inner highlight: the most important single detail

A 1 px line inside the top edge, inset horizontally by the corner radius, **fading to 0 over the
outer 15 % on each side** (centre at full strength). This is the "specular edge" of visionOS and
the inset highlight of Raycast.

| On | Alpha at centre |
| --- | --- |
| `s1` surface, HUD card | white 7 % (`0x12FFFFFF`) |
| `s2` raised | white 9 % (`0x17FFFFFF`) |
| `s3` hover / `s4` selected | white 11 % (`0x1CFFFFFF`) |
| Accent fill | white 22 % (`0x38FFFFFF`) |
| Focused or active panel (optional signature) | accent gradient `#5B8CFF` → `#A66BFF` at 35 % (`0x59`) instead of white |
| Sunken `s0` | none on top; a **bottom** 1 px "lip" of white 4 % (`0x0AFFFFFF`) instead |

### 3.3 Edge: a glass border, not a hard line

Use a 1 px stroke with a **vertical gradient**: white 10 % (`0x1AFFFFFF`) at the top and white 3 %
(`0x08FFFFFF`) at the bottom. Light seems to catch the top edge, and the bottom edge fades into the
shadow. It replaces the flat `border` token on sheets, popovers and HUD cards. Inside panels, the
round 1 rule stands: no borders.

For HUD cards over bright scenery (snow, sand, sky), add an optional **outer 1 px contact ring** of
black 30 % (`0x4D000000`). This is Raycast's double ring, and it keeps the card's edge visible
without a big shadow.

### 3.4 Inner shadows

- **Sunken wells** (slots, text fields, meter tracks, slider tracks): a 3 px vertical gradient from
  black 40 % (`0x66000000`) at the top inside edge to 0, plus the 4 % bottom lip from 3.2. Together
  they read as "pressed in" without any border.
- **Buttons and raised cards:** no inner shadow. The darker bottom stop from 3.1 already does the
  job. A bottom inner shade would look like a 2010s bevel.

### 3.5 Drop shadow (screens only, never the HUD)

This uses a pre-blurred 9-slice texture, `shadow.png`: 48×48 with a 12 px Gaussian falloff, white
with alpha, tinted black.

| Element | Tint alpha | Offset | Spread past the edge |
| --- | --- | --- | --- |
| Sheet / dialog | 45 % | y +2 gp | 10 gp |
| Popover, dropdown, tooltip | 32 % | y +1 gp | 6 gp |
| Dragged HUD card in the editor | 40 % | y +3 gp | 8 gp |

Fallback without a texture: four stacked rounded rects expanding by 1, 2, 3 and 4 gp, at black
10 %, 6 %, 4 % and 2 %.

The HUD gets no drop shadow. It sits over the moving world, where a shadow reads as dirt. The
contact ring from 3.3 is enough.

### 3.6 Grain

- **Texture:** `grain.png`, 128×128, *two-sided*: each texel is either white or black, with alpha
  `|n| · 255`, where `n` is blue noise (or Gaussian noise clamped to ±1) with a mean of 0. Because
  it is two-sided, it does not lift the surface's average brightness. Blue noise gives a finer, more
  even grain with no clumps.
- **Draw:** one texel per screen pixel, static, over the surface fill and under highlights, icons
  and text.
- **Strength** (tint alpha multiplier):

| Surface | Grain alpha |
| --- | --- |
| Scrim / large full-screen backdrop | 8 % |
| `s0` sunken, `s1` sheets and panels | 6 % |
| `s2` to `s4` | 5 % |
| HUD cards (small, over the world) | 4 % (off by default for cards shorter than 24 gp) |
| Accent fills | 3 % |

Tune by screenshot between **3 % and 8 %**. If you can point at the grain at arm's length, it is too
strong.

### 3.7 Animated colour, slight and purposeful

Marc asked for "maybe even slight gradient animation". These three uses stay inside "less is more":

1. **Meter shimmer** (XP bar, boss bar, HUD meters, which already use the gradient): the fill is
   sampled from a looping 3-stop ramp `#5B8CFF` → `#A66BFF` → `#5B8CFF`, laid over **twice the
   meter width** and translated left-to-right over **10 s**, linear and looping. The colours move;
   the shape does not.
2. **Ambient aurora behind full screens** (settings, HUD editor, our menus): two soft radial glows
   drawn above the scrim and below the sheet. Glow A is `#5B8CFF` at 7 %, diameter 60 % of the
   screen height. Glow B is `#A66BFF` at 6 %, diameter 50 %. They drift on slow Lissajous paths
   (periods of 23 s and 31 s, amplitude 8 % of the screen), so they never visibly repeat. Use
   grain at 8 % over them; without it, radial gradients band badly.
3. **Focus ring breath:** the focus ring alpha eases between 70 % and 100 % over 2.4 s (sine) while
   an element keeps focus.

Rules for all three:
- Never animate the surface fills.
- Never animate the gradient on buttons or text.
- No hue rotation outside the two gradient stops.
- With **Reduce motion** on, all three freeze at phase 0. The aurora becomes static at its
  start positions.
- Animated elements are drawn in a per-frame layer, so the HUD's cached draw lists stay cached.

### 3.8 Elevation table, revised (replaces §4.4 "no shadow")

| Level | Fill | Highlight | Edge | Shadow | Grain |
| --- | --- | --- | --- | --- | --- |
| −1 sunken | `s0` inverted gradient | bottom lip 4 % | none | inner top 3 px, 40 % | 6 % |
| 0 backdrop | blur + `scrim` | none | none | none | 8 % + aurora |
| 1 surface | `s1` gradient | 7 % | glass 10 %→3 % | sheet 45 % (screens) | 6 % |
| 2 raised | `s2` gradient | 9 % | glass (popovers only) | 32 % (floating only) | 5 % |
| 3 hover / selected | `s3` / `s4` gradient | 11 % | none | none | 5 % |
| Accent | accent gradient | 22 % | none | none | 3 % |

## 4. Can the 26.4 GUI renderer do it?

`MinecraftPainter` draws every shape as a unit square via `graphics.fill` under the pose matrix.
Rounded corners come from `RoundedRect`, which splits the shape into rows with coverage alpha.

| Effect | How | New pipeline or shader? |
| --- | --- | --- |
| Vertical gradient | Vanilla's GUI rect render state takes a top colour and a bottom colour (`fillGradient` in earlier versions). Confirm the method name on 26.4's `GuiGraphicsExtractor`. For **rounded** shapes, `RoundedRect` already emits rows, so give each row the colour lerped at its y (or a gradient per row). That is no extra cost. | No |
| Horizontal gradient (highlight fade, meter) | Draw the vertical gradient under a pose **rotated 90°** (`Matrix3x2fStack.rotate`), or split it into two quads (fade in, fade out). A custom GUI element render state with four vertex colours also works. | No |
| Gradient stroke (glass edge) | The stroke's rows and columns from `RoundedRect.stroke`, each coloured by its y. | No |
| Grain | A texture in our own namespace, `assets/skyblockultimate/textures/gui/sprites/grain.png`, with a GUI sprite `.mcmeta` `{"gui":{"scaling":{"type":"tile","width":128,"height":128}}}`, drawn with `blitSprite` under `pose.scale(1/guiScale)` so 1 texel = 1 screen pixel. Rounded corners: draw the grain through the same `RoundedRect` rows, one blit per row with matching UVs (only the corner rows are extra quads), or skip the corner rows (at ≤ 6 % the difference is invisible). | No |
| Drop shadow | `shadow.png` as a GUI sprite with `"type":"nine_slice"`. | No |
| Aurora glows | One 64×64 radial-falloff sprite, stretched and tinted twice per frame. | No |
| Inner shadow, lip, highlight | Gradient rects. | No |
| Backdrop blur | Vanilla's menu blur already exists (we use it in round 1); no second pass. | No |

- **Sodium:** Sodium replaces terrain and entity rendering, not the GUI path, so none of this
  interacts with it.
- **Resource packs:** our sprites are in our own namespace. Hypixel's pack only overrides
  `minecraft:` assets, so it will not replace them by accident. A player pack can retheme them on
  purpose, which is a feature.
- **Cost:** per panel, about 2 gradient quads plus the corner rows, 1 to 3 highlight quads, 1 tiled
  grain sprite and 1 nine-slice shadow. That is trivial next to item rendering.
- **The later SDF corner pipeline** (docs/ui-toolkit.md) would fold gradient, edge, inner shadow
  and grain into one shader pass. That is nice to have, not needed for round 2.
- **Theme tokens:** add `surface_top` and `surface_bottom` per level, `highlight_alpha`,
  `edge_top` and `edge_bottom`, `grain_alpha`, `shadow_alpha`, `aurora_a` and `aurora_b`, and
  `motion_shimmer_period`, so the high contrast option can zero grain and aurora and make surfaces
  opaque.

## Recommendations

1. **Light from above on every surface:** a vertical gradient from "40 % toward the next level" at
   the top to "30 % toward the level below" at the bottom (e.g. `s1` `#15172F` → `#0F1125`). That
   is about 3 to 4 % lightness, enough to read as shading without being visible as a ramp. Sunken
   wells invert it.
2. **Add a 1 px inner top highlight that fades at the ends** (white 7 % / 9 % / 11 % on
   surface / raised / hover, 22 % on accent fills). This one detail does most of the "premium"
   work in visionOS, Raycast and Linear.
3. **Replace flat borders with a glass edge:** a 1 px stroke from white 10 % at the top to 3 % at
   the bottom on sheets, popovers and HUD cards. Add an optional black 30 % outer contact ring for
   HUD cards over bright scenery. Inside panels there are still no borders.
4. **Add static two-sided blue-noise grain at 1 texel per screen pixel:** 6 % on panels, 8 % on
   backdrops, 4 % on HUD cards, 3 % on accent. It dithers gradient banding and gives the surface a
   tactile feel. It must never be GUI-pixel scaled, or it brings back the Minecraft-pixel look.
5. **Bring back shadows for screens only:** a pre-blurred 9-slice sprite at 45 % for sheets and 32 %
   for popovers and tooltips. Sunken wells get a 3 px 40 % inner top shadow. The HUD gets no drop
   shadow.
6. **Animate colour, never surfaces:** a 10 s looping shimmer of the `#5B8CFF` → `#A66BFF` gradient
   inside meters; two slowly drifting aurora glows (7 % and 6 %, periods of 23 s and 31 s) behind
   full screens; a 2.4 s focus-ring breath. All of them freeze under Reduce motion.
7. **Loosen the gradient budget by exactly one place:** the 1 px top highlight of the focused or
   active panel may use the accent gradient at 35 %. Buttons, toggles, sliders and text still never
   get it, so it stays our signature.
8. **Everything is feasible on the vanilla 26.4 GUI path** with no custom shader: per-row lerped
   colours in `RoundedRect`, a rotated pose for horizontal gradients, `tile` and `nine_slice` GUI
   sprites for grain and shadow. It is Sodium-safe and in our own namespace, so Hypixel's pack
   cannot override it.
9. **Put every value in theme tokens** (`surface_top/bottom`, `highlight_alpha`, `edge_top/bottom`,
   `grain_alpha`, `shadow_alpha`, `aurora_*`), so the mocks and the high contrast option are tuned
   in JSON. Then judge by side-by-side screenshots (flat round 1 vs. round 2) before committing to
   the numbers.
