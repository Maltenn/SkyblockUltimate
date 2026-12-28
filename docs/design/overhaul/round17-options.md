# Round 17: new choices to pick from

**Answered on 2026-12-28:** [feedback-round17.md](feedback-round17.md).

The page is [mocks/r17.html](mocks/r17.html). Every part has an address (`#frame`, `#xp` and so on), its version of
today, and a few designs that really differ. Arrow keys change the design, `H` hides the bar, and **Pick** keeps your
choice on the last tab (`#picks`), which you can copy as text.

Nothing here is decided and no default changes. Everything settled in rounds 5 to 16 stays. All drawings are ours, the
numbers and names are examples, and nothing was tried in the game yet. "Cost" is a guess at the building work:
**small** is one place in the code, **medium** is a few places plus new pictures, **large** touches many screens.

## The five that matter most

These come first on the page. They decide whether the whole mod reads as one thing.

| Part | Question | Choices | I would take | Why | Cost |
| --- | --- | --- | --- | --- | --- |
| `#lite2` One Lite | In Lite our screens are indigo and the game's are grey. Which one gives way? | Two halves (now), Pixels, Stone, Slate | **Pixels** | Lite is then "Overhaul in pixels" | Medium: Overhaul's skin for the game's windows exists; Lite needs a version with hard edges and the game's letters. Stone and Slate: large, all our menus change |
| `#frame` One frame | Ten sheets of ours have ten different headers. One frame for all? | Now, Bar, Side column, Nameplate, Tabs only | **Bar** | Title, search, way out and actions are always in the same place | Large, but in steps: one shared frame, then sheet by sheet |
| `#depth` Depth | An open sheet looks flat. How much depth? | Now, Lifted, Spotlight, Slab | **Spotlight** | The sheet is the one lit thing on the screen | Small: the shared background and sheet shadow |
| `#rhythm` HUD rhythm | Five kinds of edge and many distances. What lines up? | Now, One margin, Two columns, No edges, Docked | **Two columns** | All picks stay; only the chat gets the edge of a card | Medium: default places, widths that snap, one chat panel. Layouts that players moved must stay as they are |
| `#numbers` Numbers | How loud may a card be? | Now, Strict, One number, Big number | **One number** | White is a fact, colour means look here | Medium: a rule plus a pass over every card; columns need one new row type |

Two more questions sit in `#frame`: does the settings screen get a title, and is the way out `×` or **Back**?
I would give it a title and use `×`. In `#numbers`: facts in a row as columns or with dots? I would take columns.

## The other parts

| Part | Question | Choices | I would take | Why | Cost |
| --- | --- | --- | --- | --- | --- |
| `#xp` XP bar | Should it match our health and mana bars? | Today, Matching, Hairline, Ten blocks, Level block | **Matching** (Lite and Classic: Today) | One family; the XP bar follows the bars above it | Small |
| `#lite` Lite opacity | How see-through may Lite cards be? | Fade all, Solid edge, Text strips, Checkered, Steps | **Fade all at 73 %** (now 85 %) | The lowest value where a label still reads over snow | Small; the others: medium |
| `#tour` Tab list | A second design for the setup tour (#691) | Two halves (now), Side strip, Loose blocks, Three numbers, Hypixel tidied | **Side strip** | The middle of the screen stays free | Medium |
| `#tour` Boss bars | Same | Name above (now), Inside, Notched, Nameplate, Along the top | **Inside** | Words sit on the bar, never on the sky | Small |
| `#tour` Pop-ups | Same | Icon card (now), One line, Unroll, Over the hotbar, Big picture | **Unroll** | The opposite of the card: opens, says it, closes | Medium |
| `#tour` Settings rows | Same | Branch (now), One block, Tiles, Two panes, Tight list | **One block** | A feature and its options are one thing | Medium |
| `#tour` Title buttons | Same | Left column (now), One slab, Big Hypixel, Bottom row, Only words | **Bottom row** | Shows the whole town, and is the most different | Small |
| `#accent` Colour sets | Other colours than indigo? | Indigo, Tide, Moss, Ember, Graphite | **Indigo stays; build Graphite first** | Ember is close to warnings, Moss to "good" | Medium: panels change too, not only the accent |
| `#season` Season | A small touch at Halloween, Christmas and Easter? | Card edges, Only the pictures, One spot, In the air, Only the hotbar | **Card edges**, off by default | You see it at once and it takes no room | Medium, small drawings per season |
| `#lines` Lines and marks | A guide line that is easy to see | Dashes (now), Dots, Chevrons, Ribbon, Next steps; labels Today, Tag, Picture, Distance first, Post | **Chevrons** with the **Tag** label | Shows the way and lies flat on the ground | Medium: new world shapes, cost to be measured |
| `#next` Next card | How does the next step in a dungeon stand out? | Today, Arrow block, Ladder, Under the crosshair, Role strip | **Arrow block** | You read the arrow before the words | Medium; an arrow only where the place is known |
| `#log` New drop | How does the collection log show a new drop? | Today, One line, Into the slot, Plate, Opening, Party | **Into the slot** | You see your own collection fill up | Medium |
| `#moments` Small moments | Motion for a level up or a big hit? | Today, Ten blocks, Lift, Light run, Heavy | **Lift** for a level, **Heavy** for a hit | The new number grows out of the bar; a hit lands | Medium; needs an off switch and the still mode |
| `#hotbar` Hotbar (extra) | Should the hotbar match? | Today, Slab, Blocks, Rail, Corners, Fade | **Slab** (Classic: Today) | Same block as the cards, one bright slot | Small to medium |
| `#warp` Warping (extra) | Something better than the black screen? | Today, Block wipe, Doors, Big name, Postcard | **Block wipe** | One motion in the colour of where you go | Medium; it must never make a warp longer |

## Small questions from the pass over every card (2026-12-25)

These came up while every card, menu and panel was checked in all three looks (PR #1479). They are not on the page.
"Now" is what the mod does today; nothing changes until Marc picks.

| Question | Now | Other choice | I would take |
| --- | --- | --- | --- |
| Whole minutes and hours | `6m 0s`, `1h 0m` | `6m`, `1h` | **Other**: shorter, and nothing is lost |
| Fight timers | `1m 23s` | `1:23` | **Now**: one form everywhere |
| Crop milestones panel | XP per hour and time on each line | Only the time; XP per hour while hovering | **Other**: half the numbers |
| Heart of the Mountain and Forest panels | Next cost and the way to max | Only the next cost; the rest while hovering | **Other** |
| A panel with more lines than room | `+4 more · scroll` | Fewer lines, no scrolling | **Now** |
| Event reminder card | One line | Name and time on two lines | **Now** |
| Lite: chest and pause menu | Indigo, beside grey game screens | Grey like the game | See `#lite2` above |
| Death screen | Hotbar and crosshair stay | Both hidden | **Other** |
| Names in the world | The game's font | Our font | **Other**, in Overhaul only |
| Beams | As bright as the game's | Softer | **Other** |
| You on our maps | A dot | A dot that shows where you look | **Other** |

## What was checked

- Every button and slider on the page was pressed by a script in Overhaul, Lite and Classic, with no page errors.
- All five colour sets pass the page's contrast test (design language 2.9), 104 of 104 pairs each. The game's own test
  has to pass again when a set is built.
- The 73 % for Lite is worked out from colours over snow, not measured in the game.
