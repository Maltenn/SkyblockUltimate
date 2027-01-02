# The quiet screen (#1597)

Marc, 2026-12-28, with a picture from the Glacite Tunnels: "All that is really needed is the commission ground guide, the scoreboard, and
maybe something smaller for pickobulus cool down", and later: "no matter what you are doing your screen should be clean and automatically
show you only what you need without showing you too much".

## Rules

1. **Everything** is the default preset and turns helpers, marks and lines on the ground on. It adds no cards: `everything.cards` stays empty
   (`PresetsTest`).
2. A card is there by default only when the player must act on it now, or came for it (a dungeon run, a slayer quest, Kuudra supplies). Counters,
   rates, prices and progress are `.hiddenByDefault()` and wait in `/sbu hud`. One exception, because Marc asked for it on 2026-12-30 ("a tiny profit tracker"): the one line
   with coins per hour of [what you are doing](everyday.md#what-you-are-doing-everydayactivity).
3. Nothing twice: what the scoreboard, hotbar, tab list or a line on the ground already says gets no card.
4. No card stands over the crosshair (`CardFlow.sight`), except the dungeon arrow, which belongs there, and alerts.
5. A card the player added or moved is an entry of their own layout. It stays, whatever the preset says.

New in place of what left: the small **Pickobulus** card in the top right corner (`mining.ability`), and `mining.now`, which is up only for a treasure
chest, a compass or a Mineshaft about to close. Skill XP, drill fuel and Vitality left the line above the hotbar (options under **Chat**), chat stands
left of the hotbar where there are 150 px for it, and the suggested warp is a key (**Controls, Use the suggested warp**), one command per press.

Cards that cannot matter at once take turns (`takesTurns`): Diana's at `world.diana_burrows`, fishing's at `fishing.tracker`. A card whose facts stand
in the world as a label (burrows, a totem) rests until there is something the label does not say.

Since the second pass (alpha 37), more cards share a place or rest: mining at the top right (`mining.ability`), lasso, capsule, shard goals and the
Park quest, one Kuudra card (the overview), the boss clock (`dungeons.tick_timers`) and the areas of the Crimson Isle (`combat.area_bosses`). Goldor
tasks, Guardians and Terracottas stand on the dungeon card. The slayer card waits for a danger or the end (kills left until the boss only with `combat.slayer.show_kills_left`, since 2026-12-30); the team card for
somebody low or dead; the inventory line for no free slot. A card of such a place that the player moves leaves it and keeps its own spot.

## One card under the scoreboard

Marc, 2026-12-29, about the plan "Fewer cards on screen": "Yes build it like the plan, I like it, just keep in mind you will have to build it with
multiple styles depending on which scoreboard style the user selects."

- **The activity card.** The default cards of nearly every activity share the place `hud.activity`, right under the scoreboard. The most important
  one that has something to say stands there: a fight, then what waits at login, then what you are doing, then a guide, then the season. The order is one
  table, `core/hud/CardPlaces`; a new default card joins by taking turns with a group in it, or by a line of its own (`HudCardsTest` checks the names).
- **Not in it:** the dungeon map, the next step of a run and the boss clock, questions that wait for an answer (invites, chat confirmation), dangers
  over the crosshair, and lists the player starts. The dungeon score keeps its block of lines.
- **What the player chose stays.** A card they added, moved or sized stands where it always did, and a moved group leaves the shared place. The place
  itself can be moved in `/sbu hud`; the list there still has every card under its own activity.
- **The details key** shows all cards at once, each at its own spot.
- **It looks like the scoreboard** (`core/ui/board/BoardCards`). Whichever of the six styles is picked, the card and the Now line are more lines of
  it: dots to the values (Receipt, Header with receipt), hairlines and the island's edge (Ledger), a plain rule (Header), blocks (Tiles), or "Word: value" in the
  game's font (Hypixel). One ground, no seam. A new `BoardLook` needs its case in every switch there. While the game draws its own scoreboard, the
  cards keep the player's card design and still take turns.

## The Now line

Beside the scoreboard stand at most two things: the activity card and under it one line, [Now](everyday.md#now-line-everydaynow)
(`everyday.now`), for what needs the player now on any island. Before adding a card or an alert for news of this kind, give the Now line
a note instead. What it says needs no card by default: Inventory space (`everyday.full_inventory`) and Reminders
(`everyday.reminders`) are off until the player adds them. The Dark Auction card stays: it shows the lot and its price, which one line cannot.

The Garden card (`garden.hud`) holds only things to do. Rates and progress wait for the details key.

Counted again with both (2026-12-29): in the 23 busy scenes three cards at most are up, in 17 of them only one, the Now line. In the
recorded real play the average is 1.0 in the Spider's Den and the Park, 0.7 in The End, 0.6 in the Garden, 0.1 on Galatea and 0 in the Hub. The tables
below are from before; where they name `everyday.full_inventory`, the line now says it.

## Pop-ups

Marc, 2026-12-30, about "Supper egg respawns in 3m: find it or lose it" above the hotbar: "little pop ups like this that are completely
useless". Small notices were off already, but only the cards at the top right listened to that switch.

- **`Alerts.line` and `Alerts.notice` are news.** Both follow `appearance.notices.show` (off): one gray line in chat, or nothing when chat says
  it already. So never build a feature that needs its line to be seen.
- **`Alerts.asked`** is the same line for what the player set up or turned on by name: a timer, a goal, a rule, a setting that is off by default.
  With a picture in front it is the card at the top right: `asked(icon, text, seconds)`. Never use `notice` there, or it is a gray line in chat.
- **`Alerts.urgent`** stays for danger, countdowns of seconds and answers to a key.
- **`Alerts.toast`** is the small card at the top right that always shows. It is for the few moments a player waits for: the slayer boss, a
  Special Zealot, the own Vanquisher, a Superior Dragon, a goal reached. These stood as big text in the middle before (Marc: "just be like a small pop up
  in the top right"). Big text (`Alerts.title`) is left for what needs a hand this second, such as "Break the glyph".
- Confirmations of what the player just saw are off: an egg about to respawn, "Arrived", "Ballista built", "Snake cleared", a Kloon terminal,
  the Berberis order, Trevor's animal in sight.
- **Small stats above the hotbar** are left out (`appearance.chat.action_bar_gains`): XP, essence, drill fuel, armor stacks, ability costs, and any number
  named only by an icon. What an activity needs stays: secrets, Rift time, treasure distance, race times.

## Say it once (#1703)

Every activity was played in a test game with all defaults on, and compared with Marc's recordings. What came out of it:

- **No made-up card.** A card without its value returns `Element.EMPTY`, never its title alone (checked after every feature test), never a sample number (`orElse(4.2)`): a sample in a warning colour looks like an
  alarm and holds the card up. The Fire pillar card stood through whole Blaze quests like that. Samples belong in `.preview(...)`. `IdleCardsTest` in
  `bench` warps to every island, with and without a slayer quest, and expects no card.
- **Not what the scoreboard above says.** The dungeon card lost the floor and the time, the Watcher takes one row, Kuudra's supplies say no "Recover supplies". The rest is on the details key.
  `SaidTwiceTest` in `bench` plays 32 kinds of scoreboard (events, bosses, minigames) and fails when a row of a card has only numbers that stand there
  already. A new scoreboard text gets a line in it.
- **Not what the name tag says.** A rare sea creature is an outline; text over it only for a shield, for the seconds it takes no damage and for its last minute.
- **Only near the edge.** The lootshare circle shows from 8 blocks inside its edge to 16 outside.
- **Short rows.** A card in the scoreboard's column makes the whole column as wide as its longest row: a shared spot is what and which way, one row.
- **Not what chat just said.** News that chat shows in our own shorter words counts as told, and a reminder a few seconds later is dropped when a line of the
  server holds all its words. So start a reminder with the game's own words ("Talk to Maddox · no slayer quest").
- **Small screens too.** At 1366 x 768 with GUI scale 3 the screen has only 455 x 256 GUI pixels. There the chat ends before the crosshair, and a wide card
  under the news at the top right steps aside (`CardFlow.clearNews`).
- **Nothing that is over.** "Blood done" leaves the dungeon card in the boss room.
- **Never "+1 more".** One hidden row needs as much room as saying so. Ask `Ui.shown(all, most)` how many rows a list shows.
- **One panel per menu says one thing.** Menu value is for storage only: with `every_menu` it added up the icons of shops, crop milestones and plots as if the
  player owned them, and the preset Everything had that on. Where a feature knows a shop better, the general shop panel steps aside (Garden shops, coupons). Beside Garden shops it still lists what costs coins alone and earns something, because that card has no coin trades.
- **The best few.** A panel beside a menu lists about five and says "+8 more"; the thing the player works on always stays in. No rows that only say "Open SkyMart".
- **Not what the game's own tooltip beside it says.** The party finder card no longer lists the members and the note, a pet no XP to the next level (only the
  time, for the pet you are leveling), a shop item no "no price for Bronze medal" above the line that says what a medal brings.
- **No choice nobody makes, no advert.** Slayer levels count the two highest open tiers and the cheapest, not 24,692 Tier I bosses. No row that only names a command of ours or a widget to turn on.
- **Lists start on the left.** A long name in a narrow panel goes on below its own start; a value on the right wraps into a ragged column (Loadouts).
- **A count ends with its activity.** Bosses killed and session profit stayed on screen after a slayer quest and went along to The End and The Park. They are on the details key.
- **Card or chat line, not both.** A state that a card shows until it is over gets at most a sound when it starts (composter low). The line in chat is for players without the card.
- **Nothing to act on in a fight.** Server lag is on the details key of the F7 timers and in the run summary. A countdown has one unit.

The game test section `in_play` plays the scenes and fails when one has too many cards, names in the world or lines of ours in chat, a card over the crosshair, off the screen or over
another, or one wider than a third of the screen. One scene: `-Dsbu.scene=garden`, with `-Dsbu.scale=4` and `-Dsbu.look=lite` for another size and look. Pictures are named `play-<scene>`.
A new activity gets a scene there. `-Dsbu.scene=menus` takes a picture of 110 SkyBlock menus as a new install shows them (7 minutes; `-Dsbu.menus=anita,pets` only those).

## Before and after

Counted with `./gradlew :bench:cardCount` on the preset Everything. Before is alpha 35. A busy scene is made up and fuller than real play. Its full
inventory brings the one card that nearly every row still has.

| Island | Cards that can show, before | now | Most at once in a busy scene, before | now |
| --- | --- | --- | --- | --- |
| Crimson Isle | 109 | 44 | 18 | 2 |
| Crystal Hollows | 103 | 40 | 18 | 1 |
| The Park | 100 | 39 | 18 | 3 |
| Hub | 108 | 46 | 18 | 3 |
| Glacite Mineshaft | 101 | 40 | 18 | 1 |
| Torrhus Canyon | 103 | 38 | 17 | 1 |
| Kuudra | 107 | 41 | 17 | 1 |
| Dwarven Mines, Glacite Tunnels | 107 | 41 | 17 | 1 |
| The End | 103 | 39 | 16 | 1 |
| The Farming Islands | 99 | 41 | 16 | 2 |
| Galatea | 102 | 38 | 16 | 1 |
| Garden | 105 | 39 | 16 | 2 |
| The Rift | 116 | 44 | 16 | 1 |
| Spider's Den | 100 | 39 | 15 | 1 |
| Dungeon | 126 | 61 | 15 | 2 |
| Dungeon Hub | 97 | 39 | 15 | 1 |
| Backwater Bayou | 97 | 38 | 15 | 1 |
| Lotus Atoll | 99 | 38 | 15 | 1 |
| Gold Mine | 97 | 38 | 15 | 1 |
| Deep Caverns | 98 | 39 | 15 | 1 |
| Safari | 99 | 41 | 15 | 1 |
| Jerry's Workshop | 98 | 39 | 15 | 1 |
| Private Island | 98 | 38 | 11 | 1 |

Activities, as many cards as were up together:

| Activity | Before | Now | What is left |
| --- | --- | --- | --- |
| diana | 17 | 2 | `everyday.full_inventory`, `world.diana_rare` |
| souls | 15 | 2 | `everyday.full_inventory`, `everyday.griffin_check` |
| kuudra | 14 | 2 | `combat.kuudra_overview`, `everyday.full_inventory` |
| dungeon | 13 | 5 | `dungeons.copilot`, `dungeons.copilot_aim`, `dungeons.score`, `dungeons.teammates`, `everyday.full_inventory` |
| dungeon map | 13 | 4 | `dungeons.copilot`, `dungeons.copilot_aim`, `dungeons.map`, `dungeons.score` (since 2026-12-29 the map speaks for the team) |
| role | 13 | 4 | `dungeons.copilot`, `dungeons.copilot_aim`, `dungeons.map`, `dungeons.score` |
| garden | 12 | 2 | `everyday.full_inventory`, `garden.hud` |
| guides | 12 | 2 | `combat.blaze_fire`, `combat.rescue` |
| rift | 12 | 1 | `everyday.full_inventory` |
| commission | 11 | 0 | nothing |
| mining | 11 | 1 | `everyday.full_inventory` |
| nest | 11 | 1 | `combat.end_protector` |
| build | 10 | 1 | `combat.kuudra_overview` |
| egg | 10 | 0 | nothing |
| goldor | 10 | 3 | `dungeons.devices`, `dungeons.terminal_hud`, `dungeons.tick_timers` |
| isle | 10 | 2 | `combat.blaze_fire`, `everyday.full_inventory` |
| puzzle | 10 | 2 | `dungeons.ice_fill`, `dungeons.teammates` |
| shaft | 10 | 0 | nothing |
| hotspot | 9 | 0 | nothing |
| dragon | 8 | 1 | `dungeons.m7_dragons` |

Recorded real play (there is no recording of mining, a dungeon run or Kuudra):

| Island | Played | Average before | Average now | Most now |
| --- | --- | --- | --- | --- |
| The End | 192 s | 6.3 | 1.1 | 2 |
| Galatea | 280 s | 3.4 | 0.2 | 1 |
| Spider's Den | 121 s | 3.3 | 1.6 | 2 |
| Crimson Isle | 22 s | 2.7 | 1.8 | 2 |
| Hub | 2112 s | 1.4 | 0.1 | 1 |
| Garden | 183 s | 1.2 | 0.6 | 1 |
| The Park | 73 s | 1.0 | 1.0 | 1 |
| The Rift | 41 s | 1.0 | 0.0 | 0 |
| Private Island | 291 s | 0.7 | 0.0 | 0 |
| Dungeon Hub | 56 s | 0.0 | 0.0 | 0 |
| Jerry's Workshop | 40 s | 0.0 | 0.0 | 0 |

The game test section `quiet_screen` looks at every default card at once at GUI scales 1 to 4, the chat and the line above the hotbar.

## Small screens

A 1366 x 768 window at GUI scale 3 has 455 x 256 GUI pixels, what "Auto" picks on such a laptop. To play the `in_play` pictures there, replace 1920 and
1080 in `platform/build/gametest-launch.args` and pass `-Dsbu.scale=3 -Dsbu.gametest.only=in_play`. The defaults stay clear of the chat and the bars there. With many
extra cards switched on such a screen is simply full: "Size of all" at 80 % in the HUD editor makes room.
