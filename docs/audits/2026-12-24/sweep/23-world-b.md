# Sweep 23-world-b: features/world, classes I to R

Not checked on live Hypixel.

## Fixed

| Fault | Fix | Test (failed before) |
| --- | --- | --- |
| Medium. Deep Caverns descent set to `always` (`Races`): after a warp the guide showed, then vanished when the profile id arrived a few seconds later. It stayed away until the player left the first layer and came back. | An id that arrives after a warp keeps the run and loads that profile's best time. A real profile change still ends it. | `RacesTest.alwaysStaysWhenTheProfileArrivesAfterTheArea` |
| Medium. Ordered route (`RouteWalker`): skipping the last or the first stop of a loop lost the lap, and the next lap time covered two rounds. | A skip over the start counts as a lap when more than two thirds of the stops were reached. Turning back early is still no lap. | `RouteWalkerTest.aStopSkippedAtTheWrapStillEndsTheLap`; `turningBackToTheStartIsNoLap` guards the other side and passed before too |
| Low. Ordered route (`OrderedRoute`): adding or removing a stop behind you moved the target one stop, so the guide skipped one or sent you back. | The target and the last stop follow their numbers, not their places in the list. | `OrderedRouteTest.aStopPutInOrTakenOutBehindYouLeavesTheTarget` |

## Read without a fault

- **Whole:** the other races and route classes, Mirrorverse, relics and `collect/Lead`, Motes (tried with a real warp: the
  summary comes once), Rift Time, Ubik, Crux, Volt, Shy, Vermin, McGrubber, Kloon, Effigies, Bacte, Gecko, Agaricus, Berberis,
  Metal, Snake, Suit, Timite, Creatures, Blobbercysts, Orbs, Dance Room, Punchcard, Rift Guide, the Diana helpers (`RareBook`,
  `LootWindow`, `LandingBook`, `MythTag`), pads, `RelayPuzzle`, `IncomingShares`, `LookText`, `RoomPlayers`.
- **Only as far as these classes use them:** `DescentWay`, `SnakeWatch`, `TimiteClock`, `ShyWatch`, `CruxBook`, `VoltWatch`, `BerberisFields` and other
  helpers whose names lie outside I to R.

## Seen, not changed

- **McGrubber:** a count read in the Consumable Items menu wins over the chat line for good, so a burger eaten later shows only after the
  menu is opened again. The doc and a test say so on purpose. Decision: should a higher chat count win?
- **Ordered route:** the first lap may start in the middle of the route and can become the best lap. Known since 2026-12-22, still a decision.
- **Ordered route:** a route chosen by name shows "No route here" on every other island. Documented.

## Only live Hypixel can settle

- **Descent:** set `descent` to `always`, warp to the Deep Caverns from another island. The guide should show and stay.
- **McGrubber:** eat a burger after opening Consumable Items. Does "You have N Grubber Stacks" still appear?
