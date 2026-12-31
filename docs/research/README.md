# Research: optimization, UI, HUD and visuals from the best clients and mods

Written 2026-12-14. Status: **research findings and proposals**. Nothing here is decided until it
is moved into [../decisions.md](../decisions.md) or [../architecture.md](../architecture.md).

Six research passes ran in parallel, one per topic. Each report studies techniques only: no code
or assets from any mod or client were copied. Claims that could not be checked against a primary
source are marked in each report.

| Report | Covers |
| --- | --- |
| [parity-gaps.md](parity-gaps.md) | Missing features and options across eight reference mods, source checks and ten recommended jobs |
| [rendering.md](rendering.md) | Sodium, Iris, ImmediatelyFast, Entity Culling, More Culling, Enhanced Block Entities, and how Minecraft 26.x renders now |
| [cpu-memory-startup.md](cpu-memory-startup.md) | Lithium, FerriteCore, ModernFix, Krypton, C2ME, spark, Fabric event dispatch, Java 25 techniques |
| [commercial-clients.md](commercial-clients.md) | Lunar, Badlion, Feather (now Dawn), LabyMod 4, Essential, OptiFine: performance claims, UX, cosmetics, Hypixel limits |
| [ui-frameworks.md](ui-frameworks.md) | YACL, owo-lib, MidnightLib, Cloth Config, Mod Menu, MoulConfig, Elementa, LibGui, Fzzy Config, ResourcefulConfig, vanilla 26.x GUI |
| [hud-and-overlays.md](hud-and-overlays.md) | HUD editors and world overlays in SkyHanni, Skyblocker, SBO, NEU, Skytils, Odin, Firmament, SBA, Lunar, MiniHUD, JourneyMap, Xaero |
| [data-sources.md](data-sources.md) | Where each data table in the jar comes from, its licence, and which wiki may not be used (2026-12-31) |
| [player-wishes.md](player-wishes.md) | What players on the forums wish a mod could do, and which of it we have (2026-12-30) |
| [upgrade-value.md](upgrade-value.md) | What an upgrade is worth: gain for its job by coins, what experienced players say, the order for twelve pieces (2026-12-30) |
| [dungeon-speedrun-roles.md](dungeon-speedrun-roles.md) | Who does what in a fast dungeon run, by role, class and floor (2026-12-24) |
| [dungeon-boss-phases.md](dungeon-boss-phases.md) | What to do in each boss phase, F1 to M7: times, class jobs, where sources disagree (2026-12-24) |
| [ui-sounds.md](ui-sounds.md) | What makes UI sounds smooth and pleasant, with our rules (2026-12-21) |
| [cosmetics-and-visuals.md](cosmetics-and-visuals.md) | Cosmetics systems, SkyBlock texture packs (Catharsis, Firmament), visual polish, Iris compatibility |

---

## 1. The big picture in five sentences

1. **We should not compete on FPS.** The performance mods (Sodium, Lithium, FerriteCore, ModernFix,
   ImmediatelyFast) are excellent, free and already installed by most SkyBlock players; even Lunar
   ships a patched Sodium and Iris. Our job is to cost almost nothing and to work perfectly next to
   them.
2. **Minecraft itself now does much of what mods used to patch.** Since 1.21.6 the GUI is deferred
   and batched by vanilla. 26.x splits world rendering into an *extract* phase and a *submit* phase,
   added a Vulkan backend (26.2), moved the render API into a new package (26.3) and added
   order-independent transparency (26.3). Raw OpenGL from a mod is now simply wrong.
3. **Our architecture already points the right way** (features describe, `platform` draws, retained
   draw data, compile-time registration). The research turns those principles into concrete rules,
   listed in §3 below.
4. **No existing UI library fits all our needs.** We should build our own small retained UI toolkit
   for settings, HUD, HUD editor and overlays, split across `api`, `core` and `platform` like the rest
   of the mod.
5. **The HUD editor is where we can be clearly better than every SkyBlock mod**: none of them has
   undo, multi-select, a resolution preview or reliable "show every widget" previews.

## 2. New facts that affect our plans

- **Minecraft 26.4 is already out** (8 December 2026). It changes `LevelRenderEvents` and HUD draw
  signatures again, so a port is already due. This confirms the cost model in architecture §2 and §11.
  Several libraries (YACL, Cloth, Mod Menu, Essential) already support 26.4.
- **Minecraft 26.x is unobfuscated** and ships OpenJDK 25. Fabric no longer remaps Minecraft
  (Loader 0.18.x and newer, new Loom).
