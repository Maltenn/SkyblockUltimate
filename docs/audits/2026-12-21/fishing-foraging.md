# Pattern re-audit: fishing and foraging (2026-12-21)

Second pass under rule 14, `features/fishing` and `features/foraging` (main and test). Every
`OBSERVED` claim was reopened in the named reference file; data tables (sea creature catch lines,
trophy fish, common catches) were diffed against Feesh `SeaCreatures.kt`, Skyblocker
`SeaCreature.java` and the SkyHanni-REPO sea creature list (as copied in Skysoft
`sea_creature_catches.json`). Marc's live recordings of 2026-12-14 and 2026-12-17 were used as
ground truth where they hold our text (Sweep Details, sack rows, tab Event, Volcano and Trophy Fish).

## Counts

| | fishing | foraging | total |
| --- | --- | --- | --- |
| Hand-written patterns checked | 43 (+1 new) | 67 (+1 new) | 112 |
| Generated patterns checked (species, rare alerts, common-catch groups) | 125 | 0 | 125 |
| OBSERVED confirmed as they were | 28 | 55 | 83 |
| Fixed (regex or examples changed) | 12 | 5 | 17 |
| Relabelled (comment explains the missing reference) | 6 | 11 | 17 |
| UNVERIFIED -> OBSERVED | 5 | 1 | 6 |
| Still UNVERIFIED | 10 keys (+ leftover catch lines) | 11 | 21 |
| Hidden game-text reads found / moved or fixed | 18 / 8 | 8 / 2 | 26 / 10 |

## Fixes

| key | what was wrong | reference | what changed |
| --- | --- | --- | --- |
| `chat.fishing.trophy_fish` | "Mana Ray BRONZE x2!" (double catch) did not match; only the U+E02A icon allowed | Feesh TrophyCatchPublisher.kt | Any one icon, optional ` x<count>`; count used by tracker, collection and share |
| `chat.fishing.trophy_frog` | Synthetic examples, no ` x2`, private-use icon only | Feesh TrophyCatchPublisher.kt | OBSERVED, count group, Feesh examples; double catch counts twice |
| `chat.fishing.trophy_discovery` | Only Diamond referenced | Feesh TrophyCatchPublisher.kt | OBSERVED, Bronze examples |
| `menu.fishing.trophy_frogs` | No reference | Feesh InventoryItemPickupPublisher.kt | OBSERVED |
| `chat.fishing.treasure` | Leading glyph had to be private-use, so the real "⛃ GOOD CATCH!" (U+26C3) never matched; x-suffix took no commas | Feesh ShardsCaughtPublisher.kt, TreasureCatchPublisher.kt | Glyph `(?:\S )?`, comma suffix, 7 Feesh examples |
| `chat.fishing.species.night_squid`, `.titanoboa` | Live wording missing ("Pitch darkness reveals…", "Its body…") | Feesh SeaCreatures.kt, SkyHanni-REPO | Observed lines added, old kept |
| `chat.fishing.species.hub_guardian`, `.outpost_protector`, `.manta_ray` | Species missing: never counted or alerted | Feesh SeaCreatures.kt, SkyHanni-REPO | New rows in `sea_creatures.csv` |
| `chat.fishing.loot_share` | Bare-header example missing | Feesh HideLootshareMessages.kt | Example added; shard shares still rejected |
| Carmine Dye area drop | Dyes never come as "RARE DROP!": dead live | Feesh RareDropsPublisher.kt, Skyblocker DyeSpecialEffects.java | Counted from the gained `DYE_` item |
| `item.fishing.carnival_rod` | Full match on the bare name; a prefixed name broke the skip | Feesh ItemUtils.kt | `(?:.+ )?Carnival (?:Fishing )?Rod` |
| `sidebar.fishing.festival` + new `tab.fishing.event_ends` | Read only from the sidebar; live it is the tab Event widget ("Event: Fishing Festival" with " Starts In: 4h" when upcoming). Shark Bait warned "outside festival" always | SkyHanni ScoreboardPattern.kt (eventtime), ScoreboardEventActiveTablist.kt; live recording | Festival is on when the sidebar line exists or the tab Event widget names it with an "Ends In" line; test with the live widget |
| `tab.fishing.volcano` (Volcano feature) | Read only a widget named "Volcano"; live it is an indented line of the Area widget, so the feature was dead | SkyHanni TabWidget.kt VOLCANO (matches any line); live recording | Reads the widget header or any tab line; test with the live Area layout |
| bait names / ids | MINNOW/DARK/LIGHT_BAIT show live as Basic/Epic/Legendary Bait; Obfuscated baits unmapped | Feesh BaitUtils.kt | `RENAMED` map and `BaitReadings.id` |
| `thunder_charge` custom data | Labelled no reference, no percent | Feesh ThunderBottleProgress.kt | OBSERVED; full charge 50k / 500k / 5M gives max and percent |
| FishingBait island fallback | Compared modes to `"park"` (never a mode) | api `Islands` | Through `Islands.id`: `hub`, `the_park`, `jerrys_workshop` |
| `fishing.trophy_frogs` scope | Galatea and Torrhus only | Feesh TrophyCatchPublisher.kt | `lotus_atoll` added |
| `menu.hunting_box.rarity` | Live line "RARE WATER SHARD (ID R4)" not matched | Skyblocker AttributesDebug.java | Optional family word and `(ID X)`; OBSERVED |
| new `tab.foraging.beacon_widget` | Literal "Moonglade Beacon" | SkyHanni TabWidget.kt MOONGLADE_BEACON | `\w+ Beacon` |
| `menu.foraging.beacon_pause` | Paused read from a guessed `lime_dye` | SkyHanni ForagingBeaconSolver.kt | Terracotta pause control, red = paused |
| `foraging.beacon` scope | Galatea only | SkyHanni ForagingBeacon* (FORAGING_CUSTOM_TREES) | Adds Torrhus ids |
| `chat.foraging.sweep_details`, `foraging.wood.name` | No live examples | Live recording 2026-12-14 | "Sweep Details: 652.1\uE023 Sweep", "Oak Log", "Enchanted Oak Log" added |

