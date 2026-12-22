# Fourth pass: damage share, Dungeonbreaker, Sludge, Monoliths, tick timing (2026-12-22)

Scope: the listed classes from PRs 993, 1008 and 1018, read whole with their tests. Every fix has a test that fails
without it. Nothing was checked on the live server.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `dungeons.breaker` "full in" (`RechargeRate`) | The recharge clock restarted at every charge used. Mining until just before the next charge measured a tenth of a second per charge, so "full in" was far too low. Taking the tool out did the same. | Only the time from one rise straight to the next counts. |
| `world.diana_rare` | "2 dug · 1 killed" and both session values started at zero after every warp. | Kept until the game closes, per profile. Turning the feature off clears them. |
| `dungeons.invincibility` | Phoenix protection ended after 3 s. Odin `InvincibilityTimer.kt` has 80 ticks (4 s). | 4 s by default. A changed setting stays. |
| `world.ordered_route`, loop off | A second run kept the first run's clock, so `seconds` in the finished trigger covered both and the break between them. | Reaching the first stop after a finish starts a new clock. |
| `/sbu route back 2` at the end of a route | Went back one stop, whatever the number. | Goes back as far as asked. |

Two existing tests changed. `RechargeRateTest` got an earlier rise, so its first interval is a whole one; its
expected numbers are the same. `BreakerTest` counted the time after a used charge as an interval, which was the
bug. It now has one more rise and expects 34 s for 17 charges at 2 s.

## Checked, nothing to fix

- **Ticks and lag:** `TickClock`, `ServerHeartbeat` and its capture, and the users `TickTimers`, `BloodCamp`,
  `KuudraSplits`, `M7Dragons`, `Relics` and `Terracotta`. Ticks turn into seconds with 20 per second everywhere, a
  count stands still while the server does, and a missed heartbeat or a new connection falls back to an estimate.
  Terracotta's 300 and 240 ticks match Odin.
- **Damage:** `DamageShareBook`, `DamageSplash`, `EntityAttacked`, `DamageLedger`, `DamageNumbers`, and the attack
  and block click hooks in `WorldSignals`. The 1 %, 900 ms and five blocks match SBO.
- **Others:** `Breaker`, `BreakerPatterns`, `BreakerReading`, `SludgeCrowd`, `SludgePlan`, the Monolith classes
  (reward line as in SkyHanni `DarkMonolithFeatures.kt`), `Timers`, `TimerInput`, and `Terracotta` on Galatea.

## Needs a live check or a decision

- **Goldor's 60-tick cycle may be out of step.** We start it a fixed 100 ticks after Storm's death line and ignore
  Goldor's greeting, as the docs say. Odin starts the cycle at the greeting and has 64 ticks for its own "start"
  countdown. Suggestion: restart the cycle at the greeting. Record one F7 fight first.
- **Invincibility runs on real time**, Odin's on server ticks. On a lagging server ours ends early.
- **A learned mask cooldown applies everywhere.** Two saves close together in a dungeon, with Mage reduction, also
  shorten the cooldown shown outside. That could say "ready" too early.
- **Dark Monolith notice:** once per spot and server, as documented. A new egg on a spot already announced there is
  silent.
- **Breaker recharge:** no recording shows whether using a charge restarts the running one. The estimate now holds
  either way.
- **Ordered routes:** returning to a lobby restores the lap clock with the time away included.
