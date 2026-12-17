# Round 6: scoreboard styles and no needless titles

Marc on walkthrough 4 ([feedback-round6.md](feedback-round6.md)): the scoreboard "looks really
ugly; try a bunch of different styles; maybe more transparent or smaller", and "stop giving
everything a title; side menus do not need to say Skyblock Ultimate".

## Scoreboard: seven styles, one setting

Same rows in every style (location after a map, SkyBlock time and date, purse after a coin, Bits
after a diamond, the objective after a target; clutter dropped as in 9.9). Rendered by the game
test (`scoreboardStyles`, screenshots `sbu-r6-scoreboard-*`) at 1920 x 1080 over sky, glowstone,
stone and leaves:

![The seven styles over a busy background](round6/scoreboard-styles.png)

| # | Style | What it is | Verdict |
| --- | --- | --- | --- |
| 1 | Card | Round 5's lit card | Heavy: the box is the loudest thing on the right |
| 2 | **Fade** | No card; right-aligned at the screen edge on a dark fade that feathers out to the left, top and bottom; soft text shadow | **Overhaul default.** Lightest, reads like an MMO objective tracker; the quiet time line is the weakest part over glowstone |
| 3 | Glass | Very transparent card, hairline edge, no shadow or wash | Cleaner than Card, still a box |
| 4 | Compact | The glass card at 80 % | Good when space is short; small on 1080p |
| 5 | Minimal | No surface, outlined text, small symbols | Busiest over terrain |
| 6 | Edge strip | Slim panel flush to the right edge, accent line on its inner side | Most legible; hard panel edges |
| 7 | **Pixel** | Square, game font and shadow, dark panel in a 1 gp indigo frame | **Lite default.** Leans into Minecraft's pixel look (Marc: Lite was too close to Overhaul) |

Setting **Scoreboard style** (`appearance.game_ui.scoreboard_style`): **Look's own** (default:
Fade in Overhaul, Pixel in Lite), or any of the seven. Keeping them all is cheap: one enum in
`SidebarStyle` and a surface recipe each. Classic keeps the game's own scoreboard.

Better than SkyHanni / Skyblocker / SBO: theirs restyle the vanilla box (background colour,
alignment); none drop the box for a feathered edge fade with symbol rows, and none offer a
pixel-frame variant matched to a lighter look.

Still open: the quiet time and date line over very bright blocks (glowstone) in Fade.

## Titles removed

Kept only what orients the player. Before and after screenshots come from the game test.

| Where | Removed | Why it adds nothing |
| --- | --- | --- |
| Settings, an area's list | The area name ("Appearance") over the list | The selected sidebar row says it |
| Settings, search | "Search" over the results | The search field says it; results keep their area names |
| HUD editor drawer | "Widgets 33/39" row | The drawer is the widget list; folded areas keep their own count |
| Tour, look step | "HUD" caption over the sample card | The card is obviously a HUD card |
| Chest menus | "Chest", "Large Chest", "Barrel", "Shulker Box" | The slots say it; named menus (Bazaar, Ender Chest, Backpack) keep their title |
| Connection card | "Connection" title | The Server and Ping rows say it |

Kept on purpose: inside a feature the settings path (`Garden › Pest tracker`, it is the way
back), the pause screen's place line (`Hypixel · Garden`), SkyBlock menu titles, card headers that
carry a value (`Pickups +4.1M`, `Wood 1.2k/h`), the tour's step titles and the welcome brand.
