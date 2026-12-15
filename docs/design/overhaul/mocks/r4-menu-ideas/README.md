# SkyBlock menu: ten ideas for Marc (round 4)

Marc's round 4 answer on the SkyBlock menu was "still too plain, something more standout; theorize
about 10 good ideas for me to review" ([feedback-round4.md](../../feedback-round4.md)). Sixteen
theorized ideas were merged and cut down to these ten, ordered from safe to bold. Each has a
1280 x 720 mock at GUI scale 2 (`idea-NN.html`, screenshot `idea-NN.png`). They are not exclusive:
most combine, and the recommended mix is at the end.

The mocks share `base.css` and `base.js` (palette, the Hub backdrop, slot builders and the real
54-slot SkyBlock Menu layout). Item textures load by relative path from the git-ignored `sources/`
folder (Hypixel pack and vanilla), so open them from a checkout that has `sources/`; nothing from
it is committed. Nebulas, brushed metal, pixel-art vistas and grain are our own, generated in the
page.

Rules every idea keeps: only `platform/` touches Minecraft; slots never change their click area,
the click on a slot is still the player's own vanilla click and nothing extra is sent to the
server; values are read only from items the server already sent; every animation respects
"Reduce motion"; an unrecognised menu falls back to the plain styled grid.

| # | Idea | Pitch | What it adds | Cost |
| --- | --- | --- | --- | --- |
| 01 | Layered glass slab | The flat panel becomes a thick slab of indigo glass with three layers (nebula, dot grid, frosted front) that shift a little against the cursor, so the menu floats in front of the world. | Depth and texture on every menu at almost no cost; the inventory slab sits one step further back until the cursor enters it. | Low |
| 02 | Carved slot wells, rarity under-glow | Only occupied slots get a well carved into the slab, lit from below in the item's rarity or category colour, with a faint floor reflection. | Important items glow, filler disappears, the 6 x 9 grid stops reading as a spreadsheet; works in every chest menu. | Low |
| 03 | Grouped plates | Soft rounded plates in a group tint behind related buttons (You, Progress, Time and money, Belongings, System) where the filler glass was. | The menu reads as calm clusters instead of a scatter of icons; a group's name shows only while one of its buttons is hovered. Data-driven map per menu; slots never move. | Low |
| 04 | Focus lens and tactile press | The hovered button lifts to 1.25x and names itself in a fixed caption strip; a click squashes, ripples and shimmers until the server answers. | Satisfying feel on every hover and press, fewer tall tooltips (full tooltip on Shift or after a pause), latency feels like "working". | Low |
| 05 | Cursor light on brushed glass | A soft light follows the cursor and catches the slab's grain, brushed lines, slot rims and frame edge. | A premium material feel with nothing added to the layout; drifts back to centre when idle. | Medium |
| 06 | Profile hero band | The empty top two rows become a lit band with your own character on a pedestal, your level ring and purse. | The menu opens on you, not on a grid; other menus reuse the band for their subject (active pet, selected skill). | Medium |
| 07 | Live glances | Each button carries one piece of live state from its own lore: a progress ring, a "new" pip, a value in the caption strip. | The menu shows how you are doing before you click; a failed pattern shows nothing, never a wrong value. | Medium |
| 08 | Inspect dock | Hovering fills a slim glass dock beside the menu with a big lit render of the item, its name and one key line. | No floating tooltip over the grid; every hover feels like inspecting something; Shift expands the full cleaned tooltip in the dock. | Medium |
| 09 | Living backdrop | A slowly drifting pixel-art vista of the island you are on sits behind frosted glass, and the hidden filler becomes an etched cross-hatch. | Each island (and menu family) feels like a place; "more going on" without a word of text. Needs our own art per island. | High |
| 10 | One frame: breadcrumbs and shared transitions | Going SkyBlock Menu to Skills to Farming slides content inside one frame that never closes, with an icon breadcrumb trail and the clicked icon flying to the title. | Hypixel's chain of separate chests feels like one app; Back reverses the slide. Breadcrumbs only highlight the server's own Back slot. | Medium |

## Merged and dropped

- "Hero spotlight" and "Profile spotlight" became 06. "Regrouped clusters" (moving items) and
  "Grouped plates" became 03, keeping the version where slots never move.
- "Focus lens" and "Satisfying press" became 04. "Choreographed transitions" folded into 10 (open,
  cascade and sub-menu motion) and 04 (press).
- "Per-menu ambient scenes" and "Living backdrop" became 09.
- Held back: "Keyboard focus and type-to-find" (strong for power users, but a behaviour feature, not
  a look; worth its own issue).

## Recommended mix

A safe base of 01 + 02 + 03 + 04 on every chest menu (all low cost), then 06 and 07 to make the
SkyBlock Menu itself stand out, with 10 as the signature motion. 05, 08 and 09 are the bold
options for Marc to pick from.
