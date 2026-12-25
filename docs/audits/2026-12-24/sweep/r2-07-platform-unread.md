# Sweep round 2, 07: platform classes nobody had read

| Fault | Fix | Test |
| --- | --- | --- |
| **Low.** Clicking the All tab and then the Chat tab sent `/chat a` twice, and Guild, System, Guild sent `/chat g` twice. | A tab does not repeat the command sent last on this connection. After any other command (such as `/chat p` or `/msg`) it sends its own again. | `ChatTabCommandTest.allAndChatShareOneChannelSoItIsSentOnce` (fails on the old rule; the other two cases guard a typed channel and a new connection) |

The test covers the choice of command. The click itself and the command listener were not run in the game.

## Read without a fault

- **Setup and lists:** `TourPanel`, `TourStage`, `WelcomeScreen`, `KeysScreen`, `ListScreen`, `WaypointsScreen`, with their core pages.
- **Drawing and text:** `VanillaSkin`, `QuadBatch`, `MouseButtons`, `MenuIcon`, `Words`, `MinecraftTextMeasurer`, `ItemCard`, `StyledText`,
  `TextEffects`, `StatColors`, `UiFonts`, `ContainerStyle`, `ChatBacking`, `ChatRoom`, `XpBarHook`, `Narration`, `NpcSkinLoader`.
- **Hooks:** the mixins for tooltips, menu sounds, menu scale and skin, `EntityCapture`, `SmoothSwapHook`, `SkyblockUltimateClient`.

## Seen, not fixed

- Taking a potion out of a Brewing Stand plays the click, not the pick-up sound (`MenuSounds.ITEM_MENUS` leaves that menu out).
- In `SkyblockUltimateClient.onEndTick` the first capture steps share one catch: if one throws, the later ones wait for the next tick.
- If the server opens a screen during the first setup tour, the tour closes and does not come back by itself (`/sbu tour` opens it).
- `ContainerStyle` remembers an item's rarity colour, so an open menu may keep the old tint after a look change. Not checked in the game.
- A command run by clicking a chat line does not reach the listener, so a tab would not notice a channel change made that way.

## Only live Hypixel can settle

- Click All, Chat, Guild, Chat with **Tab switches channel** on: expect one server answer per real channel change and no red line.
