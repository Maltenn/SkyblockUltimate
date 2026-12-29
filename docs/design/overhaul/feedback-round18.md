# Round 18: Marc's notes from the setup tour (2026-12-29)

After trying the tour in the Tide colors. They win over earlier rounds.

| Marc | Built |
| --- | --- |
| Some cards are not docked with Docked chosen | Tiles and No panel stood apart. Every card style docks now: one column, one width |
| No panel should have no panel, with a slider for a drop shadow | Nothing behind the card; **Drop shadow** stands in the tour where Opacity was |
| Holiday card edges on by default | On in all three looks, a switch in the tour |
| Inventory: the number of a stack should fade with the items, be off center like Minecraft's, and not be the focus | The number fades with its item, is smaller, grey, with a plain shadow (`TextShadow.QUIET`), and reaches a pixel over the lower right corner |
| Title screen: the same space under Hypixel as between the others, and a larger word | One gap; "Hypixel" is as wide as "Singleplayer" under it |
| The logo should match the color set | One picture a set, turned like the menus (`tools/ui/logo_colors.py`) |
| The guide should change to the color you select | The tour's own panel wears the color that is picked or pointed at |
| The scoreboard is another shade than everything else in this color set | Its ground is the cards' own. In Tide, Moss and Graphite the island's tint gives way to the accent |
| The level does not sit nicely between health and mana | Larger, down to the middle of the XP bar; both bars are 4 px shorter towards it |
