# Outline or name: what a mark in the world looks like

Marc, 2026-12-30: "Keep labels only for really important things and other things can just be outlined when in your
vision. This should also all be customizeable in the mod settings." This page is the review behind it, the rule for
new marks and how the choice works.

## The rule

- A thing in the world gets an **outline while it is in sight**. That is the default.
- It gets a **name** only when one is worth stopping for (Vanquisher, a rare sea creature), when the player asked for
  exactly that place (compass, Metal Detector), or when the name tells two alike apart (Livid, corpses, burrows).
- A **place to walk to** shows through walls without a name.
- Something that says a fact instead of a name stays text: time left, an answer, health, a price.

## For players

One choice per kind of mark, in the settings of its feature: Outline, Outline through walls, Outline and
name, Both through walls. **`/sbu marks`** (also **Marks** in the settings) goes through them area by area
with a picture of each choice, and opens at the island you are on. A click there changes it at once.

"Through walls" holds at any distance. Not every kind offers it. Hypixel does not allow a mod to show mobs, players or hidden secrets through
walls ([rules](research/hypixel-rules.md), section 5), so those marks leave the choice out and the screen says why.

Whoever had changed the older switches for names or walls keeps what they chose (`SettingMoves`). Who had not gets the
new default. The Waypoint look (`world.waypoint_style`) still decides color, thickness and distance per category.

## Every mark and its default

| Area | Mark | Setting | Starts as | Through walls possible | Why |
| --- | --- | --- | --- | --- | --- |
| Everywhere | Hoppity egg places | `world.hoppity_eggs.mark` | Outline, in sight | yes | the outline says enough |
| Everywhere | Egg the Egglocator points to | `world.hoppity_eggs.guess_mark` | Outline and name, through walls | yes | the game points there |
| Everywhere | Fairy Souls | `world.fairy_souls.mark` | Outline, through walls | yes | a place to walk to |
| Everywhere | Runic and corrupted mobs | `combat.special_mobs.mark` | Outline, in sight | no | the outline says enough |
| Everywhere | Hidden Jerry | `everyday.jerry_marker.mark` | Outline, in sight | no | the outline says enough |
| Everywhere | Rare sea creatures | `fishing.rare_highlight.mark` | Outline, in sight | no | its own name tag says who it is; Immune, shield and the last minute are said with either style |
| Hub | Diana's burrows | `world.diana_burrows.mark` | Outline and name, in sight | yes | start, mob and treasure play differently |
| Hub | Rare Diana mobs | `world.diana_rare.mark` | Outline and name, in sight | no | rare, worth stopping for |
| The Barn | Trevor's animal | `combat.trevor.mark` | Outline and name, in sight | no | one animal, on a clock |
| Garden | Pests | `garden.pest_finder.pest_mark` | Outline, in sight | no | the outline says enough |
| Garden | Farm start and last stop | `garden.farm_start.mark` | Outline, through walls | yes | a place to walk to |
| Galatea and Torrhus | Floor Drops | `foraging.floor_drops.mark` | Outline, in sight | no | the outline says enough |
| Galatea and Torrhus | Critters | `foraging.critters.mark` | Outline, in sight | no | the outline says enough |
| Galatea and Torrhus | Places where critters live | `foraging.critters.spot_mark` | Outline, through walls | yes | a place to walk to |
| Galatea and Torrhus | Rare plants | `foraging.plants.mark` | Outline, in sight | no | the outline says enough |
| Galatea and Torrhus | Honeyhives not checked yet | `foraging.honeyhive.mark` | Outline, in sight | yes | the outline says enough |
| Galatea and Torrhus | Invisibugs | `foraging.invisibug.mark` | Outline, in sight | no | the outline says enough |
| Galatea and Torrhus | Queen Ant | `foraging.queen_ant.mark` | Outline and name, in sight | no | a boss with her own drops |
| Critter Safari | Critters, nests and walls | `foraging.safari.thing_mark` | Outline, in sight | no | the outline says enough |
| Critter Safari | Places Hideyho may be | `foraging.safari.spot_mark` | Outline, through walls | yes | a place to walk to |
| Critter Safari | Your Critter Capsules | `foraging.capsule.mark` | Outline, in sight | no | the outline says enough |
| Dwarven Mines | Glacite gem veins | `mining.tunnel_gems.mark` | Outline, in sight | yes | the outline says enough |
| Dwarven Mines | Mobs of your commission | `mining.commission_target.mark` | Outline, in sight | no | the outline says enough |
| Dwarven Mines | Goblin Raid | `mining.goblins.mark` | Outline and name, in sight | no | the raid is on a clock |
| Dwarven Mines | Treasure chests | `mining.treasure_chests.mark` | Outline and name, in sight | yes | the name is the time left |
| Dwarven Mines | Puzzler block | `mining.puzzler.mark` | Outline and name, through walls | yes | one right block of ten |
| Dwarven Mines | Dark Monolith places | `mining.monolith.mark` | Outline, through walls | yes | a place to walk to |
| Glacite Mineshafts | Corpses and the exit | `mining.mineshaft_marks.mark` | Outline and name, through walls | yes | the name says which key it takes |
| Crystal Hollows | Where the compass points | `mining.compass.mark` | Outline and name, through walls | yes | you asked for this place |
| Crystal Hollows | Metal Detector chest | `mining.metal.mark` | Outline and name, through walls | yes | you asked for this place |
| Crystal Hollows | Gem veins you mined before | `mining.hollows_veins.mark` | Outline, in sight | yes | the outline says enough |
| Spider's Den | Relics | `world.relics.mark` | Outline, through walls | yes | a place to walk to |
| The End | Voidgloom's skulls | `combat.void_glyph.skull_mark` | Outline, in sight | no | the outline says enough |
| Crimson Isle | Vanquishers | `combat.vanquisher.mark` | Outline and name, in sight | no | rare, worth stopping for |
| Crimson Isle | Ashfang's blazes and orbs | `combat.ashfang.mark` | Outline, in sight | no | the outline says enough |
| Crimson Isle | Atoms | `combat.atoms.mark` | Outline, in sight | no | the outline says enough |
| Crimson Isle | Trophy Fish spots | `fishing.trophy_spots.mark` | Outline, in sight | no | the outline says enough |
| Crimson Isle | Thunder Sparks | `fishing.thunder_sparks.mark` | Outline, in sight | no | the outline says enough |
| The Rift | Enigma Souls | `world.enigma_souls.mark` | Outline and name, through walls | yes | one goal you chose to look for |
| The Rift | Pieces of Montezuma | `world.montezuma.mark` | Outline, through walls | yes | a place to walk to |
| The Rift | Wooden buttons | `world.rift_buttons.mark` | Outline and name, through walls | yes | one goal at a time |
| The Rift | Wilted Berberis | `world.rift_berberis.mark` | Outline, in sight | no | the outline says enough |
| The Rift | Blobbercysts | `world.rift_blobbercysts.mark` | Outline, in sight | no | the outline says enough |
| The Rift | Motes orbs | `world.rift_orbs.mark` | Outline, in sight | no | the outline says enough |
| Dungeons | Secrets in this room | `dungeons.room_marks.mark` | Outline, in sight | no | the outline says enough |
| Dungeons | Where the Secret Tracker points | `dungeons.secret_tracker.mark` | Outline and name, through walls | yes | the game points there |
| Dungeons | Doors and keys | `dungeons.door_keys.mark` | Outline and name, through walls | yes | the team waits for it |
| Dungeons | Starred mobs | `dungeons.starred.mark` | Outline, in sight | no | the outline says enough |
| Dungeons | The real Livid | `dungeons.livid.mark` | Outline and name, in sight | no | five look alike |
| Lobby | Presents in the lobby | `world.lobby_hunt.mark` | Outline, through walls | yes | a place to walk to |

