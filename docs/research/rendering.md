# Rendering performance: what the big mods do, what Minecraft 26.x already does, and how our `platform` layer should draw

Research for Skyblock Ultimate (Java 25, Fabric, Minecraft 26.3). Written 2026-12-14.
This covers techniques only. No code from the studied mods is reproduced. Short class and API names are given
so the reader can find things. Where a claim could not be checked against a primary source, it is marked
**(unverified)**.

## Summary

- **Minecraft has changed underneath the optimisation mods.** From 1.21.2 to 26.3 Mojang split rendering into an
  *extraction* phase, which collects immutable render state, and a *drawing* phase. In 1.21.6 the GUI and HUD moved to
  a deferred, sorted and batched `GuiRenderState`. World features now go through a submit and feature-renderer queue
  that batches by render type (1.21.9). `MultiBufferSource` and direct vertex uploads outside chunk rendering were
  removed in 26.2, and `Font` lost its draw methods. 26.2 added an experimental **Vulkan** backend; OpenGL will be
  removed once Vulkan is stable. In 26.3 the render API moved out of Blaze3D into a separate project called
  **Renderpearl** (`com.mojang.renderpearl.*`) and gained **order-independent transparency** (OIT) for the
  "improved transparency" option.
- **Much of what ImmediatelyFast used to do is now vanilla.** HUD batching and buffer batching are built in.
  ImmediatelyFast for 26.4 now only tweaks vanilla's own systems: it forces render-group reordering, replaces the
  linear GUI node search with a spatial list, batches animated items in the GUI item atlas, enlarges the font atlas,
  and turns off text translucency sorting.
- **Sodium, Entity Culling, More Culling and Enhanced Block Entities** speed up terrain, entities and block entities,
  not mod overlays. What we take from them is technique: region-relative geometry, upload only on change,
  culling against the frustum and against visibility on worker threads, reusing allocated structures, and rendering
  only the faces that can be seen. We also need to stay compatible with them. For example, Entity Culling and
  Enhanced Block Entities change which entities and block entities vanilla renders, so our highlights must not hang
  off vanilla renderers.
- **For us this means:** draw only through vanilla and Fabric extension points (`HudElementRegistry`,
  `LevelExtractionEvents.END_EXTRACTION`, `LevelRenderEvents.COLLECT_SUBMITS` with `submitCustom` and
  `FeatureRendererRegistry`). Use vanilla pipelines and vanilla text submission wherever possible. Register every
  custom pipeline with Iris and give it an OIT variant. Cull and pack our retained draw data at extraction time into
  reused primitive arrays. Measure all of it with counters and timers per feature.

## Per-mod findings

### Sodium (CaffeineMC), 0.9.x for 26.1 to 26.3

- **Scope:** replaces terrain (chunk) rendering and parts of entity and item rendering. As of 0.9.0 (26.2), *all*
  Sodium rendering goes through Mojang's Blaze3D (now Renderpearl) API, with **experimental Vulkan support**. The
  current dev source imports `com.mojang.renderpearl.api.*`.
- **Regions and multi-draw.** Chunk sections are grouped into regions of 8×4×8 sections. Each region keeps its
  geometry in shared GPU buffers and issues one cached **multi-draw batch** per render pass, sized for six quad facing
  directions times the sections in the region. Quads are bucketed by facing, so the CPU can skip whole facing groups
  that point away from the camera (back-face culling of whole groups).
- **Compact vertex format.** Each vertex is 20 bytes, with position quantised to 20 bits per axis relative to the
  section. Texture coordinates are quantised; only the sign of a small bias is stored, and the GPU removes the bias.
  The lesson: store geometry relative to a local origin and send less data.
