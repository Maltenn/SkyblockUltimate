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
- `RaceBook` cleared the time difference at every finish. Fixed: the card keeps it, against the old best.
- Diana loot could count burrow coins as scavenger coins when a dig follows a kill within four
  seconds. Needs a recording.
- Some saved labels were parsed without a guard. Fixed for sea creature fights, lootshare range, trophy fish
  and frog sync times, bait sack, Diana streaks, Magic Find and Crown (`api.track.SavedNumbers`). The same is
  left in `ProtectorBook` and `DragonBook` (combat), and in the Nucleus and Fossil bests (mining).
  The combat and mining bests (Protector, Dragon, Nucleus, Fossil) were guarded the same way afterwards.

## Second pass: warps

Every island change opens a new connection. All values go empty and every feature starts again with
fresh fields. State now kept is per profile unless noted, and ends when the feature is turned off.

| Where | What went wrong at a warp | Now |
| --- | --- | --- |
| `world.diana_burrows` | Chain progress was lost. | Kept until the profile changes. |
| `world.ordered_route` | Stop, lap and times were never restored on returning to a lobby, though the docs promise it. | Restored. |
| `world.chat_coords` | Markers from chat vanished. | They stay until they run out. |
| `world.rift_vermin` | Session count, rate and bin were lost. | Kept. |
| `world.races` | Session attempts restarted. | Kept. |
| `world.warp_suggest` | A typed warp to another island was never learned, because the landing came after the restart. | Learned. |
| `world.rift_creatures` | Learned skins were wiped, though the docs keep them for the game session. | Kept. |
| `fishing.bait` | The low bait title came again after each warp. Bag and sack counts and the pace were lost. | Warns once. Readings kept. |
| `fishing.golden_fish` | "Keep on server" never worked. "Not on the Crimson Isle" showed when changing lobby on the Crimson Isle. Session catches and waits were lost. | All three fixed. A surfaced fish is left behind. |
| `fishing.bite` | Session bites, misses and averages restarted. | Kept. |
| `fishing.treasure` | Streak and last catch were lost. The dry rule fired again when the count stood exactly at the limit. | Kept. It fires only on the reel that reaches the limit. |
| `fishing.tracker` | "Last rare" and the last trophy fish left the card. | Kept. |
| `fishing.thunder_sparks` | Totals restarted between Crimson Isle lobbies, against the docs. | Kept until you reach another island. |
| `fishing.share_key` | `!catch` said "No recent catch" after a warp, and the wait between shares was skipped. | Works for its full minutes. |
| `fishing.charge_bottle` | The "full" reminder ignored its minutes. | It waits. |

Belongs to one lobby or visit, so it goes on purpose: volcano, hotspots, totems, Barn timer,
lootshare tracks, rare creature marks, ready check, Rift puzzles and timers, barn clues, guide line.

### Needs a live check or a decision

- Golden Fish: does the server keep the clock when you change lobby? The option stays off until known.
- `fishing.lootshare`: the farthest share of the session restarts at a warp. The profile best is kept.
- `world.coord_share`: its card goes at a warp by design, while the chat marker now stays.
- `world.diana_times`: the values of the last fight clear at a warp.
