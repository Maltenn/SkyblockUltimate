# Game text audit: world, first half (2026-12-24)

Rule 14 check of the text read by Diana, the Rift, Hoppity, the barn clues, areas, races and guide lines. Proof is our
own recordings first, then a reference mod that reads the same text live.

| | Count |
| --- | --- |
| Patterns listed and checked | 46 |
| Confirmed | 45 |
| Of these, label corrected | 1 |
| Still without a proof | 1 |
| Files checked for hidden game text | 125 |
| Hidden reads wrong and fixed | 1 |

Patterns: Sphinx (34), Rift Punchcard (3), Spider's Den relics (3), barn clues (2), Crown of Avarice (2), Diana lobby (1),
Rift Guide (1).

## Fixes

| Where | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `DianaDrops`, `DianaLoot` | The Mythological Dye was kept as `MYTHOLOGICAL_DYE`. The item is `DYE_MYTHOLOGICAL`, so it never had a price, and a dye that was only picked up was not counted | SkyHanni-REPO `constants/DianaDrops.json`, Skysoft `item_list/items.json` | Real id; an older save gets the new price and name |
| `tab.diana_lobby.player` | Label only: said OBSERVED | Matches every player row in our tab list recordings | VERIFIED |
| `HoppityEggs.TEXTURES` | Label only: said UNVERIFIED | Skyblocker `EggFinder.java` finds the eggs by these three skins | OBSERVED |

## Still unproven

- `menu.rift.guide_go`: the words before a place name in a Rift Guide task. No reference mod reads these lines.
- `lore.rift.kloon_color`: SkyHanni `KloonHacking.kt` finds the colour in the picker's lore, but shows no full sentence.
- `menu.diana.autopet_burrow` and `menu.diana.autopet_kill`: the condition names come from SBO's rule data. Our
  recordings show other Autopet rules, not these two.
- Rift Motes orbs: rate and height of the particles come from SkyHanni `RiftMotesOrb.kt`; the drawn position is not seen live.
- `chat.world.treasure_hunter_hint` and `chat.world.hungry_hiker_want`: the plain lines are OBSERVED (Skyblocker). The
  form with the phone sign is our guess and only adds a variant.

## Logic faults

None found.
