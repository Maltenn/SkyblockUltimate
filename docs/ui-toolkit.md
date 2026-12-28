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
| `api/ui` | What features describe: `Element` (text, box, row/column flow, flex, stack, bar, item icon, worn set, spacer), `Span`, `ColorRef` (fixed colour or theme token), `ThemeTokens`, `Anchor`, `Rect`, `Size`, `Insets`, `BoxStyle`, `TextShadow`, `Align` |
| `api/hud` | `Hud` (the service), `HudWidget` (id, name, settings link, default placement, content function, preview values), `Placement` (target + two anchors + offset + scale), `VanillaElement` |
| `api/value` | `ValueReader`, which `Values` now extends; HUD content functions read values through it |
| `core/ui` | Layout (`ElementLayout`, `Constraints`, `LayoutNode`), `DrawList`, the `Painter` and `TextMeasurer` interfaces, themes (`Theme`, `Themes`, `ThemeCodec`), `LegacyText` (§ codes to spans), `TextCanvas` (ASCII painter for tests) |
| `core/ui/anim` | `AnimationClock`, `Easing` (named curves + CSS cubic-bezier), `Tween`, `Spring` |
| `core/ui/widget` | Interactive components for screens: `UiRoot` (layout, cached painting, hit test, pointer capture, focus and Tab order, one popup layer), `Panel`, `Label`, `Button`, `Toggle`, `Segmented`, `Dropdown`, `Slider`, `TextField` + `TextEditState`, `ScrollList` (virtualised, rows of their own heights), `Marks` |
| `core/ui/input` | `Key`, `KeyEvent`, `PointerEvent`, `Modifiers`, `Clipboard` |
| `core/hud` | `HudRuntime` (the live HUD and the editor's catalog), `HudLayout` (base + per-context overrides), `WidgetLayout`, `WidgetStyle`, `PlacementResolver`, `AutoAnchor`, `Snapper`, `EditHistory`, `HudSpace`, `ScreenProfile`, `LayoutCodec` |
| `core/hud/editor` | `HudEditor` (the editor's whole model, input to edits) and `HudEditorView` (records how it looks) |
| `platform/ui` | `MinecraftPainter` and `MinecraftTextMeasurer` over the game's GUI renderer and font, `HudHost` (the HUD layer that calls `HudRuntime.frame`, the `Hud` service, `hud_layout.json`), `HudEditorScreen` (input mapping, clipboard), `Narration` (narrator bridge), `VanillaHudRects` |

Features see only `api`. Everything that can be tested without the game is in `core` and has
tests; only the drawing calls and input plumbing are left for `platform`.

Experimental `api.text.DisplayMasks` applies equal-length replacements to display copies of sidebar, Tab, chat and local output. `ChatFilter` runs earlier. The platform wraps a temporary chat message and refreshes scrollback from originals when masks change. Own mask and overlay registrations through the feature context.

## Armor on the player's model

`Ui.worn(pieces)` (`Element.WornSet`) shows four `WornPiece`s on the player's own model. A piece is a
SkyBlock id plus an optional `WornPiece.Look`, an opaque copy of the real item that only `platform` can
read; get it from the `WornLooks` service while the menu is open (`menuSlot(slot, id)`), and keep it as
long as the game runs. Without a look the piece is drawn from the item list. `WornLooks.available()` is
false where there is no model (tests, tools): show icons then. A `Painter` that cannot draw the model
draws the icons.

`platform/ui/WornFigure` builds a render state of its own (the player's skin and layers, a fixed pose)
and never touches the player. It is rebuilt only when the pieces, the skin or the world change, and
costs one entity draw per frame. The game has one texture for entities in the GUI, so a second set in the
same frame would show the wrong armor: show one at a time.

A menu panel gets the width and height of the free side. A row too long for it puts its value under the name
(`NarrowRows`), so a name is never cut for its value; a sentence wraps at its words. A column too tall folds its tallest
cards (`PanelFold`): title and warnings stay, the last line counts the missing rows, and the wheel over the card moves them.

A row of a menu panel can open a card beside the menu: return `PanelPart.card(shift -> ...)` from the
panel's `PartProvider`. It shares its place with the card of a hovered slot.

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

### One number, and facts in columns (round 17)

- **`Ui.key`** marks the one number of a card the player came for; `Ui.keyRow`, `Ui.keyItemRow` and `Ui.keySpan`
  are its row forms. `Ui.card` gives the key colour to a plain number beside its title by itself, unless a row
  carries the key. `Ui.row`, `Ui.value` and `Ui.itemRow` with a `Tone` colour only `SUCCESS`, `WARNING` and
  `DANGER`; every other tone is plain. The theme decides the colour (token `key_value`).
- **`Ui.columns(label, facts...)`** is a row with one to four facts, each `Ui.value` or `Ui.key`, for cards that
  list the same facts for several things. All such rows of a card, also those in its groups, share one grid
  (`core.ui.ColumnRows`): columns are right-aligned, 9 px apart, 5 px at least when the card is narrow. When
  even that does not fit, every row turns into the usual text with dots, which wraps on narrow panels. A row
  with fewer facts fills the last columns; `Ui.value("")` leaves one empty, and a column that is empty in every
  row takes no space. `Ui.itemColumns` puts an item icon in front.
- **`Ui.columnNames("time", "to best")`** names the columns. It is not one of a closed card's lines and shows
  only above two rows or more.

### Menu panels on small screens

Standing panels use their natural width on the right, then the left. If neither side fits,
`MenuPanelRegistry` caches a narrower layout for the wider side (right on ties). A 480 × 270
screen leaves 144 pixels beside a standard chest with tabs. Side lists reserve their own
width. Tall columns start below any search box in their path and can run off the bottom.

Only these panels shorten labels before values, keeping span colours and the original row's
tooltip and click action. Meters shrink and fixed grids that cannot fit drop out individually.
The panel avoids slots, buttons, search and hover cards, moving clear of item tooltips where
possible. Below 60 available pixels it stays hidden with one debug message per menu title.

## Themes

A theme is data: colour tokens (`text`, `text_muted`, `accent`, `danger`, `success`, `surface`,
`surface_raised`, `border`, `focus_ring`, `hud_background`, `bar_track`) and number tokens
(`radius`, `spacing`, `border_width`, `hud_padding`, `duration`). A theme lists only what it
changes and inherits the rest from its parent. Built in: `vanilla` (square, game-like) and
`modern` (inherits from vanilla). JSON format in `ThemeCodec`; packs will carry themes. A token
no theme defines draws magenta so it is easy to spot; a test checks that both built-in themes
define every token. Changing the theme re-records every widget once.

**The design system (tokens, components, motion, editor look) is in
[design-system.md](design-system.md).** Since 2026-12-14 themes also carry text tiers, tones with
soft fills, scrim, shadow, three radii and three durations; `BoxStyle` can take its radius from the
theme and have a shadow (`elevation`).

**Style rule (Marc, 2026-12-14), for the mod, the client and the launcher:** really clean, smooth,
minimal wording, responsive, blue. `modern` (rounded, dark blue surfaces) is
the default HUD theme (accent now `#69ADFF`). Widgets use short labels ("Pests 4", not "Pests alive: 4"), the accent
colour for titles and animate changes instead of jumping.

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

`Choice` cycles through a few values (label left, value right in the accent colour); `FillColumn`
is a centred full-height card with a header and a body that fills the rest. Both are kept for
other screens; the settings screen no longer uses them.

**Input contract (design-language.md 6.1).** `UiRoot` draws and hit-tests from one layout:
`hit` goes to the frontmost child first, a component may `claimsPoint` before its children (the
list's scroll thumb), and clipped rows never react because a point outside a list never reaches
its rows. A drag stays captured until release. `onHover` tells the component under the pointer
where it is (segment hover, the reset mark). Keys and typed characters go to the focused
component and then its parents, or to the page when nothing is focused (the settings sheet takes
`/` and Ctrl+F there). **One popup layer** sits over the tree (`openPopup`, `closePopup`): it is
hit first, a click outside it only closes it, the page under it does not scroll, Escape closes it
first and focus returns to the control that opened it.

**Controls for list rows** (all row-tall, 16 gp, design-language.md 4.2 and 6.2):
`Toggle(…, bare)` is the track only, its knob lit while the pointer is anywhere on its row;
`Segmented` is a `segmented_width` (116 gp; wider only when a label would not fit, as with the
game font) sunken strip of up to four equal segments, the chosen
one a lit `surface_selected` pill in Medium; `Dropdown` shows the value in Medium with a drawn
chevron and opens a `Dropdown.Menu` popover (16-tall rows, a drawn check on the current value,
arrow keys, Enter, Escape); `Slider.showValue()` puts the value at the right in a column sized for
the widest value, with the track before it; `TextField` takes a right-aligned `hint` and a drawn
search glass. `Marks` draws the shared marks as shapes (focus ring, chevrons, the close cross,
the search glass), because a font may lack the glyphs. `ScrollList` takes a height per row
(section labels are taller) and has the 6.2 scrollbar: hidden at rest, a 2 gp thumb while the
pointer is over the list or for 600 ms after a scroll, 4 gp under the pointer, an 8 gp strip that
can be dragged.

**Settings screen** (`/sbu settings [search]`, or a widget's settings link in the HUD editor;
design-language.md 9.12): the annotation processor lists each feature's
`public static final Setting` fields in its descriptor; `core.setting.SettingsCatalog` turns
modules, feature switches and settings into areas (sidebar order: everyday first, Appearance
last), rows, one-line descriptions and choice names, with search (every word must match; a module
or feature match keeps everything under it). `core.setting.SettingsPage` is the whole screen:

- A centred sheet, 448 x 238 at 480 x 270 (544 x 276 from 640 gp wide), with the sidebar flush at
  its left (search field, then the areas; the selected one with the drifting signature bar), the
  close cross at the top right, and the content column: the title (the area, or
  `Area › Feature` whose area part goes back), the rows and the description line.
- Rows: a feature's switch (its row opens its settings in place when it has any), or one setting
  with the control for its kind: switch, segmented choice (up to four values), dropdown (more),
  slider with its value (whole numbers over a range of up to 1000, and decimals), text field, or a
  color field (`ColorField`). A one-feature area with five or more settings shows them directly
  under a section label carrying the feature's master switch. Every row is a target: a click on
  the label flips the switch, moves to the next option, opens the dropdown or focuses the field.
  A changed value shows the `↺` reset mark before its control; pointing at it says what comes back
  ("Back to 30"), and Delete does the same for the focused row. A feature's own `↺` puts its switch and
  settings back in one step, but never text the player wrote. While a feature is off its settings are
  disabled, and its open row says so.
- A slider's number can be typed: click the number, or type while the slider has the focus. A number with
  its own field says its range ("0 to 5,000"); one that does not fit is not stored, and the row says so.
- **Colors** (`Setting.color`): a swatch, which opens a popover of twelve named colors (arrow keys, Enter, Escape; a
  color without a fixed default also offers "Usual color"), and a field that takes a code or a name ("red", "light
  blue"). A name is stored as its code, as see-through as the default. What is no color is not stored, and the row says
  so. Screen and features read a color with the same `api.setting.ColorCode`.
- **Settings that need another one** (`Setting.onlyIf`, `onlyIfNot`): while the other one is off, the row is dimmed and its
  line says why ("Needs Play a sound"; with a chain, the first thing to change). It can still be set, and the
  feature is not touched. `core.setting.SettingNeeds` finds the line; the row grows for it when it has no line.
- **HUD editor** and the settings return to each other: `HudEditorScreen(host, back)` makes the screen it came from again.
- Every change is stored at once; the session's changes can be undone (the quiet `Undo` at the
  right of the description line). Switching a feature restarts or stops it.
- Search is focused only when the screen opens with a query, by Ctrl+F or by `/`. Results show
  each area's name above its rows, with the matched letters in `accent_text`; "Nothing found"
  suggests one plain word and has a quiet Clear. `changed` (or the **Changed** button beside the list of
  areas) lists everything that is not at its default; **HUD editor** stands beside it, and **Recent** (what the mod said lately) where the window has room or for a search for alerts. A query that is exactly an area's name opens that area, and a feature id opens that
  feature. Escape clears the search, then closes an open feature, then the screen.
- At 640 gp and wider a 150 gp **preview window** sits right of the rows: a hole in the sheet
  through which the blurred world shows, tinted toward the surface with a soft vignette, with the
  open feature's HUD card (`WidgetCatalog.paintPreview`) at its real size 8 gp from the corner.
  When there is no card to show (search results, a feature without a card) there is no window
  and the rows keep the width: an empty window would be the largest shape on screen (density
  first).
- No description lines under rows: the one-line description shows only in the description line,
  for the hovered or focused row.
- Below 420 gp wide the sidebar becomes an area picker (a dropdown) beside the search field. A
  dropdown menu opens below its control when it fits, else above, else on the roomier side cut to
  the screen; a cut menu scrolls with the wheel and follows the arrow keys.
- Reopening restores the last area, open feature and scroll position (`SettingsPage.Memory`).

A setting that holds a list of the player's own (the to-do list, short commands, menu shortcuts, the
wheel, player tags) shows **Edit** in place of its raw text. It opens the list editor below and comes back here.

The platform `SettingsScreen` only forwards input and draws the backdrop: the game's menu blur at
the player's setting with `scrim` over it (`scrim_opaque` when blur is off), 4 % grain, and two
aurora glows (blue and violet) drifting on 23 s and 31 s Lissajous paths in the margin on the
shared ambient clock. Labels come from the language file (`skyblockultimate.module.<id>`,
`.feature.<id>`, `.setting.<id>`, `.desc` after a feature or setting key for its description,
`.choice.<setting id>.<value>` for a choice's name) or are made from the id.

Tests: `SettingsPageTest` clicks every control kind at its centre and four inner edges and checks
exactly one change, the popup swallowing a click outside it, a slider released outside its track,
scrolling, search, the keyboard, feature pages, undo and the reset mark, memory, and the narrow and
wide layouts. The client game test does the same through the real mouse
(`SbuClientGameTest.settingsScreen`).

Not built yet: the quiet Preview row on screens narrower than 640 gp, a persistent `danger` line
when saving fails, the knob stretch while a switch is pressed, the caret blink, the hover glow,
keyboard help, a colour picker, a keybind field and a multi-line text area.

### Widgets and rules of the player's own

`core.studio.StudioPage`, platform `StudioScreen` (`/sbu widget edit`, `/sbu rule edit`, a button in the settings). It is
a page of its own because a list editor field cannot hold a value picker, a live card or a condition.

- `Form` holds named rows of controls, scrolls to the one in use and lets Up and Down go through the rows.
- `TemplateField` is a text field with values in it. Each value is one character in the edit state, shown as a word on
  a block, so the caret, Backspace and selection treat it as one. Copying gives `{id:format}` and pasting reads it.
- `Picker` chooses one of thousands: only the rows in view exist, and it asks for current values when it draws.
- `Rows` is a list that takes the focus as one control. `StudioPage.Host` is what the game does for the page: draw the
  real card, open the sound picker or the HUD editor, clear the view for **Try it**.
- `WidgetDraft` and `RuleDraft` hold what is being edited. `CustomContent` keeps the read JSON of every entry and
  writes only the fields that changed.
- `SharePreview` shows what a pasted code holds and asks. Its words come from `ShareFacts`, and long texts go on in the
  next line, so a stranger's rule can be read to its end.

Tests: `ShareCodeTest` (round trip, broken, newer, hostile), `StudioPageTest` (clicks and keys only, `custom.json` byte for byte, 100 widgets, 200 rules and 3,600 values),
`StudioExamplesTest` in `bench` (each example against the features and the pattern catalogue), `StudioNamesTest` in
`platform`, and `StudioGameTest` in the slots game test.

### Editor for the player's own lists

One screen (`core.ui.page.ListPage`, platform `ListScreen`) edits every list the player keeps. A feature
describes its list as an `api.ui.EditList` (experimental) and opens it with the `ListEditor` service.
The page keeps nothing: after each call it reads the entries again. Parsing, limits and storage stay with the feature.

| Opened by | List | Add | Order | On or off |
| --- | --- | --- | --- | --- |
| `/sbu todo edit` | `TodoList` | yes | yes | no |
| `/sbu alias edit` | `AliasList` | yes | no | yes |
| `/sbu nav edit` | `NavList` | yes | yes | no |
| `/sbu radial edit` | `RadialList` | yes | yes | no |
| `/sbu tag edit` | `PlayerTagList` | yes | no | no |
| `/sbu replace edit` | `ReplaceList` | yes | yes | yes |
| `/sbu mute` | `MuteList` | yes | no | no |
| `/sbu words edit` | `ChatWordList` | yes | no | yes |
| `/sbu room edit` | marks | in the world | no | by pack |
| `/sbu waypoint edit` | `WaypointsPage` | in the world | no | by route |
| `/sbu scoreboard edit` | `ScoreboardList` | yes | yes | yes |
| `/sbu tablist edit` | `TabSectionList` | no | yes | yes |

- **Fields.** Up to seven per entry: `TEXT` (each key counts), `LINE` (counts with Enter or on leaving the
  field, for values that do harm half typed, such as a count), `CHOICE`, `SWITCH`, `ICON` (an item id with its
  picture beside it), `COLOR` and `PERCENT`. A field's hint shows while it is empty.
- **Wrong input.** The list throws `IllegalArgumentException` with one short line and changes nothing. The page
  shows it under the name; typed text stays to be corrected.
- **Adding.** `blank()` says what to ask for, `add` returns the new id. An empty list opens on that form.
- **Moving.** `ordered()` brings the Up and Down buttons.
- **Deleting** takes two presses: the button asks "Sure?" and forgets it when the focus moves on.
- **Keyboard.** Up and Down choose an entry, Tab walks the controls, Ctrl+Up and Ctrl+Down move the entry, Enter
  adds or finishes, Escape leaves a new entry and then the screen. Text that would be lost because it cannot be
  saved is named first; the next Escape closes.
- Nothing in it can send a command.

Tests: `ListPageTest`, `PlayerListsTest`, `PlayerTagListTest`, and `ListsGameTest` in the `-PsbuSlots` run
(pictures `sbu-lists-*` at GUI scale 2 and 4).

### The warp screen

`core.ui.page.WarpPage` (platform `WarpMapScreen`) is opened by a feature through the experimental `WarpScreen`
service with a `Model`: the islands, the favorites and where a choice is kept. The page never sends. It hands one word
to the platform, which sends `/warp` through `CommandSend` and says whether it left; the page takes no second press
after that. When `CommandSend` wants something first (a rare mob of yours in a cocoon), it gives the page the line to show, since
the HUD is behind it. It tries seven sizes from large islands with full names down to small ones with item buttons and uses the
first that fits. Tests: `WarpPageTest`, `WarpPictureTest` (all real islands from 320 x 240 to 1920 x 1080 in every
look), `WarpScreenGameTest` (section `warp_screen`) and the critique pictures `warps*`.

## The player's own player list (`/sbu tablist`)

The player list of the look (`platform/ui/vanilla/TabListStyle`, drawn by `TabHalves`) takes the player's choices.
With none made it is the list as before: `TabChoice.apply` returns the same plan, and the game test compares the list
before and after a round of choices.

- **Sections.** `/sbu tablist edit`, or **Edit** beside *Tab sections* in the settings, lists what the list holds
  where you stand: each player list, the top line (place, profile, pet) and every section. A switch hides one;
  **Up** and **Down** move a section. A section goes by the name the tab cards use (`TabWidget.key`), so a choice
  holds on every island where Hypixel sends it, and a section Hypixel adds later shows by itself. Only sections you
  moved trade places; players and the top line keep theirs. `hide <section>`, `show <section>`, `list` and `reset`
  do the same by hand.
- **An island of its own.** `/sbu tablist here` gives the island you are on its own list, which starts as the one
  for everywhere; `everywhere` drops it again. The editor's title names the island it edits. Scoreboard lines have
  the same two words (`/sbu scoreboard here`). Both save through `api.setting.ScopedRows` (experimental): rows
  `at <island> ...` beside the rows for everywhere, in the one setting.
- **Players.** *Tab player names*: as sent, or the name alone (everything Hypixel puts behind it goes). *Tab player
  levels* and *Tab player heads* switch those off. *Tab players side* puts them right of the sections.
- **Narrow.** *Narrow tab list*: always the tight rows, columns six pixels apart and only as wide as what they say.

The reading stays in `domain/tab/TabSheet`; `TabChoice` (same package, pure) holds the choice. The tab cards
(`everyday.tab_widgets`) read the tab list on their own and are not touched by it: a section hidden here can still be a
card. Tests: `TabChoiceTest`, `ScopedRowsTest`, and the `game_ui` section of the game test (pictures
`sbu-gametest-ui-tablist-compact` and `-editor`).

Not verified yet: the choices on Hypixel itself. Other lists (a dungeon run, an island Hypixel sorts differently) fall
back to the one-sheet path, which takes the player options and the narrow rows, not the section choice.

## Placement model

A `Placement` puts point `self` of the widget on point `at` of a target, moved by an offset, with
the widget's own scale. Targets: the screen, another widget (stacks follow their top widget), or a
vanilla HUD element (hotbar, boss bar, sidebar, …) whose position the platform reports each frame.

- **Clamped when drawn, never when stored:** a small window for a moment never destroys a layout.
- **Hidden or empty widgets take no space**, so a stack closes the gap.
- **Cycles** cannot be made in the editor; in a loaded file they are broken by placing against
  the screen. A missing parent (an add-on removed) also falls back to the screen.
- **A parent that is not there now** (its feature is off, asleep or on another island) stands in as a
  hidden card, so a card below it stays in its column. A parent that takes turns stands where the shared
  place is.
- **One coordinate conversion:** `HudSpace` turns GUI pixels into layout space (global HUD scale,
  and the GUI-scale correction when "constant pixel size" is on). The editor converts the mouse
  once, which avoids the kind of bug Skyblocker had when a separate HUD scale was applied.

## Layouts and contexts

`HudLayout` holds a base layout plus sparse overrides per context id (for example
`island.garden`, `dungeon.f7`, `menu`). An override contains only the widgets changed there; the
rest comes from the base. Entries for widgets that are not installed are kept untouched. Global
HUD scale and "constant pixel size" are stored with the layout. So is `card_scale`, the size of every card the player did
not size by hand; the setting `appearance.style.card_size` is what counts, the editor writes both. An entry keeps its
own size when its scale is not 1 or it is marked `"sized": true` (a card set to exactly 100 %).

Saved in its own file, `hud_layout.json` (format 1, crash-safe write with backup, one broken entry
skipped and reported, never the whole file). An entry marked `"default": true` was switched, locked or
styled but never moved, so it follows the widget's default place, also when a later version moves that.
A file that could not be read at the start (locked, damaged, from a newer version) is renamed to
`hud_layout.json.broken` before the first save; settings, styles, waypoints and trackers do the same. `LayoutCodec.toShareString` makes a compact
`SBU-HUD1:` string (gzip + Base64) for chat or Discord; reading one is size-limited.

### Held layer

Reserve `held` for everywhere and `held.<context>` for an island. While shown, the first
entry wins in this order — held island, held everywhere, ordinary island, base, widget default.
A held entry wakes a When-active card with content. Empty cards still take no space. In replace
mode, ordinary fallbacks keep their placement but are hidden. Alert cards and cards with live
warnings keep their normal layout. These are ordinary format-1 contexts, so existing files and
`SBU-HUD1:` shares need no migration.

### The game's own parts (`everyday.vanilla_hud`, #1452)

The player moves six parts of the game's HUD in the same editor: hotbar, XP bar, health and mana (hearts,
armour, hunger, air; our bars in their place), action bar, held item name and scoreboard. `/sbu hud`, Tab,
**Game HUD**, switch a part on, drag it. The tab list, chat and boss bars stay where they are.

- **Nothing moves by itself.** A part is a layout row like a card's (`everyday.vanilla_hud.hotbar`, `.xp`, `.stats`,
  `.action_bar`, `.item_name`, `.scoreboard`), hidden until the player switches it on. Switched on it lies exactly on the
  game's part; it counts as moved only once it was dragged or scaled. Until then no pose is touched and the reserved
  zone at the bottom is the one there always was: `VanillaMovesTest.withNoChoiceMadeNothingMoves` and
  `aPartSwitchedOnStaysWhereTheGameDrawsIt` hold that at every window size, GUI scale and HUD scale.
- **Where it lives.** `core.hud.VanillaMoves` (no Minecraft) turns the rows into moves: from a box, to a box, a scale.
  It is the experimental service `api.hud.HudParts`: a feature offers the parts (`HudParts.movable(part)`), so the
  feature's switch, the kill switch and a pause all put the game's HUD back. Its `catalog(...)` wraps the card list
  for the editor; `WidgetCatalog.moves(id)` says which element a row moves. `platform/ui/VanillaMover` wraps the
  game's drawing steps (Fabric's `HudElementRegistry`) in a shifted pose, so whatever is drawn inside moves along: the
  game's drawing, ours (`StatBars`, the action bar's backing, the scoreboard card) and other mods'.
