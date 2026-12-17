# Performance pack (milestone 6)

SkyBlock-aware limits on what the game draws (roadmap area 14, architecture §18.2). General mods
(Sodium, Entity Culling, ImmediatelyFast) cannot tell a decorative armor stand from a boss name tag;
we can. **Rendering only:** an entity we limit stays in the world and is only not drawn; a
particle we filter is not created. Nothing reaches the server.

**Off by default until measured** (§18.2 rule 5). Marc's rule (2026-12-15): once measured, `light`
becomes the default if it gains at least 10 % FPS and keeps every name tag visible. To measure on Marc's PC: stand in the hub
square, note the FPS with `performance.preset off`, then `light` and `strong`
(`/sbu perf strong`), same spot and view; repeat in the Dungeon Hub and on the
Garden. Record the numbers here. Issue: see the milestone 6 follow-up.

## How it works

- `api.render.RenderLimits`: features hand in `Limits`; when several do, the strictest of each wins.
- `OtherHooks` adds crowd watching, owner exceptions and positional particle filtering. `Stats` reports hook and entity counts, fishing drops, thinned sounds, FPS and hook health.
- `core.render.RenderPlan`: sorts loaded entities into roles (decorative stand, name tag, damage
  number, ground item, other player) and picks the ids not to draw; nearest ones are kept under a cap.
- `platform.render.RenderLimitHook` re-plans four times a second; the mixin on
  `EntityRenderDispatcher.shouldRender` then costs one set lookup per entity. The mixin on
  `ParticleEngine.createParticle` drops filtered particles (the game already handles a `null`
  particle). Both are optional injections: if one fails to apply or throws, everything is drawn
  again and `/sbu status` says so.
- [Fishing clutter](combat-fishing.md) adds bobber and chum limits, positional particles and an optional `SoundManager.play` hook for distant repeats. Missing sound hooks leave playback alone. Errors disable filtering and appear in `/sbu status`.
- Only on SkyBlock. NPCs (version-2 UUIDs) are never treated as other players.

| Role | How it is recognised |
| --- | --- |
| Decorative stand | invisible armor stand, no visible name, wears nothing |
| Name tag | invisible armor stand with a visible name |
| Damage number | a name tag that is only digits and symbols (`✧12,345✧`) |
| Ground item | an item entity |
| Other player | a player with a version-4 UUID who is not you |

The cap still decides which numbers are drawn, and `combat.damage` changes only the text of those drawn because a capped stand never reaches the rewriter.

## Settings (`performance.*`)

Pick a preset in game with `/sbu perf off|light|strong|custom`.

| Setting | Default | Meaning |
| --- | --- | --- |
| `preset` | `off` | `off`, `light`, `strong`, or `custom` (the settings below) |
| `decorative_stands` | true | hide decorative stands |
| `name_tag_distance` | 0 | hide name tags farther than this (0 = no limit) |
| `max_name_tags` | 0 | at most this many name tags, nearest first |
| `keep_names` | | comma list; a name tag containing one is always drawn |
| `max_damage_numbers` | 30 | cap on floating damage numbers |
| `max_items` | 0 | cap on ground items |
| `hide_players` | `off` | `off`, `busy` (hub, Dungeon Hub, Crimson Isle, Dwarven Mines), `everywhere` |
| `hidden_particles` | | comma list of particle ids (`crit`, `minecraft:flame`) |
| `particle_percent` | 100 | share of the other particles drawn |

`light`: decorative stands, 30 damage numbers, 150 items. `strong`: plus name tags within 48
blocks and at most 80, 15 damage numbers, 60 items, other players hidden and 50 % particles on
busy islands (75 % elsewhere). Every preset keeps name tags containing `✯`, `[Lv`, `Slayer` or
`Spawned by`, so mobs and slayer bosses stay visible.

## Next

Measure (above); particle rules per island from the data repository; pets of hidden players;
our own overlays' level of detail; shareable presets as packs.

