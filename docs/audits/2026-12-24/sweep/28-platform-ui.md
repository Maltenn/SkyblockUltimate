# Sweep 28: platform ui, radial, menu, chat and their mixins

| Fault | Fix | Test |
| --- | --- | --- |
| **Medium.** Earlier chat was added again on every warp. The game empties the chat and puts the same lines back while it changes island, and `ChatHistory` took that for a new chat: the saved lines (up to 300) came in again below a new divider, every line got the warp as its arrival time, and lines erased with `/sbu chat history clear` were saved again. | What is known about the lines is kept until the join, and dropped only when they did not come back or the server is another one. Clearing while empty no longer forgets arrival times. | `ChatHistoryWarpTest` (2 of 3 cases fail on the old code; the third guards the new chat case). The client game test plays one island change (compiled, not run). |
| **Low.** The pause menu named the island after Hypixel's mode: "Combat 3" on The End, "Mining 3" in the Dwarven Mines, "Dynamic" on the private island. | The mode goes through `Islands.id` first, with the apostrophes three names need. | `IslandNameTest` |
| **Low.** With the HUD hidden (F1) and chat open, a click could press a card nobody sees, also one that sends a command such as a chat prompt. | `HudHost.click` ignores clicks while the HUD is hidden, as the answer and share keys already did. | None: traced only. The HUD layer hangs on the player list, which the game skips when hidden, and `cardAt` kept the last places. Needs a running game. |

## Read without a fault

- chat: everything else in the package. The chosen chat tab, command completion and stat bars survive a warp, because
  Fabric's disconnect event does not come on one (settles the open question in the audit of 2026-12-22).
- radial and menu: all.
- ui: the HUD host and editor, settings, pages, item pages, collection log, notes, sheets, sound picker, studio,
  styles, looks, level plate, menu skin, container look, vanilla menus, painter and most of the setup.
- ui/vanilla: chat, stat bars, sidebar, action bar, boss bar, tab list, tooltip box.
- mixins: chat, command suggestions, mouse, keyboard, HUD, signs, containers, slots, boss bar, tab list, title, screenshots.

Not read: `TourPanel`, `TourStage`, `KeysScreen`, `ListScreen`, `WaypointsScreen`, `VanillaSkin`, `QuadBatch`,
`Narration`, `NpcSkinLoader`, `ItemCard`, `StyledText`, `TextEffects`, `StatColors`, `XpBarHook` and the mixins for
tooltips, menu sounds and menu scale.

## Only live Hypixel can settle

- Chat tabs: click All and then Chat. Both send `/chat a`; see whether Hypixel answers with a red "already in this channel" line.
- Warp twice with old chat saved: one "Earlier chat" divider, and the times beside the lines do not change.
- HUD hidden with F1 and chat open: click where a card with an action was. Nothing should happen.