- **Cards know the real places.** `VanillaHudRects.at` returns the moved places, so a card set against the hotbar
  follows it, and `reserved()` holds the bars still at the bottom plus each moved bar where it is now.
- **A part differs from a card** in four ways: it is only ever placed against the screen (never against a card or
  another part, whatever a file says), it drops exactly where it is released, it has no lock, and it is drawn in the
  editor as a hairline box, because the game's own part is already under it.
- **The scoreboard** steps down under news as before; it is moved from its place without that step, so the step
  stays a step. Until our board was drawn once it has no box and stays.
- **Fails open.** A drawing step that cannot be wrapped, or a move that cannot be read, leaves that part where the game
  draws it. `/sbu diagnostics` has the line *Moved game HUD*.
- **To add a part:** a constant in `VanillaElement` with its box in `VanillaLayout`, a line in `VanillaMoves.PARTS`
  and `IDS`, its drawing steps in `VanillaMover.STEPS`, a name `hud.everyday.vanilla_hud.<part>` in the lang file,
  and the part in `VanillaHud.PARTS`.

Not done: a row of the held layer does not move a part; the chat's rise over a moved action bar and the bars'
clearance for an open chat still reason from the game's own place. Nothing of this was seen on Hypixel yet
(playtest step `vanilla_hud`).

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
| Copy | **Ctrl+C** copies the selected cards (the whole layout with none selected), **Ctrl+V** places them in the edited scope beside what is there. As text (`SBU-CARDS1:`) they also go to a friend. **W** gives the selected cards the same place on every island |
| Settings | Right-click a widget opens its settings link |
| Per context | Choose "everywhere" (base) or a context; the editor warns when the chosen context is not the current one |
| Held layer | **G** switches the edited scope to the held layer (everywhere or this island) |
| Resolution preview | `ScreenProfile.PRESETS` (1080p at GUI 2/3/4, 1440p, ultrawide, 768p laptop, 4K): the simulated screen is drawn fitted into the real one and input is mapped into it |
| Overlaps | Overlapping visible widgets are outlined in red |

