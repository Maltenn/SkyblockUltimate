# Game text audit, 2026-12-24

Rule 14 check of every piece of game text added or changed since the [audit of 2026-12-21](../../2026-12-21/README.md):
about 1,100 patterns, the text compared without a pattern, 57 data tables, island scopes, sounds and commands. 18 areas,
one report each beside this page. Proof was, in this order: Marc's recordings of 2026-12-14 and 2026-12-17 (private,
never committed), then a reference mod that reads the same text live. Nothing here was checked in the live game.

## Would have been dead or wrong live, most players first

| What | Why | Report |
| --- | --- | --- |
| Mana cost of a held item read as 0 | The live line ends with a private-use icon | [api1](api1.md) |
| Favourite pets not recognised in the Pets menu, Exp Share and item level | The live name starts with a star | [api1](api1.md), [items2](items2.md) |
| Slayer bosses never counted as bosses (card, health, Voidgloom, Blaze and Revenant guides) | Live tags have no skull | [engine](engine.md) |
| Slayer RNG meter, slayer level and tiers not read from the menus | The numbers are on the next line | [combat2](combat2.md) |
| No price for renamed enchantment books, books by name and seven shards | The game kept the old ids | [data](data.md) |
| Warps to Lotus Atoll, Torrhus and others unknown | Missing in our lists, present in the live menu | [scopes](scopes.md), [world2](world2.md) |
| Protector, Broodmother and dragon never read from the tab list | They are lines under `Area:`, not widgets | [combat1](combat1.md) |
| Stats and Guide menus taken for Bazaar products | The title pattern was too wide | [engine](engine.md) |
| Empty Croesus runs never cleared, unopened Kuudra runs not counted | Capital letter; no status line at all | [dungeons2](dungeons2.md) |
| Carnival prompts without keys | Each choice is on its own line | [everyday2](everyday2.md) |
| Mining weight had no XP with Mining maxed | A maxed skill shows only the total | [minefish](minefish.md) |

What could not be proven, most players first, with a walk to settle it: [unproven texts](../../../unproven-text.md).

## Lessons

- SkyHanni removed `ScoreboardPattern.kt` after 9.8.0. Check sidebar text against the tag `9.8.0`, not the newest version.
- Lore keeps the icons Hypixel puts behind numbers. A whole-line pattern for lore needs them optional.
- A menu often splits a label and its value over two lines. Test with a recorded page, not a made-up one.
- An example nobody can find in a recording or a reference mod is a guess, whatever its label says.
