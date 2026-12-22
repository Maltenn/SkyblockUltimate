# Fifth pass: world, foraging and fishing (2026-12-22)

Reviewed by reading the merged code of the features listed below, with the SkyHanni source for game text and distances. The game was
not started.

## Fixed

| Where | What was wrong | Now |
| --- | --- | --- |
| `RiftBacte` (`world.rift_bacte`) | Every change of sidebar area threw the fight away. Bacte's fight spans "Colosseum" and "Around Colosseum", so stepping or being knocked from one into the other lost the clock, your participation and the tentacle hits. If you had not yet hit or come close again, the kill was not counted; if you had, it had no time and no best time. | The fight goes on while you are in either area. Leaving both, a new server or another profile still resets it. |
| `/sbu waypoint add <name>` (`WaypointStore.place`, `SbuCommands`) | Using a saved name again moves that waypoint, but it also reset the colour, opacity and mark chosen on the waypoints screen to the default. The screen itself points to this command for moving places. | The place moves and keeps its look. New names start with the default as before. |

The first test failed before the fix. The second fix adds a new method, so its test was checked by turning the "keep the look" step
off, which makes it fail. The command line that calls the method is compiled but has no test. That fix is outside the area's own
modules: one small method in `core` and one call in `platform`.

## Checked, nothing to fix

- **Hidden information:** marks on mobs, tentacles, plants and drops are hidden behind walls or come from particles and blocks already sent to the
  player. Your own waypoints, learned spots, the ready Honeyhive marks and (by its setting) Diana burrows show through walls, as documented.
- **Saved data:** Diana loot, history, streaks and crown, Honeyhives, Lottery and Sweep are kept in trackers. A
  damaged entry reads as empty.
- **Diana history:** a year with creatures but no saved loot has a gap in every chart, also the creature chart. Documented and
  tested as intended.
- **Diana burrows:** route, chain and marker lists stay within their fixed sizes.
- **Bacte and Ubik chat patterns:** the same variants as SkyHanni (`BacteApi.kt`, `KillZoneWarning.kt`, `UbikReminder.kt`).
  Sulphur spots use SkyHanni's radius. No pattern was changed.

## Needs a live check or a decision

- **Bacte:** whether the sidebar really switches to "Around Colosseum" when the boss throws you out. The fix is right either way.
- **Floor drops and plants** (decision): `floor_drops_found_session` and `plants_picked_session` start at zero after every warp.
  [foraging.md](../../foraging.md) says "since activation", so this was left. Other session counters there last across islands.
- **Waypoint import and export:** the exported format has no mark (box, outline, beam), and importing over a saved place
  resets its mark. Colour is kept. Small, not changed.
- **Diana loot:** coins read from the purse without a chat line are booked one to two seconds later. A warp in that moment loses
  them. Found by reading, not reproduced, not changed.

## Coverage

- **Read whole:** the Bacte, kill zone, Glowing Mushroom, Ubik, Rift Time, Spade, streak and waypoint features; Diana history, archive,
  crown, creatures, loot and burrows; in foraging all named features; in fishing Creature Routes, Geyser, Nessie, Puddle, Sulphur and
  trophy spots, FishMark and Golden Fish. Of `SpadeTrail` and `GuideLine` only the changes, and of `SweepStats` all but
  the end of its card.
- **Also read, not in the task:** Sun Gecko, Living Metal suit, Blobbercysts, area guide, room players, snake and defense block
  helpers. No bug found.
- **Not read:** changes in the platform's entity capture and world signals beyond the first part, the rest of the Rift changes (dance, metal, Berberis,
  crafting) and most tests.
