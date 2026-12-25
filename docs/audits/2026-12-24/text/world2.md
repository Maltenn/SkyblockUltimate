# Text audit: world, second half (Diana, Rift, collectibles, warps)

45 patterns in the list, all checked, and every file of the share read for game text outside patterns.

| | |
| --- | --- |
| Confirmed as they were | 42 |
| Fixed | 3 patterns, 3 hidden reads (warp names, Odonata skin, Volt skins) |
| Labelled anew | 25 (18 in `DianaGearPatterns` had no label) |
| Still without a reference | 1 (`mob.rift.shy`), and 3 whose whole line is unknown (`chat.diana.myth_fish`, `menu.diana.autopet_burrow`, `menu.diana.autopet_kill`) |

## Fixes

| Where | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `data/world/warps.csv` | The Fast Travel menu writes `/warp golem`, `/warp moonglade`, `/warp torrhus` and `/warp lotus`. None was known, so those warps were never read as unlocked, typed ones were not learned, and `/sbu area` named no warp for Torrhus Canyon, the Safari and the Lotus Atoll | Live recordings of Fast Travel and Hub Warps; SkyHanni-REPO `constants/Warps.json` | Four new rows, the missing spellings, names as the menu writes them |
| `domain` `WarpCatalog.java` (outside the share) | `/warp golem` and `/warp moonglade` were not completed | Same | Two rows |
| `RiftVolt.TEXTURES` | Empty, so nothing warned of a charging Volt until its skin was learned from two strikes | SkyHanni `VoltHighlighter.kt`, SkyHanni-REPO `constants/Skulls.json` | The three skins as default; charge time 12 s, as there |
| `RiftCreatures.ODONATA_TEXTURES` | Empty, so no Odonata was marked until learned | SkyHanni `RiftOdonata.kt`, `Skulls.json` | The skin as default |
| `chat.diana.myth_fish` | Wanted exactly one form; the reference allows any words around the name | SBO `Tracker.kt` | Wider |
| `chat.diana.dye_found` | One rank tag only | SBO `ArchfiendHelmet.kt`, Skyblocker `DyeSpecialEffects.java` | Several tags, an example with `#7` |
| `world.warp.menu_locked` | "Scroll bought from NPC!" was missing. Harmless: "Warp not unlocked!" stands beside it | Live recordings | Added |

Both head skins are data from an MIT project, notice in `data/world/head_skins.LICENSE.txt`. Neither was seen in our recordings.
`/warp safari` stands in SkyHanni-REPO's command list only; the live menu does not show it.

## For others

- The live menu says "Available during Carnival!" for a closed Carnival. `WarpSuggest` reads the warp as unlocked and may suggest it.
  Reading it as locked would stick until the menu is opened during the Carnival, so it needs a third state.
- The Volt warning radius is 8 blocks, SkyHanni draws 7. Left as a margin.
- `ShyPatterns.CUE`: SkyHanni looks at the name of any entity, our capture gives only armour stands with a visible name.
- `SpadeCurveTest.thirtyFitsWithinBudget` measures wall time and fails on a busy machine.
