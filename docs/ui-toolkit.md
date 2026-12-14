# UI toolkit and HUD editor

Written 2026-12-14. Status: **api, core and the platform half built; the editor runs in game**
(checked by the dev-client self-test, see "Platform work" below).

This implements architecture.md §8.4 and §17 ("own retained UI toolkit", "one HUD system and one
editor") and follows the research in `docs/research/ui-frameworks.md` and
`docs/research/hud-and-overlays.md` (pull request 3). No other project's code was used; owo-ui's
braid, Elementa, Skyblocker's `PositionRule`, Odin and SBA were studied for ideas only.

## The split

| Layer | What lives there |
| --- | --- |
| `api/ui` | What features describe: `Element` (text, box, row/column flow, flex, stack, bar, item icon, spacer), `Span`, `ColorRef` (fixed colour or theme token), `ThemeTokens`, `Anchor`, `Rect`, `Size`, `Insets`, `BoxStyle`, `TextShadow`, `Align` |
| `api/hud` | `Hud` (the service), `HudWidget` (id, name, settings link, default placement, content function, preview values), `Placement` (target + two anchors + offset + scale), `VanillaElement` |
| `api/value` | `ValueReader`, which `Values` now extends; HUD content functions read values through it |
| `core/ui` | Layout (`ElementLayout`, `Constraints`, `LayoutNode`), `DrawList`, the `Painter` and `TextMeasurer` interfaces, themes (`Theme`, `Themes`, `ThemeCodec`), `LegacyText` (§ codes to spans), `TextCanvas` (ASCII painter for tests) |
| `core/ui/anim` | `AnimationClock`, `Easing` (named curves + CSS cubic-bezier), `Tween`, `Spring` |
| `core/ui/widget` | Interactive components for screens: `UiRoot` (layout, cached painting, hit test, pointer capture, focus and Tab order), `Panel`, `Label`, `Button`, `Toggle`, `Slider`, `TextField` + `TextEditState`, `ScrollList` (virtualised) |
| `core/ui/input` | `Key`, `KeyEvent`, `PointerEvent`, `Modifiers`, `Clipboard` |
| `core/hud` | `HudRuntime` (the live HUD and the editor's catalog), `HudLayout` (base + per-context overrides), `WidgetLayout`, `WidgetStyle`, `PlacementResolver`, `AutoAnchor`, `Snapper`, `EditHistory`, `HudSpace`, `ScreenProfile`, `LayoutCodec` |
| `core/hud/editor` | `HudEditor` (the editor's whole model, input to edits) and `HudEditorView` (records how it looks) |
| `platform/ui` | `MinecraftPainter` and `MinecraftTextMeasurer` over the game's GUI renderer and font, `HudHost` (the HUD layer that calls `HudRuntime.frame`, the `Hud` service, `hud_layout.json`), `HudEditorScreen` (input mapping, clipboard), `Narration` (narrator bridge), `VanillaHudRects` |

Features see only `api`. Everything that can be tested without the game is in `core` and has
tests; only the drawing calls and input plumbing are left for `platform`.

## How a feature shows a HUD widget

```java
ValueKey<Long> PURSE = ValueKey.of("skyblock.purse", Long.class);

context.own(context.service(Hud.class).add(HudWidget.builder("economy.purse")
        .settings("economy.purse")
        .placement(Placement.screen(Anchor.TOP_RIGHT, -4, 4))
        .content(values -> values.get(PURSE)
                .map(p -> Element.panel(Element.text(Span.of("Purse: ", ThemeTokens.TEXT_MUTED),
                        Span.of(String.format("%,d", p)))))
                .orElse(Element.EMPTY))
        .preview(PURSE, 1_234_567L)
        .build()));
```

The content function is not a draw call. `HudRuntime` calls it, records which values it read, and
calls it again only when one of those values changes. Returning `Element.EMPTY` hides the widget
(and lets widgets stacked under it close the gap). The same function draws the editor preview from
`preview(...)` values, so preview and live drawing can never disagree.

## Cost model (architecture §18.1)

- **Per frame, nothing changed:** for each visible widget, one `pushTransform`, a replay of its
  cached `DrawList` (flat arrays, no objects created), one `popTransform`. No layout, no content
  function, no placement maths.
- **A value changed:** only the widgets that read it rebuild: content function, layout, record.
- **Placements** are resolved again only when a widget's size, the layout, the screen size, the
  vanilla element positions or the context changed.
- **Screens** (`UiRoot`) record their draw list only after a component calls `repaint()` or
  `relayout()`; animations repaint until they settle.
- Tests check the rebuild counts (`HudRuntimeTest`, `WidgetTest`).

## Layout

Box constraints, as in Flutter and owo's braid: a parent passes the largest (and smallest) size a
child may take, the child answers with its size, the parent places it. Containers: `Flow` (row or
column with gap and cross-axis alignment, including stretch), `Flex` (shares leftover space by
weight), `Stack` (layers aligned to an anchor), `Box` (padding, background, border, radius,
minimum size). No general constraint solver: it stays fast and predictable. Golden tests draw
layouts as ASCII with `TextCanvas`.

## Themes

A theme is data: colour tokens (`text`, `text_muted`, `accent`, `danger`, `success`, `surface`,
`surface_raised`, `border`, `focus_ring`, `hud_background`, `bar_track`) and number tokens
(`radius`, `spacing`, `border_width`, `hud_padding`, `duration`). A theme lists only what it
changes and inherits the rest from its parent. Built in: `vanilla` (square, game-like) and
`modern` (inherits from vanilla). JSON format in `ThemeCodec`; packs will carry themes. A token
no theme defines draws magenta so it is easy to spot; a test checks that both built-in themes
define every token. Changing the theme re-records every widget once.

## Animation

Time-based, never per frame or tick. `AnimationClock` advances from the real clock with each step
clamped to 100 ms, so lag spikes do not make things jump. `Tween` retargets from its current value
when interrupted. `Spring` (critically damped by default, as the research recommended for drag and
snap) keeps its speed when the target moves. "Reduce motion" makes every animation finish at once.

## Interactive components

`UiRoot` runs a screen: lays out on resize, records once per change, hit-tests from the top,
captures the pointer during drags, tracks hover, and moves keyboard focus with Tab and Shift+Tab
in tree order. Every component has a `Role`, `label()` and `valueText()` so the platform can bridge
them to the game's narrator. `TextEditState` is the full one-line editing logic (caret, selection,
word jumps with Ctrl, cut/copy/paste, select all, length limit, filtered characters, never splits
surrogate pairs). `ScrollList` creates rows only for the visible range, so a settings list with
thousands of entries costs the same as one with twenty.

Not built yet (next for the settings screen): tabs, dropdown, colour picker, keybind field,
tooltips, a multi-line text area, and the generated settings screen itself.

## Placement model

A `Placement` puts point `self` of the widget on point `at` of a target, moved by an offset, with
the widget's own scale. Targets: the screen, another widget (stacks follow their top widget), or a
vanilla HUD element (hotbar, boss bar, sidebar, …) whose position the platform reports each frame.

- **Clamped when drawn, never when stored:** a small window for a moment never destroys a layout.
- **Hidden or empty widgets take no space**, so a stack closes the gap.
- **Cycles** cannot be made in the editor; in a loaded file they are broken by placing against
  the screen. A missing parent (an add-on removed) also falls back to the screen.
- **One coordinate conversion:** `HudSpace` turns GUI pixels into layout space (global HUD scale,
  and the GUI-scale correction when "constant pixel size" is on). The editor converts the mouse
  once, which avoids the kind of bug Skyblocker had when a separate HUD scale was applied.

## Layouts and contexts

`HudLayout` holds a base layout plus sparse overrides per context id (for example
`island.garden`, `dungeon.f7`, `menu`). An override contains only the widgets changed there; the
rest comes from the base. Entries for widgets that are not installed are kept untouched. Global
HUD scale and "constant pixel size" are stored with the layout.

Saved in its own file, `hud_layout.json` (format 1, crash-safe write with backup, one broken entry
skipped and reported, never the whole file). `LayoutCodec.toShareString` makes a compact
`SBU-HUD1:` string (gzip + Base64) for chat or Discord; reading one is size-limited.

## The editor

`HudEditor` is the editor's whole behaviour without drawing; `HudEditorView` records how it looks.

| Action | How |
| --- | --- |
| Move | Drag. Snaps to edges and centres of the screen, other visible widgets and vanilla elements, with guide lines. Hold **Alt** to move freely. Optional grid |
| Anchor | Automatic: a free drop anchors to the nearest third of the screen and keeps the exact position, so right-side widgets stay right on any monitor |
| Attach | Drop so it snaps to the same widget (or vanilla element) on both axes, for example docked under it. Dragging it away again detaches. `attachBelow` refuses cycles |
| Scale | Drag a corner handle (scales around the opposite corner), or + / - |
| Nudge | Arrow keys, Shift for 10 |
| Multi-select | Ctrl+click, box select on empty space, Ctrl+A. Group move, align (edges and centres), distribute, centre horizontally |
| Hide, lock, reset | Delete hides or shows (hidden widgets stay visible as ghosts). Lock blocks moves. Reset per widget or for the whole scope |
| Undo / redo | Ctrl+Z, Ctrl+Y or Ctrl+Shift+Z. Every action is one step, a whole drag included. Escape cancels a drag without a step |
| Settings | Right-click a widget opens its settings link |
| Per context | Choose "everywhere" (base) or a context; the editor warns when the chosen context is not the current one |
| Resolution preview | `ScreenProfile.PRESETS` (1080p at GUI 2/3/4, 1440p, ultrawide, 768p laptop, 4K): the simulated screen is drawn fitted into the real one and input is mapped into it |
| Overlaps | Overlapping visible widgets are outlined in red |

Every registered widget appears in the editor, drawn from its preview values, so nothing has to
be "on screen recently" to be movable (SkyHanni's limitation). A widget with no preview still gets
a labelled box to grab.

## Platform work

Done 2026-12-14 on Minecraft 26.4, in `platform/src/main/java/.../platform/ui/`:

1. **`MinecraftPainter`** over `GuiGraphicsExtractor`. Every rectangle is a unit square drawn under
   the pose transform, so fractional positions and hairlines (1 / scale) survive instead of being
   rounded to whole GUI pixels. Text: plain, `SHADOW` (the game's shadow) and `OUTLINE` (four
   offset copies in black). Bold goes through a bold component. Clips use the game's scissor stack,
   which applies the pose and intersects nested clips. Item icons: vanilla ids draw their item;
   before a world is joined (title screen) and for SkyBlock ids, a grey placeholder is drawn,
   because the game cannot make item stacks before item components are bound (found by the
   self-test: it crashed the editor at the title screen). Corners are still square.
2. **`MinecraftTextMeasurer`** over the game font, bold included; falls back to 6 px per character
   and a 9 px line before the font loads.
3. **`HudHost`** registers one Fabric HUD element after all vanilla ones
   (`HudElementRegistry.addLast`) that calls `HudRuntime.frame` with `HudSpace.of(guiWidth,
   guiHeight, guiScale, layout)`, the vanilla element rectangles and the context
   `island.<Mod API island>`. Drawing errors are logged three times and never crash the game.
   `VanillaHudRects` reports the hotbar, experience bar and health/food row from the game's fixed
   layout; boss bar, sidebar, chat and action bar depend on content and are still to do.
4. **Startup:** `HudHost` creates `HudRuntime` (vanilla theme), registers it as the `Hud` service
   before features activate, loads `config/skyblockultimate/hud_layout.json` (a damaged file falls
   back to its backup, then to an empty layout) and saves a copy on the background writer whenever
   the editor closes.
5. **`HudEditorScreen`**, opened by `/sbu hud` (on the next tick, after chat closes) or the
   "Open HUD editor" key (unbound by default, under the "Skyblock Ultimate" category). Mouse and
   keys go to `HudEditor`; keys are mapped by position for arrows and the like and by typed
   character for letters, so shortcuts follow the keyboard layout. The view is recorded after
   input or a layout change and replayed every frame. Extra keys: scroll wheel scales the
   selection, Ctrl+C copies the layout as an `SBU-HUD1:` string, Ctrl+V imports one as one undo
   step, P cycles the resolution previews, E switches between everywhere and this island, H hide,
   L lock, R reset (Shift+R everything). Right-click names the settings link; the settings screen
   is not built yet. The editor never pauses the game.
6. **`Narration`** turns a component's `Role`, `label()` and `valueText()` into what the narrator
   reads ("Volume, slider, 40%") and queues text with the game narrator when it is on. The editor
   narrates its title and usage, and reads out the selected widget.
7. **Screenshot test:** the dev-client self-test (`gradlew :platform:runClient -PsbuSelfTest`) now
   also checks the font measurer and the `Hud` service, adds a sample widget, opens the editor,
   writes `platform/run/screenshots/sbu-hud-editor.png`, closes the editor and checks that
   `hud_layout.json` was saved, then removes the sample again. Result on 2026-12-14: PASS (20
   checks). A screenshot of a live HUD widget needs a world, so it waits for a client game test
   (Fabric's `fabric-client-gametest-api-v1`, which can create a world).

![HUD editor at the title screen, from the self-test](images/hud-editor-selftest.png)

Still to do on the platform side: rounded corners (SDF pipeline), item icons for SkyBlock ids
(needs the item data repository), the remaining vanilla element rectangles, a world-based client
game test, and the settings screen that right-click should open.

## Open points

- Whether the HUD editor also opens over inventories for in-menu layouts (the model supports it:
  "menu" is just another context; the screen part is platform work).
- Whether "constant pixel size" should be on by default.
