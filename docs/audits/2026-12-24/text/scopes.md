# Signals that are not text: islands, zones, sounds, skins, commands, dates

Checked for everything added or changed since `114ffe088`, all feature modules. "Confirmed" means the
same value was found in a reference mod that reads it live, in our recordings, or (ids) in the 26.4 registry.

| Group | Checked | Confirmed | Faults |
| --- | --- | --- | --- |
| Island scopes (`islands=`, `Scope.islands`) | 256 | 256 include the raw Hypixel mode | 0 |
| Island comparisons in code | 406 | 406 (both spellings, or through `Islands.id`) | 0 |
| Zone names in code | all, by script | all but the ones under "Still unproven" | 1 missing |
| `minecraft:` ids (sounds, particles, blocks, entities) | all, by script | all exist in 26.4 | 0 |
| Sounds and particles with pitch, volume, count or speed | about 40 | all found in a reference, see below | 0 |
| Head skins | all | all found in a reference | 0 |
| Commands sent or completed | the literal ones | all known to a reference | 0 |
| Warp names | 44 places, 73 short commands | all but 3 names | 26 names missing |
| Calendar | year cycles, monthly and daily rolls | Pig cycle, Cult meetings, daily rolls | 0 |

Hidden reads of game text found: 0. Relabelled: 1.

## Fixed

| File | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `features/combat` `WrongPatterns.java`, `SlayerAreas.java` | A wolf quest fought in the Restless Cave on Galatea counted as "wrong area", with a line sending the player to the Hub | SkyHanni `SlayerApi.kt`, `checkTypeForCurrentArea` | The cave is a wolf area; the rest of Galatea still is not |
| `features/world` `warps.csv` | No warp for Torrhus Canyon, Torrhus Springs or Lotus Atoll: `/sbu area` named the island without a way to it, and their landings were never learned. 15 places missed names | SkyHanni-REPO `constants/Warps.json` (MIT, notice beside the file); most also in Skysoft `WarpAliases.kt` | 3 places and the missing names added |
| `features/everyday` `warp_aliases.csv` | 26 short commands such as `/atoll`, `/torrhus` and `/ci` did nothing | same | Added, also in `docs/everyday.md` |
| `features/world` `BurrowParticles.java` | Nothing; the note said "unverified" | SkyHanni `GriffinBurrowParticleFinder.kt`, SBO | Relabelled OBSERVED |

## Still unproven

- Warps `wasteland`, `scarleton` and `dragontail`: in no reference list. An unknown name gets the server's own answer.
- `/warp safari`: SkyHanni-REPO lists the command without a place, so it is left out.
- First day of Harvest Feast, and the Years of the Seal and Witch: no reference mod computes them.
- The zone each Crimson Isle miniboss stands in (`CrimsonBoss.java` says so already).
- Block and entity kinds were checked against the registry, not one by one against a reference.

## For others (not changed)

- `SlayerCleanup` does not run on Galatea, so it hides nothing in the Restless Cave.
- `SecretChime` mutes the chest and lever sounds. SkyHanni also mutes the harp jingle of a chest and
  `block.anvil.break` at pitch 1.698 for levers.
- `Wormholes` does not use the departure sound SkyHanni listens to (`entity.enderman.teleport`, pitch 0.698).
- `SpringCharge` counts every charge sound; Odin counts the one at pitch 0.698 at most twice.
- About 18 features list only the raw Hypixel mode in their scope (for example `rift`). It works live.
