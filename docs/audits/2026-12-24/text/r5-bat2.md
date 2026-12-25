# Round 5, batch 2 to 3, second half (`bat2`)

Commits: slayer view (#1411), Sven Tier V, attunement, pups, RNG meter (#1410), Zealots, area minibosses, ground drops
(#1412), Rift time, buttons, pillar (#1396), soul minibosses.

10 patterns new or changed: 7 confirmed, 1 fixed (`mob.name`), 2 without proof (`menu.combat.slayer_rng_nothing`,
`mob.combat.sven_pups`). The older `menu.combat.slayer_rng_none` is proven for the Catacombs meter only. 3 patterns added.
Also checked: 2 carried blocks, 3 particle kinds, 2 fireball types, the 56 buttons, 6 gate times, zone names, island scopes.

| Where | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `mob.name` (`MobReader`) | The Demonlord's demons are named in circled letters, which `\p{L}` does not match. Without that name the mob was only read if another of its tags passed as a name, so a demon showing `CRYSTAL ♨8` could have no box and no dagger advice. Our tests used "Quazii" | SkyHanni `MobFinder.kt` | Circled letters start a name; tests use the real ones |
| `combat.slayer_focus` | Demons, the pups since 0.28 and Packmaster Soul's four wolves counted as strangers' mobs and faded between you and the boss | SkyHanni `MobFinder.kt`, `WolfSlayerFeatures.kt`; pups: recorded boss menu | `mob.combat.demonlord_demon`, `mob.combat.sven_chief`, both pup names stay solid |
| `combat.slayer.rng_empty` | Waited for words no recording or mod shows for slayers, so it might never have spoken | SkyHanni `SlayerRngMeterDisplay.kt` (page without `SELECTED` is empty); page recorded 2026-12-17 | The meter's page with drops to pick, none selected and no drop on its own button is empty |
| `world.rift_time.gate_times` | Mirrorverse 3:30 is the older number | [our guide](../../../game/guides/rift.md) (wiki, not live) | 3:00 |

Confirmed: tier V names and tag form, soul minibosses from tier IV (Skyblocker `SlayerType.java`), 25% per pup (recorded
menu), `Selected Drop`, the five area minibosses (two recorded), end portal frame and ender chest, spawn particles, both
button lines, all 56 places against the file, `BERBERIS_BLOWGUN`, `Temporal Pillar`.

Not provable here: the rows in `unproven.tsv`. Zealot blocks and ground items are not in our recordings; the blocks rest on SkyHanni and Skyblocker.
