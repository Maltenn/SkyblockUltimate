Keep the island in view and give the eye one place to land.  
Violet marks where you are. Blue marks what you can change.  
A short line beside the current page becomes a ruler under the number you track.  
Open a chest and the frame falls quiet so the items supply the colour.  
Open the editor and every number stays exactly where you left it.

# Meridian · a design language for Skyblock Ultimate

## Principles

1. **Use alignment as the signature.** In menus a 2 × 10 violet stroke sits flush with the leading edge of the current destination. Its label begins 8 px from that edge. In play the eye follows the opposite edge, where values, meter ends and timers meet. Mirror the layout for right-to-left languages and keep number runs intact.
2. **Give each colour one job.** Violet locates a section. Blue shows the primary action, a control's setting or progress. An ice-white outline follows keyboard focus independently. A selected tab stays violet when focus moves to a slider. Item colours belong to items.
3. **Spend space on decisions.** One solid primary action per view at most. A list shares a single surface. Separate groups with space before drawing a line. Show the consequence of a change beside the control, with more detail on request.
4. **Keep the world steady.** Numbers update in place. A moving pointer can cross a whole chest without triggering a parade of transitions. Decorate the edges of the screen and leave the middle clear during play.
5. **Make the first click count.** The shape that lights up is the target that responds. No animation, hint, preview or invisible parent gets first refusal on an input. A visual overhaul passes only when the controls work.

## Colour specification

Proposed replacement values for `modern`. Six digits mean opaque sRGB. Eight digits use Java **#AARRGGBB**, alpha first. Names shared with `Themes.java` retain their existing roles unless specified here. New names describe theme extensions. Keep `vanilla` as an independent fallback. Features request semantic tones through `Ui`. Only the theme resolves hex values.

| Token | Hex | Placement |
| --- | --- | --- |
| `canvas` | `#0C0D1B` | Full background when no world or panorama exists |
| `surface` | `#14152A` | Screen, menu rail, grouped list |
| `surface_inset` | `#0F1021` | Empty slots, model recess, editable well |
| `surface_raised` | `#20213B` | Secondary control, menu above a list |
| `surface_hover` | `#292B48` | Hot row or control |
| `surface_pressed` | `#302F50` | Held control |
| `surface_disabled` | `#191A2D` | Unavailable control |
| `tooltip_background` | `#19192F` | Opaque floating information |
| `hud_background` | `#EB111328` | HUD and closed chat default, about 92% |
| `scrim` | `#8009091D` | World behind a full menu |
| `editor_scrim` | `#4009091D` | World behind editable widgets |
| `shadow` | `#40050514` | Single 2 px downward offset behind a popup only |
| `divider` | `#292A43` | Group break |
| `border` | `#404261` | Outer hairline on floating surfaces |
| `hud_border` | `#505F679B` | HUD perimeter against dark scenery |
| `control_edge` | `#969BBF` | Essential boundaries, off switch, scroll thumb |
| `bar_track` | `#373A59` | Empty meter or slider bed |
| `text` | `#F6F5FF` | Values, names, primary labels |
| `text_secondary` | `#D0D2ED` | Row labels, prose, HUD units |
| `text_muted` | `#A9ACCD` | Metadata, placeholder, key hints on opaque panels |
| `text_disabled` | `#9094B4` | Inactive labels only |
| `text_on_accent` | `#101124` | Ink and knob on solid blue |
| `accent` | `#89AEFF` | Action fill, on track, progress |
| `accent_hover` | `#A0C3FF` | Hot primary fill |
| `accent_pressed` | `#829CFA` | Held primary fill |
| `accent_soft` | `#202F50` | Text selection, secondary active well |
| `accent_text` | `#B6BCFF` | Page heading, actionable text |
| `location` | `#BD99FF` | Current destination stroke and editor handles |
| `location_soft` | `#30284B` | Current destination background |
| `focus_ring` | `#DEF5FF` | Keyboard outline and insertion caret |
| `focus_gap` | `#0A0B19` | Dark isolation line against bright fills or scenery |

### Status

| Foreground | Hex | Background | Hex | Pair with |
| --- | --- | --- | --- | --- |
| `success` | `#6BE3B6` | `success_soft` | `#15352F` | Check or signed gain |
| `warning` | `#FFD080` | `warning_soft` | `#3D3022` | Time remaining, scope mismatch or overlap |
| `danger` | `#FF97AC` | `danger_soft` | `#422336` | Loss, error or destructive verb |
| `info` | `#87D8FA` | `info_soft` | `#173149` | Notice with a source |

