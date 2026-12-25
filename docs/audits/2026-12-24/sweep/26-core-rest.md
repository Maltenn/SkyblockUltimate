# Sweep 26: core without screens, and the logic in api

Read: every core package except ui, hud, studio, custom, render, setting, dialogue and note, the core root classes, and
the api classes that hold logic (calendar, prices, recipes, patterns, warps, walked paths, records with checks).

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| On an Ironman, Stranded or Bingo profile, visiting someone's island switched item values from NPC to market prices for the visit, and a visit could take over the host's mode. The guest sidebar says nothing about the visitor's own profile (SkyHanni `HypixelData.kt` skips it too) | `ValuationPolicy` leaves the mode alone while `skyblock.guest` is true or unknown | `ValuationPolicyTest.aVisitDoesNotChangeWhatThePlayersOwnProfileCounts` |
| Collection log: with the arrow keys the chosen source left the visible part of a long list, and the log reopened with it out of sight | The list scrolls as far as the chosen source needs | `CollectionLogPageTest.theChosenSourceStaysInSight` |

Both tests were seen to fail before the fix.

## Read without a fault

- Kernel, features, scheduler, events, pause, modules, values, trackers, saves, `Kept`, `Told` and `AcrossWarps`.
- Price feed, Bazaar history, craft graph, recipe plan, item list, upgrades, pet levels, auction fees, short numbers.
- Signed data, pattern overrides, chat and tooltip registries, share and prompt keys, command keys, sounds, presence.
- Walked and mapped paths, rounds, places to avoid, guide line order, waypoints with every import and export format.
- Calendar and events, menu, tab and inventory records, shared text patterns against their own examples.

## Found, not fixed

- Domain: `SidebarPatterns.PROFILE_MODE` reads the title `SKYBLOCK ♲` but not `SKYBLOCK ☀`, which SkyHanni `HypixelData.kt`
  reads as Stranded. Without the older `☀ Stranded` line a Stranded player counts as a normal profile. No recording of it here.
- Pet and quiver history try a failed write again only with the next change. Seen in the code only, not reproduced.

## Only live Hypixel can settle

- On an Ironman profile, open a chest on your own island, visit another player, and hover the same kind of item: the value stays the
  NPC price, and `/sbu values` shows `prices.valuation` as `npc` in both places.

## Not read

`RenderLimits`, `ThemeTokens`, `Ui`, and api interfaces without logic.
