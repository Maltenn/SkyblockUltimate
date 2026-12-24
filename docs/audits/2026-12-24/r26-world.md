# Review round 26 (2026-12-24): guides along known ways, features/world

Read after it merged: PRs #1301 to #1319, the parts in `features/world`. Not checked on live Hypixel.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `collect/Lead` (Relics, Fairy and Enigma Souls) | A block closing a known way makes a new order. It still counted places found since the last one, so the guide could turn away from the place it led to. | Such an order is not followed; a new one is asked for over the open places. |
| `AreaGuide` | Walking into another entrance than the one the line led to ended the line without a word. | It is the arrival: "Arrived", and that entrance is the one checked against the sidebar. |
| `AreaGuide` | With a wide arrival radius (up to 16) the line ends early. Stopping there for three seconds deleted your own learned entrance, or set a bundled one aside. | An entrance is only judged after you came within 3 blocks of it. |
| `AreaGuide` | `/sbu area forget Farm`, as the message about wrong entrances asks, forgot your own Farmhouse instead. `/sbu area farm` led to Farmhouse when every Farm entrance was set aside. | The exact name of a bundled area is that area. A part of a name still finds the longer one. |
| `Races` | A recorded way out and back was timed against the way out alone: never a best, no splits. | It has its own best, the one the built-in guide already kept for "and back". Bests saved with their own route stay. |

## Read and found right

- **Late answers:** each round belongs to the question it was asked for; a warp, a profile change, or switching ways off drops it.
- **Leaks:** timers, lines and marks end with the feature, the island and the last find. Ways that load late reach a player who stands still.
- **Quiet:** no line before the first relic click, the souls guide or the Rift Guide; bundled areas only after a command.
- **Wrong place:** waypoints lie under the live island name. Mapped ways and bundled areas are off on Alpha. Private islands and gardens know none.
- **Races:** `moveOld` runs before the route is looked up, so your own route wins over the built-in one. No course passes near its own end early.

## Open

- A soul range or "this zone only" can drop the led Enigma Soul while its way leads around a wall. Both are off by default; left as it is.
- With a built-in race route a run only counts when it ends near our last stop. If Hypixel moved a finish, no time is kept.
