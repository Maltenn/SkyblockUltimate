# Guides for new players (`world.guides`)

`/sbu guides`, or the key "Open the guides" in Controls: a searchable list of short step-by-step guides. Issue #54. Nothing shows until
one is started. Part of the free mod ([client.md](client.md) section 2). Quests, experience, rewards and the ghost guide are not.

| Guide | Steps | From |
| --- | --- | --- |
| First days | 12 | [first-day.md](game/guides/first-day.md), [skyblock-level.md](game/guides/skyblock-level.md) |
| Skills and collections | 10 | [skills.md](game/guides/skills.md), [collections.md](game/guides/collections.md), [skyblock-level.md](game/guides/skyblock-level.md) |
| Unlock the Garden | 8 | [garden.md](game/guides/garden.md), [islands-and-travel-scrolls.md](game/guides/islands-and-travel-scrolls.md) |
| Your first Dungeon | 9 | [dungeons.md](game/guides/dungeons.md) |
| Hub Fairy Souls | 6 | [fairy-souls.md](game/guides/fairy-souls.md) |

## Following one

- **Card:** the guide, "4/12", the step, how far its place is, and up to three short lines (the details key shows them all). Click it with the
  chat open for the list.
- **Way:** on the right island a marker and a line along known ground lead to the step's place, as in [Areas](combat-fishing.md#areas). They leave
  once you were there, also after a warp. One guide line at a time: its rank is `STARTED`. On another island the card names the island.
- **Ticked off by itself** where the game shows it: SkyBlock level, skill level (tab list "Skills", Your Skills menu), Garden level, Fairy Souls, the
  island you are on, a menu that opened, an NPC that spoke. A step that is done already is passed at once. Everything else is yours to tick.
- **By hand:** `/sbu guides next`, `back`, `stop`, `/sbu guides <name>`, or the list, where a press on any step goes on from there. A step you
  picked stays, even when its goal is reached. These commands can sit on a [command key](customization.md).
- Progress is kept per profile and per guide. The mod never clicks, warps or types for you.

Settings: `world.guides.way` (on) and `world.guides.auto` (on). Values: `world.guides_name`, `world.guides_step`, `world.guides_step_number` and
`world.guides_steps`, absent without a guide. Triggers: `world.guides_step_began` (`guide`, `step`, `number`) and `world.guides_finished` (`guide`).

## Writing a guide

Data: `features/world/src/main/resources/data/world/guides.json`, made so that it can move to the data repository (that needs a dataset there and
a reader in `core/data`; not built). A guide that does not read is left out and the others stay. A goal of a later version is ticked off by hand.

| Field | What |
| --- | --- |
| `id` of guide and step | Kept in the save: never rename one. New steps can go anywhere |
| `title` | 24 characters at most, so that it fits a line of the list |
| `text` | One to three lines of 42 characters at most. What to do first, why second |
| `at` | `island`, and with a place `kind` (`npc`, `area`, `inside`, `place`) and `name` exactly as in `area_places.csv` |
| `done` | `type`: `island`, `npc`, `menu` (a type in `MenuTypes`), each with `name`; `level`, `garden_level`, `souls`, each with `amount`; `skill` with both; `near`. Without it: by hand |
| `source` | File and heading in `docs/game/guides` that says so |

Take facts from those notes only, and leave out what they call disputed. When a note changes, change the step. `GuideCatalogTest` checks lengths,
places, goals and that every source heading exists.

## Not checked live

Every place and text. The names NPCs speak under come from SkyHanni-REPO's map and may differ in chat; then the step waits for `next`.
