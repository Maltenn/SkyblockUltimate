# Sweep 2026-12-24: everyday, classes Q to Z

Read as one evening of play: join, warp, profile switch, visiting, disconnect, feature off and on.

## Fixed

Each test was seen to fail on the old code.

| Fault | Fix | Test |
| --- | --- | --- |
| `Spooky`: after a warp the card said "Last 0s ago · every ~0s". The chest count of the session went on, but the time it was divided by started at zero | Time, chests and candy baseline go on across a warp. The average uses the chests of the same time. Another profile starts fresh | `SpookyTest.theAverageGoesOnAfterAWarp` |
| `Spooky`: the final score and rank, promised for five minutes, vanished at the first warp | Kept with the rest | `SpookyTest.theResultStaysOnTheCardAfterAWarp` |
| `SoundBoard`: one route that cannot be used wrote "Skipped 1 sound routes" in chat after every warp, and at every step of the volume slider | Said once, and again only when the list of bad routes changes | `SoundBoardTest.aBrokenRouteIsReportedOnceNotAfterEveryWarp` |
| `QuickNav`, `Radial`: on another player's island or Garden, which Hypixel reports as `dynamic` and `garden` too, the Island shortcut was hidden and Garden was hidden or marked as "you are here" | A visit does not count as home (`QuickNav.here`) | `QuickNavTest.theWayHomeStaysOnAnotherPlayersIsland` |
| `Weather`: the start warning could come twice for one start. The tab list shows whole minutes ("in 2m"), and the exact seconds near the end move the start back by up to a minute, after the first warning was forgotten | A warned start is remembered 90 seconds longer | `WeatherTest.wholeMinutesInTheTabListWarnOnce` |

The guest check rests on the sidebar title ending in GUEST (SkyHanni `HypixelLocationApi.kt`, the value `skyblock.guest`).
Without that title everything behaves as before. That the tab list drops the seconds rather than rounding them is assumed.

## Read without a fault

Quiver, Raffle, Winter, Season lock, Witches Stew, Time Tower, Timers, To-do list, SkyBlock XP, level bar, skill tracker, tab sections,
text replacement, streamer mode, recent servers, queue estimate, zoom, warp aliases, share card, screenshots, stash, rabbit and
reward folds, sack rows, stalls and server rate, shootout marks, treasure book and marks, and the profile viewer's skill readers.

## Found, not fixed

- **To-do list and timers in the main lobby.** Right after the game starts, before SkyBlock names the profile, the list shows every task open,
  and a task ticked there is lost on joining. Hiding the list there or carrying ticks over is a decision.
- **Quiver on a first install.** Arrows added before the first reading of the quiver count from zero, so one "Quiver low" can be wrong.
  Holding a bow corrects it. SkyHanni counts the same way.

## Only live Hypixel can settle

- Visit another player's island and open the inventory: the Island tab must be there, also on the wheel.
- On Spider's Den, record the tab list from "in 3m" to the start: does it round down, and when do seconds appear?
- During a Spooky Festival, see two chests, warp to the Hub and back: the card goes on with a believable average.
