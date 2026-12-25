# Round 5, riv4: combat, fishing, world, dungeons, platform

Game text that is new on `claude/project-thread-i6xpl2`, checked against Marc's recordings and the reference mods.
The main code of the four feature modules was read whole. `platform/` was read by its strings and its capture code only.

Counts are texts and constants, by topic and approximate for "confirmed": about 90 confirmed, 7 fixed, 1 table relabelled
UNVERIFIED (the altar amounts), 4 rows still unverified, no hidden read found. Tables, compared by program:
51 warps, all changed rows of `area_places.csv` (every round, the Crimson minibosses, the Crystal Hollows), 12 frogs.

## Fixed

| Key or file | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `safari` in `WarpCatalog`, `warps.csv`, `warp_aliases.csv` | It lands in Torrhus Canyon, not on the Safari: the landing was thrown away as "wrong island", so never learned, and the warp was never suggested in the canyon | live recording 2026-12-14 ("Torrhus Canyon - Critter Safari Entrance"), Skysoft items.json (scroll lore) | Island and name; `AreaGuide` still offers it for places on the Safari |
| `drag`, `void`, `smold`, `kuudra` in `WarpCatalog` | Shown as if everybody could use them: the scrolls are EPIC and need MVP+ | item list, scroll lore | Marked epic |
| `restless` | Called "Restless Spirit"; the game says "Restless Cave" | live recording 2026-12-14 | Name, two lists |
| `menu.diana.autopet_combat` | Example was our own words | SBO PetRulesReader.kt ("You enter combat.") | Example, source, OBSERVED |
| `menu.diana.autopet_relic` | No source beside it | SBO PetRulesReader.kt, Skysoft items.json | Source, OBSERVED |
| `Sacrifice.ALTAR` | Centre came from a wiki and lay at the edge: the far corner of the Void Slate was out of reach | SkyHanni DraconicSacrificeTracker.kt | Middle of its area |
| `AltarEstimate` | Amounts and bonus odds read as proven | Only a wiki; SkyHanni's examples agree for Ender pieces (3) and dragon helmets (25) | UNVERIFIED |

## Confirmed

- **Warps:** every id in the recorded Fast Travel and Hub Warps menus and in SkyHanni-REPO Warps.json is known, none twice.
- **Kuudra and Kismet:** SkyHanni CroesusChestTracker.kt, Skyblocker ChestValue.java and CroesusHelper.java, Odin Vesuvius.kt;
  stand names in `kuudra_spots.csv` as in Odin PearlWaypoints.kt.
- **Fire Freeze circles:** sounds, volumes, pitch and the time from the pitch as in SkyHanni FireFreezeFeatures.kt.
- **Hotspot dust:** colour and packet shape as in SkyOcean HotspotAPI.kt. **Wormhole arrows:** SkyHanni WormholeFinder.kt.
- **`trophy_frog_guide.csv`:** all twelve lines say what the item texts say (Skysoft items.json).
- **`diana_armor.csv`:** ids, levels and reforges stand in SBO guide/diana.json.
- **`area_places.csv`:** every new round and the Crystal Hollows rows lie on the node with that tag or name in SkyHanni-REPO.
- **Rabbit the Fish guard:** both texts as in SkyHanni. **Vermin:** silverfish with 8 health and two skins, SkyHanni VerminHighlighter.kt.
- **`/call slayer`:** Skyblocker CallMaddox.java.
- **Not there to check:** party loot share and eggs per island in Fast Travel left this branch (6b956cc5c). The waypoint
  screen adds labels and mineshaft layouts, no new import parser. Ashfang changed only its drawing.
- `ways.csv` has one new line, for our own built Crystal Hollows file; it holds no game text and was not walked.

## Logic faults, for others

- `FreezeSounds`: active Thunder Sparks play the sound of a Fire Freeze charge at the same volume. SkyHanni skips sounds within two
  blocks of a spark; we do not, so thunder on the Crimson Isle may draw a circle nobody cast.
