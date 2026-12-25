# Round 5, new features: Century Party, lobby presents, Diana, eggs, rabbits, pigs, Safari, areas and minion labels

Checked: the commits for #1405, #1371, #1379, #1380, #1400 and #1398, and the settings clean-up after them. Marc's six
recordings were replayed through every module (1,807 menu pages, no error).

## Counts

| | |
| --- | --- |
| Patterns new or changed | 27 |
| Confirmed in the named source | 27 (`menu.diana.flat_more` also in a recording) |
| Faults fixed, labels changed | 0 |
| Hidden reads | 5 checked (cake slice ids, team colours, `SHINY PIG`, Safari biome ids, Fast Travel warps), all right |
| Unproven rows | see `par3` in the joined list |

## What proves them

| Feature | Proof |
| --- | --- |
| `everyday.century_guests` | SkyHanni CenturyPartyInvitation.kt and Year400Features.kt; the 13 colours of a new invitation in Skysoft items.json, now a test. The five slice ids and team colours are SkyHanni's; the lore of Lemon Cheesecake says YELLOW. |
| `items.npc_shop` | Replay of Anita's shop, 2026-12-14: 13 trades. There every item says `Click to trade!`. `You can't afford this upgrade!` is only in SkyHanni LoreCostUtils.kt. |
| `world.lobby_hunt` | SkyHanni PresentWaypoints.kt and HypixelLocationApi.kt (lobby name without its number). All 95 places equal SkyHanni-REPO EventWaypoints.json. No lobby is recorded. |
| `world.diana_gear`, sources | Replay of `Magic Find ➜ Flat Bonuses`: all eleven sources read, both called Magic Find kept apart, what is missing is right. `And 7 more...` is only on the page before. `✔ Diana's Favor (3/3)` in Tasks, Event. Tracking's page is not recorded. |
| `world.diana_rare`, party | SBO LootshareParty.kt (`[SBO] Lootshared X!`, `[SBO-LS]`, the shared place) and Skysoft DianaLootshareReadyMessage.kt. |
| `world.hoppity_eggs`, warps | The 15 `/warp` lines are on the recorded Fast Travel page. The collection's lines: SkyHanni HoppityCollectionStats.kt. |
| `everyday.hoppity_collection`, islands | The same file: residents, hotspot, requirement, and that a missing rabbit is a dye. |
| `world.shiny_pigs` | SkyHanni PigFeaturesApi.kt and MobFilter.kt (`SHINY PIG`), its orb skin equals SkyHanni-REPO's; the id `SHINY_ORB` is recorded. |
| `foraging.safari`, biomes | Skysoft SafariZoneState.kt and Skyblocker SkyBlockBiomes.java, the same ids. |
| `performance.frost` | Skyblocker HudMixin.java fades the same vanilla frost (ticks frozen) in the Icy Biome. |
| `world.areas`, signs | Every named area in the recorded sidebars is in the bundled list. Not in it, as expected: `None`, the player's own island, the Garden and lines that name a whole island. |
| `items.minion_storage`, labels | SkyHanni MinionFeatures.kt (pickup line, `Held Coins` in slot 28) and Skyblocker ChestValue.java. No minion menu is recorded with its contents. |

Logic faults noted for others: none.
