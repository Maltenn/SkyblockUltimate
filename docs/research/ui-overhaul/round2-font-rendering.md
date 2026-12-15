# Round 2: rendering a smooth, professional font (technical)

Marc's round 1 feedback: the pixel Minecraft font has to go for our own UI; text should look
clean and professional, with more shading and a slight animated gradient. This note covers only
the technique: how to get smooth, crisp text into the Minecraft 26.4 GUI from `platform`. Other
mods were read for how they work, never for how they look. The Essential mod's own repository was
not opened.

Facts marked **(jar)** were checked in the mapped 26.4 client jar from our Loom cache
(`minecraft-merged-11758013b2-26.4.jar`) with `javap`, and in its shader sources. Everything else
is linked.

## 1. How vanilla text works in 26.4 (jar)

- `Font` draws glyphs from `FontSet`s; a `Style` picks the set by `FontDescription.Resource(id)`,
  so a mod can add its own font id (`assets/skyblockultimate/font/ui.json`) without touching
  `minecraft:default`.
- GUI text becomes `GlyphRenderState`s (a `GuiElementRenderState`) added with
  `GuiRenderState.addGlyphToCurrentLayer`. `GuiGraphicsExtractor.guiRenderState` is a **public
  field**, and `GuiRenderState.addGuiElement` / `addGlyphToCurrentLayer` are public, so a mod can
  submit its own element with its own `GuiPipeline` and texture, and it is sorted and batched with
  vanilla GUI elements.
- `GuiElementRenderState` is four methods: `buildVertices(VertexConsumer)`, `pipeline()`
  (`GuiPipeline`), `textureSetup()` (`TextureSetup.singleTexture(view, sampler)`) and
  `scissorArea()`, plus `bounds()` from `ScreenArea`.
- `GuiPipeline.of(Supplier<RenderPipeline>)` wraps a mod pipeline. The vanilla text pipeline is
  `RenderPipeline.builder(GLOBALS_SNIPPET)` with bind group layouts `PROJECTION`,
  `DYNAMIC_TRANSFORMS`, `SAMPLER0`, shaders `core/text`, `QUADS`, vertex format
  `POSITION_TEX_COLOR` (GUI variant) and `BlendFunction.TRANSLUCENT`. Some of the API moved to
  `com.mojang.renderpearl.api.*` in 26.4 (`GpuTexture`, `GpuSampler`, `FilterMode`,
  `BlendFunction`), so expect churn here every version.
- The `Globals` uniform block every pipeline with `GLOBALS_SNIPPET` gets already holds
  `GameTime` and `ScreenSize`. **An animated gradient needs no custom uniform.**
- `text.fsh` discards fragments with alpha < 0.1. Anti-aliased TTF edges lose their faintest
  pixels; our own shader should not do that.

## 2. Option A: vanilla `ttf` provider in our resources

What the 26.4 code does (jar):

- Glyphs are rasterised by **FreeType** (LWJGL `lwjgl-freetype 3.4.3-mojang-2.15.0`, FreeType
  2.14.3 headers), not STB any more. `TrueTypeGlyphProvider` calls
  `FT_Set_Pixel_Sizes(round(size × oversample))`, applies `shift` through `FT_Set_Transform`,
  and renders each glyph with `FT_Load_Glyph(FT_LOAD_RENDER)`, which means FreeType's default
  hinting and 8-bit grayscale anti-aliasing.
- Codec fields and defaults: `file`, `size` (float, default 11), `oversample` (float, default 1),
  `shift` ([x, y]), `skip` (string or list). The glyph is drawn at `1 / oversample` scale.
