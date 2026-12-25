# Round 15 d: PR 1495, features/world

Read: `AreaGuide`, `IslandWays` with `island_ways.csv` and its build script, `WarpSuggest`, `Guides`, `GuideCatalog`, `GuideProgress`, `GuideList`,
`GuideLine`, `guides.json`, `EnigmaSouls`, `SoulReach`, both `SoulBook`, `FairySouls` with its card, data and marks, `GuideMenuRead`, `Tia`,
`DianaSources`, `area_places.csv` (by script, plus the changed rows) and the licence files.

## Fixed

| Where | Wrong | Now |
| --- | --- | --- |
| `SoulReach` | The four wire souls counted as ready with one Larva Silk. A wire takes two ([rift.md](../../../game/guides/rift.md), "Tools that come up again") | Asks for 2 Larva Silk |

## Checked, nothing to fix

- Every place, menu type and area name a guide step uses exists; every step's source heading exists. An event step ends only on game text the
  module reads elsewhere too. A slayer boss that dies before the sidebar names it ticks off both steps.
- Way to the islands: all 16 steps against islands-and-travel-scrolls.md (gate and place). A refused warp leads on this island only.
- A warp keeps the last profile's tracker until another profile is named, so a warp that works is not saved for nobody.
- Fairy Souls: the level task and Miscellaneous (10/17) against the recording of 2026-12-14; old saves without the two new numbers load; Tia's 17 slots.
- Diana sources: old saves lack the attribute, and it stays unlisted until the page is read again.
- Guide lines: every feature here that draws a way joins `GuideLines`. Marks lie under the live island name.
- Licences: Baker and the second Bartender are our own rows now, no row of NotEnoughUpdates-REPO is left in `area_places.csv`.

## Open

- The four wire souls also need the Silkwire Stick to ride the wire (rift.md). The label names only the silk. Adding the stick (`SILKWIRE_STICK` in our recipes) needs a two-item rule: a choice, not made here.
- The pad to The End is at another height in both wikis (open question 2 of the travel guide).
