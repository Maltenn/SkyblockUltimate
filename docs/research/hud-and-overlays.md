# HUD editors, overlays and in-world visuals: research for Skyblock Ultimate

Date: 2026-12-14. Scope: how SkyBlock mods and general HUD mods position, edit and style HUD elements, and how they draw world overlays. Input to architecture section 8.4 (one HUD system, one editor).

Method: I read the current source of SkyHanni, Skyblocker, SBO, Odin, Firmament (and its vendored Jarvis library), NEU, Skytils, SkyblockAddons (SBA) and MiniHUD on GitHub, plus issue trackers and product pages. I studied technique only and copied no code. **Not verified** (marked where used): Lunar/Feather editor internals (closed source; only patch notes were read), Xaero's settings (closed source), and anything about SkyHanni's issue tracker, which this session could not open. The web-fetch budget ran out partway through, so a few general-mod details come from GitHub-hosted docs only.

---

## 1. Summary

- **Three position models exist.** (a) Signed pixels: SkyHanni and NEU use x/y in GUI pixels, where a negative value means "measured from the right or bottom". (b) Fractions: Skytils stores x/y as a fraction of the screen, and Odin stores a fraction of the *free space* (screen size minus element size). (c) Anchor plus offset: SBA (5 screen anchors), Skyblocker's `PositionRule` (a 3×3 anchor point on a parent, which is the screen or **another widget**, plus a 3×3 point on the element and an integer offset) and Jarvis (quadrant anchors). Skyblocker's model is the most capable one in the SkyBlock space and is the closest to what we want.
- **Snapping varies a lot.** Odin snaps by default to the edges and centers of the screen and of other elements, shows aqua guide lines, and Shift turns snapping off. Skyblocker snaps only while Shift is held, but a snap also **creates an anchor link** to the other widget ("docking" opposite edges, "aligning" same edges). SBA snaps to other elements' edges and draws blue guides. SkyHanni, NEU, SBO and Firmament do not snap.
- **Nobody has undo, multi-select, or a way to preview other GUI scales.** Only Skyblocker has per-context layouts (per island and per tab layer). Previews with fake data are common (`demoRender`, `drawExample`, `exampleView`, `extractWidgetRenderStateForConfig`). SkyHanni is the exception: its editor shows only elements drawn in the last 15 seconds.
- **Typical complaints:** positions not saving or resetting after a restart (Skyblocker #2217, #2726), widgets overlapping on certain islands with no easy fix (#1428), the editor's math breaking when a separate HUD scale is applied (#670), elements you cannot edit because they are hidden (SkyHanni's own editor hint), and snapping to hidden elements (fixed in Lunar).
- **World rendering in MC 26.x** uses "extract, then submit". The best design is Skyblocker's: a collector that frustum-culls at submit time, keeps depth-tested and through-walls lists separate, draws boxes **instanced** in one call, has OIT pipeline variants, and **assigns each custom pipeline to an Iris program** through the optional Iris API. Firmament users asked for the same thing (Firmament #304).

---

## 2. Per-mod findings

### SkyHanni (Kotlin, MoulConfig `Position`)
- **Storage:** `Position(x, y, scale, centerX, centerY)` as integers in GUI pixels. A negative x or y means "anchored to the right or bottom edge". When you drag past the middle of the screen, `moveX`/`moveY` **flip the sign automatically**, which gives an implicit 2-way anchor per axis. `centerX`/`centerY` align content around the point. When drawn, the position is clamped into the screen, but the stored value is left unchanged. Scale is per element (0.1 to 10) times a global GUI scale setting.
- **Editor (`/sh gui`, or a hotkey):** drag; scroll to scale by 0.1; arrow keys nudge by 1 (Shift: 10); a reset key; **right-click opens the element's config option** (enforced by `@ConfigLink`, and the dev build crashes if a link is missing). It also works over open inventories, with a separate "chest GUI" position variant.
- **Weakness:** it only lists elements rendered in the last 15 seconds. The editor itself tells users "To edit hidden GUI elements set a key… then click that key while the GUI element is visible". It has no snapping, undo or multi-select.

### Skyblocker (Java, `WidgetsConfigurationScreen`, `/skyblocker hud`)
- **Storage:** `PositionRule(parent?, parentAnchor{v,h}, thisAnchor{v,h}, relativeX, relativeY)`, saved through a Codec to `hud_widgets.json` with a data fixer and tests. The parent can be another widget, so widgets chain into stacks.
- **Auto-anchor:** when a widget has no parent, the editor picks the screen anchor from which third of the screen the widget's center is in (a dead zone of ±25 px around the center). Moving a widget from left to right therefore re-anchors it to the right without the user doing anything, much like SBA.
- **Snapping (Shift held):** it builds a snap box per edge and scores candidates by Manhattan distance. "Docking" snaps opposite edges together (widget B sits under A), and "aligning" snaps the same edges. The best candidate becomes the widget's **parent**. The screen is treated as a pseudo-widget, so edge snapping uses the same code.
- **Other editor details:** arrow nudge by 1, Delete removes a widget from the layer, a side panel holds per-widget options (`getOptionWidgets`), there is an "add widget" list filtered by location, and holding Ctrl removes the background blur so you can see the game. A **per-location** `ScreenConfig` with three layers (HUD, main tab, secondary tab), and a `CopyTracker` copies a layout to other islands. It warns when you edit a location you are not in.
- **Previews:** every widget has `extractWidgetRenderStateForConfig`, its own config-preview render.
- **Weaknesses:** the issues listed in section 3. The model is powerful but hard to explain. A separate legacy editor still exists for titles and status bars, which is the "second position system" we want to avoid.

### SkyblockOverhaul (SBO)
- `HudElement(name, x, y, scale)` in absolute GUI pixels, kept per account. It is **clamped into the screen** at draw time (`baseX`/`baseY` clamp) and on edit, and scale is limited to 0.5–5 (scroll or +/-). Elements have example views, so empty overlays can be positioned. Each overlay has a collapse "eye" toggle, an allowed-screens list (draw in chat or inventory), and cheap requirement bitmasks checked every 4 ticks. Reset per element and for all. No snapping or anchoring.

### Odin (Kotlin, `HudManager`)
- **Storage:** `relX`, `relY` in the range 0..1 as a fraction of the *free space* (`screen − scaledSize`), plus scale and enabled. 0 means flush left/top and 1 means flush right/bottom. **It cannot go off-screen at any resolution or GUI scale, and an element at the right edge stays at the right edge.** It includes a migration from legacy pixel values.
- **Editor:** snapping is on by default, and holding Shift turns it off. Snap lines are the start, center and end of the screen and of every *enabled* HUD element, and both axes snap on their own, drawn as aqua guide lines. Arrow keys nudge by 5, +/- scale by 0.1, and a hover label shows the name and description. Every element draws an example while the editor is open.
- **Limit:** with fractions there are no element-to-element anchors. If a neighbour grows, nothing follows it.

### Firmament and Jarvis
- Firmament stores `HudPosition(x, y, scale)` in absolute pixels and registers each HUD with **Jarvis**, nea's cross-mod "common config index and HUD editor" library (LGPL/GPL, now vendored in Firmament). `JarvisHud` exposes id, position, `isEnabled`, `isVisible`, unscaled size and label. The `Scalable` sub-interface adds scale, and `getEffectivePosition` uses a visited set to guard against **anchor cycles**. The Jarvis editor scales by **dragging a corner around the opposite corner**, which is more intuitive than scrolling, and anchors by screen quadrant. Snapping "to other HUD elements" is still an open item in Jarvis's TODO. Firmament's adapter returns `isVisible = true` with a TODO note.

### NotEnoughUpdates
- MoulConfig `Position(x, y, centerX, centerY)`, the ancestor of SkyHanni's model (signed pixels, with no scale in the base class). The editor edits all text overlays at once and keeps the original positions so they can be restored.

### Skytils
- `GuiElement(name, scale, x, y, textShadow)`, with x and y stored as **fractions of screen size** of the top-left corner. Each element has a text shadow mode (none, normal, outline) and `demoRender()` for the editor. Because the fraction is of the top-left corner, an element placed near the right edge can stick out after a GUI-scale change. That is exactly what Odin's free-space fraction fixes.

### SkyblockAddons (SBA, legacy 1.8.9)
- **Anchors:** TOP_LEFT, TOP_RIGHT, BOTTOM_LEFT, BOTTOM_RIGHT and **BOTTOM_MIDDLE** (for things around the hotbar), with float coordinates relative to the anchor. `setClosestAnchorPoint` re-anchors to the nearest one when you release the element. The anchor points are drawn in the editor, and the one in use is highlighted.
- **Snapping** to other elements' edges, within a radius of 120 px, with blue guide lines. It can be toggled in the editor.
- Corner **resize handles**. Separate edit modes for "rescale features" and "resize bars" (bars have their own x/y size). "Show colour icons" lets you recolour elements from the editor.

### General HUD mods
- **Lunar** (patch notes only, internals unverified): fixes for "snap after release", "center snap not snapping", and notably "**mods no longer snap to hidden mods**", plus easier edge placement, a move cursor while dragging, and 1 px outlines between adjacent mods.
- **HUD Designer** (Fabric, up to 26.2): drag, resize handles, **lock**, show/hide, live preview, reset per element or all. Snapping guides, profiles and import/export are listed as planned.
- **MiniHUD:** info lines placed by `hudAlignment` (one corner or center) plus `textPosX`/`textPosY`, with `fontScale`, `useTextBackground`, `useFontShadow`, sort lines by length, and `requireSneak` or a required key to show them. Of note: **`offsetSubtitleHud` moves the vanilla subtitles out of the way** of its text, a simple fix for collisions with vanilla elements.
- **AppleSkin:** draws *on top of* vanilla hunger and health bars (saturation, exhaustion, and a flashing preview of what held food would restore) and adds food values to tooltips. A good model for features that add to vanilla UI rather than replace it.
- **Status Effect Bars:** thin duration bars under the vanilla effect icons. Colours and bar position are configurable, and bars hide for beacon or very long effects to reduce clutter.
- **WoW Edit Mode** (player feedback, for comparison): players asked for stronger element-to-element snapping, arrow nudging, a "center" button, and mirroring. These are the same gaps as in Minecraft mods.

---

## 3. Common complaints and how better mods solve them

| Problem | Seen in | Better solution |
| --- | --- | --- |
| Elements off-screen or misplaced after a GUI scale or resolution change | Pixel and top-left fraction models (Skytils); SkyHanni clamps when drawing | Clamp when drawing but never write the clamp back (SkyHanni, SBO). Store relative to the nearest anchor (SBA, Skyblocker) or as a free-space fraction (Odin) |
| Editor math wrong when an extra HUD scale applies | Skyblocker #670 (tab HUD scale ≠ 100%) | One coordinate space: convert mouse to layout space once, in one place |
| Positions reset after restart | Skyblocker #2217, #2726 | Atomic saves, versioned codec, tests (Skyblocker now has a HUD data-fixer test); save on editor close and on every commit |
| Widgets collide on a specific island | Skyblocker #1428 | Per-context layouts *plus* per-widget scale; anchoring widgets to each other so stacks reflow |
| Can't edit an element that isn't showing | SkyHanni (only shows recently drawn elements) | Show every registered widget in the editor with mock data (Odin, Skytils, SBO, Skyblocker); mark disabled or out-of-context ones as ghosts |
| Snapping to hidden or irrelevant elements | Lunar (fixed) | Snap only to elements visible in the edited context |
| Anchor chains that loop or break when a parent is removed | Jarvis guards with a visited set | Validate the anchor graph as a DAG; when a parent is hidden or deleted, fall back to the parent's own anchor |
| Two position systems | Skyblocker (legacy editor for titles and bars), SkyHanni (chest-GUI variant) | One model and one editor for everything, including titles, bars and in-menu overlays |

---

## 4. In-world visuals

**Render architecture (MC 26.x).** Both Skyblocker and SBO use the extract-then-submit flow. Skyblocker's design is the reference to follow:

1. At `LevelExtractionEvents.END_EXTRACTION` it makes a primitive collector with the camera frustum. Features call `submitFilledBox`, `submitOutlinedBox`, `submitFilledBoxWithBeaconBeam`, `submitLinesFromPoints`, `submitLineFromCursor` (tracer), `submitText`, `submitCylinder`/`Sphere`/`Circle`, `submitBlockHologram`, `submitTexturedQuad`.
2. Primitives are **frustum-culled on submit** and stored as plain state records, in separate lists for depth-tested and through-walls drawing.
3. At `LevelRenderEvents.COLLECT_SUBMITS`, registered feature renderers draw them. **Filled and outlined boxes are instanced**: box data is packed into a texel buffer and drawn in one call with a small custom vertex shader.
4. Pipelines are built from vanilla snippets. Through-walls variants simply remove the depth-stencil state. There are **OIT variants** for the order-independent-transparency path, and the Vulkan backend is detected for its quirks. Client game tests compare screenshots of OIT and non-OIT output.

This is the shape architecture section 8.4 already describes ("features describe shapes, platform draws them, batched and culled").

**Shader packs (Iris) and Sodium.** Custom pipelines are invisible or broken under shader packs unless they are assigned to an Iris program. Skyblocker calls `IrisApi.assignPipeline(pipeline, IrisProgram.BASIC | LINES | TEXTURED)` through `MethodHandle`s, so Iris stays an optional dependency, and SBO registers its pipelines the same way. Firmament issue #304 asked for exactly this. JourneyMap has a "Shader Beacon" toggle ("lets shaders do their thing… may have unexpected results"), so offering an opt-out is sensible. I found no Sodium-specific problems for overlays drawn through vanilla pipelines and Fabric events. Sodium matters only for mixins into chunk or block rendering, which we should avoid (not verified beyond the absence of issues).

**Waypoints.**
- Types: filled box, outline, beacon beam, highlight, or combinations. Each has its own colour, alpha and through-walls flag (Skyblocker `NamedWaypoint`).
- Labels use **distance scaling**: Skyblocker's scale is `max(distance/10, 1)`, which keeps the label the same size on screen beyond 10 blocks. SkyHanni's `drawDynamicText` does the same job.
- JourneyMap's beacon settings make a good checklist: show name, show distance, label background, bold, font scale (0.5–5), **auto-hide label or icon unless you look roughly toward it (horizontal and vertical angle ranges)**, minimum distance (hide when you are on top of it), maximum distance, ignore render distance, and stationary or rotating beam. Xaero offers similar options (not verified).
- SBO precomputes guess lines per tick and only draws in the render callback, and Skyblocker caches per tick. Never compute paths per frame.

**Entity highlighting.** There are two techniques:
- The vanilla **outline (glow)** buffer with a per-entity colour override. Skyblocker's `MobGlow` computes the colour once per entity per tick and caches it; per-island "glow adders" decide which mobs glow. SBO and SkyHanni use AzureAaron's `render-chest` library, which provides a `CustomGlowCallback`.
- **Model tint or hitbox boxes.** SkyHanni's `setEntityColor` with a condition, or simply a box at the interpolated bounding box.

Boxes are the robust fallback when shader packs change the outline pass (not verified per shader pack).

**Inventory and menu overlays.**
- Rarity backgrounds: Skyblocker blits a sprite behind the slot with a configurable opacity. The rarity is cached per stack (on the stack itself, through an injected interface).
- Slot text, highlights and tooltip adders are **pre-filtered per screen when the menu opens**. Our architecture already plans this ("chosen once when a menu opens").
- Tooltip extensions come from a priority-ordered list of adders. Grid tooltip components handle compact previews (backpacks).

---

## 5. Visual and theming ideas players like

- **Rarity colours everywhere:** slot backgrounds (with an opacity slider), tooltip borders, item names in trackers, and waypoint colours by rarity or category. Keep one central palette.
- **Chroma text:** an animated rainbow. It started in SBA, and SkyHanni does it with a chroma shader. Speed, size and direction settings are common (SkyHanni's options not verified in detail).
- **Text style per element:** shadow none, normal or outline (Skytils); background box with colour and alpha (MiniHUD `useTextBackground`); padding; rounded corners (Odin and SkyHanni have rounded-rectangle shaders).
- **Compact modes:** collapse an element to a title bar (SBO's eye toggle), "compact display" variants in SkyHanni, and sorting lines by length (MiniHUD).
- **Colour customisation in the editor itself** (SBA's colour icons), and one global accent colour with a darker shade for secondary info (Lunar's own advice).
- **Context-aware HUDs:** show a widget only on certain islands, or only while holding a specific item (SBO's requirement bits, Skyblocker's `available` predicate). Players want a clean screen when nothing is relevant.

---

## 6. Recommendations for our foundation

1. **Position data model.** Each widget stores a `Placement`: `target` (the screen, another widget id, or a **vanilla HUD element** such as hotbar, boss bar, scoreboard, action bar or effects), `targetPoint` and `selfPoint` (one of 9 anchor points each), `offsetX`/`offsetY` in GUI-scaled pixels, `scale`, and `visible`. This is Skyblocker's model plus vanilla targets. It covers SBA's BOTTOM_MIDDLE use case and MiniHUD's subtitle collision.
2. **Auto-anchor on drop.** When a widget is dropped without snapping, re-anchor it to the nearest of the 9 screen points and recompute the offset, so the visible position does not change (as in SBA and Skyblocker). Users never need to understand anchors, and right- or bottom-aligned widgets stay there at every resolution. Also right-align text in widgets anchored on the right, as SkyHanni does with `centerX`.
3. **Clamp when drawing, never on save.** Always keep the full widget on screen when drawing, using the same clamp as SBO and Odin. Leave the stored offset unchanged, so a temporary small window does not destroy a layout.
4. **Anchor graph rules.** Anchors form a DAG, and the editor refuses a link that would create a cycle (Jarvis's visited set). Resolve positions in topological order once per layout change, not per frame. If a parent is hidden, the child takes the parent's own anchor, so stacks close the gap. If a parent is deleted, convert the child to a screen anchor at its current position.
5. **Scale.** Effective scale = widget scale × global HUD scale. Add an optional "constant pixel size" mode that divides by the Minecraft GUI scale for users who switch GUI scale often. Convert the mouse into layout space in one place, to avoid Skyblocker #670.
6. **Per-context layouts as sparse overrides.** One base layout plus *override entries* per context key (island, dungeon floor or boss, "in menu", custom condition from the Values registry). An override holds only the changed placements. This avoids copying whole layouts (Skyblocker's `CopyTracker`). The editor shows which context is being edited, offers "edit for: everywhere / this island / …", and warns when that context is not the current one.
7. **Editor: show everything.** List every registered widget, not only recently drawn ones (avoiding SkyHanni's gap). Each widget declares a `preview()` that feeds **mock Values** through its normal template, so previews and live rendering share one code path. Out-of-context or disabled widgets appear as ghosts that you can toggle on. Snap only to widgets visible in the edited context (Lunar's fix).
8. **Editor: snapping and guides.** Snapping is on by default and a modifier disables it (Odin's behaviour is friendlier than Skyblocker's Shift-to-snap). Snap targets are the edges and centers of the screen, of other widgets and of vanilla elements. Draw guide lines. A snap to another widget offers "attach" (create an anchor link, Skyblocker-style docking or aligning) or "align only". Add an optional grid (size setting) and a "center horizontally" button.
9. **Editor: interaction.** Drag; corner handles scale around the opposite corner (Jarvis); scroll or +/- to scale; arrow keys nudge by 1 (Shift: 10); **multi-select** (drag a box or Ctrl+click) with group move, align and distribute; **undo/redo** (a command stack, which none of the studied mods has); per-widget and global reset; lock; right-click opens the widget's settings (SkyHanni's `@ConfigLink` idea, checked at build time by our annotation processor); an overlap highlight; Ctrl to see the world without blur; open over inventories for in-menu layouts.
10. **Editor: resolution preview.** A switch that simulates other GUI scales and aspect ratios (for example 2/3/4 and 16:9 or 21:9) inside the editor, so users see clamping and overlaps before they happen. No studied mod does this. It is a direct fix for the most common category of complaint.
11. **Uniform style properties.** These are handled by the platform for every widget: text shadow (none, normal, outline), background colour and alpha, padding, border and corner radius, text colour and accent, chroma (shader-based), text alignment, compact or collapsed mode. Store them in the layout, so packs carry them.
12. **Storage and sharing.** Keep layouts in their own versioned file (not in feature settings) with a codec, migrations and tests (Skyblocker has a HUD data-fixer test; positions resetting is the top complaint). Write atomically when the editor closes. Export and import a layout, or one context, as a pack section, plus a compact copy-paste string for Discord. Record the reference screen size in exports for information only; the anchor model makes positions portable without it.
13. **World overlay pipeline.** Adopt the collector design: features submit shapes (box, outline, beam, line, tracer, text, circle, sphere) in the extract phase; the platform frustum-culls, keeps depth-tested and through-walls lists apart, instances boxes, and supplies OIT variants. Register every custom pipeline with Iris through an optional reflective call, and add a "let shaders affect overlays" toggle. Add screenshot game tests early, as Skyblocker does.
14. **Waypoint and label defaults.** Labels scale with `max(distance/k, 1)`; minimum and maximum distance; auto-hide by view angle; label background; distance text; per-waypoint through-walls flag; colour by category or rarity; and a per-frame label budget with the nearest drawn first. Paths and guesses are computed per tick or on events, never per frame.
15. **Entity highlight service.** One service decides each entity's highlight once per tick from registered rules (glow colour, box, tint), with conflict priority between features. It renders through the vanilla outline pass, with a box fallback. Consider `render-chest` (check its license) or our own equivalent.
16. **Menu overlays.** Slot backgrounds, slot text and tooltip lines are registered through the "chosen on menu open" mechanism, with a central rarity palette and opacity setting and per-stack caching of parsed item data.

---

## 7. Sources

Source code (read for technique only):
- SkyHanni `Position.kt`, `GuiPositionEditor.kt`: https://raw.githubusercontent.com/hannibal002/SkyHanni/beta/src/main/java/at/hannibal2/skyhanni/config/core/config/Position.kt and `.../config/core/config/gui/GuiPositionEditor.kt`
- Skyblocker `PositionRule.java`, `WidgetsConfigurationScreen.java`, `HudWidget.java`, `SkyblockerRenderPipelines.java`, `IrisCompatibility.java`, `NamedWaypoint.java`, `ItemRarityBackground.java`: https://github.com/SkyblockerMod/Skyblocker (master, under `src/main/java/de/hysky/skyblocker/`)
- SBO `OverlayEditScreen.kt`, `HudElement.kt`: https://github.com/SkyblockOverhaul/SBO (`src/main/kotlin/net/sbo/mod/utils/overlay/`)
- Odin `HudManager.kt`, `HudLayer.kt`, `HUDSetting.kt`, `HUDElement.kt`: https://github.com/odtheking/Odin (`src/main/kotlin/com/odtheking/odin/clickgui/`)
- Firmament `JAnyHud.kt`, vendored Jarvis `JarvisHudEditor.java`: https://github.com/FirmamentMC/Firmament ; Jarvis: https://github.com/nea89o/jarvis (`JarvisHud.java`, `TODO.md`)
- NEU `Position.java`, `GuiPositionEditor.java`: https://github.com/NotEnoughUpdates/NotEnoughUpdates
- Skytils `GuiElement.kt`: https://github.com/Skytils/SkytilsMod (dev)
- SkyblockAddons `LocationEditGui.java`, `ConfigValues.java`, `EnumUtils.java`: https://github.com/BiscuitDevelopment/SkyblockAddons (development)
- MiniHUD `Configs.java`: https://github.com/sakura-ryoko/minihud (1.21.11)

Issues:
- Skyblocker #2217 https://github.com/SkyblockerMod/Skyblocker/issues/2217 ; #2726 https://github.com/SkyblockerMod/Skyblocker/issues/2726 ; #1428 https://github.com/SkyblockerMod/Skyblocker/issues/1428 ; #670 https://github.com/SkyblockerMod/Skyblocker/issues/670 ; #2478 https://github.com/SkyblockerMod/Skyblocker/issues/2478
- Firmament #304 (Iris support) https://github.com/FirmamentMC/Firmament/issues/304

Product pages and docs:
- JourneyMap waypoint beacon settings: https://github.com/TeamJM/journeymap-docs/blob/6c060919b96ec1f5b88b2458497ce967e1bffaf9/docs/en/client/settings/waypoint-beacon.md
- Lunar Client patch notes 17: https://lunarclient.com/news/patch-notes-17 ; HUD setup article: https://www.lunarclient.com/news/the-best-hud-setup-for-lunar-client
- HUD Designer: https://modrinth.com/mod/hud-designer
- MiniHUD: https://modrinth.com/mod/minihud ; AppleSkin: https://modrinth.com/mod/appleskin ; Status Effect Bars: https://modrinth.com/mod/status-effect-bars
- Firmament: https://modrinth.com/mod/firmament
- WoW Edit Mode feedback: https://us.forums.blizzard.com/en/wow/t/feedback-on-the-hud-edit-mode/1387986
- Existing project notes: `docs/mods/SkyHanni.md`, `docs/mods/Skyblocker.md`, `docs/mods/SBO.md`