Use the soft pair for a chip or local message. Leave ordinary enabled settings blue. A warning needs a word, symbol or signed number even in monochrome.

### Rarity

| Token | Hex | Token | Hex |
| --- | --- | --- | --- |
| `rarity_common` | `#ECECFA` | `rarity_uncommon` | `#82E694` |
| `rarity_rare` | `#87A6FF` | `rarity_epic` | `#C98AFF` |
| `rarity_legendary` | `#FFBF5C` | `rarity_mythic` | `#FF8DDF` |
| `rarity_divine` | `#72EBFF` | `rarity_special` | `#FF8791` |
| `rarity_very_special` | `#FF8791` | `rarity_ultimate` | `#FF7388` |
| `rarity_admin` | `#FF7388` | `rarity_unknown` | `#D0D2ED` |

These are display colours for known item names and rarity words on our dark surfaces. Preserve the actual tier text even when colours coincide. An unknown or custom tier keeps its supplied formatting where available. Never infer rarity from a coloured name alone. Preserve chat ranks, enchant colours, pack artwork and server instructions.

**Contrast checks.** On `surface_pressed`, primary, secondary, muted and accent text measure 11.79, 8.57, 5.75 and 7.05 to one respectively. Dark ink on the darkest pressed blue measures 7.17 to one. The default HUD over white composites to approximately `#242639` with sRGB channel blending, giving secondary text 10.01 to one. Verify real screenshots because blending can differ. Decorative hairlines may recede. Essential shapes need at least 3 to one and small text 4.5 to one. Offer opaque cards. If a player lowers opacity, preview it against snow and a cave and offer a dark backing behind the text.

## Type and geometry

All dimensions are scaled GUI pixels. Compose at **480 × 270**, stress at **320 × 240**, then check 640 × 360 and 960 × 540. Bigger windows buy breathing room. They never stretch the distance between a label and its switch indefinitely.

| Role | Scale / line box | Treatment |
| --- | --- | --- |
| Display | 2× / 22 | One short title on the title screen if the logo is absent |
| Page | 1× / 14 | Accent text, sentence case, 8 clear below |
| Section | 1× / 12 | Primary, 12 clear above, 4 below |
| Body | 1× / 12 | Primary for choices, secondary for explanations |
| Reading | 1× / 11 | Lore and compact values, default glyph height budget 9 |
| Detail | 1× / 11 | Muted on panels, secondary in play |

Use the active Minecraft font and its fallback glyphs. Snap origins to whole pixels. No synthetic tracking or Unicode small caps. Allow taller line boxes for accented glyphs, uniform fonts and translations. Flat panel type (`surface_text_shadow` 0). Keep native shadow for bare world text. Use 10 × 10 utility icons with a 1 px stroke and 16 × 16 native items. Draw a text label when the icon would need a legend.

Reserve the widest expected formatted value per column. Default digits advance 6 px. Measure again on font changes. Right-align values, hold units in a separate fixed column where they repeat, keep signs attached. Use `3m 05s` and `12.4k/h` for glanceable rates. Keep exact prices, costs, quantities and decision thresholds. Wrap a long label before sacrificing a digit. Never rely on hovering a gameplay HUD to recover an exact amount.

| Scale | Values and purpose |
| --- | --- |
| Space | 1 hairline, 2 internal separation, 4 related gap, 6 compact inset, 8 control inset, 12 group gap, 16 page margin, 24 major break |
| Corners | 0 grid seams, 2 small chips and tracks, 4 controls and cards, 6 outer sheets and popups. Cap at half the short side |
| Theme defaults | `spacing` 4, `border_width` 1, `hud_padding` 4, `radius_small` 2, `radius` 4, `radius_large` 6 |
| Targets | 20 high for actions and rows, 20 square for utility buttons, 4 between independent buttons. Adjacent list rows share a boundary. Native slot geometry stays native |

## Components and input

Resting controls sit on raised fill. Hover changes the fill, press deepens it immediately, release outside cancels ordinary buttons. Disabled controls use disabled fill and text with a readable reason nearby. A 1 px focus ring sits beyond a 1 px dark gap. Reserve both pixels in the layout. Keep selection visible underneath focus. On a clipped list, scroll a focused target fully into view first.

