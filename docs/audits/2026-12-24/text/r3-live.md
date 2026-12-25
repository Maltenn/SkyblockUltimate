# Game text audit 2026-12-24, round 3: faults that only live data shows

Scope: the seven faults the replays of round 2 left open ([replay 1](r2-replay1.md), [replay 2](r2-replay2.md)).
Six fixed or partly fixed, one was no fault. All 1,807 recorded menu pages were replayed whole and cut in half before and after.

## Fixes

| Fault | Proof | Change |
| --- | --- | --- |
| Menus in two parts (67 of 1,197) | Every first part is the upper slots; the rest came one tick later, no slot changed. | Capture holds the first contents until the menu is whole (`MenuArrival`: all contents at once, a slot behind the menu's own as SkyHanni does, every slot filled, or three ticks). `MenuChanged.contentsArrived()` is also true when items were added, for old recordings. The seven readers are cured without a line of their own, except Greenhouse, whose `greenhouse_diagnosed` now fires once, with the status. |
| The same in other readers | Halved replay: "God Potion ended" said falsely, Bazaar order age back to 0, Attribute pages miscounted, storage, sack and Hunting Box triggers twice. | The hold in capture is meant to cure these; only the effects reader also has a check of its own. |
| God Potion as about 35 rows | `/effects`, 2026-12-17: every part has the potion's time left. | Four or more effects with the God Potion's time are one row. Ended effects are removed only when the list holds as many as `Currently Active` says. |
| "No Bits left to earn" each session | First reading is 0 in the SkyBlock Menu. | The first reading is a baseline; an empty cookie slot says nothing. |
| `+0` sack row | `[Sacks] +1 item, -1 item. (Last 7s.)` | Items that cancel out are neither a row nor a chat line. |
| Purse gains as slayer profit | +5 every minute in both sessions, with and without a quest. SkyHanni leaves out +1. | Gains of exactly 1 or 5 are not mob coins. Other small income during a quest still counts. |
| Gravity Storm cooldown | Odin now counts the wand's particles, SkyHanni its sound (pitch 0.619). | The sound starts the timer while the wand is held; the mana line still works and starts nothing twice. The ring no longer turns grey for Cells Alignment. |

## No fault

- "Matcha Dye 2,264": the name is read right. The number is the drop's price, and 2,264 was the made-up price of the replay tool.

## Open

- **Not compiled:** the changes in `platform` (`GameCapture`, `CaptureHooks`, `ClientPacketListenerMixin`). The packet and method names were
  checked against the Minecraft 26.4 jar. Run `:platform:build` and the client game test before merging.
- **Mayor fallback, not built:** Calendar and Events, slot 37, has `Mayor <name>` with `The mayor has been elected for` / `year <n>` and each perk
  as a title followed by its text. Perk titles need a list of names to tell them from the text, and only the Mayor card would gain: the other
  readers use the `Election` service.
- Another player's Gravity Storm heard while you hold the wand starts your timer. A left click fact would settle it.