- **Graph occlusion culling.** A breadth-first search walks the section graph outward from the camera. Each section
  carries a precomputed bitmask of which faces can see which other faces. The search only crosses into neighbours
  that a path of visibility reaches, and it adds tests on viewing angle and the frustum. The 26.2 release added
  **asynchronous graph culling** (PR #2887): the search runs on another thread and its result is reused across
  frames. A synchronous fallback runs when the camera teleports. Chunk rebuild tasks are scheduled by age, distance,
  type and whether they are in the frustum, with a per-frame budget based on estimated cost, not frame rate.
- **Buffer management.** 0.9.2 added a terrain buffer allocator that cuts reallocation as chunks load and unload,
  plus a multi-arena allocator that sizes itself and defragments a little at a time. It also restored a fast quad
  encoder for entity buffers. Translucent geometry is sorted on worker threads (`translucent_sorting` package).
- **Status:** 0.9.2 is the 26.3 release (15 Sep 2026); 0.9.3-beta exists. The 0.9.2 notes for 26.3 said: "Iris is
  not yet compatible." Whether a 26.3 Iris has shipped since: Modrinth lists Iris as supporting 26.3 and 26.4, but
  the exact version could not be read **(partly verified)**.

### Iris (IrisShaders)

- Iris replaces the vanilla shader programs with the shader pack's own programs (gbuffers, shadow pass, deferred).
  Its compatibility document says **custom shaders added by mods are ignored or break when a pack is active**, and
  that two complete shader programs cannot be merged in general. Mods should avoid their own shaders, or keep a
  fallback path that uses vanilla shaders.
- For custom `RenderPipeline`s, Iris has a public API: `IrisApi.getInstance().assignPipeline(pipeline,
  IrisProgram.X)`, which maps a mod pipeline to a pack program such as BASIC, LINES or TEXTURED. Skyblocker calls it
  by reflection for each of its pipelines (filled boxes and through-walls boxes → BASIC, line pipelines → LINES,
  textured → TEXTURED). SBO does the same. A pipeline that is not assigned gets wrong or missing output under
  shaders.
- Shader packs also render a shadow pass, which runs geometry a second time. The Entity Culling FAQ notes that F3
  counts rise with shaders for this reason.

### ImmediatelyFast (RaphiMC), 1.18.x for 26.4

- **Historically (1.19 to 1.21.5)** it replaced immediate-mode rendering with its own batching buffer: one
  persistent buffer per render layer, drawn together at the end. It also batched the HUD (+40% FPS in its HUD
  benchmark), put map textures into an atlas, cached text lookups, and enlarged the font atlas.
- **Now (26.4 branch)** vanilla does the batching, so its mixin list is small and aimed at vanilla's own systems:
  - `enhanced_batching`: forces `RenderTypeFeatureRenderer` groups to be reorderable, so more submits with the same
    render type merge into one draw. It has special handling for Iris.
  - `fast_gui_layer_lookup`: replaces the plain `ArrayList` in `GuiRenderState` nodes with a spatial list. This shows
    that finding a node for each new GUI element, by testing it for overlap against the elements already there, is a
    real hot spot when there are many elements.
  - `batch_animated_item_updates`: a separate atlas for animated items in the GUI item atlas, so only those are
    redrawn each frame.
  - `font_atlas_resizing` (larger glyph atlas pages), `fast_text_lookup` (caching in the glyph renderer),
    `skip_text_translucency_sorting` (no per-upload sorting for text render types), `map_atlas_generation`, and
    `avoid_redundant_framebuffer_switching` (redundant framebuffer binds in the GL command encoder).
- The lesson for us: the cost has moved from "number of draw calls" to "number of elements and nodes, text
  preparation, and state changes". We control the first two.

### Entity Culling (tr7zw)

- **Asynchronous ray-cast occlusion.** A worker thread casts rays from the camera to the visible faces of each
  entity's and block entity's bounding box, stepping through the voxel grid with a DDA. It uses the LogisticsCraft
  `OcclusionCulling` library, which keeps a per-cell opacity cache, reuses its data structures (a reused bitset and
  vectors), and treats the camera inside a box as visible. The main thread gathers the needed data every few ticks.
  Results feed a "skip rendering" flag, and optionally skip client ticking of hidden entities.
- It errs on the side of rendering near walls. It must be told about things that render outside their bounds: its
  README names the beacon beam as an example.
- **Pitfall for us:** an "ESP" outline or glow on a mob behind a wall is drawn by the entity renderer, so it vanishes
  when Entity Culling culls that entity. Through-wall highlights must be drawn from our own entity snapshot as world
  shapes, not by hooking the entity renderer. Glow outlines need Entity Culling's whitelist or API **(the API to
  force visibility is unverified)**.

### More Culling (FxMorin), latest supported MC 26.2 per its README

- **Aggressive block-state culling:** culls a face against a non-full neighbour when the two voxel faces fully
  overlap. At startup and on resource reload it caches which model faces have transparent pixels, so x-ray holes
  cannot appear.
