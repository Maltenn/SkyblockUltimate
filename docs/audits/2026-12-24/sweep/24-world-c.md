# Sweep 24-world-c: features/world, classes S to Z

| Fault | Fix | Test |
| --- | --- | --- |
| Low. Vermin (`RiftVermin`, `VerminBook`): with a goal set, "Vermin goal reached" came again after the feature was switched off and on, and when the vacuum was read before the profile id had arrived (also on a profile that reached the goal long ago) | The goal state is worked out at every start, and the first vacuum read after a start only says where the counts stand | `RiftVerminTest.aReachedGoalIsAnnouncedOnce`, `aVacuumReadBeforeTheProfileIdIsNoReachedGoal`. Both failed on the old code. `theKillThatReachesTheGoalStillSpeaks` guards the real alert |

## Found, not fixed

- **Warp locks are shared by all profiles** (`WarpSuggest.learned`, also read by Diana burrows and the area guide). Opening Fast Travel on a
  second profile marks its locked warps as locked for the first one too, until that menu is opened there or the warp is used. Read in the code,
  not reproduced. The menu's lock text has no reference (`world.warp.menu_locked`). Needs places kept for all and locks kept per profile.
- **Your own island's waypoints also show on someone else's island** (`WaypointMarkers`): a visit has the same live mode. Not changed, because hiding them would
  also hide a waypoint added during the visit, and the guest title (`sidebar.guest_title`) is not verified.

## Read without a fault

Spade guess, curve, trail, advice, music list, reminder; streaks; share book, token and fill; trip watch and travel times; warp input, list and
planner; rare mob timers and records; Tia's relays; Volt; Bacte tentacles; Timite clock, ores and card; Living Metal Snake and suit; Ubik patterns;
Enigma Soul book and catalogue; Fairy Soul book, route, hunt and matcher; teleport pads; walked ground; waypoint look and its command;
Shy; Sphinx; Treasure Hunter hints. Their callers `RiftTimite`, `RiftShy`, `DianaTimes`, `DianaSphinx`, `EnigmaSouls` were read for how they use these.

## Only live Hypixel can settle

- Warp locks: open Fast Travel on two profiles, one with a scroll the other lacks, and note the lore of the locked warp.
- Waypoints: add one at home, visit another island, and note the sidebar title and whether the mark shows there.