| Component | Construction and behaviour |
| --- | --- |
| Button | 20 high, 8 horizontal padding, minimum width 44 for text. Primary uses solid blue and dark ink. Secondary uses raised fill. Quiet actions gain fill on hover. Destructive actions use a danger verb on a soft field and retain existing confirmations. Enter or Space activates once |
| Toggle | 22 × 12 rounded track, 8 × 8 knob inset 2. Off has an outlined bed and light knob at the start. On has blue fill and dark knob at the end. Whole single-action row toggles. Announce label and on/off state |
| Slider | 20 high target, at least 72 wide, 3 high track, 8 × 12 thumb. Blue from minimum to thumb. Reserve a measured value at the end. Track click sets position, drag stays captured, arrows step, Home and End reach limits |
| Field | 20 high, inset fill, control edge, 6 px inner sides, 1 px caret. Show placeholder until typing begins. Keep a persistent accessible name. Selected text uses primary on soft blue. Errors get a danger edge and a reason below. Keep invalid drafts editable |
| Row | 20 minimum, 32 with a description, 8 px sides, 12 minimum between label and control. Wrap and grow for translations. Single action owns the row. For disclosure plus toggle, give the name and chevron one target and the switch a separate trailing target |
| Card | One surface per group, 8 padding, 4 gap. Optional header with at most one chip. HUD variant below. No inner card frames. Empty content takes zero space |
| Chip | 13 high, 4 horizontal inset, 2 radius. One short state on its soft pair. Passive by default. If it filters a list, place it inside a 20 high button with focus and a selected indicator |
| Tabs | 20 high, 8 side inset. Horizontal current tab has a 2 px violet underline. Vertical navigation uses the leading stroke. Arrow keys move among peers, Tab enters content. Replace overflow with a named section picker |
| Scrollbar | Reserve a 12 wide gutter on scrolling lists. Thumb 3 wide, 16 minimum length, proportional to viewport, 5 wide on hover. Entire gutter takes input. Track click pages. Hide only when everything fits |
| Tooltip | Opaque floating card, 6 padding, 1 border, 4 radius. Width follows content up to 220 for help. Anchor 8 away, flip at an edge, clamp to a 4 margin. Pointer-transparent. Keyboard focus exposes the same help |

**Input contract.** Draw, hit-test, clip and narrate from the same final layout. Convert the pointer to GUI units once, apply each scroll offset once and discard off-viewport targets. Test the frontmost visible child first. A consumed event never toggles its parent. Captured drags end on release or loss of focus. Recompute bounds after resizing, filtering or changing GUI scale. Tab and Shift+Tab follow reading order. Restore focus to the opener when a popup closes. Escape dismisses the innermost layer first. Preserve native controls' input semantics on game screens.

## Motion

| Token | Time | Use |
| --- | --- | --- |
| `instant` | 0 ms | Press, focus, actual state, values, slot contents, drag, close |
| `duration_fast` | 80 ms | Hover colour in and out, linear |
| `duration` | 120 ms | Toggle travel and menu scrim entry, ease out |
| `duration_slow` | 160 ms | Neighbouring HUD cards settle into a vacated space, ease out |
| `help_delay` | 350 ms | Pointer dwell for optional help only. Keyboard help and item lore are immediate |
| `notice_hold` | 2600 ms | Transient confirmation, then 80 ms fade. Errors stay until addressed |

Ease out uses cubic Bézier (0.2, 0.8, 0.2, 1). Retarget from the current painted value on reversal. Use elapsed time and the existing animation clock. Text, icons and hit targets appear together at final positions. Only passive neighbours move. No number tween, menu zoom, spring, idle shimmer or new chat slide.

**Reduce motion** sets all animation durations to zero, including fades and reflow. Keep dwell and reading time. Switching it on finishes active transitions immediately. Blur is independent. Honour the game's blur amount where the game already uses it, skip at zero, never add a second pass or blur the HUD. The entire design must work with plain fills and existing rounded rectangles.

## The screens

### Title

Let the panorama fill the window. Centre the existing game logo over a compact 216 wide sheet with 8 padding. Stack Singleplayer, Multiplayer and Realms in familiar order. Give Multiplayer the blue fill when available. Keep Options and Quit side by side, language and accessibility within easy reach, and version and legal text on the lower edge. Show the mod name once in the footer if space permits. Keep splash text clear of controls. Preserve injected widgets and original actions. If the composition collides, retain the host layout and apply compatible styling only.

### Pause

