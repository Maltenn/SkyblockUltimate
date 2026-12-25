# Game text audit, round 5: chests, next floor, Kuudra and M7 dragons

Scope: the part of PR #1433 about Croesus, chest profit, runs that expire, the next floor, bonus clears, Malik, gear, Catacombs level,
Kuudra, M7 dragons, relics, Necron, Dungeonbreaker and roles.

**What the recordings hold:** one whole Dungeoneering page (2026-12-14). Croesus, Catacombs Gate and Party Finder are there as titles only, without
items. No Kuudra, no dungeon run, no Malik. So the Croesus rows below rest on reference mods, not on a page.

## Fixes

| Key or file | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.dungeon.mastery_progress` (new), `NextFloor`, `CataBook` | We said the Dungeoneering menu has no XP and dropped ours when it showed another level. The only other source for XP is a tab line nobody has shown for the Catacombs, so "~9 F5 clears" might never have appeared. | recorded page: `Progress to Mastery 25: 37.3%` | The percent is read. Our own finer count stays while it rounds to the same. |
| `menu.dungeon.own_level` | At level 0 the icons carry no number, so a new player's level stayed unknown. | Skyblocker CatacombsLevelAdder.java | No number is level 0. |
| `chat.dungeon.ultimate_ready`, `ClassHint` | Only `Rapid Fire` counted. The menu calls the Archer's ultimate `Machine Gun Bow`. | recorded page; SkyHanni DungeonChatFilter.kt has Rapid Fire in chat | Both names count. The new one is a guess in chat. |
| `tab.dungeon.catacombs_level` | Labelled OBSERVED. SkyHanni reads the line with any skill, Skyblocker's sample says `Foraging 23: 11.4%`. | TabWidget.kt, DungeonsTabPlaceholder.java | UNVERIFIED, reason in the comment and in dungeons.md. |

## Confirmed

| Text | Proof |
| --- | --- |
| Class and Catacombs levels, XP per level 12, 18, 20, 22 and 24 in `FloorLadder` | recorded page (3.8k, 27.6k, 52.5k, 97k, 180k) |
| `Catacombs Gate`, `Croesus` titles | recorded |
| Croesus states, floor, tier, struck `Kismet Feather`, `Reroll Chest`, `You already rerolled a chest!`, 60 runs, 3 days, none for the Entrance | SkyHanni CroesusChestTracker.kt, Odin Croesus.kt |
| Kuudra: supplies, Ballista, pods, real lair, `KUUDRA DOWN!`, Paid and Free Chest | Odin SplitsManager.kt, Skyblocker Kuudra.java, SkyHanni KuudraApi.kt |
| Dragons: spawn and statue places, flames, 100 ticks, packed ice within 8 blocks | Odin WitherDragonsEnum.kt, DragonCheck.kt |
| Spring Boots pitches and heights | Odin SpringBoots.kt |
| Four Dungeonbreaker chat lines | Skyblocker DungeonBreakerFilter.java and its test |
| `XP` line shape, `Complete previous floor first!`, ids `reflection`, `thorns` | Odin ExtraStats.kt, SkyHanni DungeonFinderFeatures.kt, SkyHanni-REPO Enchants.json |

## Named source not at hand

NoammAddons, OdinLegacy and Devonian are not among our local reference mods and could not be fetched, so these labels stand on the
author's word: the Wither King's three lines, the relic line and places, Storm's crush lines, Necron's drop line, `Convert to Dungeon Item`,
Blue's box from y 16 (Odin: 13), flames at y 27. `catacombs_requirements` comes from Hypixel's item list, which was not reachable either.

Roles: the player sees advice from guides and names of rooms from the map, no game text. Its source table and `BossJobs` agree.
The row for `chat.dungeon.kuudra_stunned` in the joined unproven list is out of date: the pods line now covers it.

No logic faults to pass on.
