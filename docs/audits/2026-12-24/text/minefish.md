# Game text: mining and fishing

All text patterns added or changed in `features/mining` and `features/fishing` since 2026-12-21, the
hidden reads in their files, and the shared patterns their new features use.

| | |
| --- | --- |
| Patterns checked | 31 (whole list) |
| Confirmed by a recording or a reference mod | 21 |
| Fixed | 3 (one real fault, two defensive), 1 pattern added |
| Relabelled | 11 |
| No proof in what we have | 10: four Puddle Jumper lines, five Goblin Raid sidebar lines, the shard hotspot line |
| Hidden reads that needed a pattern | 1 (the total XP line below) |

Fixed or relabelled patterns are also counted as confirmed where a source reads them.

## Fixes

| Where | What was wrong | Proof | Change |
| --- | --- | --- | --- |
| `WeightReaders`, new `menu.mining.weight_skill_reached` | A maxed skill shows `Max Skill level reached!` and under it the whole XP alone. We threw the XP away, so Your Skills gave a maxed miner no XP and the Mining weight stayed without it until an action bar line with a `/0` total | Our recording of Your Skills (`menu_items`, Alchemy, Enchanting, Foraging, Runecrafting; Mining itself was not maxed there); SkyHanni `SkillApi.kt` `onUpdateMax` | The line after it is read as the whole XP |
| `sidebar.mining.cold` | Needed the snowflake after the number. The chat already uses a glyph for it (`chat.mining.campfire`), and the sidebar loses glyphs. Defensive: no recording of Cold in the sidebar | SkyHanni `MiningApi.kt`, Skyblocker `GlaciteColdOverlay.java` read `Cold: -N❄` | A negative number counts without the snowflake |
| `chat.mining.monolith` | Knew the old powder symbol only; with a glyph the reward fell into "unknown reward". Defensive | SkyHanni `DarkMonolithFeatures.kt`; glyphs replaced the other stat symbols | Any one symbol before Mithril Powder |

## Labels

- To VERIFIED: the six `menu.mining.weight_*` patterns, `fishing.hotspot.tag`, `fishing.hotspot.bonus`
  (Double Hook and Treasure Chance; the other stats stay OBSERVED).
- To OBSERVED: `tab.mining.ability` (Skysoft `MiningAbilityCooldownDisplay.kt`, Skyblocker
  `PickobulusHelper.java`), `chat.mining.monolith` (its Rock the Fish branch stays UNVERIFIED) and
  `area.fishing.blazing_volcano` (had no label).
- Puddle Jumper: Feesh names both tags in a comment but reads neither, so they stay UNVERIFIED.

## Channels and islands

Confirmed: Heart of the Mountain perks, gem names, corpses, wormholes (chat line and particles),
hotspot islands, ring and radar particles, geysers, Hollows NPCs, Divan chests and sounds, Pickobulus
(its header is in our recording), Fossil Excavator and Muncher riddles, rod types and collection ids. Except
Copper, Timite and Metal Heart: not discovered in the recording, so their collection ids are unproven.
No feature of the area reads from the wrong channel or runs on the wrong island.

## For others

- The Goblin Raid sidebar patterns cite SkyHanni `ScoreboardPattern.kt`. That file is not in the present
  checkout of SkyHanni and no other reference has the lines. The 2026-12-21 audit saw them there, so the
  label stays, but they could not be checked again. 33 Java files in all modules cite that file.