- **26.3 render API**: the render abstraction moved from Blaze3D to `com.mojang.renderpearl`;
  26.2 added an experimental Vulkan backend; Sodium 0.9.x draws only through Mojang's render API.
- **Market**: Lunar bought Badlion (March 2025). InPvP bought Feather and renamed it Dawn (mid 2026).
  Lunar's official "Hypixel Skyblock" Fabric modpack ships Skyblocker and SkyHanni, so running inside
  Lunar's Fabric mode is a real way players will reach us.
- **SkyBlock texture packs have standardised on Catharsis** (MIT, Fabric, supports 26.3). FurfSky
  Reborn and Hypixel Plus require it; Skyblocker already integrates with it.
- **owo-lib stops at 26.2**; MoulConfig and Elementa need Kotlin; Fzzy Config's licence forbids
  bundling; SBO's WeaveUI is "all rights reserved".
- **Essential's mod source licence forbids using it even as a reference.** Its open-source libraries
  (Elementa, Vigilance, UniversalCraft, LGPL-3.0) are fine. See the team rule in §5.

## 3. Recommendations for the foundation

Grouped by architecture section. Each points to the report with the details and sources.

### 3.1 Kernel, events and startup (architecture §3, §5, §12)

1. **Feature metadata as data.** The generated module index holds ids, scopes, setting defaults and
   descriptions as plain data. The settings screen and scope logic never load feature classes; a
   feature class loads on first activation. Entrypoints only register. Data repo and HTTP work start
   after the title screen, on workers. Startup time is logged every launch. ([cpu-memory-startup.md](cpu-memory-startup.md))
2. **Event bus**: one generated `static final` channel per event type, holding fixed arrays of
   handlers per scope, rebuilt only when a feature activates or deactivates (copy-on-write). Handlers
   are direct generated calls, never reflection. Check "anyone listening?" before building an event.
   Exceptions are caught per handler (feeds the circuit breaker). A JMH benchmark lives in the repo
   from day one.
3. **Allocation rule** in the coding guide, checked by review, the replay benchmark and static checks
   where possible: no streams, `Optional`, boxing, varargs, `values()`, string formatting or capturing
   lambdas in per-frame, per-tick or per-packet code.
