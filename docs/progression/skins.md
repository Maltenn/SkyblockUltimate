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

## The NPC skin table (built 2026-12-19, issue #95)

The mod knows which skin most NPCs wear, by name: `core/src/main/resources/skyblockultimate/npc-skins.json`,
579 rows of NPC name to skin id, read through `core.dialogue.NpcSkins`. It is facts only: the id is the last
part of a `https://textures.minecraft.net/texture/<id>` address (usually the SHA-256 of the picture: 420
of the 426 checked), `:slim` marks slim arms, `@rift` the Rift's version of somebody who also lives
elsewhere. The NPC dialogue portrait uses it; quest menus can too.

**Which skin is shown, in order:** the NPC's own entity, with its armour and items, while it is loaded;
the skin this player's game last saw that NPC wear; the table; a default skin chosen by the name.
The picture is loaded by the game's own skin manager from Minecraft's skin host, off the render thread, into
the game's own cache, as for any player or player head. The mod never asks the wiki for anything.

**Sources and credit.**
- The list of NPCs, where they live and which of them share a look: the
  [Hypixel SkyBlock Wiki's list of NPCs](https://hypixelskyblock.minecraft.wiki/w/NPCs) (CC BY-NC-SA, link
  from Marc). We take names only. The wiki shows 3D renders, not skin files. It does note skin ids on
  its `File:` pages, but its robots.txt closes those pages and `api.php` to automated clients, so we do not
  collect them. Its pictures were used to check the table by eye (every matched NPC, side by side).
- The skin ids: the [NotEnoughUpdates item data repository](https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO)
  (MIT, notice in `npc-skins.LICENSE.txt` next to the table), commit `a8b83fa2`.
- The skins are Hypixel's. No picture of any of these is in our repositories or our jar.

**Coverage: 534 of the wiki's 665 names**, plus 45 the wiki's list does not have (Dante, Joyful Viking, ...).
Of the 534, 471 are matched by name, 18 share the look of a matched NPC (the wiki draws them with the
same picture), and 45 are vanilla villagers or witches, which wear no player skin: they get Hypixel's own
villager and witch skins. **Not covered: 131.**
- 16 have a new look since the data repository recorded theirs (Salesman, Karl, the four gem miners, Einary, ...;
  `OUTDATED` in the script).
- About 30 are animals, other mobs or objects (piglins, golems, cats, Shania, Button, Plate): no player skin.
- The rest have no entry in the data repository (Auction Agent, Banker, Bazaar Agent, the Rabbit family,
  the Keepers, King Yolkar, ...).

**The gaps fill themselves.** When an NPC standing near the player talks, its entity's skin id is kept by
name in `config/skyblockultimate/npc-skins.json` (`core.dialogue.NpcSkinMemory`; local only, ids only, never
from a real player's model). It wins over the table, so a changed look is right after one visit.

**Refreshing the table:** `python tools/npc-skins/build.py` (its header says what to put in `sources/`).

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
models from Hypixel's server resource pack (which Hypixel uses for its font glyphs since late 2026). A recording
notes the entity type, its equipment items and any skin when the boss is seen (next section), to draw that. Fallback when nothing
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

## Capturing looks with a recording (built 2026-12-24, issue #95)

While `/sbu record` runs, the mod notes once a second what every named NPC, boss and mob within 48
blocks looks like (`LookCapture` in `platform`, rules in `domain/world/LookNotes`). Each look is written
once per recording, as an `entity_look` line:

| Field | What |
| --- | --- |
| `name` | From the name tag, without level, health, icons and slayer tier (`☠ Revenant Horror IV 1.5M❤` is `Revenant Horror`) |
| `type`, `boss` | Entity type; whether the tag has a skull or `﴾ ﴿` |
| `skin`, `slim` | Texture id of a player-shaped body |
| `head` | Texture id of the player head it wears |
| `worn` | Per slot the SkyBlock id, or else the vanilla id, and the dye colour |

A boss that changes its items in a fight gives a line per look, at most 8 per name. Invisible bodies are
skipped: the vanilla client does not draw them.

**Real players stay out.** Not noted: a body with an account's id (or a nicked player's), a mannequin that
names an account, a skin or head that somebody in the player list or in sight wears, and a name with one
of their names or an owner in it (`Player's Ender Dragon`).

**From recordings to the data set:**

```
node tools/quests/skins.mjs --quests quests.json --out skins.json <recording.jsonl or folder> ...
```

- Without `--quests` it keeps everybody it found. With it, only who the quests name, and it lists who is missing.
- An NPC who also lives in the Rift keeps the look from elsewhere. Start the recording before entering the
  Rift, so the tool knows where it was.
- An existing `--out` file is updated, so several people's recordings add up.
- One unknown word on a player model may be somebody's account name. Those are left out and listed;
  add `--allow "Name"` after a look in the game. Names the quests or the NPC table know pass.
- The result is keyed by the quests' `ref`, for `datasets/skins/v1/skins.json` in SkyblockUltimate-Data:

```json
{ "schema": 1, "skins": { "revenant_horror": { "name": "Revenant Horror", "entity": "minecraft:zombie", "boss": true,
  "head": "<texture id>", "equipment": { "chest": { "item": "minecraft:diamond_chestplate" } } } } }
```

**The converter warns** (`no skin yet for boss "Arachne" (arachne), used by ...`) about an NPC or boss that is
in neither the data set nor, for NPCs, the skin table above. It reads `data/datasets/skins/v1/skins.json`
once that exists, or the file given with `--skins`. Often the name in the sheet differs from the name tag.

## What is still to do (follow-up)

1. **Record the bosses the quests need.** Nothing has been captured on Hypixel yet; the items in the
   example above are made up. Stand near the NPC or boss for a few seconds while recording.
2. **Add the `skins` data set to SkyblockUltimate-Data** (JSON Schema and CI there), together with `quests`.
3. **Quest menu rendering** (with the progression UI, Lucas's design): draw the player model with a
   captured texture, a vanilla mob model with its items, or an item icon, in a slot or a side panel.
