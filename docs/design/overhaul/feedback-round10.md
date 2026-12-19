# Marc and Lucas's feedback on round 9 (2026-12-19)

Round 10 brief: "some just build my picks, some give me options". "Built" is in the mod; "mocks"
are to play with in `mocks/r10.html` (`#tooltips`, `#setup`, `#editor`, `#scoreboard`).

| Screen | Answer | What we did |
| --- | --- | --- |
| Settings | 3 On and off, purple and grey | Built: a feature is a raised block, its switch two halves, ON and OFF (`Toggle`) |
| Chest menus | 1 Tabs on top by default, 2 and 3 as options; Oxanium. The menu stays centred; the side list is as tall as the open menu and always aligned | Built (`MenuButtonsLayout`: `top`, `side`, `named`). Tabs that do not fit on top hang under the menu. The named row goes under the menu, or one row over and one under a tall menu |
| Chat | Alignment as today, the panel behind the text while playing, open chat good | Built: `appearance.chat.background` is `always` by default |
| Scoreboard | 2 Frame only, Oxanium, Rise. Narrower and taller, the objective under its word; show it stretching from nothing to 10 billion; a Bank, Purse, Bits version | Built: `SidebarStyle.Style.FRAME`, Overhaul's own; new values rise into place and the width eases. Mocks: 4 layouts, 3 money orders, full or short numbers, a Play button. Bank is only in the mock: Hypixel's scoreboard does not show it |
| HUD cards | 3 Icon block by default "but very specific about the icons"; 1 and 5 as options | Built: `CardLook` (`appearance.style.card_look`) and `CardIcons`, an icon chosen for every card, with a test that none is missing and a game test that every item exists |
| Tooltips | 4 Light, best enchants only, but "redesign from the ground up", many mock-ups for Vanilla, Lite and Overhaul with lots to adjust | Mocks: 8 designs, 5 frames, 3 fonts and choices for stats, enchants, ability, price, text edge, width, size and opacity, kept per look. The mod's tooltips wait for the pick |
| Pause | Back to the player's head with the name at the right, with the new nameplate and level | Built: button column and the player's card stand side by side in the middle; the card leaves when there is no room or More needs it |
| HUD editor | Widget page good. Tabs: always on, then each activity with its own defaults; widgets should not overlap; "liberal" with defaults | Mocks: 3 ways to pick the activity; a dropped card moves to the nearest free spot. "Liberal" read as many widgets on by default; asked |
| Guided setup on first launch | Transparent chat, fonts, size, outline, shadow, with sliders over the real screen | Mocks: 7 steps over the live screen. Fits the plan in [style-builder.md](../../style-builder.md) |

## Level colours

Marc sent Hypixel's 16 official codes (`§0` to `§f`, the game's own chat colours). The name plate
already had them. The level in front of a name in chat and the tab list went through our softer
table, and the tab list drew it grey; a number right after `[` now keeps its exact colour (`StyledText.exact`).
Other server text stays in our table (`appearance.game_ui.original_colors` turns that off).
One colour per 40 levels: gray, white, yellow, green, dark green, aqua, dark aqua, blue, light
purple, dark purple, gold, red, dark red.

## Waiting on Marc and Lucas

The tooltip pick per look, the setup, the editor's tabs and what "liberal" means, the scoreboard
layout, and whether the XP bar should match the health bars.

## Website shots

`gradlew :platform:runClientGameTest -PsbuWebsite` shoots one farm, one camera, four screens (HUD,
pause, chat, tooltip) in four states: everything of ours off, Classic, Lite, Overhaul. Motion comes
from `-PsbuMotion` (contact sheets). Both use sample data, not live Hypixel.