A mark that is met in several areas stands here once; `/sbu marks` lists it in each.

## Left as they are

These write a fact and not a name, so an outline alone would lose what they are for. Each has its own switch.

| What | Shows |
| --- | --- |
| Atoned Horror, Fire Freeze, Cocoons, Honeyhives already looted, tree regrowth, Totem, Blood room | the time left |
| Kuudra, Mob health, Guardians, Voidgloom's laser | health or a countdown |
| Puzzle and terminal solvers, Tic-Tac-Toe, Tia's relays, Effigies | the answer or the order |
| Area minibosses | when the next one comes; no name while one stands there |
| Fishing hotspots, Wormholes, Visitors, plots, Goldor tasks | which one it is or what it wants |
| Commission route, guide lines, warps, places from `/sbu area` | where the line goes |
| Coordinates from chat, your own waypoints | the name somebody gave them |
| Item prices on the ground | the price |

## For developers

- A new mark declares `MarkStyle.seen(id, default)` (a mob, a player, a dungeon secret from our list) or
  `MarkStyle.place(id, default)` (a public place, or one the game gave the player), and hands it to its shapes with
  `WorldShapes.Handle.style(setting)`. The feature always builds outline and name; core drops what the choice leaves out.
- It needs a row in `core/src/main/resources/skyblockultimate/marks.tsv` under each area where it is met.
  `SettingsWordsTest` stops the build without one, and when a new kind starts with a name that is not on its short list.
- Names of the four choices are shared (`mark.*` in `sbu_shared`). Code: `MarkStyles`, `MarkCatalog`, `MarksPage` in
  core, `MarksScreen` in platform. In game test: `tools/cloud/gametest.sh marks_screen,world_marks`.
