# Where the data in the jar comes from

Written 2026-12-31. The mod is LGPL-3.0-or-later, so a table in it may come from MIT, BSD, Apache-2.0 or LGPL-3.0 projects, from
Hypixel's own API, from our recordings, or from a rule we work out ourselves.

**Never from the Minecraft Wiki's SkyBlock pages** (hypixelskyblock.minecraft.wiki): CC BY-NC-SA, not for commercial use. That
also counts when another project passes it on: `bestiary.json`, `obtain_sources.json`, `max_enchantments` and the prices of
George's pets in Skysoft come from that wiki, whatever Skysoft's own licence says. The Fandom wiki is CC BY-SA: single facts, or a table with
its attribution. A single plain fact (one number, one position) may be read anywhere, if its row or comment says where.
`DataSourcesTest` in `bench` fails when a shipped table names the Minecraft Wiki and is not listed there.

NEU is NotEnoughUpdates-REPO at `ac01500e`, SH is SkyHanni-REPO at `0ef140b4`; both are MIT, with the notice beside the file.

## What was checked and rebuilt on 2026-12-31

| File | What | Source now | Licence |
| --- | --- | --- | --- |
| `items/enchants.tsv` | How far two equal books combine (was a list from the wiki's pages) | Worked out from the ways NEU names for each game book; Scuba by hand | MIT |
| `items/reforge_jobs.tsv` | Which reforge fits which job | Our own picks, checked against NEU's and Hypixel's stats; the first version followed player guides on that wiki | ours, MIT |
| `items/minion_xp.tsv` | Skill XP of minion items | Hypixel's item list since 2027-01-01; 12 items without XP by hand | Hypixel's API |
| `items/fame_ranks.tsv` | Fame Ranks | SH `FameRank.json`, all 24 equal | MIT |
| `items/inferno_minion.tsv` | Inferno Minion and its fuels | Skysoft's item list; five drop rates are single facts | LGPL-3.0 |
| `combat/bestiary.csv` | Families and kill goals | NEU; two of six hand fixes no longer needed, four left | MIT |
| `items/damage_weapons.tsv` | Damage of weapons against a mob type | NEU's item texts, all rows compared; 1.25 of two daggers is a single fact | MIT |
| `items/damage_attributes.tsv` | Attributes that raise damage | Our recording; +3 a level of the Rulers is a single fact | ours |
| `mining/tunnel_landmarks.csv` | NPCs of the Glacite Tunnels | NEU; the Fossil Excavator from SH. Three moved to the middle of their block (Excavator by 1.5 blocks) | MIT |
| `mining/fossil_muncher.csv` | Riddles, names, order | Skyblocker, Skysoft's ids; the order is a single fact | LGPL-3.0 |
| `world/diana_rates.csv` | Weights and chances | NEU's mob entries, SBO for two chances, Fandom for the weights | MIT, Apache-2.0, CC BY-SA |
| `world/area_places.csv` | Named places | SH; Baker and the second Bartender are single facts | MIT |
| `garden/mutations.csv` | Greenhouse mutations | SkyShards-Greenhouse; two chances are single facts | MIT |
| `garden/greenhouse_layouts.txt` | A Greenhouse layout for each mutation | Worked out by our own solver from `mutations.csv` (`tools/garden/build_layouts.py`) | ours |
| core `npc-skins.json` | Skin of each NPC | NEU for 528 of 579 names (was the wiki's list of NPCs); 51 names by hand, 18 of them lookalikes seen on that wiki | MIT |
| `GardenXp`, `FloorLadder` (XP) | Garden and Catacombs levels | NEU `garden.json`, `leveling.json`, equal | MIT |
| `FloorLadder` (floors), `MilestoneTargets`, `SpookyBracket`, `Tia` | Floor levels, class milestones, candy points, backpack slots | Fandom; milestones are worked out from each floor's damage | facts |
| `DescentLayers` | Layers of the Deep Caverns | SH, by height | MIT |
| `CloakPlan` | Attributes for each cloak reward | Our rule from six steps read on the Minecraft Wiki, the only place that has them | facts |

Rebuilt in earlier rounds the same way: `minion_facts.tsv`, the dyes and `skill_levels.tsv` name a source per row.

## One list whose names were read there

`world/chapters.tsv` (tasks of Hypixel's island chapters, #1687): the task names are the game's own menu text, but the list was read on the wiki's
pages, because the page of a single chapter was never recorded. The hints, the order and the places are ours. Replace the names from a recording
of `/chapters` as soon as there is one; until then nothing else may be added from those pages.

## Single facts read on the Minecraft Wiki

Replace one when open data or a recording has it.

- Books: how far Scuba combines, Absorb's counters since 0.27.1.
- Minion XP of Copper, Ink Sac, Sunflower, Moonflower and Wild Rose; five Inferno Minion rates (Fandom has older ones).
- Bestiary goals of Hub Guardian, Outpost Protector, Water Hydra and Honeyhog.
- Places of Baker, the second Bartender, and the moved NPCs in `tools/recipes/build_sources.py`.
- Levels for M4 to M7, Tia's last two backpack slots, six steps of David's cloak, the order of the Fossil Muncher.
- The chances of Ashwreath and Lonelily.
- NPCs: 18 lookalikes, and which 16 have a new look.
- In comments beside the code: `JawbusShield`, `BonusEvents`, `WayBack`, `GearNotes`, `BossJobs`, `DungeonScore`, `WandPreview`,
  `SafariScenePatterns`, `WarpCatalog`, and the fixes named in `tools/recipes`.

The guides in `docs/game/` are notes with links to both wikis. They are not in the jar; do not turn a table there into data without
looking for an open source first.
