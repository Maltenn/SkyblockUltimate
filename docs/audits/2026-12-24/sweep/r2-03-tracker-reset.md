# Round 2, 03: sessions, rates and totals

Lens: what every tracker shows after a reset, a pause, AFK, midnight, a warp, a profile switch, a change of the PC clock
and a long break. 234 classes use a tracker, about 90 of them show a session amount or a rate.

## Fixed

| Fault | Fix | Test |
| --- | --- | --- |
| `/sbu tracker reset <id>` said "session reset", but about 35 features went on showing the old amount until the next kill, catch or drop: slayer bosses, dragon profit, special mobs, Trevor, sacrifices, dungeon runs, own secrets, coins, skill XP, SkyBlock XP, pickups, own profit lists, fishing (creatures, profit, areas, lootshare), capsules, critters, lasso, pests, visitors, blocks, both weights, Bazaar flips, experiments, Inferno minion, commissions, powder, corpses, fossils, gems, mineshafts, nucleus, scathas, scrap, treasure chests, Rift time, Shy, Timite. Own copies of the session stayed too: the best pest drop, the farthest loot share, a pending nucleus quote, flip results | New experimental `Tracker.onReset(...)`: whoever shows a session shows it again at once | `AfterEveryTest` resets every tracker that counted something after every feature test. With the callback switched off, about 300 tests fail and name the values |
| Gem profit: after `/sbu tracker reset mining_gem` the powder from before the reset came back as profit of the new session. The feature's own reset was right | Both ways now do the same | the same check, `mining.gem_profit` |
| Suspicious Scrap: a reset by command inside a mineshaft counted the minutes before it into the new rate | Same bookkeeping as the feature's own reset | the same check, `mining.scrap_per_hour` |
| Slayer: "No quest 40 s" stood still for good after changing profile soon after a boss | It ends with the memory of the profile before | profile change in `AfterEveryTest` (`ArachneChatterTest`, `WarpTest`, `SlayerRewardsTest`) |
| Critters: the caught total was the one of the profile before until the next sighting | Read again when the profile's id comes | profile change in `AfterEveryTest` (`CrittersTest`) |
| Mining and farming weight: "today" kept yesterday's gain after midnight while nobody mined or farmed | Looks at the date once a minute | `FarmWeightReplayTest.todayStartsOverAtMidnightWhileNobodyFarms`, `MiningWeightReplayTest` |

## Kept out for good

`AfterEveryTest` has two new steps for every feature test in every module (docs/testing.md): a tracker reset, and a change to
a profile never seen before whose id comes late. No test is excepted; tests on the real clock (`bench`) skip both, since their countdowns move between two looks. A value that every warp changes by itself, such as a
count of visits, is not blamed on the reset. The check has four tests of its own.

## Read without a fault

- The tracker store: a gap over the idle limit counts no active time, so AFK, a pause, a long break and a PC clock set forward
  leave the rate alone. A clock set back adds nothing. The session ends with the profile and survives a warp.
- `/sbu pause`: features stop and start as after a warp, sessions stay, and first readings are baselines.
- Own rate books (`PaceBook`, `BitsRate`, `ProgressRate`, `PetProgress`, `VerminBook`, `WoodLedger`, `GemLedger`, `MotesLedger`):
  breaks, idle time and a clock set back are handled.
- Day changes: Bazaar and NPC limits, King, Sky Mall, Fetchur, Muncher, Carnival, Matriarch, Kuudra records and Frog Mask
  roll over on their own, without an event.
- Features that look at the tracker every second (Ghosts, Zealots, slayer profit, treasure fishing, shards, wood, tree gifts,
  sea creature species and fights, Diana creatures and others) follow a reset within a second.

## Found, not fixed

- Pinned sack items and sack watches (`PinBoard`, `WatchBook`) divide all gains by the time between the first and the last, so
  the first gain has no time of its own: with three messages in a minute the rate shows half too much. `PinBoardTest` states this
  number, so it is a decision. `KuudraLedger` does the same and docs/combat-fishing.md says so.
- `/sbu tracker reset coin` (a wrong name) also answers "session reset".
- `/sbu tracker reset` does not reach session counts kept outside the tracker: fusions, Rift vermin and sack watches.

## Only live Hypixel can settle

- Change the profile within a minute after a slayer boss: the slayer rewards card shows no time without a quest.
