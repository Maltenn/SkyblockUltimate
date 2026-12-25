# Hidden cards after PR 1456

PR 1456 stopped building HUD cards that cannot be seen. This asks two things: does a card come back right, and did any
card do work that now no longer happens.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `dungeons.score`, `Hud`, `HudRuntime` | The blood room, Livid, Simon Says, Arrow Align, devices, Quiz, Ice Fill, Water Board and the other puzzles leave their own card out while the score card carries them. They went by the run clock, not by the card: a player who switched the score card off in the HUD editor saw none of them, anywhere. Older than PR 1456. | New experimental `Hud.switchedOn(id)`; when the score card is off the HUD, each part shows on its own. Test: `ScoreCardOffTest.theBloodRoomShowsOnItsOwnOnceTheScoreCardIsOffTheHud` (failed before). Tic Tac Toe, Blaze and Three Weirdos have no card of their own, so they go with the score card. |

## When a card is not built

Only when its layout entry is hidden (the player's choice or `hiddenByDefault`), and its fade out has ended.

| Case | Built? |
| --- | --- |
| Hidden, also on one island only | No. Once when it is added, then not again until shown |
| Nothing happening, idle, waiting for its turn, empty | Yes, as before |
| Held HUD layer up | Yes, all cards: their warnings decide which layout counts |
| Guided playtest | Yes for the focused ones, hidden or not |
| F1, tab list open, HUD editor, death screen, setup tour stage | No HUD frame at all, as before; the first frame after builds what changed |
| Editor preview | Its own drawing, not affected |

A hidden card still listens to the values it read, so it is marked for building when one changes. A new theme, card look,
setting, details key, chat or hover marks it too. A change of layout, context or focus shows it in the same frame with
fresh content. Cards placed against a hidden one keep their place. An error in the content is reported when it is built.

Read and found right: the "same content, do not draw again" shortcut (elements are immutable and compare by content; theme,
look, style and folding force a new drawing), kept layout entries (revision, context, held layer, `setEveryCard`), shared
places, stand-ins, stacks, the visibility callback, the observer snapshot in `ValueRegistry`, the rewritten `CardFlow`.

One small difference, left alone: a card switched on by the player shows at once only if a value it read *at its last
build* changed in the last 10 seconds. A value it would have started to read since does not count. It wakes at the next change.

## Do cards do work while they are built?

No card in `features/`, `core/` or `platform/` does. Checked in two ways:

1. By reading every `.content(...)`, `.happening(...)` and visibility callback that is a lambda or an instance method
   (static ones that only take a reader were checked by a script for writes to fields).
2. By running: a throwaway probe built every card after every fact and tick in all tests of the 11 feature modules. It
   compared the feature's fields before and after each build and logged every value, event, trigger, alert, timer or
   HUD call made from inside one. 352 card ids were built (64 are tab sections), each card's
   first 150 builds per test game. No such call was made. The probe is not committed.

What looked suspicious, with the verdict:

| Card | Why | Verdict |
| --- | --- | --- |
| `everyday.pickup_log` | Content keeps the last rows in fields | Fine: a cache of drawn lines, looked up by row |
| `everyday.tab_widgets.*` | Visibility callback publishes how many are shown | Fine: only counts cards on screen |
| `world.rift_dance` | Visibility callback hides the game's title | Fine: a hidden card brings the title back |
| `dungeons.score` and its parts | One card stands in for others | **Fault, fixed above** |
| `dungeons.map`, `mining.hollows_map`, `mining.tunnels_map` | Read values only to subscribe | Fine: publishers run on their own timer |
| `items.minion_helper`, `items.hoppity_rabbits`, `everyday.event_timers`, `dungeons.blood`, `everyday.server_history` | `happening` looks at the clock | Fine: read again with each build, as before |
| `combat.void_heads`, `combat.slayer_best`, `world.diana_burrows`, `world.diana_info`, `world.diana_rare`, `world.enigma_souls`, `world.rift_crux`, `world.rift_guide`, `world.rift_motes`, `world.rift_time`, `world.rift_volt`, `world.rift_effigies`, `world.rift_timite`, `garden.phantomleaf`, `everyday.queue`, `everyday.inventory_hud`, `foraging.hotf`, `combat.blaze_fire` | Read feature fields next to values | Fine: they only read |
| `everyday.timer_*`, `world.diana_mobs`, `world.rift_guide` | A click changes state | Fine: a hidden card cannot be clicked |
| `sbu.alert*`, recording guide, notices, playtest, `/sbu widget` cards | Expiry and progress | Fine: run by timers, not by the card |
| Share key, Y/N answer keys, sidebar clock | Ask whether a card is on screen | Fine: hidden means no, as before |

The probe also named the maps of `Kept` and `AcrossWarps` in a few features. Those are weak maps of earlier test games
that were cleaned up at that moment, not work of the card.

## Needs a decision

The score card rests after 10 seconds without a change of score, secrets, crypts or deaths ([dungeons.md](../../../dungeons.md)),
and takes the parts it carries with it. In the replayed runs (`WholeRunTest`) the blood room is off the screen for 25
seconds while its mobs spawn. Parts that warn stay up. Keeping the card up while any part speaks is one line in
`DungeonRun` (`happening`), but it changes a written rule of the card, so it was not done here.