4. **State layer**: records for facts and snapshots, designed so they could become value classes
   later (Valhalla is still preview-only). New snapshots reuse unchanged parts. Canonicalise repeated
   ids at parse time (FerriteCore's idea), use int ids with fastutil for hot paths, and keep indexes
   updated on change instead of rescanning (Lithium's idea).
5. **Leak rules**: nothing outside a feature context may hold a level, entity, screen, item stack or
   `Component` across a world or screen change; store entity ids. Dev builds check that old worlds are
   freed.
6. **Threads**: one small low-priority pool for CPU work; blocking HTTP and disk on virtual threads
   (safe with `synchronized` since JDK 24) behind the single HTTP service; results return through one
   queue drained once per tick.
7. **Network**: no Netty handlers of our own, no reliance on pipeline handler names. Test with Krypton.
8. **Data repo**: stream-parse JSON, load each data set lazily, cache parsed results by content hash.
9. **Profiler**: counters always on; timing sampled or on while the debug screen is open; per-tick
   allocation and p99 per feature; custom JFR events. When a feature keeps exceeding its budget,
   first throttle its cosmetic work, then warn.

### 3.2 Rendering (architecture §8.4, §12)

10. **Only supported hooks, no raw OpenGL.** HUD through Fabric's `HudElementRegistry`. World through
    the extract/submit split: cull and freeze our draw data at the end of extraction, then hand it to
    Minecraft at submit time (`submitCustom`, `FeatureRendererRegistry`). ([rendering.md](rendering.md))
11. **Two halves**: features update a retained model when state changes; once per frame `platform`
    builds an immutable, culled snapshot; drawing reads only the snapshot. No per-frame allocation
    (reused arrays, double-buffered snapshots, packed int colours).
12. **A small, closed set of world primitives**: box, outline, line, quad, beam, label, icon, each in
    depth-tested and through-walls, opaque and translucent variants. One renderer per primitive, not
    per feature, so each pipeline costs about one draw call per phase. Features cannot bring shaders.
13. **Cull before writing vertices**: frustum plus per-shape max distance; bucket big static sets by
    chunk section and test the bucket first. No occlusion culling for overlays. Camera-relative
    coordinates to avoid jitter.
14. **Prefer vanilla pipelines and vanilla `submitText` for world labels.** Any custom pipeline
    lives in one registry, is registered with Iris (optional reflective call), has an OIT variant for
    26.3, and gets a "let shaders affect overlays" option. Screenshot game tests early.
15. **Do not hang highlights on vanilla entity or block-entity renderers**, because Entity Culling,
    More Culling and Enhanced Block Entities skip or replace them. One highlight service decides each
    entity's highlight once per tick; it draws our own shapes, with vanilla glow as an option where it
    works.
16. **Cache text layout** (prepared text, width, wrapped lines) keyed on content, font, style, scale
    and wrap width. Lay out the HUD only when content or screen size changes.
17. **Shape HUD output for vanilla batching**: each widget emits background, then items, then text;
    avoid many small overlapping elements and unnecessary scissor rectangles.
18. **Measured upgrades, not day-one work**: instanced box drawing (worth it above roughly 500 boxes
    per frame) and Lunar-style HUD caching (draw HUD to an offscreen texture, refresh at a capped
    rate, timers on a fast path). The design must leave room for both; build them only when the
    replay benchmark shows the need.

### 3.3 UI toolkit and settings (architecture §8)

19. **Build our own retained UI toolkit** used by settings, HUD, HUD editor, rule editors and menu
    overlays. Widget types in `api`; layout, focus, animation, themes, hit-testing and text-field logic
    in `core` (pure Java, unit-tested); only the painter, font measuring, clipboard and input in
    `platform`. This matters: 26.x renamed `GuiGraphics` and its methods, which forced every UI library
    to touch every widget. ([ui-frameworks.md](ui-frameworks.md))
20. **YACL only as an optional stopgap** settings renderer behind our own interface, bundled unmodified
    (LGPL-3.0), with no YACL types outside the adapter, removed once our screen exists. Mod Menu only as
    an optional entry point.
21. **Layout model**: box constraints (sizes limited from the parent down, reported back up) with row,
    column, stack, grid, scroll and anchor containers. Widgets observe Values; a change marks a subtree
    dirty and cached layout and draw lists are reused until then.
22. **Settings are a generated view of the schema**: virtualised list, search over name, description,
    tags and category (user's language plus English), breadcrumbs and deep links, reset per setting and
    group, a "changed from default" filter, "new since version" badges from the `since` field, presets,
    profiles, import/export with a diff, and conditions shown as "disabled, because ..." rather than
    hidden.
23. **Every feature shows a clear state**: on, off, or **locked with a reason** (Hypixel policy,
    server disable, missing dependency, kill switch). Never silently hidden. ([commercial-clients.md](commercial-clients.md))
24. **Live previews**: a setting for a visual feature shows the real widget drawn with sample Values.
    Each HUD widget links to its settings, checked at build time.
25. **One key, one screen**: settings, HUD editor, profiles and packs, waypoints, what's new and the
    profiler as tabs.
26. **Theme as data**: design tokens in JSON with inheritance, a vanilla-looking default theme and a
    modern one, shareable in packs; the game's nine-slice sprites so resource packs can re-skin us; one
    anti-aliased SDF shader for rounded rects, borders and shadows; menu blur only for full screens.
27. **Animation**: time-based and interruptible, named easing curves plus springs for drag and snap,
    animate paint (colour, opacity, offset) not layout, and a "reduce motion" option.
28. **Accessibility and tests from day one**: keyboard focus tree bridged to vanilla narration;
    layout tests without the game; screenshot tests for the painter.
29. **Profiles and share codes**: named switchable profiles; any single object (widget, layout, rule,
    waypoint set) exports as a short text code, which is just a tiny pack. No cloud sync, no backend.

### 3.4 HUD model and editor (architecture §8.4)

30. **Placement = anchor + offset**: target (screen, another widget, or a vanilla element such as
    hotbar, boss bar, scoreboard), one of 9 anchor points on the target and one on the widget, offset
    in GUI pixels, scale. ([hud-and-overlays.md](hud-and-overlays.md))
31. **Auto-anchor on drop**: re-anchor to the nearest screen point without visible movement, so users
    never deal with anchors and right/bottom widgets stay put at any resolution.
32. **Clamp when drawing, never when saving**, so a briefly small window does not destroy a layout.
    Anchor links form a graph without cycles; positions are resolved once per layout change. A hidden
    parent closes the gap; a deleted parent turns children into screen anchors.
33. **Per-context layouts as sparse overrides**: one base layout plus only the changed placements per
    island, dungeon floor, "in menu" or custom condition.
34. **Widgets have three states** (disabled, hidden, visible) and a `preview()` with mock Values, so the
    editor shows every widget, including ones whose condition is false right now.
35. **Editor features**: snapping on by default (edges, centres, other widgets, vanilla elements) with
    guide lines and a key to turn it off; optional grid; corner handles; arrow-key nudge; lock; reset;
    right-click opens settings; and three things no studied mod has: **undo/redo, multi-select with
    align and distribute, and a preview of other GUI scales and aspect ratios**.
36. **Uniform style properties** handled by `platform` for every widget: shadow, background, padding,
    border, corner radius, chroma, alignment, compact mode.
37. **Layouts in their own versioned file** with migrations and tests, saved atomically. "Positions
    reset after restart" is the top complaint in Skyblocker's tracker.
38. **Waypoint and label rules**: label scale `max(distance / k, 1)`, min and max distance, hide when
    not looked at, a per-frame label budget drawing the nearest first. Menu overlays use one central
    rarity palette.

### 3.5 Items, textures and cosmetics (architecture §7, §10)

39. **Do not invent a texture-pack format; interoperate with Catharsis** through its optional Fabric
    entrypoints, and tag our own fake or decorative item stacks for it. ([cosmetics-and-visuals.md](cosmetics-and-visuals.md))
40. **One SkyBlock item identity service** in `domain` (SkyBlock id, sub-ids for pets, books, runes,
    potions, attributes, head texture hash), memoised per stack, producing the same id strings as
    Catharsis, with a debug command that prints them.
41. **One item-appearance pipeline** with ordered providers (vanilla/Hypixel, resource packs, user
    overrides, slot decorations), one hook in `platform`, cached per stack.
42. **A content-addressed asset cache** (`<gameDir>/skyblockultimate/cache/`) separate from settings
    and saved data: hash-verified, size and image-dimension caps, LRU eviction, only allowlisted hosts.
    A reference-counted GPU texture registry on top.
43. **Cosmetics are not foundation work.** If we ever do them: no uploads, no free text, no per-player
    network lookups (those reveal who is near whom). A small UUID-to-badge list in the data repo,
    reviewed by pull request, downloaded whole and matched locally, behind the kill switch and a
    privacy switch. Never draw on invisible players, spectators or NPCs.
44. **Visible-only outlines by default.** Drawing through walls is a separate capability only
    features with an approved policy class may request (architecture §10).

### 3.6 Compatibility and testing

45. **Supported-together list**, tested in a manual or CI matrix with a SkyBlock resource pack loaded:
    Sodium, Iris, Lithium, FerriteCore, ModernFix, ImmediatelyFast, Krypton, Entity Culling,
    More Culling, Continuity, Catharsis, Entity Texture/Model Features, LambDynamicLights, Mod Menu,
    and Lunar's Fabric mode.
46. **Trust as a feature**: no telemetry by default, no ads, no auto-update without consent, an open
    licence and reproducible builds. These answer the main complaints about the commercial clients.

## 4. Where the reports disagreed, and the resolution

- **HUD caching to a texture (Lunar) vs shaping output for vanilla batching**: start with vanilla
  batching and cached layout (cheaper, no extra pipeline). Keep the retained model so an offscreen
  cache can be added later behind the same API if the benchmark asks for it (item 18).
- **Instanced boxes (Skyblocker) vs plain vertex boxes**: plain first, instancing as a measured upgrade.
- **Entity glow through vanilla's outline pass vs our own shapes**: our own shapes by default, because
  culling mods skip vanilla entity renderers; vanilla glow as an option.

## 5. Team rule (approved by Marc, 2026-12-14)

**Never open the Essential mod's own source repository.** It is published under the "Essential Mod
Source Available License", which forbids using it even as a reference for other projects. This does
**not** cover Essential's separate open-source libraries listed at
<https://essential.gg/wiki/open-source-libraries>: Elementa, Vigilance and UniversalCraft are LGPL-3.0
(checked 2026-12-14 in each repository's LICENSE) and are fine to read and use under that licence.
Other projects on that page keep their own licences; check each one before use. Treat the Lunar, Feather/Dawn and Badlion jars the same way: study only their public
pages. (Before this was known, one research pass skimmed the Essential repository. The cosmetics report
only states public facts about Essential, but whoever acts on it should not rely on Essential's code.)

## 6. Questions raised here, now decided

All three are settled in [../decisions.md](../decisions.md) (2026-12-14):

1. **Licence**: LGPL-3.0-or-later, with a written permission that add-ons and packs may use any
   licence. Bundling LGPL libraries such as YACL is therefore fine.
2. **Minecraft version**: target 26.4 (the port is done).
3. **Cosmetics**: in scope (Marc), local cosmetics first; shared cosmetics need an optional service
   and are a later decision. This overrides recommendation 43's "not in the foundation".
