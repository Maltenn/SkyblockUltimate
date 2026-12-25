# Game text audit 2026-12-24: shared patterns in `api/`, second half (`api2`)

Scope: 98 patterns new or changed since 2026-12-21 (Garden, Hoppity, Tree Gifts, Stonks, Fruit Bowl, stew, stash,
Sun Gecko, Nucleus and Hollows, Enchanted Clock, Abiphone, NPC sales, Hub Selector, dungeon and bow lines).
Checked against our own recordings and the reference mods in `sources/`.

| What | Count |
| --- | --- |
| Patterns checked | 98 |
| Confirmed by a recording or a reference mod | 84 |
| Fixed | 3 |
| Still unverified | 11, and 5 more with one unproven detail |
| Relabelled (among the above) | 10 |
| Hidden reads (game text outside a pattern) found | 0 |

## Fixes

| Key | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `chat.hoppity.egg_shared_skyhanni` | An egg shared in public chat by a player with a profile emblem before the name, or a badge after it, was ignored. Co-op chat too | Author forms in SkyHanni `PlayerChatManager.kt`; shares go to all chat in `HoppityEggsShared.kt` | Sender part accepts emblem, badge and `Co-op >` |
| `chat.hoppity.egg_shared_skyblocker` | Same; also labelled as having no reference | Skyblocker `EggFinder.java` (`shareLocation`) writes the line | Same sender part, now OBSERVED |
| `chat.mining.coords_share` | A party message from a player with a badge after the name was ignored | Weaker: our party chat pattern `ChatPatterns.PARTY` carries this form, SkyHanni's party author allows any text; no recorded share | Badge after the name accepted |

## Relabelled

- To VERIFIED (seen in our recordings): `garden.level.menu`, `.name`, `.max`, `.overflow`, `.icon`, `.tab`,
  `item.lore.shortbow`, `chat.npc.sold`.
- To OBSERVED: `chat.hoppity.egg_shared_skyblocker`, `menu.enchanted_clock.activity` (six names; Greenhouse and the
  longer spellings have no reference).
- `docs/game-state.md` still shows the old labels for the bow, the NPC sale and the clock.

## Still unverified

- Whole pattern: `lore.stonks.everyone`, `lore.stonks.position`, `foraging.tree_gift.multiple`, `.variant`, `.desert`,
  `.helix`, `.rune`, `chat.rift.gecko_modifier` (names proven, the chat line around them not), `chat.abiphone.other`,
  `hub.selector.here`, `chat.fishing.chumcap_returned`.
- One detail: the Greenhouse boost of the clock, the ends of healer orb tags, the first lore line of the Garden icon
  in the SkyBlock Menu, an NPC sale for 1 coin, a negative coordinate in an Island NPC location.

## Logic faults for others

None found.
