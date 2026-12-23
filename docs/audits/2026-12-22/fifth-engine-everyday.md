# Bug hunt 2026-12-22, fifth pass: engine, everyday, performance

Read: what changed since `938269d1` in `api`, `core`, `domain`, `platform`, `features/everyday` and
`features/performance`. Main code only; parts that were not read in full are listed at the end.

**Main cause.** The operating system repeats a held key. Minecraft 26.4 passes each repeat on as action -1 and
counts it as a new click of whatever is bound to that key. Opening a screen, also the loading screen of a warp,
clears the game's own "is down" state. A key that must count once has to ask the keyboard itself (`PressOnce`).

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `KeyboardHandlerMixin`, new `SwallowedKey` | Only the first press of a combination's last key was kept from the game. Holding it, such as Ctrl+Q, passed the repeats on: the game's own use of Q (drop), or a second command key bound to it, also fired. The same for Escape and Space in the NPC dialogue box | Repeats stay with the kept press until the key is let go, also in a menu that opened meanwhile |
| `CommandKeys` | A command key held through the loading screen of its own warp sent the command a second time | One physical press, one command |
| `FeatureKeys` (Garden plot borders), `CameraLock` (farming mouse lock) | Holding the key switched it on and off until it was let go | Once per press |

`SwallowedKeyTest` and two cases in `CommandKeysTest` cover the first two rows. The third uses the same tested
`PressOnce`, but its wiring has no test of its own.

## Checked, nothing to fix

- **Prompt keys:** one new press answers at most one prompt; both keys together, a stale prompt, an open screen
  and a warp send nothing.
- **Chat:** decorations, format, time, bridge, peek and confirm change the drawn copy, not the stored message.
- **Queue, Chumcap, distance enchants, Bits, event timers, level bar:** state survives a warp where it should.
- **Render limits, block, shulker and steady looks, axe trail, quiet armor, sky:** each hook is optional and
  falls back to vanilla drawing.
- **Smart skip:** caches are held per texture, so a resource reload starts fresh. Read only, not seen in game.
- **Visible blocks:** `FaceWalk` and `LineWalk` return only blocks the player can see.
- **Sounds, waypoint and settings screens, Bazaar history, tooltips, mob and action bar state.**

## Needs a live check or a decision

- `everyday.queue`: a reconnect within 30 seconds and five seconds without queue text counts as arrival, as
  documented. Leaving the queue for a lobby may therefore also say "You're in". No recording has a queue.
- `RenderLimits.Local.titles`: a bad expression would switch all render limits off until restart. The only user
  passes fixed ones, so nothing breaks today.

## For the next game test

None of this was run in the game: only unit tests, because a game test was already running on the machine.

1. Hold the last key of a combination for two seconds beside a plain command key on the same key, once with a
   command that opens a menu. One command, nothing dropped, the menu stays open.
2. Hold a plain command key through a warp. One command.
3. Hold the plot border and mouse lock keys. One switch.
4. Hold Escape and Space on an NPC dialogue. No pause menu, no jump until the key is pressed again.
5. Prompt keys with chat open, both at once, and after a warp. Nothing sent.
6. Smart skip pictures with view bobbing, after F3+T, and with Sodium or a shader pack.
7. XP bar number and fill, steady crops, carpets and shulker colours after a warp.
8. Chat peek, and stopping a sound preview by closing the screen.

## Not read in full

`SkyblockUltimateClient`, `SbuCommands`, `EntityCapture`, `ClientPosition`, `GameSession`, `EventTimers` and
`SkyblockLevelBar` (changed lines only), the changed tests and game tests, and `playtest.json`.
