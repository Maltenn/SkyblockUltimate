# Bug hunt: world and fishing (2026-12-22)

Read for real bugs, not style: `features/world` and `features/fishing`. Every fix has a
regression test that fails without it. Nothing here was checked on the live server.

| Where | What was wrong | Now |
| --- | --- | --- |
| `fishing.bait`, `world.diana_rates`, `world.rift_dance` (#898) | The profile-name fallback mixed Alpha and main data. A late Alpha signal kept the main data loaded. | They use the shared Alpha-aware key and reload when the network is known. |
| `world.rift_dance` | The dance opens with Move four times. Each repeat counted as a failed attempt, so the opening was never learned and false fail events fired. Source: Coleweight `data/dance.txt`. | A repeat of the step just shown is not a restart. |
| `fishing.hotspots` | Learned spots stayed loaded from before the profile id arrived, so the next save wrote them over the real profile's spots. | Spots reload when the profile or network changes. |
| `world.mirror_routes` | A run joined near the end could become the room best. | Only a full run sets the best. |
| `fishing.trophy_frogs` | `x2` after a discovery line or item find counted one frog. | It counts both. |
| `world.warp_suggest` | A refusal of a different typed warp locked the suggested one. | Only a refusal of the suggested warp locks it. |
| `fishing.sea_creatures`, `fishing.tracker` | After a profile switch the rare catch count, last rare and last trophy fish still came from the other profile. | The count is read again and both names clear. |

## Checked, nothing to fix

The feature classes and helpers of both modules, including Rift creatures, Living Metal, Berberis,
Timite, Snake, crafting and Kloon, Diana loot, guesses, chains and burrows, races, barn clues,
Hoppity eggs, waypoint style, lava view and fishing mute. They were read in a condensed view without imports, service lookups and most setting
declarations, so a wrong default or range there could be missed. Patterns were read for shape;
only the dance order was compared with a reference mod in this pass.

Frozen Treasure is in `features/everyday`, so it was not audited here.

## Needs a live check or a decision

- Ordered routes: a first lap that starts at the nearest stop, or after a jump, still counts as a
  lap and can become the best. The docs describe the clock this way. Should only full laps set it?
- Mirrorverse bests saved before this fix may come from a partial run. They are not reset.
- `RaceBook` clears the time difference when the route changes right after a finish.
- Diana loot could count burrow coins as scavenger coins when a dig follows a kill within four
  seconds. Needs a recording.
- Some saved labels are parsed without a guard (sea creature fight times, lootshare range, trophy
  sync times, streak seconds). This matters only if the tracker file is edited by hand.