Same sheet and centre line over the scrim. Back to Game spans the first row in blue. Pair related native destinations below, then one quiet Skyblock Ultimate settings entry if space exists. Leave a 12 gap before Disconnect or Save and Quit. Preserve reporting, feedback, LAN and context-specific actions wherever the game exposes them. Collapse to native layout on overflow. Never imply that a multiplayer world has stopped.

### Options

One page heading, a centred grid up to 320 wide with two equal columns and an 8 gutter, then Done on the bottom edge. Keep familiar order and native slider values. Use one column for long translations when the host supports reflow. Inside lists, share the same field, slider and scrollbar geometry. Preserve key conflicts as text plus a danger edge. Keep accessibility and resource pack previews intact. Hand off to Sodium's own video screen unchanged.

### Inventory

Draw a flat frame around the existing player model, armour, crafting and storage regions. Recess the model and use a single dark bed for each slot group with 1 px surface seams. The hotbar reads as a separate strip through its existing gap. Keep recipe book, effects, offhand and creative tabs at their actual resolved positions. Follow the inventory when the recipe book moves it.

On an 18 px grid leave the 16 px item untouched. Mark hover with a light inset edge behind the item. Counts, glint, cooldown, durability, carried stack and pack textures keep their native layers. Default rarity lives in the tooltip. An optional 5 × 1 rarity tick fits the upper leading seam, away from durability and count. Suppress it when a stronger slot state needs that seam.

### SkyBlock chest menus

Keep the real chest, its actual row count and every slot coordinate. Give the server title the upper margin and the player's inventory a secondary label on the lower bed. Use a single divider at the existing break. On recognised menus, merge the wells behind confirmed decorative panes into one quiet strip. Keep the actual panes visible. A blank name alone proves nothing. Leave unknown layouts, loading states and puzzle colours intact.

Back, next, price, confirm and cancel stay in their original slots with original lore. No synthetic navigation, intercepted transactions, solver markings, inferred hidden data or automated clicks. Even the first page paints instantly. Honour shifted clicks, number keys, drag splitting and carried stacks through the host. If another pack supplies the container layout, defer to it. Offer **Use pack menus** as an explicit escape.

### Tooltips

Show the item name at the top in its known rarity colour, followed by 4 clear pixels and native lore in original order. Keep rarity wording once where the server places it. Preserve styled lines, images, advanced details, prices and click instructions. Put optional SBU data below a divider with a source label and exact aligned amounts. Never tint the whole frame by rarity.

Item tips can use the available screen width. Choose the side with more room, then wrap at measured word boundaries. For very tall lore, drop optional additions first, keep the title visible and provide a visible scroll indicator with explicit keyboard paging for overflow. Leave ordinary slot scrolling and clicks alone. Defer to a custom tooltip renderer when its content cannot be measured safely.

### Chat

Keep the player's configured width, scale, opacity, line spacing and fade timing. Closed chat uses a common left edge and a continuous backing across adjacent visible lines, fading with them. No separate bubble per message. Open chat gains an opaque input strip with a blue caret area and a raised suggestion list above. Retain timestamps supplied by the server, rank colours, trust indicators, links, hover events, history and the scrolled reading position. A new line never slides a link under the cursor.

### Tab list

While held, show one centred sheet below the top safe margin. Keep the supplied header and footer. Align heads, names, score and latency on consistent columns with 8 px gutters. Preserve player order and SkyBlock's column groupings, empty spacers and styled names. Use the violet stroke only for a genuine current section. No extra portraits or invented categories. Remove added padding before reducing available content. Fall back to the native list if it fits better. Release hides it immediately.

### Settings

At 480 × 270 use a **448 × 238** centred sheet. Inset 8 on each side. A 20 high header holds Settings, search and Done. Below an 8 gap, a 96 wide section list and 8 gutter leave 328 for content. Reserve another 8 gap and a 20 high footer for Edit HUD, change count and Undo. This leaves 166 for the list, enough for eight plain rows or five described rows. Scroll the list independently of the header.

Below 420 screen width replace the section list with a picker and use the whole body for settings. At 320 × 240 use 8 outer margins and let search take a second header row if needed. At 640 and above cap the sheet at 624 and add a 160 wide preview only when the main column retains 320. On smaller screens **Preview** expands beneath the selected feature on demand. Keep the preview still while the mouse passes over unrelated rows.

