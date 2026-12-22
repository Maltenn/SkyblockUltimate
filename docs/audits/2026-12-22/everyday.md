# Bug hunt 2026-12-22: everyday, social, performance

Read: every feature class in the three modules (setting declarations and imports skimmed).

**Main cause.** Hypixel opens a new connection on every island change
([playtest](../../playtests/2026-12-21.md)). That withdraws all values and starts every feature
again with empty fields. Anything remembered in a plain field was therefore lost on every warp.
Older tests changed only the location and missed it. New state that must last goes in a tracker
label or in the new `AcrossWarps` helper. A warp in a test is `Facts.Connection(true)`, `HypixelHello`,
`Location`, then the profile lines.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `Timers` | Every warp stopped and erased running timers | Clocks, run counts and last times continue. More than a minute away or switching off ends them |
| `PickupLog` | Every warp set the session coins and items to zero | Cleared only on a real profile switch |
| `SkyblockXp` | Every warp set session XP, rate and level-ups to zero | Same |
| `TimeTower` | "Time Tower full" repeated after every warp | Repeats only after `full_repeat_minutes` |
| `Quiver` | "Quiver low" repeated after every warp | Once per arrow type and profile until refilled, even if slot 9 arrives before the profile line |
| `MagicalPower` | "Tuning points unassigned" repeated after every warp | Once per profile per game launch |
| `FullInventory` | Low and full warnings repeated after every warp | Armed state and cooldown survive |
| `IslandBeacon` | "Island Beacon has no power" in chat after every warp | Once per profile per game launch |
| `Weather` | A start warning for another island could repeat after a warp | Once per forecast start |
| `Gifts` | Used, rewards and profit restarted at every lobby hop | Session continues on the same profile |
| `GreatSpook` | The unchanged Fear number after a warp counted as activity and showed the card for 15 minutes | Only a changed number counts |
| `CarnivalGoals` | A goal once read as complete stayed complete when the menu showed it open | The menu sets both ways (SkyHanni CarnivalGoal.kt) |
| `chat.fold.ability`, `chat.filter.kill_combo` (#620) | Combos over 999 (`1,187`) were not matched | Grouped digits (SkyHanni GhostTracker.kt, ChatFilter.kt) |
| `chat.fold.sky_mall` | The Lottery `/hotf!` toggle line was missed | Added (Skyblocker LotteryFilterTest.java) |

Each has a regression test that fails without the fix, except `chat.filter.kill_combo`, which has a
catalogue example.

## Checked, nothing to fix

- **#452:** `chat.filter.sky_mall` already matches the "New day!" header and the "New buff:" lines,
  including Skyblocker's examples. Those are catalogue examples, so a regression fails the tests.
- **Newer features:** Winter, Spooky, zoom, chat format, streamer mode, radial wheel, HUD layer,
  raffle, tab widgets, Hoppity collection, collection log, Discord status, night vision, armor
  filter, stale entities. Carnival and Great Spook otherwise.
- **Performance:** fire overlay, particles, fishing crowd, distances, limits, dying mobs, clutter and
  status icons. No clear bug found.

## Needs a live check or a decision

- **Decision:** the everyday chat filter has no Lottery category (the general "Hide Sky Mall" fold covers it).
- **Decision:** the collection log counts every caught species as a kill for all fishing sources.
- **Pet panel:** swapping between two pets with the same name looked like a level-up and could print a
  false "reached max level". Fixed: an equip message with another level is another pet, not a level-up.
- **Party panel:** the "joined" and "leader changed" rule triggers can fire again after a warp. No alert is shown.
- **Outside this area:** other modules also call `resetSession()` on profile events and may lose
  sessions on warps the same way. Seen by search only, not confirmed: `ShardTracker`, `QueenAnt`,
  `PestProfit`, `RareCropBook`, `BazaarFlip`, `TreasureChests`, `CorpseProfit`, `NucleusProfit`,
  `FossilProfit`, `ScrapTracker`, `Mineshafts`, `GemProfit`, `Bestiary`.
- **No proof in a reference mod or recording:** Carnival "game complete" and "all goals" lines, server restart
  line, chat prompt requeue and invite, Weather widget layout, Fruit Digging and shootout bounds.
- **Live check:** warp with a timer running and with a low quiver, and hop lobbies while gifting.