## Fishing crowds (#354, `performance.fishing`)

Off by default. Enable it anywhere on SkyBlock. The **Fishing focus** card is also hidden by
default and can be pinned in `/sbu hud`. It shows the reason, hidden and nearby hooks, fishing
particles dropped per second, sounds thinned and the last FPS comparison.

Every ten ticks, `when=auto` checks for at least `crowd_fishing` other hooks while your hook
is out (default 1), or `crowd` otherwise (default 4). Both settings accept 1–40. Kept and
unknown owners count within 24 blocks. `fishing` requires your hook and uses the fishing
threshold. `always` ignores counts. A condition must hold for one second to start. The filter
stays on for `linger_seconds` after it stops holding (20 by default, 0–120).

- `bobbers` hides other hooks and their lines together. Put friends in `keep_players` as
  comma-separated names (empty by default, case ignored). Unknown owners cannot match.
  `chum` hides other players’ bucket stands and labels. Both switches start on. Your own hook,
  line, bite marker and chum are left alone by this feature.
- `hook_particle_radius` defaults to 2 blocks (0–6, zero disables). For each listed particle,
  compare the nearest hidden hook among the 64 closest to you with your hook, or your position
  between casts. Drop it only within the radius and strictly closer to the hidden hook.
  This catches a neighbour’s splash even inside your usual protected radius. A kept hook
  cannot cause drops, though overlapping effects can still be misattributed.
- `particle_ids` defaults to `minecraft:fishing,minecraft:splash,minecraft:bubble,minecraft:bubble_pop`.
  Bare ids use the Minecraft namespace. Lava effects need confirmation.
- Shared limits use the strictest settings, with owner exceptions combined. Counts include
  [Fishing clutter](combat-fishing.md) and the presets. Sounds use Fishing clutter’s distance
  rule alone. Nothing leaves the world or goes to the server. Check `/sbu status` for missing
  hooks, hidden hooks and cumulative drops. Errors disable filtering and restore drawing.

### Values and rules

All names below start with `performance.fishing_`.

- `active` is the current filtering switch. `reason` is `off`, `fishing`, `crowded`, `always`
  or `measuring`. `available` reports whether all three platform hooks are healthy.
- `hooks_near` counts nearby other hooks and `hooks_hidden` counts all hidden hooks.
  `particles_per_second` uses five seconds of counter changes. `sounds_thinned` counts
  suppressed plays since activation. `fps_on`, `fps_off` and signed percent `fps_gain`
  appear only after a completed trial.
- `on` supplies `reason` and `hooks`. `off` supplies active `seconds` and `hidden_peak`.
  Only the normal decision fires these. Trial switches are silent. `measured` fires once
  with `fps_on`, `fps_off`, `gain` and `hooks`.

Turn on `measure` (default off) in a steady crowd. At or above `crowd` it alternates 30 seconds
on with 30 seconds off. It skips the first three seconds of each phase and rejects samples whose hook count
differs by more than 30% from the median accepted count. Falling below the threshold restarts the trial.
After at least 60 sampled seconds each way, it reports the percentage change from off to on
and turns measurement off. Keep your view steady. Other features’ limits remain in force,
so this field measurement can include their effects and differs from the replay benchmark.

Outside #354 are held rod items and other equipment (`perf-armor`), automatic party detection
(which needs a party-members value), per-hook sounds, sea creature transparency, flay and
totem effects, and particle rules from the data repository.

### Not verified yet

Use `/sbu record` at a crowded Hub or Backwater Bayou pond and Crimson Isle lava with 10+
players. Enable `performance.fishing` and `measure`, fish for three minutes at each spot,
then repeat standing in the crowd without casting. Re-enable measurement for each run.
Take screenshots with filtering on and off. Check how often `getPlayerOwner()` is unknown,
which wake, splash and bubble ids appear in water and lava, whether effects land within
two blocks of their hook, and whether a named party member beside you keeps their hook.
Record FPS on, off and gain beside the preset results here. No live numbers yet.

