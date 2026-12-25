# Self-critique of the finished overhaul (2026-12-21, #160)

Every screen in all three looks at four sizes (427 x 240, 480 x 270, 640 x 360 and 960 x 540 GUI
pixels), looked through picture by picture and fixed. No pick of Marc's was changed.

**Take the pictures again:** `./gradlew :platform:runClientGameTest -PsbuCritique=<GUI scale>`
(2, 3 or 4; add `-PsbuSmallWindow` with 2 for the smallest size). About 160 pictures a run, named
`crit-<scale>-<look>-<number>-<screen>`; scale 2 in the big window adds every card with its example
values. A new screen of the game gets a line in `CritiqueSheets`, a page of ours that a command opens one in `CritiquePages`; a panel
or mark on one of SkyBlock's menus gets that menu in `critique/menus.txt` (`panel-*`, [testing.md](../../testing.md)).

## What was wrong and how it is now

| Where | Was | Now |
| --- | --- | --- |
| Game menus, Overhaul | Text fields, option names, messages, toasts and the death screen in the pixel font | Oxanium everywhere (`MenuSkin`): the game measures, wraps and draws with a font of ours. Item counts, signs, books and rune text keep the game's |
| Furnace, anvil, crafting, brewing, loom, hopper and the like | The game's grey windows | Our panel colour, our wells and rarity floors, light labels and arrows |
| Advancements, friends window, recipe book, toasts | Grey | Our colours; the friends tabs are our tabs |
| Statistics, Create World | The strip beside the tabs showed the bright world | Filled as the rest of the header |
| Chat | Covered the number on the health bar under 960 wide | Sits 9 px higher while both are there |
| Tab list | The game's own list (Classic) had cards, scoreboard and boss bars under it; chat ran under ours on small windows | They step aside for either list |
| NPC box on small windows | The lifted chat lay on the pet card | Below 260 high the chat waits until the box closes (it repeats the same line); from 480 x 270 on it is lifted above the box |
| Menu tabs | The world showed as a bright line above the tabs not chosen | The header's strip fills it |
| Feature cards | A status badge on its own line stretched over the whole card; "3 / 4" and "3/4", "40 s" and "40s", "2.3m" and "2.3M", "plan" and "Plan" side by side | A badge is as wide as its words and starts with a capital; numbers are written one way (3/4, 40s, 2.3M, ×12). Values made of several parts get the value weight too (`Ui.row` with spans), which Classic showed as thin text beside bold |
| Death screen | Cards, and on small windows the scoreboard, behind the buttons | Hidden |
| Collection log | Last tab cut in Lite and Classic on small windows; empty squares for runes, dyes, pets and essences | Tabs always fit; the closest item of the game stands in (`LogIcons`) |
| HUD editor | The selected card's bar half under the open list | Beside it |
| Settings search | The matched word was hard to see | On a soft accent mark |
| Chat, small windows | A long chat reached the third card on the left | The closed chat shows fewer lines, never under three, so it ends below the cards (`ChatRoom`) |
| Setup tour, small windows | Scoreboard over the cards; "Level ups and drops" touched its switch | Side by side; "Level ups, drops" |
| New feature cards (2026-12-22) | Barn clues and Races ran out of their panel; Trevor lay on the slayer card; the rabbit card had no preview; `≈` and `≥` in the pixel font; "ttk", "DPS", "Per hour", "12 blocks" | Rows of their own, one shared place, a preview, `~12` and `12+`, "dies in", "Damage/s", "Profit/h", "12 m". `HudCardsTest` now fails on the first, third and fourth |
| Shortcut wheel | The middle ring ran behind the picked name | The ring shows only while nothing is picked |
| Dungeon terminals | Menu tabs around the board, one wrong click away | No tabs beside a dungeon menu they do not belong to, and none in terminal practice |
| Resource pack question of a server, pop-up windows, messages ("Saving world", "Out of memory") | The game's pixel font, grey or black boxes | Our font, panel and border |
| World Options, resource packs, credits, player report, dialogs | Underlined bold headings, a grey lock and warning button, a grey text area | Our headings, buttons and wells |
| Loading a world, tutorial toast | A black and green bar, a light toast | Our track and accent on our panel |
| Titles over option lists, languages and packs | On the bright sky, about 3 : 1 | On a dark strip, like the one beside the tabs |
| Page titles from Options to Language, advancements, social | Centred on one page, at the list's edge on the next, small on social | One Title style at the left edge of what the page shows; questions and messages stay centred |
| Tabs of the game's screens | "You are here" as a line on top of the block | Under the word, as on our own sheets; the block stays |
| Sign | Done over the hotbar and hearts, narrower than every other Done | Those step aside while the sign is open; 200 wide |
| HUD, small and full HD windows (2026-12-24) | Armor and Equipment lay on the last chat line, Inventory over the bars, cards showed through the open chat and the NPC box, news lay on the scoreboard, long action bar text started behind the chat | Cards at their default spot keep out of the scoreboard, the bars and the chat's newest three lines (`HudRuntime.setReserved`); under the open chat or the box they fade out (`setCovers`); the scoreboard slides down under news; the action bar text stands right of the chat |
| Scoreboard | Uneven steps between numbers, right edge off the cards', grey words hard to read in Classic | One step, the HUD's 8 px margin, lighter grey |
| HUD margin (2026-12-24) | Cards stood 4, 5, 8 and 12 px from the edges | Default spots in a corner or at a side stand 8 px in (`CardFlow.flow`); a badge hangs into the margin. On a screen too full for it the cards pack as before. A card the player placed stays to the pixel |
| Pop-ups (2026-12-24) | Some without a picture, each its own width | Every one has a picture (its own, its card's, else a bell); one width per stack |
| Badge cards | The first letter touched the badge in Lite | 3 px of air |
| Commands in chat | The game's usage line lay on the chat tabs | The tabs wait while a command is typed |
| Sign in Lite and Classic, sign and chat hints, held item's name, note box (2026-12-25) | Done lay on the hotbar and hearts in the two other looks; the price and calculator lines and the name over the hotbar were in the pixel font inside our look; the note box covered the hotbar on small windows; a dialog's title ran into its warning button | The hotbar steps aside in every look; those lines in our font; the box stands above the hotbar; the title ends before the button |
| Cards, all of them (PR #1479, 2026-12-25) | Colours without a meaning, `?` for an unknown price, `x64`, a hyphen as minus sign, three ways to write a time | Values are plain and a colour means something; "No price", "Not seen", `×64`, `−`, "1h 0m". The rules for a new card are in `CLAUDE.md` |
| Panels beside menus (PR #1479, PR #1480) | Long names cut, the value over the name, an empty line above a value without a name, actions that looked like text | Names wrap, a value moves under its name, no empty line, actions are buttons |
| HUD editor (PR #1479) | The cards list shrank to one row beside the button strip | The list takes the roomier side and keeps its rows |
| Full HUD (PR #1479) | Cards could overlap when nearly all of one activity were on | A card without a seat goes first in the next try (`CardFlow.pack`) |
| Spirit Leap in a small window (2026-12-25) | The panel said "3/4 ready" and showed no player: a badge beside a row found no room and the layout left out the whole line | A badge beside a row takes its room first; without any, the badge goes alone (`ElementLayout`) |
| Moved action bar (2026-12-25) | At the side of the screen its first words were cut, because its text is wider than the box it is moved by | It steps in until it is whole (`VanillaMoves`) |
| Storage buttons (2026-12-25) | Beside a menu in a small window the buttons of pages 8, 9, 17 and 18 were missing | A row of small buttons without room goes on below, under its first button (`ElementLayout.buttonLines`) |
| Player list editor (2026-12-25) | "Players / Players"; in Classic, sections changed nothing and nobody said why | "Always on the left"; the title and `/sbu tablist` say that our list is off |
| Newest cards (2026-12-25) | Coloured values the player never picked (Guides, Montezuma, Presents, Buttons, shard goals, Hollows pass), hyphens as minus signs | Plain values, `−` and `×` |

`GameScreenSheet` (gametest) takes the pictures of these screens, `crit-<scale>-overhaul-game-*`.

## Left as it is

- Lite and Classic keep the game's own option screens, block menus and death screen: that is what they are.
- On the smallest window (854 x 480) the dialogue box covers the lower right card. It fits from 480 x 270 on.

## How the leftovers are drawn

`platform/ui/MenuSkin.java`. **The font** is a `Font` of the game with a glyph provider around the game's
own: the default font answers with `ui_menu_x<scale>` (Oxanium 9, one pixel lower) for the characters
Oxanium has and with the game's font for the rest. **The colour** is a tint on the game's window pictures
that turns their grey into `surface_raised`, so resource packs and new menus of the game keep working
and their bevels come out as steps of our colour. Both only draw, both are optional hooks: a missing
one leaves the game's look.

## Words lost in little room

The run also lays out every panel of the sample menus, and every card closed and held open, 80, 100 and 130 pixels wide,
and writes a line `CRITIQUE LOST <look> <where> at <width>: [words]` to the log for each one that drops words. Panels get about
117 pixels in the smallest window, so what is lost only at 80 is no fault by itself. HUD cards are never laid out this narrow in the
game: their lines are a hint for a card that is also used in a menu. The `held` sheets show the cards while the details key is held,
and `marks` shows marks in the world that need something rare.
