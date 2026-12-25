# Sweep 29: platform, everything but the screens

Packages `capture`, `world`, `render`, `terrain`, `item`, `net` and `compat`, the root classes and the mixins.

| Fault | Fix | Test |
| --- | --- | --- |
| A protected consumable (`items.protect_use`) could never be used while aiming at a block. The game asks about the block and then about the item for one right click. The block question used up the confirmation, so the item question stopped the click again and warned again in chat. | `UsePress` gives the item question the answer of the block question, for the same tick and hand, once. | `UsePressTest`, two of its four tests fail on the old rule |
| Dungeon clutter and the clean end (`dungeons.cleanup`) decided about an entity in the first frame it was drawn and kept "show it" for good. A damage number, prop or ending stand whose name, head or stack came a moment later stayed visible. | "Show it" is remembered only after 10 ticks. "Hide it" is still remembered at once. | `DungeonVerdictTest`, one of its two tests fails on the old rule |

Both tests cover the deciding rule. That the game asks twice in one tick follows from the hooks and vanilla's right click, and was not played.
How often Hypixel sends a name or head later than its entity is not measured.

## Read without a fault

All of `capture`, `terrain`, `net` and `compat`, and the rest of `world`, `render` and `item`. The mixins. The root classes, among them
command keys and combinations, the command gate, notes, playtest, recorder, sounds, file player, notices, guide, waypoint
import, map reads, block and face walks, Etherwarp ray and diagnostics.

Not read: `SelfTest`, a developer tool. Read only in part: `EntityCapture`, `SmoothSwapHook` and `SkyblockUltimateClient`.

## Only live Hypixel can settle

- Hold a protected consumable, look at a block and right-click twice within three seconds. The first click warns, the second uses the item, and no second warning appears.
- In a dungeon with `dungeons.cleanup` on, hit a group of mobs for a minute. No damage number stays in the air.
