# Built-in numbers: combat, dungeons and Diana (2026-12-28)

Is every number the player sees, or that decides when we speak, right? Compared with [the guides](../../game/guides/README.md) first, then our
live recordings, then the wikis (MCW is the Minecraft Wiki's SkyBlock pages), then other mods. "Recorded" means that lines or item text of
a recording settle it. Nothing else here was checked live. `MobTypes` belongs to another part.

## Changed

| Where | Before | Now | Source |
| --- | --- | --- | --- |
| Storm's lightning (`dungeons.tick_timers`) | 520 ticks on both floors, then the row went away | M7 counts to 420 ticks, then "any moment" until 520. F7 counts to 520, then "any moment" until 620 | Giga Lightning charges 5 s in Master Mode, 10 s on F7 (guide). Odin's 520 from his greeting names no floor, and there are two readings: it is the F7 time and M7 strikes about 100 ticks sooner, or it is the M7 time (Odin is mostly used there) and F7 strikes about 100 later. NoammAddons reads the game's own title count: the lightning ends 5.4 s after "4" on M7 and 8.1 s after "6" on F7, which fits both. The row stays until the later moment of either reading, so nobody leaves the pillar on our word |
| Boss talk, F1 to F4 and F6 (`dungeons.boss_guide`) and Livid (`dungeons.livid`) | "Bonzo in 10s" | "Bonzo within 10s" | The times are the long talks. Patch 0.27.2 made them shorter for a party that has cleared the floor, by an amount no source gives |
| Ashfang's recall (`combat.ashfang`) | "now" at 46.1 s, gone at 49.1 s | "any moment" from 46.1 to 51.1 s | SkyHanni 46.1 s, guide and MCW 50 s. With 50 the row went away before it happened |
| Bladesoul, before your kills teach his time (`combat.crimson_minibosses`) | 120 s like the other four | 300 s, and the chat lines say "about" for a time not learned | MCW, 2026-12-28: he "spawns around 5 minutes after being defeated", Ashfang after 2 minutes. The reminder came three minutes early |
| Fire Veil duration (`combat.ability_areas`) | 5.5 s | 5 s | Recorded item text, MCW |

## Checked

| Numbers | Ours | Source | Verdict |
| --- | --- | --- | --- |
| Slayer fees, XP per tier, 4% discount, Inferno and Rift fees | 2,000 to 100,000; 5 to 1,500 | Guides | right |
| Voidgloom laser and glyph, Blaze pillars and pits, Revenant explosion, Mania, Packmaster phases | 8 s, 5 s, 7 s, 33%, 5 s in 7 blocks, 26 s, 66% and 33% | Guides, MCW | right |
| Special Zealot, Vanquisher | 1 in 420; 1 in 640, doubled at 640, sure at 750 | Guide, MCW | right |
| Dragon weight, Protector places and health, Broodmother, Magma Boss | 5M; 2.5 min stages; 2 min | Guides, MCW | right |
| Crimson miniboss respawn, Matriarch | 120 s until learned; 10 min after a death, reset at midnight UTC | Guides, MCW | right; Bladesoul was 120 s too, see Changed |
| Arachne: despawn, health, arrival | 10 min; the tag's own maximum; 19, 21 and 37 s, then learned | MCW, SkyHanni; her lines at 0, 6 and 12 s recorded | right; arrival open |
| Kuudra keys: coins, material, reputation | 200k to 3M; 2 to 80; 0 to 12k | Guide | right |
| Kuudra: lair health, Fresh Tools | 240M; 10 s, or the chat line's own number | Odin and Athen; the guide has an undated 300M, MCW says 5 s | open |
| Deployables: Mana Flux, Overflux, Radiant, Black Hole, Titanium Lantern, Totem | 60 s in 18 blocks; 180 s; 5 min in 30 blocks | Recorded | right |
| Gyrokinetic Wand, Soulcry, Weird Tuba, Reaper Enrage | 30 s, 6 s and 10 s; 4 s; 20 s; 6 s and 25 s | Recorded | right |
| Fire Veil radius | 3.5 blocks | SkyHanni 3.5, MCW 5 | open |
| Fire Freeze, Ragnarock | 5 s, then 10 s in 5 blocks; 10 s and 20 s | MCW, Odin | right |
| Savers: Bonzo, Spirit, Phoenix | 360 s less 3.6 per Catacombs level, 30 s, 60 s; 3 s, 3 s, 2 to 4 s | MCW | right |
| Dungeon score, ranks, secrets needed, speed limits | 30, 40, 50, 60, 70, 85, 100% | Guides | right |
| Class milestones, daily bonus, floor requirements | Tables | Guides | right |
| Guardians, Thorn, Terracotta, Livid | 10 and 7 s; 15 s; 15 and 12 s; 17 s | Guides, MCW, Odin | right |
| Spirit Bear, pads, pillar, Goldor, Blood room | 68; 20; 55; 64, then 60; 410 ticks, learned | Odin; NoammAddons has 62 for the pillar | agrees, not recorded |
| Croesus | 60 runs, 72 h, warning at 50 | Guide | right |
| Diana: creatures, weights, drop chances, gear, chains, creature time, Magic Find cap | `diana_rates.csv` and code | Guide | right |
| Diana: loot share distance, Hub warps, arrow colours | 30 blocks; warps within one block; under 117, 112 to 282, 281 to 600 | Guide | right |

## Only the live game can answer

1. Ticks from Storm's greeting to his lightning, on F7 and on M7: one recorded run of each.
2. How long each boss talks since 0.27.2 when everybody has cleared the floor.
3. Ashfang: recall after 46 or 50 seconds, freeze of 3 (SkyHanni) or 5 seconds (MCW)?
4. Fire Veil: a radius of 3.5 or 5 blocks?
5. Bladesoul's exact respawn: the wiki says around 5 minutes; three kills on one server teach it.
6. Arachne: seconds from the first line until she can be hit, for a Calling and for both Crystal cases.
7. Kuudra's lair: 240M or 300M? Fresh Tools: 5 or 10 seconds?
8. The purple pillar on F7: 55 or 62 ticks?

## Not reached

Dojo thresholds, the starting guesses for miniboss places (7 to 11 s), Vengeance (120 ticks), Cocoon hatching (6.4 s, learned), the M7 dragon (100) and
relic (42) ticks, the next run cooldown (30 s), the first Kuudra phase clocks (178 and 102 s), reach of Black Hole, flares and Umberella, Gyro reach,
Healing Melon, the Diana spade's waits (3, 2 and 1 s), and single rows of the secrets, room, Trevor and Bestiary tables.
