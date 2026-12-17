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