- Only the advance is used (`FT_GlyphSlot.advance`). **No kerning and no ligatures**
  ([Font definition](https://minecraft.wiki/w/Font_definition)). OpenType features such as
  tabular figures cannot be switched on.
- Glyphs go into 256 × 256 `FontTexture` pages sampled with **`FilterMode.NEAREST`**.

What that means on screen:

- The glyph bitmap is made once, at `size × oversample` pixels. It is pixel-exact only where
  `GUI scale × text scale × pose scale == oversample`. Anywhere else nearest sampling repeats or
  drops texel rows and columns: stems of uneven width, jaggy curves. During a scale animation it
  shimmers. This is the "blurry or jaggy at other scales" that everyone reports for TTF packs
  ([mcfonts TTF provider](https://mcfonts.readthedocs.io/latest/providers/ttf.html)).
- **A workaround that does work:** ship one font id per GUI scale (`skyblockultimate:ui_s1` …
  `ui_s6`, the same file with `oversample` 1 to 6) and pick the id from
  `window.getGuiScale() × textScale` when drawing. Each id gets its own atlas. FreeType rasterises
  lazily per glyph, so unused ids cost only the parsed font file (subset it to keep that small).
  At whole-number scales this gives hinted text at the exact device size, the same idea as Modern
  UI's "exact font size in device space" ([ModernUI-MC](https://github.com/BloCamLimb/ModernUI-MC)).
  Hinted advances differ a little between sizes, so the measurer has to use the same id as the
  painter, and layouts must rebuild when the GUI scale changes.
- Cost and compatibility: as vanilla text, it costs nothing extra, and Sodium, Iris and
  ImmediatelyFast already handle it. `Font.width(Component)` measures it, so
  `MinecraftTextMeasurer` barely changes. It also works inside vanilla `Component`s (tooltips,
  vanilla buttons).
- Limits that stay: no kerning (a modern sans looks loosely spaced on "AV", "To", "Ty"), no
  tabular digits unless frozen into the font file, only the hard 1 px vanilla shadow, one flat
  colour per glyph (no gradient), and it is not smooth while scaling.

## 3. Option B: our own MSDF/MTSDF glyph atlas and shader

How it works:

- A multi-channel signed distance field stores distance-to-edge in RGB. The shader takes the
  median of the three channels and turns it into coverage. Corners stay sharp at any
  magnification. **MTSDF** adds a true SDF in alpha, which gives soft effects (shadow, glow)
  from the same texture ([msdf-atlas-gen](https://github.com/Chlumsky/msdf-atlas-gen),
  [Red Blob Games, distance field effects](https://redblobgames.com/x/2404-distance-field-effects)).
- **Atlas generation offline**, with `msdf-atlas-gen` (MIT): `-type mtsdf -size <px per em>
  -pxrange <n> -charset <file> -format png -json <file> -yorigin top`. The JSON gives
  `metrics` (em-relative ascender, descender, line height), per-glyph `advance`, `planeBounds`
  (quad in em) and `atlasBounds` (pixels), and `kerning` pairs when the font's table is
  readable ([README](https://raw.githubusercontent.com/Chlumsky/msdf-atlas-gen/master/README.md)).
  Reports say it does not read every GPOS kerning format, so extracting kerning pairs with
  fontTools at build time is safer
  ([Red Blob appendix](https://www.redblobgames.com/articles/sdf-fonts/appendix.html)).
- Shader core, kept as simple as possible (our own code):

  ```glsl
  float median(float r, float g, float b) { return max(min(r, g), min(max(r, g), b)); }
  vec4 s = texture(Sampler0, texCoord0);
  vec2 unitRange = vec2(PX_RANGE) / vec2(textureSize(Sampler0, 0));
  float screenPxRange = max(0.5 * dot(unitRange, 1.0 / fwidth(texCoord0)), 1.0);
  float alpha = clamp((median(s.r, s.g, s.b) - 0.5) * screenPxRange + 0.5, 0.0, 1.0);
  ```

  `PX_RANGE` is a shader define. `fwidth` and `textureSize` mean no custom uniforms. Effects come
  from the same field: a soft shadow or glow uses `smoothstep` over `s.a`, an outline uses a
  second threshold, and weight can be nudged with a small threshold bias. Per-vertex colour gives
  a horizontal or vertical gradient across a whole run, and `GameTime` together with
  `gl_FragCoord.x` gives a slow moving highlight (Red Blob, same page).
- Small sizes: SDF text is softer than hinted raster text below about 14 device px, and Unity's
  TextMeshPro users fight that with a sharpness setting and bigger atlas sizes
  ([Unity forum](https://discussions.unity.com/t/sdf-vs-bitmap-low-font-size-bug/806109),
  [three.js forum](https://discourse.threejs.org/t/msdf-text-rendering-text-looks-weird-when-zooming-out/87713)).
  For us that matters less than it sounds. Auto GUI scale on 1080p is 4 and on 1440p is 6
  ([typography-density.md](typography-density.md) §2), so a 9 gp line is 27 to 54 device px. Only
  GUI scale 1 gets into the soft range, and there we fall back to Option A's `ui_s1`.
- Integration in 26.4: one `GuiElementRenderState` per text run, submitted with
  `addGlyphToCurrentLayer` so that it layers like vanilla text, on our `GuiPipeline.of(...)`, with
  a `TextureSetup` that has a **linear, clamp-to-edge** sampler on our atlas texture. Vertex
  format `POSITION_TEX_COLOR`, four vertices per glyph. Snap the baseline to device pixels (not
  GUI pixels) so horizontal stems stay crisp. MSDF does not need x snapping.
- Cost: a 1024 × 1024 RGBA atlas holds about 400 glyphs at a 40 px em (4 MB of VRAM per weight).
  Draw cost is a few ALU operations per fragment and one batch per pipeline and texture.
  Layout (glyph positions, kerning) is done once, when the draw list is built.
- Compatibility: Sodium does not touch GUI rendering. Iris replaces world programs; Caxton's MSDF
  breaks under Iris only **in the world**
  ([Caxton](https://v13.next.forgejo.org/crystal/caxton)), and our text is GUI-only. Still test
  with a shader pack on, and register with `IrisApi.assignPipeline` if Iris complains
  ([rendering.md](../rendering.md)). ImmediatelyFast batches HUD draws; since we go through
  vanilla's `GuiRenderer` and not our own render pass, we stay inside its batching. Shaders must
  follow vanilla's GLSL 330 conventions (`layout(location)`, the
  `GL_ARB_separate_shader_objects` extension, vanilla includes) so they also compile for the
  experimental Vulkan backend. No native library is needed, so macOS (Intel and ARM) and Linux
  ARM work too.
- **Maintenance risk:** Elementa's MSDF `FontRenderer` is deprecated and "does not currently
  support 1.21.5+"
  ([source](https://raw.githubusercontent.com/EssentialGG/Elementa/master/src/main/kotlin/gg/essential/elementa/font/FontRenderer.kt)),
  and Modern UI dropped its SDF shaders for 26.1 ([motion-effects.md](motion-effects.md)). Custom
  GUI pipelines break with Blaze3D changes. Keep ours in about three `platform` classes behind
  a fallback.

## 4. Other approaches

| Approach | How | Verdict |
| --- | --- | --- |
| Runtime FreeType SDF | The game's own LWJGL FreeType has `FT_RENDER_MODE_SDF` (= 5), and the Windows x64 `freetype.dll` contains the `sdf` and `bsdf` modules (checked). It rasterises any glyph of the font lazily, with no offline step. | Single-channel SDF rounds corners unless the em is large (48 px or more); the native build on macOS and Linux is not verified. Good **later** for glyphs outside the baked charset, not as the base. |
| Runtime raster at exact device size, own atlas | FreeType grayscale at `size × guiScale`, hinted; atlas rebuilt on GUI scale change; nearest or linear 1:1 sampling (Modern UI's 2D approach). | Best quality at small sizes, but blurs or rebuilds when scale animates, and needs the same custom render state as Option B. Option A's per-scale fonts get 90 % of it for free. |
| Caxton as a dependency | MIT, Rust native (HarfRust shaping, fdsm MSDF), custom core shaders. | No: natives only for x86_64 Windows and Linux, it replaces vanilla text globally (known conflicts with Iris in-world, Emojiful, REI layout), and its last port is 1.21.11 with "prep work for 26.1" ([Caxton](https://v13.next.forgejo.org/crystal/caxton)). |
| Replace vanilla `Font` globally (Modern UI, Caxton) | Mixins into the text renderer. | No: restyles chat, signs and other mods, and conflicts with every mod that touches text. Ours is opt-in for our own UI only. |
| Java AWT rasterisation | `java.awt.Font` into a `BufferedImage`. | No: headless and macOS main-thread issues, worse hinting than FreeType. |
| HarfBuzz shaping | LWJGL's HarfBuzz bindings, with the engine linked into the FreeType native. | Not needed: Latin UI labels only need kerning and frozen features, not shaping. |

## 5. Mixing with vanilla and Hypixel text

- Hypixel's server pack adds **private-use-area glyphs to `minecraft:default`** (stat, skill,
  mob and weather icons as 7 px bitmaps; checked in `sources/hypixel-pack`, not committed).
  Server strings in the sidebar, tab list and lore use them. So any codepoint missing from our
  atlas **must** fall back to the vanilla font, drawn at a whole-number scale (pixel icons next
  to smooth text read like item icons, which is fine).
- Layout splits a string into runs: atlas runs and fallback runs. Fallback runs are measured with
  vanilla `Font.width` through a callback that `platform` passes into `core`.
- Legacy `§` colour codes map to our palette tokens; `§l` maps to the strong weight, not fake
  bold (vanilla bold draws the glyph twice 1 px apart).
- Chat, item lore, signs, the scoreboard and vanilla screens stay vanilla. Never change
  `minecraft:default`.

## 6. Font file preparation (build time, not at runtime)

- Fonts must allow embedding and modification: OFL ones such as Inter, Geist, Manrope or Plus
  Jakarta Sans (choosing one is the design track's job). Check for a Reserved Font Name before
  modifying, because a modified OFL font with an RFN has to be renamed.
- Freeze the features we want into the font before baking (tabular figures `tnum`, maybe `ss`
  or `cv` sets) with fontTools / `pyftfeatfreeze`, then subset with `pyftsubset` (Latin-1,
  Latin Extended-A, punctuation, arrows, `✓`, `·`, `•`, digits). Bake **two weights** (regular
  and semibold); fake bold (SDF bias) is only for small nudges.
- Store the generated PNG and JSON plus the OFL licence text in
  `platform/src/main/resources/assets/skyblockultimate/font/`, and put the script that makes them
  in `tools/fonts/`. The generator binary is not committed.

## Recommendations

1. **Build Option B (MTSDF atlas + our own `GuiPipeline`) as the target text path for our own
   UI.** It is the only path that gives kerning, smooth scaling during animations, and the
   shading Marc asked for (soft shadow, glow, gradient, a slow `GameTime` highlight) from one
   texture, with no native libraries.
2. **Ship Option A at the same time as the fallback and the first step:** our TTF font under
   `skyblockultimate:ui_s1..s6` (one `oversample` per GUI scale). It ends the pixel look within
   a day, needs no shader, is used by `Component`-based text (tooltips, vanilla buttons) and at
   GUI scale 1, and is what we draw if our pipeline fails to compile or is missing, following our
   rule that broken hooks degrade cleanly.
3. **Put the text metrics in `core`, pure Java:** `core.ui.font.FontData` (parses the
   msdf-atlas-gen JSON plus kerning), `TextLayout` (runs, kerning, letter spacing, fallback runs)
   and an `MsdfTextMeasurer` that implements `TextMeasurer`. The same layout feeds measuring and
   drawing, so widths always match, and it is unit-tested without Minecraft (kerned "AV" narrower,
   tabular digits equal, PUA characters fall back).
4. **Widen the text API once:** replace `boolean bold` in `TextMeasurer.width` and
   `Painter.text` with a small `TextStyle` (role `UI` / `UI_STRONG` / `VANILLA`, size, tracking,
   effect: none / shadow / glow / gradient). `MinecraftTextMeasurer` stays as the `VANILLA` role.
5. **In `platform`, three classes:** `MsdfAtlas` (loads the PNG into a `GpuTexture`, linear
   clamp sampler), `SbuTextPipelines` (a `RenderPipeline` like vanilla text: `GLOBALS_SNIPPET`,
   `PROJECTION`, `DYNAMIC_TRANSFORMS`, `SAMPLER0`, `POSITION_TEX_COLOR`, `TRANSLUCENT`, shaders
   `skyblockultimate:core/msdf_text` with variants FILL, SOFT (shadow or glow from alpha) and
   SHIMMER) and `MsdfTextRenderState` (copies the pose and scissor, emits four vertices per glyph).
   `MinecraftPainter.text` submits it with `graphics.guiRenderState.addGlyphToCurrentLayer(...)`.
   If the current scissor is not reachable publicly, read it through an optional accessor mixin
   and fall back to vanilla text when that mixin is missing.
6. **Atlas settings to start from:** MTSDF, 40 px per em, `pxrange` 6, 1024 × 1024, `yorigin top`,
   no mipmaps; `screenPxRange` clamped at ≥ 1; baseline snapped to device pixels. Tune against
   self-test screenshots at GUI scales 2, 3, 4 and 6, and at mid-animation scales.
7. **Effects stay subtle and optional:** shadow and glow only on headings and hero numbers; the
   shimmer only on one accent element at a time, off with reduce motion. All are driven by
   vertex colour and pipeline variant, so there is no per-draw uniform plumbing.
8. **Never touch vanilla text globally.** No mixins into `Font`, no change to `minecraft:default`.
   Chat, lore and vanilla screens keep the game font, and any codepoint missing from our atlas
   (Hypixel's PUA icons, other scripts) falls back to the vanilla font run by run.
9. **Test matrix before shipping:** the client game test takes screenshots of our text with
   Sodium, Iris (shader pack on), ImmediatelyFast (`hud_batching` on and off), the Vulkan backend
   and macOS. `/sbu status` reports the text path in use (`msdf`, `ttf fallback` or `vanilla`).
10. **Later and optional:** runtime FreeType SDF (`FT_RENDER_MODE_SDF`, already in the game's
    FreeType) to fill glyphs outside the baked charset, after checking that the macOS and Linux
    natives have the module.