Private-use glyphs: every fishing/foraging pattern with an icon was checked against Skyblocker
SkyBlockIcons.java. Sweep (U+E023) and Magic Find (U+E01A, `\p{Co}`) were already accepted and now
have live examples; catch lines accept any leading icon. Rod part icons (U+0DAE, U+AA03, U+0FC9)
are what Feesh (MC 26.3) still reads, so they were left as they are. No fishing or foraging feature
reads the sidebar area line (U+E067).

## Still UNVERIFIED (need a playtest step)

| key | feature | in-game step |
| --- | --- | --- |
| `chat.fishing.double_hook_alt` | species, compact catch | Get a Double Hook; record the line |
| leftover catch lines in `sea_creatures.csv` (second lines for Night Squid, Frozen Steve, Frosty, Werewolf, Trash Gobbler, Banshee; both Sea Emperor lines) | species, alerts | Record catches in the Winter, Spooky, Bayou and Hub pools |
| `chat.fishing.creature_cap` | Barn timer | Fish at the Barn up to the cap; record the line |
| `tab.fishing.volcano_erupting` | Volcano | Read the Volcano line during an eruption |
| `chat.fishing.lootshare_call` | Loot share range | Party chat "LS" from a ranked player |
| `menu.fishing.trophy_rank`, `menu.fishing.trophy_rank_caught`, `menu.fishing.fillet` | Trophy collection | Open Odger's menus; record rank items, "Caught x/y" and the fillet button |
| `item.fishing.selected_bait` | Bait tracker | Hold a rod with bait; record lore lines about bait |
| `sidebar.fishing.festival` | Shark Bait warning | During a festival, record sidebar and the tab Event widget |
| `lore.fishing.bottle_charge` | Charge Bottle | Hover a part-charged Thunder Bottle; record lore |
| `menu.foraging.hotf_filler`, `_spent`, `_tier`, `_disabled`, `_cost`, `_price` | Heart of the Forest | `/hotf`: record button names, Heart lore, a disabled perk, a perk's Cost lines |
| `item.foraging.hunting_toolkit` | Lasso | Hold the Hunting Toolkit; record its name |
| `foraging.wood.name` (Fig, Mangrove) | Wood rate | Cut Fig and Mangrove with sacks; record the sack hover rows |
| `menu.hunting_box.maxed`, `menu.hunting_box.code` | Hunting Box | Open it on a maxed shard; record the lore |
| `menu.foraging.beacon_pause` | Beacon tuner | Toggle pause; record the item at the pause slot in both states |

## Live risks unit tests can't catch

- Sea creature rarities differ between Feesh and Skyblocker (Water Hydra, Grim Reaper, Thunder, Nurse Shark, Frosty, Scarecrow); display only.
- Shard loot shares ("LOOT SHARE! You received an Alligator Shard…") are not used as a range proof.
- Dye count uses `ItemGained`, so a dye bought or moved in while in a fishing area also counts.
- Volcano now scans every tab line: a player-made widget line "Volcano: …" elsewhere would be read too (harmless).
- Festival check needs the tab Event widget enabled; without it and without a sidebar line the Shark Bait warning still fires.
- Thunder bottle "fully charged" chat (Feesh) is not read; the alert waits for the next inventory snapshot.
- Golemforge is not excluded from the ready check (Feesh excludes it; mode string unconfirmed).
- `lotus_atoll` mode string comes from Skyblocker's list, not our recordings.
- HotF "250 Gifts" perk is not in SkyHanni HotfData; if it does not exist, the whispers totals show "?". SkyHanni max levels for Strength Boost, Foraging Fortune and Efficient Forager differ from ours.
- Hunting Box count drifts until the next box read when shards are syphoned from chat.
- Sweep reading comes only from the "Stats" tab widget; Skyblocker searches all lines.
- Common-catch group keys (`chat.fishing.common_catch_N`) shift when rows are added; a data-repo override keyed by group number would move.

## Branch

`claude/audit2-fishing-foraging`. Test: `./gradlew :features:fishing:test :features:foraging:test -PskipPlatform --no-daemon` passes.
