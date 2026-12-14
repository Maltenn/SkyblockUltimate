# Skins in quest menus

Meeting decision 2.5: quest menus show the NPC, boss or mob the quest is about. Issue #78. This
page says where each kind of picture comes from, what the quest data stores, and what is still to
build. Researched 2026-12-14.

## What the sheet and the data say

| `skin_type` | `skin` column (what Lucas writes) | Stored as | Drawn from |
| --- | --- | --- | --- |
| `npc` | The NPC's name as the game shows it, e.g. `Tia the Fairy` | `{ "type": "npc", "ref": "tia_the_fairy", "name": "Tia the Fairy" }`, later `texture` | The NPC's player skin, captured in game (below) |
| `boss` | The boss's name, e.g. `Revenant Horror` | `{ "type": "boss", "ref": "revenant_horror", "name": ... }` | Captured look of the boss entity, or a fallback |
| `mob` | A vanilla mob, e.g. `zombie` | `{ "type": "mob", "entity": "minecraft:zombie" }` | Minecraft's own mob model, drawn by the game |
| `item` | A SkyBlock item id, e.g. `ENCHANTED_BREAD` | `{ "type": "item", "item": "ENCHANTED_BREAD" }` | The item icon, already built (`core.item.ItemCatalog`) |
| `player` | (empty) | `{ "type": "player" }` | The player's own skin |
| `none` | (empty) | `{ "type": "none" }` | Just the quest icon |

A 40 to 64 character hex texture hash also works in the `skin` column, for when someone already
knows it.

## Where the pictures come from

**Items.** Hypixel's public, keyless item list (`/v2/resources/skyblock/items`) gives every item's
material and, for head items, the player-head `skin` texture. The mod already loads and caches it
for item icons (`core/item`, `ItemCatalog`, refreshed daily), so `item` skins work as soon as the
quest menu exists.

**NPCs.** Hypixel's NPCs are player-shaped entities with their own skin. The client receives each
NPC's skin as a texture reference (a profile `textures` property: base64 JSON with a
`textures.minecraft.net` URL, signed by Mojang) and fetches the image from Mojang like any other
skin. Newer Minecraft versions also have a mannequin entity servers can use for NPCs, which carries
a skin the same way. So the mod can **capture** an NPC's texture the first time it sees that NPC
with a matching name tag, and draw it later with the game's own player model, even when the NPC is
far away. What we store is only the texture hash, never the image.

**Bosses.** Slayer bosses, dungeon bosses and most event bosses are vanilla mobs (zombie, spider,
wolf, enderman, blaze, wither skeleton...) or player-shaped NPCs, with Hypixel's equipment, and may use
models from Hypixel's server resource pack (which Hypixel uses for its font glyphs since late 2026). The plan: capture the entity
type, its equipment items and any skin when the boss is seen, and draw that. Fallback when nothing
was captured yet: the vanilla mob model for its type, or the boss's drop or summoning item as an
item icon. Resource-pack models can only be drawn while Hypixel's pack is loaded, which is the case
whenever the player is on the server; outside it they fall back.

**Mobs.** Vanilla mob models need no data: the game draws them from its own assets (as the
inventory screen draws the player). Only the entity id is stored.

**The player.** The player's own skin, from the game.

## Licence and Hypixel rules

- **No images in our repositories.** We store texture hashes and entity ids, never PNG files of
  Hypixel's NPC skins or models. The image is fetched by the game from Mojang's texture server,
  exactly as when the NPC is in view. Hypixel publishes head textures in its public item list
  themselves. Hypixel's skins are their artwork; drawing them in a menu inside their own game
  client-side is the same use as seeing them in the world, and other SkyBlock mods do the same
  with head textures. We do not ship them on a website or in the client launcher's store pages.
- **Hypixel rules**: drawing something the server already sent is display only, allowed by the
  QoL rules ([hypixel-rules.md](../research/hypixel-rules.md)). Capturing a texture never sends
  anything to the server.
- **Mojang**: fetching skins from `textures.minecraft.net` is what every client does. Our servers
  never proxy or host skin images (the client would have the same rule).
- Our own art (the ghost guide mascot, quest icons) is separate and covered by decision 4.4
  (all-rights-reserved cosmetic art).

## What is still to build (follow-up issues)

1. **Capture NPC and boss looks** (platform, Marc's area): during `/sbu record`, and optionally in
   normal play, note each named NPC or boss entity seen: name tag, entity type, skin texture hash,
   equipment item ids. Output goes into a `skins` data set in SkyblockUltimate-Data, keyed by the
   same `ref` the quests use (`tia_the_fairy`). The converter could then warn when a quest names an
   NPC with no captured skin yet.
2. **Quest menu rendering** (with the progression UI, Lucas's design): draw the player model with a
   captured texture, a vanilla mob model, or an item icon, in a slot or a side panel.
3. Look up the exact names of NPCs in game while capturing; names in the quest sheet should match
   the name tag (the converter makes `ref` from it).