- Cheaper item frames: draws only three faces of a cube when the frame is not rotated, skips the back of the item,
  and culls maps in frames. It also has leaf culling modes and culling for sign text, beacon beams, rain and clouds.
- The lesson: precompute expensive checks once, invalidate them on reload, and render only the faces that can be
  seen.

### Enhanced Block Entities (FoundationGames)

- Turns chests, signs, beds, bells and similar block entities from per-frame entity models into **baked block
  models inside the chunk mesh**, so they cost nothing per frame (+155% FPS with 1,700 chests). The dynamic renderer
  runs only while something is animating, such as a chest lid opening.
- It has an API that lets other mods turn it off for specific blocks.
- **Pitfall for us:** if a feature hooks the vanilla chest renderer, for example to tint it, it silently stops
  working when EBE is installed. Highlight block positions with our own world shapes instead.

## What vanilla 26.x provides (what we do not need to optimise ourselves)

| Change | Version | What it gives us |
| --- | --- | --- |
| `RenderPipeline`, `GpuDevice`, `CommandEncoder`, `RenderPass`; most `RenderSystem` state removed | 1.21.5 | Immutable pipeline objects; no global GL state to leak |
| `GpuBufferSlice`, uniform blocks and texel buffers, `MappableRingBuffer` (three buffers rotated and synced with fences) | 1.21.6 | Vanilla's version of persistent-mapped streaming; no need to build our own |
| Deferred GUI: `GuiRenderState` (strata, then a linear tree of nodes), `GuiRenderer` sorts and batches each node by scissor, then pipeline, then texture; items go to a cached GUI item atlas; text becomes glyph quads; picture-in-picture renderers | 1.21.6 | HUD batching for free, as long as we emit vanilla elements |
| `HudElementRegistry` (replaced `HudRenderCallback`, which was removed in 26.1) | Fabric, 1.21.6 | Ordered, identified HUD layers |
| Submit-node queue for world rendering (`OrderedSubmitNodeCollector`, submits batched by render type) | 1.21.9 | Batched world drawing |
| Fabric `LevelExtractionEvents` and `LevelRenderEvents` reintroduced to match the split between extraction and drawing | Fabric, 1.21.10/11 | Supported hooks; no fragile `LevelRenderer` mixins |
| Unobfuscated game, Mojang names | 26.1 | Names stay stable across ports |
| Vulkan backend (optional; OpenGL to be removed later); `GpuFormat`, `BindGroupLayout`, `PrimitiveTopology`; `MultiBufferSource` removed; feature renderers with `StagedVertexBuffer`; `Font` draw methods removed (use `submitText` or `prepareText` with a glyph visitor); `submitShapeOutline`; gizmos rendered by `GizmoFeatureRenderer` | 26.2 | Everything must go through the backend-neutral API |
| Renderpearl split (`com.mojang.renderpearl.api/backend/frontend`); shaders compiled by shaderc (`#include`, explicit `layout(location)`); **OIT** through `OitPipelineSet` and `RenderSetup#setOitPipelines`; phases renamed (`seeThrough`, `translucentGizmos`, `alwaysOnTopGizmos`); input moved from GLFW to SDL | 26.3 | Custom shaders must follow the new rules; translucent overlays need an OIT variant |
| `LevelRenderEvents` changes; `GuiGraphicsExtractor` methods no longer take mouse position and delta; GUI pipelines moved to `GuiPipeline` | 26.4 (released 8 Dec 2026) | A porting cost already in sight; keep `platform` thin |

The 26.3 Fabric events that matter to us (source checked in `fabric-api` branch 26.3):

- `LevelExtractionEvents.END_EXTRACTION`: all vanilla render state has been extracted, nothing has been drawn yet.
  **This is where to read our retained draw data, cull it and freeze it.** The context gives the level render state
  and the cull frustum.
- `LevelRenderEvents.COLLECT_SUBMITS`: add submits to `submitNodeCollector()`. Fabric adds
  `submitCustom(SubmitRenderPhase, SubmitNode)` and `FeatureRendererRegistry` for our own feature renderers.
  Skyblocker, SkyHanni and SBO all draw here.
- Also available: `BEFORE_RENDER_PASS`, `START_MAIN`, `AFTER_OPAQUE_TERRAIN`, `AFTER_SOLID_FEATURES`,
  `AFTER_TRANSLUCENT_FEATURES`, `BEFORE_BLOCK_OUTLINE`, `BEFORE_GIZMOS`, `BEFORE_TRANSLUCENT_TERRAIN`,
  `AFTER_TRANSLUCENT_TERRAIN`, `AFTER_RENDER_PASS` and `END_MAIN`. A pass you open yourself is allowed only in
  `BEFORE_RENDER_PASS` and `AFTER_RENDER_PASS`.
