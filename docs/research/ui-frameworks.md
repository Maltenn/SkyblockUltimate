# In-game UI frameworks and config libraries (research, December 2026)

Topic: which UI and config libraries exist for Fabric on Minecraft 26.x, what they do well, and how
Skyblock Ultimate should build its UI layer (settings screen, HUD, HUD editor, rule and widget editors)
given the architecture in `architecture.md` §2 and §8.

Method: shallow clones of each project's current default or 26.x branch (read for technique only, no code
copied), `git ls-remote` for branches and tags, Modrinth pages for supported versions. The GitHub REST API
and the Modrinth API were not reachable from this session, so star counts and download numbers are
left out. Dates are last commit dates on the branch named.

## Summary

- **No library matches our goals on its own.** The config libraries (YACL, Cloth, MidnightLib,
  ResourcefulConfig, Fzzy Config) render settings with vanilla widgets and cannot be reused for a HUD or
  a HUD editor. The UI toolkits (owo-ui, Elementa, LibGui, MoulConfig's GUI layer) either need Kotlin,
  do not support 26.3 yet, are inventory-focused, or bring their own look.
- **The Minecraft 26.x GUI layer is a good backend but not a toolkit.** Since 1.21.6, drawing is split
  into collecting a `GuiRenderState` and rendering it later. In 26.x the draw context is
  `GuiGraphicsExtractor`, and draw methods were renamed `render*` → `extract*` (for example
  `extractRenderState`, `extractBlurredBackground`). That rename shows why we need one thin adapter: every
  library and mod had to touch every widget for it.
- **Recommendation: hybrid (c).** Build our own small **retained** widget toolkit. Its widget tree, layout,
  theme and animation code is pure Java in `api`/`core` and can be unit-tested. Only the painter lives in
  `platform`, and it emits vanilla `GuiElementRenderState`s and custom `RenderPipeline`s. The HUD, the HUD
  editor, the settings screen and all custom-widget previews use this one toolkit. YACL (Java, LGPL-3.0,
  26.1 to 26.4, accessible) can be a throwaway interim renderer of our settings schema, kept behind our
  interface, until our own settings screen is ready.
- **Learn from, do not depend on:** owo-ui and its new Flutter-style "braid" framework (layout
  model, surfaces, hot reload, inspector), Elementa (constraints, animation API, SDF shapes), WeaveUI
  (CSS-like tokens, paint-command caching for HUD), MoulConfig/SkyHanni (search tags, HUD element →
  option links), and Dandelion (one config schema with two GUI backends, and the cost of that).

## Per-library findings

### Minecraft 26.x vanilla GUI
- **Architecture:** retained widgets (`AbstractWidget`, `Screen` with renderables and children). Layout
  helpers include `LinearLayout`, `GridLayout`, `FrameLayout`, `HeaderAndFooterLayout`,
  `TabNavigationBar`/`TabManager`, scroll lists (`AbstractSelectionList`, `ContainerObjectSelectionList`,
  `AbstractScrollArea`), and text input (`EditBox`, `MultiLineEditBox`). Rendering is deferred: widgets
  extract into a `GuiRenderState` made of `GuiElementRenderState`s and picture-in-picture states, and the
  `GuiRenderer` batches them by layer ("stratum"). Mods can add their own element render states and
  `RenderPipeline`s. owo-lib does this for blur quads, circles, rings, gradients and lines.
- **Input:** since 1.21.9, input arrives as `MouseButtonEvent`, `KeyEvent` and `CharacterEvent` records.
- **Accessibility:** the best of all options. It has narration (`NarratableEntry`,
  `NarrationElementOutput`) and keyboard focus navigation (`ComponentPath`, `FocusNavigationEvent`, tab
  and arrow keys).
- **Theming:** GUI sprites live in an atlas and can be replaced by resource packs. Sprite metadata
  supports stretch, tile and nine-slice scaling (present since 1.20.2; still used through `blitSprite`
  and `WidgetSprites` in 26.x code, not checked against 26.3 source). There is no colour or token system.
- **Animation, search, data-driven layout:** none.
- **Blur:** a full-screen menu background blur (`extractBlurredBackground`), limited to one blur per
  frame. Region blur needs a custom render state, which is what owo does.
- **Status:** it is the platform itself. The game ships unobfuscated with Mojang names, which makes
  ports cheaper.

### YACL (Yet Another Config Lib), isXander
- **Version and status:** v3.9.12. The `main` branch builds MC 26.1, 26.2, 26.3 and 26.4 for Fabric and
  NeoForge through Stonecutter. Last commit 2026-12-09 (26.4 port). Very active. **License: LGPL-3.0.**
- **Architecture:** a builder API (`YetAnotherConfigLib` → `ConfigCategory` → `OptionGroup` → `Option`
  with a `Controller`), drawn with vanilla widgets (tabs, selection list). Mostly Java. A Kotlin DSL is
  optional, so Kotlin is not a runtime requirement. State managers choose between applying changes
  when saved and applying them instantly.
- **Features:** controllers for booleans, tick boxes, sliders, fields, enums, dropdowns, cyclers,
  colours (full picker), items and lists. Rich descriptions with clickable text, **WebP and animated
  WebP image previews** or a custom renderable instead of the image. Per-option reset, "restart
  required" flags, `available` (greyed out, not hidden). **Search** is a substring match on option and
  group names across all tabs. **Keyboard and controller navigation** (built for Controlify) and narration.
- **Limits:** the look is vanilla; no theming, no animation; settings screens only.

### owo-lib (owo-ui, owo-config), Wisp Forest
- **Version and status:** 0.13.1. Branches `26.1` and `26.2` exist; **no 26.3 or 26.4 build** (Modrinth
  lists 26.2 as newest, and the repo has no 26.3 branch or tag). Last commit on `26.2`: 2026-08-19.
  **License: MIT.** It is a big library (networking, registration, item groups and more).
- **owo-ui:** a retained component tree (`UIComponent`, `ParentUIComponent`) with declarative layout:
  `Sizing` (fixed, content, fill, expand), `Positioning` (layout, relative, absolute), flow and grid
  containers, `Insets`, and `Surface` backgrounds that combine (flat, outline, panorama, **blur**,
  tooltip). **Animation:** `Animatable`/`AnimatableProperty` with an `Easing` interface (linear, sine,
  quadratic, cubic, quartic, expo). **Data-driven:** XML UI models validated by an XSD (`owo-ui.xsd`),
  templates, and **hot reload** of XML during development. It has a `Hud` API (components on the HUD), a
  HUD inspector screen, and good keyboard focus handling. Narration is thin.
- **braid (new, merged into 0.13):** a Flutter-style framework. Widgets are rebuilt cheaply,
  proxies/elements keep state, and instances do layout and paint. Layout uses box constraints
  (constraints go down, sizes come up). It has `StatefulWidget`, `InheritedWidget` (good for themes),
  keys, implicitly animated widgets, `Lerp` types, a hot-reload agent and an inspector. This is the most
  modern design in the ecosystem and the best model for our own toolkit.
- **owo-config:** annotations on a model class. An **annotation processor** generates a typed
  wrapper. Annotations include `@RangeConstraint`, `@RegexConstraint`, `@PredicateConstraint`,
  `@RestartRequired`, `@Sync`, `@Hook` observers, `@Nest`, `@SectionHeader` and `@ExcludeFromScreen`.
  The screen layout is an XML model. **Search** splits the query into words, highlights matches and
  jumps to each one with a counter.

### MoulConfig (NEU, used by SkyHanni)
- **Version and status:** 4.8.x on the default branch `v4`, with `modern-26.1`, `26.2` and `26.3`
  modules. Last commit 2026-10-04. **License: LGPL-3.0.** Java plus Kotlin; it needs the Kotlin runtime
  (already ruled out by our architecture).
- **Architecture:** annotation-driven options (`@ConfigOption`, `@ConfigEditorBoolean/Slider/Dropdown/
  DraggableList/Colour/Keybind/Text/InfoText/Button`, `@Accordion`, `@Category`, `@SearchTag`,
  `@ConfigLink`, `@ConfigOverride`) with its own immediate-style editors. It also has a separate
  **XML GUI** system (`XMLGuiLoader`, `MoulConfig.xsd`, bindings) and observable `Property` types. An
  experimental `shale` branch has a pure-Kotlin layout engine with an AWT test renderer. That is a good
  idea for unit-testing layout without the game.
- **UX:** search with search tags, accordions, chroma colours, draggable lists. It scales to SkyHanni's
  thousands of options. No narration; keyboard support is minimal.

### Elementa + UniversalCraft (Essential)
- **Status:** Elementa last commit 2026-10-07. UniversalCraft `master` (2026-11-30) builds
  26.1 to 26.3 for Fabric, Forge and NeoForge, and 26.4 for Fabric. **License: LGPL-3.0** for both. Kotlin.
  The docs say to **relocate (shade)** both into your own package.
- **Architecture:** a retained tree under a `Window`. **Constraint system:** each of x, y, width,
  height, radius and colour is a constraint (`PixelConstraint`, `RelativeConstraint`,
  `CenterConstraint`, `SiblingConstraint`, `ChildBasedSize`, `FillConstraint`, `AspectConstraint`,
  arithmetic with `+`/`-`, `coerceIn`). **Animation:** constraints can be animated with named curves
  (`Animations.OUT_EXP` and others), plus `transitions`. There are effects (scissor, outline),
  **SDF rounded rectangles and circles**, **MSDF fonts**, a markdown component and SVG.
  State: `State` and a newer `unstable/statev2`; `unstable/layoutdsl` is a declarative DSL.
- **Limits:** Kotlin, no narration, and shading plus relocating LGPL code adds licence obligations.

### LibGui (CottonMC)
- 18.0.1 for MC 26.3 (built against 26.3-rc-2), last commit 2026-09-12. **License: MIT.** Java.
  Retained `W*` widgets (`WGridPanel`, `WBox`, `WScrollPanel`, `WTabPanel`, `WTextField`, `WItemSlot`)
  on an item-slot grid, `BackgroundPainter` with **nine-patch** support (via LibNinePatch), and
  narration and focus support. It is built for block-entity inventory screens. No animation and no config
  features. Useful as a reference for nine-patch painting and focus handling.

### Cloth Config
- Branches `v26.1` to `v26.4`, last commit 2026-12-13. **License: LGPL-3.0.** Java. AutoConfig
  (annotations) plus a builder; `Requirement` for dependent options; a search field in the global
  screen. The maintainer has said there will be no new features (cited in YACL's README), so it is
  mostly ported, not developed. Vanilla look.

### MidnightLib
- `multiversion` branch builds 1.21.1 to 26.4 (Fabric and NeoForge), last commit 2026-12-10.
  **License: MIT.** Java. One ~430-line `MidnightConfig` class: static fields with `@Entry`/`@Comment`,
  and an auto-generated vanilla screen. Fine for small mods, too thin for us.

### ResourcefulConfig (Team Resourceful)
- v7.0.0 (2026-12-10) for 26.4; branches for 26.1.x, 26.2.x and 26.3. **License: MIT.** Java.
  Annotations (`@Config`, `@Category`, `@ConfigEntry`, `@Comment`, `@ConfigButton`, `@ConfigInfo`), its
  own styled screen with search (`ConfigSearching`), modal overlays, and a list of all configs. It can be
  shipped inside our jar (jar-in-jar).

### Fzzy Config
- 0.7.7 for 26.4, last commit 2026-12-08, Kotlin. A rich UX: themes are in progress, plus search,
  context menus, popups and suggestions. **License: TDL-M 1.3, which is not open source:** "This
  software may not be bundled with your code in any way", and it forbids redistribution and
  ports. **Excluded.**

### Mod Menu (TerraformersMC)
- Branches 26.1 to 26.4, last commit 2026-12-13 (`default_release_type=alpha` on 26.3). **License: MIT.**
  It is not a config library. It is the standard place users look for a mod's config button
  (`modmenu` entry point, config screen factory). Integrate as an optional dependency, compile-only.

### Reference only: WeaveUI (SBO's UI library)
- Kotlin. React-style components and hooks, real CSS (flexbox, grid, custom properties, transitions,
  keyframes), an SDF shader for radius, borders and shadows, CSS filters including blur, TTF text via
  FreeType, a HUD mode that **reuses paint commands until the content changes**, and CSS hot reload.
  Supports 26.1.2 to 26.4. **License: "All rights reserved"**: do not depend on it or reuse it.

### Comparison table

| Library | Lang | Model | Layout | Anim | Theming | Narration / keys | Search | 26.3 | Last commit | License | Fit for us |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Vanilla 26.x | Java | retained + deferred render state | linear, grid, frame, tabs | none | sprites, 9-slice | **yes / yes** | no | yes | n/a | Mojang | backend |
| YACL 3.9 | Java | builder, vanilla widgets | list + tabs | none | no | yes / yes | names | yes (to 26.4) | 2026-12-09 | LGPL-3.0 | interim settings renderer |
| owo-ui / braid 0.13 | Java | retained / Flutter-style | sizing + flow/grid; box constraints | easing, lerps | surfaces, XML | thin / yes | words + jump | **no (26.2)** | 2026-08-19 | MIT | study |
| owo-config | Java | annotations + AP | XML | via owo-ui | XML | — | yes | no | 2026-08-19 | MIT | study |
| MoulConfig 4.8 | Java + Kotlin | annotations, own editors, XML GUI | custom | little | textures | no / minimal | tags | yes | 2026-10-04 | LGPL-3.0 | no (Kotlin) |
| Elementa + UC | Kotlin | retained, constraints | constraints | animated constraints | SDF shapes, MSDF | no / partial | no | yes | 2026-10 / 11 | LGPL-3.0 | study |
| LibGui 18 | Java | retained | slot grid | none | 9-patch painters | yes / yes | no | yes | 2026-09-12 | MIT | study |
| Cloth Config | Java | builder + AutoConfig | list | none | no | yes / yes | yes | yes | 2026-12-13 | LGPL-3.0 | no (frozen) |
| MidnightLib | Java | annotations | list | none | no | basic | no | yes | 2026-12-10 | MIT | no (too thin) |
| ResourcefulConfig 7 | Java | annotations | own list | none | fixed style | basic | yes | yes | 2026-12-10 | MIT | possible interim |
| Fzzy Config | Kotlin | own | own | some | themes (WIP) | yes | yes | yes | 2026-12-08 | **TDL-M (not OSS)** | excluded |
| Mod Menu | Java | entry point | — | — | — | — | — | branch, alpha | 2026-12-13 | MIT | integrate |
| WeaveUI | Kotlin | React-like + CSS | flex, grid | CSS transitions | CSS tokens | no | — | yes | 2026-12-13 | all rights reserved | study only |

## Settings UX patterns

What the best implementations do, and what we should generate from our settings schema:

- **Search across everything.** Index the setting name, description, category path, search tags and
  aliases, in the user's language **and** English (players copy names from English guides). Match each
  word separately, as owo does, so "slayer alert sound" finds "Sound" under "Slayer › Alerts". Rank
  name hits above description hits. Show results with breadcrumbs, highlight the match, and step through
  matches as owo does. Allow `/sbu config <query>` and deep links by setting id.
- **Categories and groups:** tabs or a sidebar for areas (garden, dungeons …), collapsible groups
  (YACL groups, MoulConfig accordions), a feature master toggle at the group head.
- **Descriptions and previews:** every setting has a description (required by our schema). YACL
  shows images and animated WebP. **We can do better:** our HUD widgets and the settings screen share
  one toolkit, so the preview can be the *real widget* drawn with sample values, which updates live as
  the user changes colours or templates. Use static images only for world or effect features.
- **Defaults and reset:** a reset button on every setting (YACL), reset for a group or category, a
  "changed from default" marker and filter, and an undo for the session (Fzzy has undo).
- **Presets and profiles:** named full configurations (architecture §8.2), feature presets ("minimal",
  "everything on"), SkyHanni-style mass configuration of all feature toggles, and SBO-style diff
  before loading a preset.
- **Import and export:** export a subset (one feature, one category, the HUD layout) as a pack file or
  a copyable share string. Show a diff and validate before import.
- **Conditional visibility:** conditions come from our expression language over Values and other
  settings. Default to **showing disabled with a reason** ("needs: Slayer › Alerts enabled") rather than
  hiding, so search still finds the setting. Hide only settings that make no sense (dev-only, wrong
  context). YACL `available` and Cloth `Requirement` are the precedents.
- **What's new:** `since` in the schema gives a "new in this version" badge and filter (SBO has a
  What's New screen).
- **HUD link:** clicking a HUD element in the editor opens its settings, and each setting can show its
  element. Validate at build time that every widget has a settings link (SkyHanni's `@ConfigLink`
  check crashes dev builds when a link is missing).
- **Scaling to thousands of options:** a **virtualised list** (lay out and draw only the visible rows),
  lazy creation of controllers per category, a search index built from the schema once at startup (or by
  the annotation processor), and no per-frame string work. SkyHanni and MoulConfig show the
  annotation approach scales; the UI must not build every widget eagerly.

## Build vs depend

**(a) Depend on one library.** YACL is the only candidate that is Java, maintained, on 26.3 and
accessible. It covers settings only. It cannot draw the HUD, the HUD editor, custom widgets or rule
editors, and it cannot be themed. owo-ui would cover more, but it has no 26.3 build today, and every
port would wait on a third party. Elementa needs Kotlin and shading. Dandelion (Skyblocker) shows
what happens when one schema feeds two GUI libraries: you get only the features both share. Verdict:
not enough for "near-endless customization" or a HUD editor that shares widgets.

**(b) Build our own toolkit on vanilla rendering.** This gives one look, one theme system and one set
of widgets for the settings screen, HUD, editor, previews and overlays. Ports touch only the painter
and input adapter in `platform`, which fits the architecture rule that features never see Minecraft. Cost:
widgets, text input, scrolling, focus and narration must be written and tested. This is a few thousand
lines, the same size as SkyHanni's `Renderable` system or SBO's WeaveUI, which both projects found
worth building.

**(c) Hybrid (recommended).** Our own toolkit is the long-term UI for everything. During the first
months it is acceptable to render the *settings schema* through YACL behind a `SettingsRenderer`
interface so settings work before our toolkit is ready. That adapter is throwaway and must not leak
YACL types anywhere. Accessibility is kept by bridging our focus tree to vanilla narration and focus
navigation in `platform`.

**Licensing.** We have not chosen a licence yet. LGPL-3.0 libraries (YACL, Cloth, MoulConfig, Elementa)
may be used by code under any licence if they stay separate, replaceable jars: a Modrinth dependency
or Fabric jar-in-jar, unmodified, with their licence included. Shading and relocating (Elementa's
recommended route) makes the obligations harder to meet. Copying LGPL code into our files makes those
files LGPL. MIT code (owo, LibGui, MidnightLib, ResourcefulConfig, Mod Menu) may be copied with its
notice kept, but CLAUDE.md rule 4 still says to learn techniques rather than copy. Fzzy Config (TDL-M)
and WeaveUI (all rights reserved) cannot be bundled.

## Animation and theming techniques worth adopting

- **Time-based, interruptible animation.** Animate with real elapsed time (clamp `dt` after a lag
  spike), never per frame or per tick. When a target changes mid-animation, retarget from the current
  value (owo's `Animatable`, Elementa's animated constraints, braid's implicitly animated widgets).
- **Easing curves** as a small set of named curves (linear, cubic and expo in/out) plus a CSS-style
  cubic-bezier for packs. **Springs** (stiffness, damping, critically damped by default) for drag,
  snap and the HUD editor. They keep velocity on retarget, which easing curves cannot. No library
  we studied has springs, so this is our own addition.
- **Animate paint, not layout,** where possible (opacity, colour, offset, scale), so animating does not
  trigger relayout. Add a "reduce motion" setting that turns all durations to zero.
- **Design tokens.** A theme is data: named tokens for colours (surface, surface-raised, text,
  text-muted, accent, danger, focus ring), radius, spacing scale, border width, shadow, text scale and
  durations. Widgets reference tokens, never raw values. State variants (hover, pressed, focused,
  disabled) come from token rules. Themes are JSON and part of Packs. Ship a "vanilla" theme (sprites,
  no radius) and a "modern" theme. Theme inheritance flows down the tree (braid's `InheritedWidget`,
  WeaveUI's CSS custom properties).
- **9-slice** through vanilla GUI sprites with nine-slice scaling metadata. Resource packs can
  re-skin them for free (LibGui shows the painter pattern).
- **Rounded rectangles, borders and soft shadows** in one anti-aliased SDF fragment shader, registered
  as a custom `RenderPipeline` and emitted as our own `GuiElementRenderState`. Elementa, SkyHanni and
  WeaveUI all use SDF shapes; owo shows how custom render states fit into the 26.x GUI renderer.
- **Blur** via vanilla's menu background blur for full screens. Region (frosted panel) blur only as an
  opt-in theme feature using a custom render state, as owo does. It costs extra framebuffer passes, so
  keep it off the HUD by default.
- **Text:** use the vanilla font by default (pixel-consistent with the game, resource-pack aware).
  MSDF or TTF text (Elementa, WeaveUI) is a later, optional theme feature.

## Recommendations for our foundation

1. **Adopt option (c).** Build our own retained UI toolkit as the single UI for settings, HUD, HUD
   editor, rule and widget editors, and menu overlays. Allow YACL only as a temporary settings renderer
   behind `SettingsRenderer`, jar-in-jar, unmodified, with no YACL types outside its adapter.
2. **Split the toolkit by the dependency rule.** The widget description types live in `api`. Layout,
   focus, animation, theme resolution, hit-testing and text-field editing logic live in `core`, all pure
   Java. Only the painter (draw commands → `GuiElementRenderState`s and pipelines), font measurement,
   clipboard and input adapters live in `platform`.
3. **Layout model: box constraints** (braid/Flutter style: constraints down, sizes up), with a few
   containers (row, column, stack, grid, scroll, anchor-to-edge or to another widget). This covers
   Elementa-style relations without a general constraint solver, and it is fast and predictable.
4. **Retained and invalidated, not rebuilt per frame.** Widgets subscribe to observable Values. A
   change marks the widget dirty; layout and paint-command lists are cached per subtree and reused
   every frame until they are dirty again (WeaveUI HUD technique). Batch by pipeline, cull off-screen.
5. **Test layout without the game.** A headless measurement stub plus golden tests for layout trees
   (the idea behind MoulConfig's `shale` AWT renderer), and Fabric client game tests with screenshot
   comparison for the painter (Skyblocker already does this).
6. **Accessibility from day one.** The focus tree supports tab and arrow navigation and visible focus
   rings. `platform` bridges each widget's role, label and value to vanilla narration. Plan for
   controller input via the same focus model (YACL works with Controlify).
7. **Settings screen as a generated view of the schema:** virtualised list, word-based search over
   name, description, tags and category in both the user's language and English, breadcrumbs and jump,
   per-setting and per-group reset, a "changed" filter, "new since" badges, presets and profiles,
   import and export with a diff, and conditions shown as disabled-with-reason.
8. **Live previews:** settings for visual features show the real widget drawn with sample Values;
   static images and animated WebP only where a live preview is impossible.
9. **One HUD system and one editor** built from the same widgets: drag with spring snapping, scale,
   anchor to edges or other widgets, per-context layouts, and click-to-open settings. A build-time check
   ensures every HUD widget links to its settings.
10. **Theme as data:** a design-token JSON schema with inheritance, a vanilla and a modern built-in theme,
    themes shareable in Packs, and SDF rounded shapes and optional blur as theme features.
11. **Data-driven layouts later, not first.** owo's XML models with hot reload are valuable for
    custom widgets and Packs. Add a JSON layout format over the same `api` widget types once the code
    API is stable, and include a dev-only hot reload and widget inspector (owo and braid both have one).
12. **Integrate Mod Menu** as an optional compile-only entry point. Do not depend on owo-lib (no 26.3,
    large), MoulConfig or Elementa (Kotlin), Fzzy Config or WeaveUI (licences).
13. **Choose our own licence soon.** If it is not LGPL-compatible in spirit, keep all LGPL libraries as
    separate jar-in-jar dependencies and never copy their code into our sources.

Unverified items: vanilla nine-slice sprite metadata in 26.3 specifically (inferred from libraries'
`blitSprite`/`WidgetSprites` use and earlier versions); Mod Menu's 26.3 release state (branch exists,
build marked alpha); exact current Modrinth version lists (the pages load them dynamically).

## Sources

- Architecture input: `/tmp/research/architecture.md` §2, §8; project docs `docs/mods/SkyHanni.md`,
  `docs/mods/Skyblocker.md`, `docs/mods/SBO.md`, `docs/comparison.md`.
- YACL: https://github.com/isXander/YetAnotherConfigLib (README, `settings.gradle.kts`, `gradle.properties`, `src/main/java/dev/isxander/yacl3/{api,gui}`), https://modrinth.com/mod/yacl
- owo-lib: https://github.com/wisp-forest/owo-lib (branches `26.2`, `braid-ui`; `owo/ui/core`, `owo/ui/hud`, `owo/ui/parsing`, `owo/braid`, `owo/config`), https://modrinth.com/mod/owo-lib
- MoulConfig: https://github.com/NotEnoughUpdates/MoulConfig (branches `v4`, `shale`; `docs/Module.md`, `HEADER.txt`), https://notenoughupdates.org/MoulConfig/
- Elementa: https://github.com/EssentialGG/Elementa (README, `docs/`, `constraints/`, `unstable/`)
- UniversalCraft: https://github.com/EssentialGG/UniversalCraft (`settings.gradle.kts` on `master`)
- LibGui: https://github.com/CottonMC/LibGui (README, `gradle.properties`, `widget/`, `NinePatchBackgroundPainter`)
- Cloth Config: https://github.com/shedaniel/cloth-config (branch `v26.4`), https://github.com/shedaniel/ClothConfig/wiki
- MidnightLib: https://github.com/TeamMidnightDust/MidnightLib (branch `multiversion`)
- ResourcefulConfig: https://github.com/Team-Resourceful/Resourceful-Config (branch `26.x`), https://modrinth.com/project/M1953qlQ/version/2qMl5afY
- Fzzy Config: https://github.com/Fzzyhmstrs/fconfig (README, `LICENSE` TDL-M 1.3), https://github.com/fzzyhmstrs/Timefall-Development-Licence-Modified
- Mod Menu: https://github.com/TerraformersMC/ModMenu (branch `26.3`, `gradle.properties`)
- Dandelion: https://github.com/AzureAaron/dandelion (README)
- WeaveUI: https://github.com/SkyblockOverhaul/SBO-WeaveUI (README, LICENSE), https://skyblockoverhaul.github.io/maven/weaveui/
- Stonecutter (multi-version builds used by YACL, MidnightLib, SkyHanni): https://stonecutter.kikugie.dev/