Search across all areas, show the section above each result group and highlight matching text without resizing it. A command query opens prefilled. Otherwise restore the last section, scroll and focused control. Ctrl+F jumps to search. Clearing restores the previous list. For zero results show **No matches** and **Clear search**. Feature names disclose settings, switches change state. Keep dependent rows readable with a reason when disabled. Show reset only for changed values in a reserved target. Preview appearance changes immediately. Apply valid edits live, keep Undo available for the session and surface a failed save persistently. Done closes the screen.

### HUD cards

Use a small ledger in the outer thirds. General values stack left, contextual values tuck below the sidebar when space permits. Reserve chat, hotbar, boss bar and subtitle areas. Leave the centre third clear. A single value gets a single line. Two or three related values share a card. Use the first row for the identifying noun and its most useful live value.

```text
Garden          3m 05s
Pests                2
Copper          12,480
━━━━━━━━━━━━──────────
```

The example shows an active Garden countdown. Label the event explicitly if more than one timer could apply. The last line represents a 2 px progress meter drawn as rectangles, shown only for a known total. With 4 horizontal and 3 vertical padding, three 9 px lines, two 2 px gaps and a 3 px gap above the meter, this card is **42 px tall**. Aim for 112 wide. A simple one-line card is 15 tall. Keep default cards together below 15% of the viewport. Drop repeated headers and optional meters first. Respect player-pinned content and exact values.

Empty cards disappear. Unavailable data uses a dash with a readable reason in the editor. Zero remains zero. Reserve amber for an actual deadline and use a signed value for gains or losses. Keep the scoreboard's original lines and the boss bar's native meaning. Use matching backing and alignment where possible. Hide decorative HUD content with the game's HUD toggle.

### HUD editor

Keep the actual gameplay coordinates and card dimensions over the lighter scrim. Show realistic labelled samples for inactive cards. A compact top strip holds scope, Undo, Redo, Widgets, Help and Done. On narrow screens move secondary commands into More. Dock the widget list to the edge on request without rescaling the canvas. Close it when placement starts. Move the strip to the opposite edge before a drag if it covers the selection, then freeze it during the drag.

Hover shows an edge. Selection adds four violet 4 px corner handles on 16 px targets and a short name tag. A focused handle gets the ice ring. For small cards use a separate scale control when targets would overlap. Locked cards show a lock and remain selectable. Hidden cards appear only in **Show hidden**, dashed at 35% with an opaque label. Keep scope visible, especially an amber **Only Garden** when editing from elsewhere.

Drag follows the pointer exactly. Show coordinates in the strip, 1 px blue guides within 3 px of an edge or centre, and amber only over the intersecting area. Alt temporarily bypasses snapping. Ctrl+click adds to selection. Arrows nudge 1 px, Shift+arrows 4. Escape cancels the current drag. One drag creates one undo step. Expose scale, lock, hide and reset through the selected item's controls. F1 opens shortcuts. Done returns to the previous screen with the same placement.

## What we remove

- Gradient switches, glowing titles and repeated accent rails. A violet location mark stays identifiable beside an Epic item because it has a fixed shape and place.
- The recommended borderless HUD. A snowfield should never decide whether a number can be read.
- Always-open three-column settings, automatic search focus on every return and disappearing Undo. These cost working space or interrupt a second edit.
- Blank-name filler removal and automatic hiding of rarely used vanilla actions. Keep the evidence a player needs to understand a click.
- Sliding chat, animated prices, spring dragging and even the first chest fade. Timing and pointer position matter more than a transition here.
- Decorative badges, repeated item chips, per-row frames, permanent shortcut legends and a separate title row for every counter.
- A shader dependency, forced blur and a global font replacement. The design should survive the simplest renderer and the player's chosen pack.

## Acceptance checks for an implementation

- Capture title through editor at GUI scales 2, 3 and 4, including 320 × 240, long translations, uniform font, snow, lava and caves. Check actual composite contrast, exact amounts, clipping and focus visibility.
- Click the centre and inner edges of each visible settings control before and after scrolling, filtering and resizing. Verify one intended change, zero changes in clipped rows, and no click through a popup. Repeat with keyboard and narration. Test a slider release outside its track.
- Compare native inventory and chest behaviour with the skin on and off using local fixtures. Check page swaps, carried stacks, custom lore, puzzle panes, pack menus and unknown containers. No extra interactions.
- Keep Minecraft rendering and input in `platform/`. Cache geometry and slot decorations until data or layout changes. Check Sodium, Iris, ImmediatelyFast batching and injected buttons. A failed restyle yields the original screen. Verify instant motion mode and zero blur independently.