- HUD: `HudElementRegistry.addFirst/addLast/attachElementBefore/attachElementAfter/replaceElement/removeElement`.
  Elements receive a `GuiGraphicsExtractor` (which only records into `GuiRenderState`) and a `DeltaTracker`.

The 26.3 Fabric docs still use a `LevelRenderer` mixin to place a raw custom pass inside translucent terrain.
That shows the raw path is fragile; the submit path is supported.

## Compatibility rules

1. **No raw OpenGL, ever.** It breaks on Vulkan, and Mojang and Fabric both say so. Use only the Renderpearl API, and
   prefer the higher-level submit API to raw `RenderPass` work.
2. **Prefer vanilla pipelines and render types**, such as lines, debug filled box and the text render types. Iris
   already maps them to pack programs, and vanilla gives them OIT variants. Every custom pipeline must be
   (a) assigned with `IrisApi.assignPipeline`, called by reflection so Iris stays optional, (b) given an
   `OitPipelineSet` if it is translucent, and (c) written in GLSL that follows the 26.3 rules (`#include`, explicit
   layout locations, separate shader objects).
3. **Draw in the right phase.**
   - Opaque world shapes: `COLLECT_SUBMITS` into the solid phase.
   - Translucent world shapes: the translucent phase, so they sort and composite with OIT.
   - Through-walls ("see-through") shapes and text: the `seeThrough` or always-on-top phases, or a pipeline with no
     depth test.
   - Do not open your own render pass inside the main pass. That breaks with Iris's G-buffers and with OIT, which
     renders the same phase several times; with improved transparency on, `renderAllFeatures` must not be called on
     an OIT-enabled storage.
   - HUD: only through `HudElementRegistry`. Screens: through Fabric screen events **(exact 26.3 event names
     unverified)**.
4. **Keep extraction pure.** Render states must be immutable and cheap to build, and must not reference
   `ClientLevel` or entities. Vanilla's stated goal is to draw frame N while extracting frame N+1.
5. **Do not depend on vanilla rendering a thing in order to decorate it.** Entity Culling, More Culling and Enhanced
   Block Entities skip or replace vanilla renderers. Highlights come from our domain state as world shapes.
6. **GUI ordering is by sorting, not by call order.** Elements whose bounds overlap go up to new nodes. Inside a
   node, order is by scissor, then pipeline registration order, then a texture hash that may not be deterministic.
   Do not rely on draw order between overlapping elements that use different pipelines. Use `nextStratum` only for
   real layers such as a tooltip over the HUD.
7. **The version churn is real.** Packages were renamed in 26.3 (`blaze3d` became `renderpearl`), and events and GUI
   signatures changed again in 26.4. All of this stays inside `platform`.

## Recommendations for our `platform` render layer

1. **Two halves, matching vanilla.** *Retained model* (client thread, updated on state change by features through
   `api`): widget trees, world shapes, labels. *Frame snapshot* (built in `END_EXTRACTION` and in the HUD element
   callback): culled, packed and immutable for that frame. Drawing reads only the snapshot. This fits the threading
   table in section 6 of the architecture and vanilla's direction.
2. **A small closed set of world primitives**: filled box, outlined box, line or polyline, quad, beacon beam, text
   label, and textured icon (waypoint). Each primitive has variants for depth-tested and through-walls, and for
   opaque and translucent, so it maps to a known pipeline. Features cannot bring shaders. If a new primitive is ever
   needed, it is added in `platform` with Iris and OIT handling.
3. **One feature renderer for each primitive and variant, not one per feature.** At `COLLECT_SUBMITS`, submit one
   `SubmitNode` per primitive *batch* with `submitCustom` and its `batchKey`, and register the renderers with
   `FeatureRendererRegistry`. Each renderer writes all its shapes into the `StagedVertexBuffer` in a single
   `prepareGroup`, which costs one draw per pipeline per phase. For text labels, use vanilla `submitText`
   (`DisplayMode.SEE_THROUGH` for through-walls) so glyph batching, Iris and OIT handling come for free.
