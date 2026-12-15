# Motion and effects in Minecraft 26.4 GUI rendering

Research for the UI overhaul (purple-blue, clean, futuristic, "less is more"). What each effect costs, how it
is done on 26.4, and whether it survives Sodium, Iris, ImmediatelyFast and the Vulkan backend.

## What 26.4 gives us (checked in the mapped 26.4 jar, December 2026)

- GUI drawing goes through `GuiGraphicsExtractor` (extraction model: calls submit elements to a render state,
  `GuiRenderer` draws them later). Elements are sorted by scissor, then pipeline, then texture
  ([NeoForge 1.21.6 primer](https://docs.neoforged.net/primer/docs/1.21.6),
  [Fabric docs, 26.3](https://docs.fabricmc.net/develop/rendering/gui-graphics)).
- Methods present on 26.4 `GuiGraphicsExtractor`: `fill(GuiPipeline, ...)`, `fillGradient(x1, y1, x2, y2,
  top, bottom)` (vertical only), `blitSprite(...)` (nine-slice via sprite metadata), `nextStratum()`,
  `blurBeforeThisStratum()`.
- `GuiPipeline.of(Supplier<RenderPipeline>)` exists, so a mod can submit GUI quads with its own
  `RenderPipeline` (own shader) and they still sort and batch with vanilla GUI elements.
- `Screen` has `extractBlurredBackground`, `extractMenuBackground`, `extractTransparentBackground`;
  `Options.menuBackgroundBlurriness()` is the player's blur slider (0 to 10).
- Vanilla core GUI shaders are written as `#version 330` with explicit `layout(location = n)` and
  `#include <minecraft:dynamictransforms.glsl>` (so they compile for both the OpenGL and the experimental
  Vulkan backend). Our own shaders must follow the same conventions.

## Effects

### Background blur behind menus
- **How:** vanilla's `post_effect/blur.json` is 6 full-screen passes of a separable box blur (3 x horizontal +
  vertical). Triggered with `blurBeforeThisStratum()`; **only once per frame**, between strata
  ([primer](https://docs.neoforged.net/primer/docs/1.21.6)).
- **Cost:** full-screen, resolution-bound. It was a known frame-time problem at release
  ([MC-268902](https://bugs-legacy.mojang.com/browse/MC-268902), fixed 24w11a); the "No More Blur" mod exists
  because blur still ran at 0 % ([Modrinth](https://modrinth.com/mod/no-more-blur)). Fine on a desktop GPU
  for a menu that is open; not acceptable every frame on the HUD.
- **Pitfall:** mods that re-implement the blur instead of calling vanilla's break other screens
  ([FancyMenu #1665](https://github.com/Keksuccino/FancyMenu/issues/1665)). Blur+ ([Modrinth](https://modrinth.com/mod/blur-plus))
  shows the polish route: animate the blur/dim in, skip drawing when fully faded, never draw the gradient twice.
- **Compat:** vanilla path, so Sodium, Iris and ImmediatelyFast already handle it. Respect the player's
  blurriness slider; 0 must mean no blur pass.

### Gradients
- `fillGradient` is vertical, two colours, per-vertex: free (same cost as `fill`). Horizontal or diagonal
  gradients and gradient borders need either our own quads with per-vertex colours (cheap) or a shader.
- Banding is visible on large dark gradients with 8-bit colour; keep gradients small or low-contrast
  (a subtle top-lit panel, an accent edge), or add a 1-bit dither in a shader.

### Rounded corners: geometry vs SDF shader
- **Today:** `core.ui.RoundedRect` cuts a rounded rect into rows and draws edge pixels at partial alpha, all
  through `fill`. Correct, no shader, but many quads per corner and only pixel-level anti-aliasing at
  GUI scale (corners look stepped at scale 2).
- **SDF shader:** one quad per box; the fragment shader evaluates a rounded-box distance
  ([Inigo Quilez, 2D distance functions](https://iquilezles.org/articles/distfunctions2d/)) and uses it for
  fill, 1 px border, soft shadow and glow in the same draw, anti-aliased at framebuffer resolution (not GUI
  pixels). Libraries doing this on modern Fabric: [Brapi](https://modrinth.com/mod/brapi),
  [Spell Renderer](https://modrinth.com/mod/spell-renderer), AxolotlClient Rendering (ideas only).
- **Risk:** Modern UI dropped its "smart SDF shaders" for 26.1+ ([Modern UI](https://modrinth.com/mod/modern-ui)),
  a sign that custom GUI shaders churn with each Blaze3D change and with the Vulkan backend. Iris replaces
  world shaders, not GUI ones, but needs `IrisApi.assignPipeline` for any custom pipeline it might
  intercept (see [rendering.md](../rendering.md)). ImmediatelyFast batches HUD draws and has broken
  custom screens before ([ImmediatelyFast #512](https://github.com/RaphiMC/ImmediatelyFast/issues/512)); going
  through `GuiPipeline` (not our own render pass) keeps us inside its batching.
- **Cost:** an SDF quad is cheaper than the geometry path in vertex count; fragment cost is a few ALU ops per
  pixel. Negligible for menus and HUD cards.

### Soft shadows and glow
- Geometry: 3 to 4 expanding rounded rects at falling alpha. Cheap but stepped.
- SDF: `smoothstep` over the same distance field with a larger radius; one extra quad, smooth falloff.
  Glow = the same with the accent colour and additive-looking alpha. Keep both subtle (8 to 16 px, alpha
  under 0.35) or they read as "gamer RGB", the opposite of clean.
- Text: Minecraft's font has a hard 1 px drop shadow only. A soft text glow would need a shader on text,
  which we should not do (text pipelines are what Iris and ImmediatelyFast touch most).

### Hover and press feedback
- No GPU cost: per-element animated state (colour, 0 to 1 px lift, accent edge) from our existing
  `core.ui.anim` (`Easing`, `Tween`, `Spring`). Draw lists are cached, so only the animating element
  should be rebuilt.
- Durations from common design systems: 100 to 150 ms for hover and press, 200 to 250 ms for small
  transitions, 300 ms for panels; decelerate when entering, accelerate when leaving
  ([Material duration and easing](https://m1.material.io/motion/duration-easing.html),
  [Material customization](https://material.io/design/motion/customization.html),
  [Atlassian motion](https://atlassian.design/foundations/motion/applying-motion)).
- Press feedback must not wait on the animation: the click acts on mouse-down/up immediately.

### Screen open and close transitions
- Open: fade + 4 to 8 px rise with a decelerate curve, 150 to 200 ms; blur and dim fade in alongside
  (animate the dim alpha; the blur pass itself has no strength-per-frame control except the radius uniform,
  so fade the overlay over it). Close: 100 to 120 ms fade, or instant.
- Chest GUIs on Hypixel are reopened by the server for every page change; a transition on each reopen
  would feel slow. Animate only the first open of a container session, then swap content instantly.
- Never delay input or the server-side click: transitions are visual only.

### Reduce motion
- Already a setting (`appearance.style.reduce_motion`). With it on: no movement, scale or spring; fades
  capped at about 80 ms or instant; no pulsing or looping glow. This matches the intent of
  [WCAG 2.3.3, Animation from Interactions](https://www.w3.org/WAI/WCAG21/Understanding/animation-from-interactions.html).
- Also tie the default to the vanilla accessibility options where possible (blurriness slider 0 means no
  blur, "Darkness effect" and "Screen effect" scales low means calmer visuals).

## Sodium, Iris, Vulkan summary

| Effect | Path | Sodium | Iris | ImmediatelyFast | Vulkan backend |
| --- | --- | --- | --- | --- | --- |
| Menu blur | vanilla `blurBeforeThisStratum` | fine | fine | fine | fine (vanilla) |
| Vertical gradient | vanilla `fillGradient` | fine | fine | fine | fine |
| Rounded rect, geometry | many `fill` quads | fine | fine | fine | fine |
| Rounded rect / shadow / glow, SDF | own `RenderPipeline` via `GuiPipeline.of` | fine (GUI untouched) | assign pipeline, test | test with `hud_batching` on | must compile; test both backends |
| Hover, press, transitions | CPU animation only | fine | fine | fine | fine |

Sodium does not touch GUI rendering; the risks are Iris, ImmediatelyFast and the backend switch
([Vulcade notes on Vulkan and Iris](https://modrinth.com/mod/vulcade)).

## Recommendations for Skyblock Ultimate

1. **Use vanilla blur, never our own.** Call the vanilla blurred-background path on our screens, honour the
   player's blurriness slider (0 = no pass), and never blur behind HUD widgets.
2. **Pair blur with a purple-blue tinted dim** (accent-tinted navy at about 40 to 55 % alpha) that fades in
   over 150 ms; this does most of the "futuristic" look at zero cost.
3. **Build one SDF "panel" pipeline** in `platform` (`GuiPipeline.of` plus our own shader in vanilla's GLSL
   style): rounded fill, 1 px border, soft shadow and accent glow in one quad. Keep `RoundedRect` geometry
   as the automatic fallback if the pipeline fails to compile or a backend is unsupported.
4. **Register the pipeline with Iris by reflection** and test the stack Sodium + Iris + ImmediatelyFast
   (`hud_batching` on and off) and the Vulkan backend in the client game test before shipping it.
5. **Gradients sparingly:** a faint vertical top-light on panels and an accent gradient only on the active
   or selected element. No large dark gradients (banding).
6. **Shadows and glow stay subtle** (under 16 px, alpha under 0.35, glow only on focus or selection). Clean
   beats flashy; this is the main fix for "tacky".
7. **Motion tokens in the design system:** hover 120 ms, press 80 ms, small change 200 ms, panel or screen
   180 ms open and 110 ms close; decelerate in, accelerate out; one spring preset for drag in the HUD editor.
8. **Animate the first open of a chest GUI only**; page changes inside a Hypixel menu swap instantly so the
   mod never feels slower than vanilla. Input is never delayed by an animation.
9. **Reduce motion** turns off all movement and loops, caps fades at about 80 ms, and is on by default when
   the vanilla blurriness is 0.
10. **Budget:** whole mod UI under 0.3 ms per frame in a busy menu; measure with the self-test and keep the
    cached draw lists rebuilding only animating elements.
