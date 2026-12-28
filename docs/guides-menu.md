# Guides for new players (`world.guides`)

`/sbu guides`, or the key "Open the guides" in Controls: a searchable list of short step-by-step guides. Issue #54. Nothing shows until
one is started. A new player hears of it once, not again on another profile: below SkyBlock Level 5, after a minute of walking on the own island or in the Hub,
one chat line with a button that opens the list. Not on Stranded or Alpha, and not once the list was opened or a guide begun. The last page of the
setup tour names the command too. Part of the free mod ([client.md](client.md) section 2). Quests, experience, rewards and the ghost guide are not.

| Guide | Steps | From |
| --- | --- | --- |
| First days | 17 | [first-day.md](game/guides/first-day.md), [skyblock-level.md](game/guides/skyblock-level.md) |
| Skills and collections | 10 | [skills.md](game/guides/skills.md), [collections.md](game/guides/collections.md), [skyblock-level.md](game/guides/skyblock-level.md) |
| Unlock the Garden | 9 | [garden.md](game/guides/garden.md), [islands-and-travel-scrolls.md](game/guides/islands-and-travel-scrolls.md) |
| Your first Dungeon | 9 | [dungeons.md](game/guides/dungeons.md) |
| Hub Fairy Souls | 6 | [fairy-souls.md](game/guides/fairy-souls.md) |
| Your first Slayer quest | 10 | [slayers.md](game/guides/slayers.md), [first-day.md](game/guides/first-day.md) |
| Start the Crimson Isle | 13 | [crimson-isle.md](game/guides/crimson-isle.md) |
| Your first Kuudra run | 11 | [kuudra.md](game/guides/kuudra.md) |
| The Rift's Timecharms | 13 | [rift.md](game/guides/rift.md) |
| Your first Diana event | 10 | [diana.md](game/guides/diana.md) |

All ten were checked against those notes on 2026-12-25 (patch 0.28). The last five are issue #1490. They say so where the notes are not sure: the
price of a Common Griffin, and the armor a first Basic Kuudra needs. First days, Skills and collections and the Slayer guide were checked again on 2026-12-28: Smelter
Sienna, the Bartender, the Lumber Jack and Ike with his mob types are steps now ([first-day.md](game/guides/first-day.md), part 3). The Celestial charm is only named, not guided.

## Following one

- **Card:** the guide, "4/12", the step, how far its place is, and up to three short lines (the details key shows them all). Click it with the
  chat open for the list.
- **Way:** on the right island a marker and a line along known ground lead to the step's place, as in [Areas](combat-fishing.md#areas). They leave
  once you were there, also after a warp. One guide line at a time: its rank is `STARTED`. On another island the card names the island.
- **Ticked off by itself** where the game shows it: SkyBlock level, skill level (tab list "Skills", Your Skills menu), Garden level, Fairy Souls, the
  island you are on, a menu that opened, an NPC that spoke, Slayer quest started, boss there and quest done, Kuudra down, a Griffin burrow, a creature
  and the end of a chain, the Mythological Ritual perk, reputation, and the Rift zone that a Timecharm opened. A step that is done already is passed at once. Everything else is yours to tick.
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
| `at` | `island`, and with a place `kind` (`npc`, `area`, `inside`, `place`) and `name` exactly as in `area_places.csv`. A place that file lacks: `name` and `spot` `[x, y, z]` from our notes, without `kind` |
| `done` | `type`: `island`, `npc`, `menu` (a type in `MenuTypes`), each with `name`; `level`, `garden_level`, `souls`, each with `amount`; `skill` with both; `near`; `area` (sidebar name; only a zone nobody can enter before the step is done); `perk` (`mythological_ritual`); `reputation` with `amount`; `event` with a `name` from `GuideCatalog.EVENTS`. Without it: by hand |
| `source` | File and heading in `docs/game/guides` that says so |

Take facts from those notes only, and leave out what they call disputed. When a note changes, change the step. `GuideCatalogTest` checks lengths,
places, goals and that every source heading exists.

## Not checked live

The line for new players and its button.

Every place and text. The names NPCs speak under come from SkyHanni-REPO's map and may differ in chat; then the step waits for `next`.
The Bartender stands at -40.5 69 -72.5 until his quests are done, then in the Tavern: the Slayer guide leads to the first place.
The Living and Globulate charms are ticked off by hand: the sidebar may say "Colosseum" outside its gate, and the Château also needs the Rift Boat.
New steps stand behind the older ones of a guide where they can: progress is the id of the step to do, so a step that moved back would be skipped by
a player who was there (Farmer Rigby stays right after the Lazy Miner for that reason, though first-day.md walks to him later).
Smelter Sienna and the Lumber Jack speak before their work is done and no line we know says when it is, so the player ticks those two steps.
That Ike speaks as `[NPC] Ike:`, and his two lines before he takes the player on (they tick nothing), are from the wiki alone. What five mob types pay comes from one wiki page, so that step
ends with Combat VIII, whatever it came from.
Whether a second dig after a creature counts as a burrow in chat is not known either, so that step waits for the end of the chain.