4. **Instancing for boxes, as a measured upgrade.** Skyblocker draws filled and outlined boxes as instances: box data
   goes into a texel buffer, and a custom vertex shader expands it. That minimises CPU vertex writes for hundreds of
   boxes, but it needs custom shaders, an Iris assignment and an OIT set. Start with plain vertex-written boxes on
   vanilla pipelines. Switch to instancing only if the benchmark shows vertex writing matters (more than about 500
   boxes per frame).
5. **Frustum and distance culling in the snapshot step.** Test each shape's bounding box against the cull frustum
   from `LevelExtractionContext`, before writing any vertices. Every shape also has a max render distance (default
   per primitive, overridable per feature). For large static sets such as route waypoints, crop locations or mining
   blocks, bucket shapes by chunk section in the retained model. Then test one box per bucket first, as Sodium does
   with regions. No occlusion culling for our overlays: most are meant to be seen through walls, and the rest are
   cheap.
6. **Camera-relative, origin-local coordinates.** Store retained shapes in double world coordinates. Convert to float
   only relative to the camera, or to a bucket origin, at snapshot time; this avoids jitter far from 0,0. If static
   buckets are ever kept in GPU buffers across frames, keep them local to the bucket origin and pass the offset as a
   uniform (Sodium's region technique). Then a bucket is uploaded only when it changes.
7. **Cache text layout.** Each label and widget text holds a cached layout: the `FormattedCharSequence` or prepared
   text, its width and height, and its wrapped lines. Key it on (content version, font, style, scale, wrap width) and
   invalidate it only when one of those changes, or on resource reload or GUI scale change. Never parse, format or
   measure strings each frame. Our `api` text type converts to a vanilla `Component` once per change, not once per
   frame.
8. **HUD output shaped for vanilla batching.** Lay out widget trees only when content or the screen size changes
   (cache rectangles). Emit each widget in a fixed order: background rect, icons and items (through the vanilla item
   path so the item atlas is used), then text. Non-overlapping widgets then share nodes, and all backgrounds batch
   together, then all text. Avoid many tiny overlapping elements, which grow the node search (the hot spot
   ImmediatelyFast patches). Merge background segments into one rect where possible. Use scissor only where needed,
   because each scissor rectangle splits batches. Use picture-in-picture renderers (render to a texture) only for 3D
   previews such as entities, and update them only when they change.
9. **No per-frame allocation in the snapshot or draw path.** Use reused, growable primitive arrays (structure of
   arrays: float or int buffers) for shape data. Use two snapshot buffers swapped each frame. Use reused
   `Matrix4f`/`Vector3f` scratch objects. No streams, boxing, captured lambdas, `Optional`, `String.format`, iterator
   allocation over hash maps, or `Component` building per frame. Shape colours are packed ARGB ints. The dev build
   runs an allocation check: JFR allocation sampling during the replay benchmark, which fails on per-frame
   allocations in `platform.render`.
10. **No work for idle features.** A feature that publishes nothing costs zero. The renderer iterates only over
    non-empty active shape sets, which are registered and unregistered with feature activation (section 3.2 of the
    architecture). Animated values (pulsing, interpolation) are computed in the snapshot from a time value, not by
    features each frame.
11. **Compatibility layer in `platform/compat`.** Iris pipeline assignment by reflection. Detect the Vulkan or OpenGL
    backend for known quirks (Skyblocker does this). Detect Entity Culling and EBE to note that glow and outline
    features are limited. A user toggle to fall back to vanilla-only pipelines if a shader pack misbehaves. Test with
    Sodium + Iris + ImmediatelyFast + Entity Culling + More Culling, the usual SkyBlock stack.
12. **Measure.**
    - Counters per frame, shown on our debug screen: shapes retained, shapes after culling, vertices written, bytes
      staged, submits, labels, HUD elements emitted, text layouts rebuilt.
    - `System.nanoTime` per feature for retained-model updates, and per primitive renderer for snapshot and prepare.
      This feeds the built-in profiler in section 12 of the architecture.
    - `RenderPass.pushDebugGroup` labels on every custom draw so RenderDoc captures are readable.
    - Spark or JFR for CPU and allocation work. Minecraft's built-in Tracy support (`--tracy`) for frame timelines
      **(unverified that it still exists in 26.3)**.
    - A CI replay benchmark (busy dungeon run, garden with many crop highlights, crowded hub) that asserts frame-time
      and allocation budgets. Screenshot comparison tests (as Skyblocker does) for OIT on and off, and through-walls
      variants.
13. **Defer:** our own text or glyph engine, an occlusion culler, and persistent GPU buffers for static shapes. Vanilla
    or the mods above already cover these, or they cost more than they save at our scale. Revisit only with benchmark
    evidence.

## Sources

- Fabric blog posts (source in `FabricMC/fabricmc.net`, `_posts/`):
  - 1.21.5: https://fabricmc.net/2025/03/24/1215.html
  - 1.21.6: https://fabricmc.net/2025/06/15/1216.html
  - 1.21.9: https://fabricmc.net/2025/09/23/1219.html
  - 1.21.11: https://fabricmc.net/2025/12/05/12111.html
  - 26.1: https://fabricmc.net/2026/03/14/261.html
  - 26.2: https://fabricmc.net/2026/06/15/262.html
  - 26.3: https://fabricmc.net/2026/09/15/263.html
  - 26.4: https://fabricmc.net/2026/12/08/264.html
- Fabric docs (reference code targets 26.3):
  - https://docs.fabricmc.net/develop/rendering/world
  - https://docs.fabricmc.net/develop/rendering/hud
  - https://docs.fabricmc.net/develop/rendering/basic-concepts
  - Source: https://github.com/FabricMC/fabric-docs
- Fabric API 26.3 (`LevelRenderEvents`, `LevelExtractionEvents`, `FeatureRendererRegistry`, `SubmitRenderPhase`,
  `FabricOrderedSubmitNodeCollector`, `HudElementRegistry`): https://github.com/FabricMC/fabric-api/tree/26.3/fabric-rendering-v1
- NeoForged porting primers:
  - 1.21.6 (GUI prepare and render, strata, comparator, `MappableRingBuffer`): https://github.com/ChampionAsh5357/neoforged-github/blob/update/1.21.6/primers/1.21.6/index.md
  - 26.2 (Vulkan, feature rendering, `Font`): https://github.com/ChampionAsh5357/neoforged-github/blob/port/26.2/primers/26.2/index.md
  - 26.3 (Renderpearl, shaders, OIT, phases): https://github.com/ChampionAsh5357/neoforged-github/blob/port/26.3/primers/26.3/index.md
- Mojang, "Another step towards Vibrant Visuals for Java Edition" (Vulkan plan): https://www.minecraft.net/en-us/article/another-step-towards-vibrant-visuals-for-java-edition
- Sodium:
  - Repository: https://github.com/CaffeineMC/sodium (README; `RenderRegion`, `OcclusionCuller`, `CompactChunkVertex`, `DefaultChunkRenderer` on branch `dev`)
  - Releases: https://github.com/CaffeineMC/sodium/releases
  - 0.9.0 for 26.2: https://github.com/CaffeineMC/sodium/releases/tag/mc26.2-0.9.0
  - PR #2887 (asynchronous graph culling): https://github.com/CaffeineMC/sodium/pull/2887
- Iris:
  - Repository: https://github.com/IrisShaders/Iris
  - Core-shader compatibility document: https://github.com/IrisShaders/Iris/blob/trunk/docs/development/compatibility/core-shaders.md
  - Supported versions: https://modrinth.com/mod/iris/versions
- ImmediatelyFast (README, config and mixin list on `master`, MC 26.4): https://github.com/RaphiMC/ImmediatelyFast
- Entity Culling: https://github.com/tr7zw/EntityCulling
- OcclusionCulling library: https://github.com/LogisticsCraft/OcclusionCulling
- More Culling: https://github.com/FxMorin/MoreCulling and its wiki pages (BlockState Culling, Item Frame Culling,
  Leaves culling): https://github.com/FxMorin/MoreCulling/wiki
- Enhanced Block Entities: https://github.com/FoundationGames/EnhancedBlockEntities
- Skyblocker (world rendering and Iris compatibility, for technique): https://github.com/SkyblockerMod/Skyblocker
  (`utils/render/RenderHelper.java`, `FrustumUtils.java`, `compatibility/IrisCompatibility.java`), and our own
  notes in `docs/mods/Skyblocker.md`, `SkyHanni.md` and `SBO.md`.

**Not verified:**
- Exact Iris version for 26.3, and whether Iris works on the Vulkan backend.
- Entity Culling's API to force an entity visible.
- The names of the 26.3 Fabric screen events.
- Whether Tracy support is still present in 26.3.