## Distance limits (`performance.distance`)

Off by default (#441, SAFE). FPS **not measured**. This changes drawing only. Nothing leaves
the world, nothing goes to the server and nothing hidden is revealed. Boss bars are separate.
Each category has its own range. Adding decorations cannot push a player or mob out of a
shared nearest-N list or cause flicker as that list reshuffles.

### Island rules and exceptions

By default only the Hub, Dungeon Hub, Crimson Isle and Dwarven Mines use these limits.
With `where=everywhere`, other known islands also use them, with these protections.

- In Dungeons and Kuudra, all players and mobs stay in range for party members, bosses
  and starred enemies. Dungeon puzzle frames also stay in range. Stands and drops use
  their normal limits, as do frames in Kuudra.
- On the Garden, all mobs stay in range so distant pests remain visible.
- Off SkyBlock or on an unknown island, no distance rules apply.

The feature skips you, NPCs, fishing hooks, withers and ender dragons. It keeps everything
within eight blocks, including pets and summons following close by. Summons have no known
tag format. Within the **48-block mob read**, recognized bosses, your own spawns, any mob
with a recorded owner, starred mobs and matching mob names keep their entity IDs. Beyond
that read these exceptions cannot protect a body. Floating names have a separate range.

Presets and fishing filters still apply. The strictest limit wins and keep lists combine.
For example, a named friend can still be hidden by the strong preset’s player switch.
Check `/sbu status` for hook health. A render failure restores drawing.

### Settings

All keys start with `performance.distance.`. Changes apply immediately to the plan.

| Setting | Default | Meaning |
| --- | --- | --- |
| `where` | `busy` | `busy` or `everywhere` |
| `players` | 32 | Other real players |
| `mobs` | 40 | Mob bodies |
| `stands` | 32 | Visible armour stands and stands wearing equipment, including heads |
| `frames` | 24 | Regular and glowing item frames |
| `items` | 16 | Dropped items |
| `name_tags` | 0 | Floating tags. When enabled, always keep tags containing ✯, ☠ or “spawned by” |
| `keep_players` | empty | Exact player names, useful for party members |
| `keep_mobs` | empty | Parts of mob names |
| `keep_names` | empty | Extra parts of floating tags to keep when `name_tags` is enabled |

Distances are in blocks from you. Zero disables a limit, 1–7 count as 8, and the maximum
is 256 (128 for mobs). Lists use commas and ignore case, surrounding spaces and blank entries.

### Values

- `performance.distance_active` (Boolean) reports whether this island has any distance limit from this feature.
- `performance.distance_kept` (Long) counts exception IDs in its last plan.
- `performance.distance_available` (Boolean) reports render hook availability.

The hidden count combines every filter, so there is no distance-only count or FPS value.
The feature checks the island every 20 ticks, requests mob reads only when needed and updates
its handle only when limits or exceptions change. With category limits active, the platform
includes eligible living bodies and frames in its five-tick plan. Drawing still checks the
cached ID set. Turning the feature off removes its workload.

### Not verified yet

Use `/sbu record` in the Hub square, Dungeon Hub and a Crimson Isle town. At each spot keep
the same view, take a screenshot each way and compare FPS with the feature on and off.
Check that distant players, equipped stands, frames and drops disappear while nearby ones
stay. Count frames and equipped stands. Check for NPCs with version-4 UUIDs. Confirm a
slayer boss and its tag stay visible. Look for floating names left behind when bodies
disappear and try matching `name_tags` to `mobs`. Add FPS results here only after measuring.

Outside this run are an FPS measurement or built-in A/B trial, automatic party detection
outside Dungeons and Kuudra (needs a party-members value), pairing tags with hidden bodies
in the render plan, mob exceptions beyond 48 blocks, island profiles from the data repository,
dead entities (`perf-dead`), armour layers (`perf-armor`), stale entities (`perf-ghost`),
distance changes to the existing presets and a HUD card.