Every registered widget appears in the editor, drawn from its preview values, so nothing has to
be "on screen recently" to be movable (SkyHanni's limitation). A widget with no preview still gets
a labelled box to grab.

**The look** is in [design-system.md](design-system.md#hud-editor) ("HUD editor", round 8).
`EditorChrome` draws and places the strip, the selection bar and the widget drawer, `HudEditorView` the
canvas, `CanvasMotion` holds what moves (cards gliding, the selection marks, the controls fading during a
drag). Icons come from `core.hud.editor.Glyphs` (10 × 10, 1 px stroke), so they need no texture.
**Default spots never overlap:** `CardFlow` runs after `PlacementResolver` in the HUD and in the editor;
it moves only cards nobody placed, and nothing is stored. The client game test drives the editor with
the real mouse (`sbu-gametest-editor*.png`); `./gradlew :platform:runClientGameTest -PsbuCards` runs only
the card sheets and the editor in all three looks (`sbu-cards-*.png`) and checks that no two cards
overlap and the strip covers none. While a boss bar shows, a default card that reaches it moves below it too
(`setKeepClear`, 2026-12-21); a card the player placed stays.

**Cards that take turns** (round 12, Marc: things that cannot be on screen together are one card that
changes). `HudWidget.builder("dungeons.quiz").takesTurns("dungeons.score", 50)` shares the place of
`dungeons.score`: the highest turn with something to say shows there, the card the place is named after
last. Every part keeps its own switch and preview. The place, size and lock are kept under the named card's
id, also while that card is switched off. In the editor the canvas has one card for the place and the
list hangs the parts under it (`HudEditor.face`, `toggleCard`); hiding it on the canvas hides them all.
Use it only for cards that are never needed at the same moment.

**Live HUD versus editor.** Switching the held layer reuses the live enter, exit and glide motion, instant with reduced motion.
Density first: the live HUD lays a card out with `new
ElementLayout(measurer, widget.rows(), false)`, so it shows its first one or two lines and drops the
rest without a hint (a `warning` line is kept ahead of a quiet one; a meter stays with its line).
While the HUD details key is held (`HudRuntime.setExpanded`), it uses `new ElementLayout(measurer,
Ui.MAX_ROWS)`: more than four lines show three and a `+N more` hint. The editor draws a card
as the HUD does, with its one or two lines. **Show:** `HudWidget.show()` (`Show.ALWAYS` or
`Show.WHEN_ACTIVE`, the default) and the player's pick in `WidgetLayout.show()`; a When-active card
fades out 10 s after the last change of its `activity()` values (any value it reads when empty) and
back in on the next; a card with a `warning` value always shows. `hiddenByDefault()` cards start
with a hidden layout entry (`WidgetCatalog.defaultLayout`). `HudRuntime.coverage()` measures the
density budget; `preview(ids)` draws real widgets from their preview values (the game test). Cards placed straight above or
below each other (`Placement.below` at the same scale) take the widest card's width
(`HudRuntime.stretchStacks`), so a stack has one straight edge.

The HUD supplies `HudWidget.CHAT_OPEN` to content and `happening` readers (false without a host signal). Cards using this signal with a predicate follow their normal idle timeout even for warnings.

## Platform work

Done 2026-12-14 on Minecraft 26.4, in `platform/src/main/java/.../platform/ui/`:

1. **`MinecraftPainter`** over `GuiGraphicsExtractor`. Every rectangle is a unit square drawn under
   the pose transform, so fractional positions and hairlines (1 / scale) survive instead of being
   rounded to whole GUI pixels. Text: plain, `SHADOW` (the game's shadow) and `OUTLINE` (four
   offset copies in black). Bold goes through a bold component. Clips use the game's scissor stack,
   which applies the pose and intersects nested clips. Item icons: vanilla ids draw their item;
   before a world is joined (title screen) and for SkyBlock ids, a grey placeholder is drawn,
   because the game cannot make item stacks before item components are bound (found by the
   self-test: it crashed the editor at the title screen). Rounded corners and SkyBlock item icons:
   see "HUD editor polish" below.
2. **`MinecraftTextMeasurer`** over the same font the painter draws with (`UiFonts`: Inter at the
   current GUI scale, or the game font, bold included); falls back to 6 px per character and a
   9 px line before the font loads. Text is measured and drawn by `TextStyle` (weight and size),
   see [design-system.md](design-system.md#type-round-2).
3. **`HudHost`** registers one Fabric HUD element after the vanilla ones but before the tab list
   (`HudElementRegistry.attachElementBefore(PLAYER_LIST, ...)`, so the held tab list covers our
   cards) that calls `HudRuntime.frame` with `HudSpace.of(guiWidth,
   guiHeight, guiScale, layout)`, the vanilla element rectangles and the context
   `island.<Mod API island>`. Drawing errors are logged three times and never crash the game.
   `VanillaHudRects` reports every vanilla element (see "HUD editor polish" below).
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

8. **Game UI** (`platform/ui/vanilla/`, December 2026): tooltips, chat backing, tab list,
   scoreboard and boss bar in our style, each behind its own setting, see
   [design-system.md](design-system.md#game-ui-tooltips-chat-tab-list-scoreboard-boss-bar). Hooks,
   all optional: `GuiGraphicsExtractorMixin` (tooltip draw, cancelled when ours draws),
   `TooltipMixin` (tooltip split width), `ChatComponentMixin` plus `ChatBackgroundAccessMixin` and
   `ChatFocusedAccessMixin` (collect the per-line fills, restyle line colours), `HudMixin`
   (scoreboard sidebar, action bar colours), `BossHealthOverlayStyleMixin` (bar and name) and
   `PlayerTabOverlayMixin` (tab list). A part that throws is switched off for the session and
   the game draws it again.

![HUD editor at the title screen, from the self-test](images/hud-editor-selftest.png)

## HUD editor polish (issue #18)

Added 2026-12-14. The pure-Java halves are tested in `core`; the platform halves compile in CI and
are checked in the game by the client game test.

- **Rounded corners without a shader.** `core.ui.RoundedRect` cuts a rounded rectangle (fill or
  outline) into plain rectangles: one row per GUI pixel in each corner, the row's edge where the
  corner circle crosses its middle, and the pixel the edge cuts through drawn at partial alpha
  (cheap anti-aliasing). A radius of 4 costs about 25 rectangles in the same pipeline as a square
  fill, with no allocation. Tests check the covered area against the exact shape (w·h − (4 − π)r²),
  that nothing overlaps or leaves the bounds, and the outline ring. `MinecraftPainter` uses it for
  any radius of half a pixel or more; `BoxStyle.withRadius` and the theme's `radius` token now
  show. An SDF pipeline (one quad, exact edges) stays the later upgrade, with this as fallback.
- **SkyBlock item icons.** `core.item`: `ItemCatalog` parses Hypixel's keyless item list
  (`https://api.hypixel.net/v2/resources/skyblock/items`; allowed by our API policy, no key) into
  an `ItemAppearance` per SkyBlock id: the vanilla item, player-head skin, leather dye and glint.
  `LegacyMaterials` maps the list's Minecraft 1.8 material names and durabilities to modern ids
  (`SKULL_ITEM`:3 → `player_head`, `INK_SACK`:4 → `lapis_lazuli`, `GOLD_SPADE` → `golden_shovel`;
  written from the vanilla 1.13 rename tables). `ItemCatalogService` caches the list in
  `.minecraft/skyblockultimate/items/`, downloads it at most once a day with an ETag (once an hour
  after a failure) on the IO thread, and keeps the old list when a download fails or is empty.
  `MinecraftPainter.item` looks a SkyBlock id up there first, then the vanilla registry, and
  builds the stack with the `PROFILE` (skin, resolved locally, never looked up), `DYED_COLOR` and
  `ENCHANTMENT_GLINT_OVERRIDE` components; stacks are cached per id and dropped when a new list
  arrives. `/sbu status` shows an "Items" line. The format of the list was written from
  knowledge of the API and could not be fetched from the cloud; the parser is lenient (unknown
  entries are skipped and counted).
- **Resource packs on our icons.** `PackPictures` gives every item picture we make (cards, storage and recipe
  screens, menus of our own, recipe viewers, `/sbu look model`) the look the real item has. An item with art in
  Hypixel's own pack carries its `item_model` from the item list (field as read by SkyHanni and SBO; about 1,480 items in
  NotEnoughUpdates-REPO on 2026-12-24, most of them plain paper without it), set only while a loaded pack has that model. Icons are
  made again after every resource reload, because the pack arrives while joining. Catharsis packs (FurfSky Reborn,
  Hypixel Plus) learn the item through Catharsis' documented entrypoint `catharsis:imc/item_id`, with the names of
  `core.item.PackItemId`; without Catharsis nothing runs. `/sbu status` counts the items with pack art. Not checked live:
  the pack on Hypixel, and Catharsis, which had no 26.4 build on 2026-12-24. Not done: art the list does not name
  (SBO finds trophy fish and the Safari Belt by file name), attribute shards, and letting a pack hide our menu parts
  (`catharsis:imc/hidden_gui_elements`, which Skyblocker offers).
- **Stand-ins without the pack.** About 1,060 list entries have the material `PAPER` and only a model of that pack;
  `core.item.ItemStandIns` gives them a fitting game item, and `ItemCatalog.picture` does so for keys the list leaves out
  (essence, shards, `INK_SACK:15`).
- **Every vanilla element.** `core.hud.VanillaLayout` computes all ten rectangles from vanilla's
  layout rules plus a `State` the platform measures once per tick (`VanillaHudRects.tick`): boss
  bar count (`BossHealthOverlayMixin` hands over the overlay when the game creates it, since the
  26.4 `Gui` no longer exposes it, and `BossHealthOverlayAccessor` reads its bars; without them,
  room for one bar), sidebar
  line count and width (game font), chat width, height and scale settings, good and bad effect
  icons, heart rows and armour, the action bar text width (Hypixel's comes as an overlay
  system-chat message, from Fabric's message event; the `/title actionbar` packet through an
  optional `ClientPacketListenerMixin` hook) and the title and subtitle widths (same mixin; shown
  for vanilla's default 100 ticks).
  An element that is not showing gets the box it would have with one typical entry, so a widget
  attached to it does not jump. Sound subtitles always use a typical box.
- **World-based client game test.** `platform/src/gametest` (Fabric's client game test API,
  enabled in `platform/build.gradle`): `gradlew :platform:runClientGameTest` creates a
  singleplayer world, adds a boss bar, a three-line sidebar, a good and a bad effect and an action
  bar, a title and a subtitle with commands, checks that `VanillaHudRects` measured each one, draws a widget with rounded
  corners and two item icons attached to the sidebar, opens the HUD editor in the world, and takes
  the screenshots `sbu-gametest-hud` and `sbu-gametest-editor`. The result is written to
  `sbu-gametest.txt` in the test's run folder; a failed check fails the run. Needs a display, so it
  runs on a developer PC, not in CI (CI compiles it). The self-test's sample widget is now rounded
  and outlined too. The test window is **1920 x 1080** (round 4, so screenshots show real screen
  usage; GUI scale auto is 4 there, 480 x 270 gp); `-PsbuSmallWindow` runs only the Garden HUD in
  the old 854 x 480 window for comparison. Do not resize the window during a run: the second
  resize loses the GPU device.
  Pictures of world shapes (boxes, beams, labels) need `frameShot`: `takeScreenshot` draws its frame inside
  the game tick, where the shapes go to the tick's collector and never show.

Still to do on the platform side: an SDF pipeline for exact corners and the settings screen that right-click should open.

## Open points

- Whether the HUD editor also opens over inventories for in-menu layouts (the model supports it:
  "menu" is just another context; the screen part is platform work).
- Whether "constant pixel size" should be on by default.

## Keyboard input in Minecraft 26.4 (SDL3)

Minecraft 26.4 reads the keyboard through SDL3, not GLFW (found in the 2026-12-17 playtest, when no
search box of ours took any typing):

- `KeyEvent.key()` is the SDL scancode, the same numbers as `InputConstants.KEY_*` (A = 4, Tab = 43,
  Escape = 41, F4 = 61). Never compare against GLFW numbers such as 256 or 258.
- `KeyEvent.keycode()` is the character the player's layout puts on that key ('a' = 97); keys
  without a character have bit `1 << 30` set.
- Use `hasShiftDown()`, `hasControlDown()`/`hasControlDownWithQuirk()`, `hasAltDown()`,
  `isEscape()`, `isConfirmation()` and `isCycleFocus()`; `modifiers() != 0` is wrong because
  Num Lock and Caps Lock set bits too.
- SDL only sends typed characters (`charTyped`) while a vanilla `EditBox` has asked for text input.
  A text box we draw ourselves turns key presses into characters with `platform.ui.KeyText.typed`.

## Client-only chest menus

Experimental `api.item.ClientMenus` opens a feature-owned chest model on the client thread.
The host reads the title, rows and item snapshot when the version changes, forwards plain
chest clicks and ticks, and calls `closed()` once. Closing the subscription dismisses it.
The vanilla container skin applies as configured. These screens bypass live menu capture
and have no server inventory actions. A model that returns `searchText()` gets a search box above
the menu and hears each change through `search(text)`. A model that returns `command(slot)` lets a left
click there send that one command: the platform checks it like a menu button, sends it through the shared
rate limit, calls `sent(slot)` and closes the screen. A model that returns `pages()` (`ItemPages`, with the `title` the sheet shows) is shown as many
item grids in one scrolling sheet instead of a chest, with the same search, clicks and commands; `tip(page, place)`
is asked for the item pointed at. The sheet is `core.item.ItemPagesPage`: it lays out only when the pages or the
window change, records only pages in view, and draws one kind of thing after the other (wells, icons, veils,
numbers) with a new `Painter.layer()` every three pages, because the game compares every element with those before it
on its layer. An item id may name a
stand-in after a bar (`NEW_SWORD|minecraft:iron_sword`).

Experimental `api.item.MenuSearch` gives features the words in the search box over menus and the same
reading of words for items they remember. Panels are asked again when the words change.

## Menu buttons

`MenuItem.nameColor()` gives the first legacy colour code, skipping resets and formatting, or zero for plain names.

The experimental `MenuButtons` service accepts owned providers of declarative tabs. Providers get
the open menu (empty for inventory) on change and once per second. The platform paints, hit-tests
and alone sends a command after a deliberate left click on an enabled tab. Current and disabled tabs
consume clicks. Architecture §10.2 limits delivery to one logged command per input on Hypixel,
rate-limited together with Command keys. Rules can observe use and cannot initiate delivery.
