# Bug hunt, 2026-12-22

Marc asked on 2026-12-22 to keep testing the mod while he is away (#985). Every feature module was read for real bugs,
the features merged since PR 817 first. Each fix has a test that fails without it unless its report says otherwise.
Nothing here was checked on the live server.

| Area | Report |
| --- | --- |
| Combat, Kuudra | [combat.md](combat.md) |
| Dungeons | [dungeons.md](dungeons.md) |
| Everyday, social, performance | [everyday.md](everyday.md) |
| Items and prices | [items.md](items.md) |
| World, Rift, Diana, fishing | [world-fishing.md](world-fishing.md) |
| Third pass: new dungeon and Diana features, rejoining a run | [new-dungeons-world.md](new-dungeons-world.md) |
| Third pass: Museum, auction browser, recipe book, profile viewer | [new-items-everyday.md](new-items-everyday.md) |
| Garden, mining, foraging | [garden-mining-foraging.md](garden-mining-foraging.md) |
| Shared engine: saves, HUD, downloads, capture | [engine.md](engine.md) |
| Third pass: engine and domain files not read before | [core-domain-2.md](core-domain-2.md) |
| Third pass: screens, commands, tooltips, recipe plugins | [platform-2.md](platform-2.md) |
| Fourth pass: net worth, Inferno minion, coupons, Dark Auction, slot labels | [fourth-items.md](fourth-items.md) |
| Fourth pass: damage share, Dungeonbreaker, Sludge, Monoliths, tick timing | [fourth-world-dungeons.md](fourth-world-dungeons.md) |
| Fourth pass: Smart skip, commands, slot marks | [fourth-engine.md](fourth-engine.md) |
| Fourth pass: share key, Bestiary highlights, Bazaar depth, equipment | [fourth-share-bazaar.md](fourth-share-bazaar.md) |
| Fourth pass: Diana gear, room done, time away, Bazaar refresh | [fourth-gear-away.md](fourth-gear-away.md) |
| Fifth pass: combat, dungeons, Fossil Muncher | [fifth-combat-dungeons.md](fifth-combat-dungeons.md) |
| Fifth pass: items, minions, essence, Garden | [fifth-items-garden.md](fifth-items-garden.md) |
| Fifth pass: Rift, Diana, foraging, fishing | [fifth-world-foraging-fishing.md](fifth-world-foraging-fishing.md) |
| Fifth pass: keys, prompts, chat, drawing, Smart skip | [fifth-engine-everyday.md](fifth-engine-everyday.md) |
| Fifth pass: Fire Sale, wormholes, tidy inventory, drop size, burrow faces | [fifth-drops-wormholes.md](fifth-drops-wormholes.md) |

## The lesson for every feature: a warp is a restart

The live recording of 2026-12-14 shows a new connection on every island change. All values are withdrawn and every
feature starts again with empty fields. So a "warned once" flag, a running timer or a session kept in a field is gone
after each warp, and alerts repeat. Keep such state in the profile's `Tracker`, or in a static `AcrossWarps`
(`api.feature`) when it only has to last until the game closes, or in `Kept`
(`api.feature`), which also starts over on a profile switch and when the feature is turned off. In a test use `ReplayHarness.warp(...)`: a bare
`Facts.Location` does not restart anything, which is why the old tests missed this.

## Now checked by the build

Every feature test ends with a warp and with a damaged save ([docs/testing.md](../../testing.md)). The first run over
7,209 tests found more of the same:

- After a warp the server had no name until the sidebar arrived, because its name was only read from the location while
  the old one was still known. Features that remember things per server now know it from the start.
- News told again after a warp to the same server: Superior Dragon, area bosses, End Stone Protector, Broodmother,
  Healing Melon, Glacite cold, Goblin Raids and the low quiver.
- Leaving the End during a Voidgloom laser said "Laser over" and counted it. A possible Trinity was announced again after a
  rejoin in the first minute.
- Shards and the lasso stopped when their saved numbers were damaged.
