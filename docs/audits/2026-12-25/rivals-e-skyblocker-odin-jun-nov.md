# Skyblocker and Odin, June to November 2026

The fixes of both mods from 2026-06-01 to 2026-11-20 (commits whose title says fix, bug, wrong or double) against our own
code (#1501). "Had it" means that our code was read and covers the case; nothing here was checked on the live server.
Most of their dungeon faults come from reading clicks or predicting; ours read the menu or the world again each time.

## Fixed here

| Ours | Gap |
| --- | --- |
| Greenhouse layouts from the clipboard | A code was only found after `?layout=` or `&layout=`. Now also after `#layout=` and in a bare `layout=...`. The likely cause of Skyblocker's fault, a `+` that cut the code short, we had already |

## Odin

| Commit | What it was | Verdict |
| --- | --- | --- |
| 201f65e, 33e23ed | Puzzle timer, its shortest time | does not apply: no personal bests per puzzle |
| 9ce2c78 | Blaze order | had it |
| 657d4dc, 9e1c902 | Section time in the terminal message | had it: the section closes after its line |
| e511ac0 | Relic timer ran for any cauldron | had it: only the relic's own corner |
| 3bf7574 | M3 Fire Freeze after the minister change | had it: 3 seconds, a setting |
| 19118e1, 9c20dff, b005800, 035f1d6, 32222f8, a4f5cde, e414548 | Predicting and drawing their map, custom terminal drawing | does not apply: ours redraws the Magical Map |
| fbc120f | Puzzle mark after a reset | had it |
| 6a08fc5 | Phase 5 split line | does not apply: our split ends at Necron's death |
| 8eefbe8, a36cb5f, 1900687 | Blood camp timing | had it |
| b245fad | Health steps of the Watcher bar | left, see "Open" |
| 73d9134 | Dragon timer reset halfway | had it |
| 1cf5805, 5210a73 | Livid invulnerability, Melody one row shorter | had it: 340 ticks, any number of rows |
| 5a6af60, 1199163, 061351b, 237ea87 | Croesus and Vesuvius reading | had it |
| 4e9dd08 | Simon Says took any powered block | had it |
| ea4462a, 9c99dd9, f23f088 | Mask and Phoenix cooldowns | had it: read from the lore, kept apart |
| f2a7040, a29b182, e125ba5, 2f9bb0f | Same Color clicks predicted wrong | had it |
| 0d3defc, 991354e, 49ed276, 2513b96 | Starts With: items that always glint | had it |
| a617bfa | Select All: items with another name for a color | had it: colors come from the item id |
| 2e4ae96 | Room secrets of 0 not read | had it |
| abe388f | 300 score announced more than once | had it: once per run |
| 200c1a2, 4f5ed60 | Vitality in the action bar | had it |
| fa868b3, 8625503 | Water Board clicks while sneaking | had it: levers are read from the board |
| 75a80a3 | Quiz answers, Etherwarp height | had it |
| 535e561 | Room cores | had it |
| 1bb207c, d2d267c | Lever boxes, unbound keys | does not apply to the first; had the second |
| b0bb9a1 | Killed bat not detected | had it, by #254 (not read again) |
| c8d1bc7 | New id of the Wither Essence head | does not apply: no such id is used |
| 563970d, 4e95954 | Pages of the Pets menu, pet keys | had the pages; no pet keys |
| 4e5cede, 98546c2 | Secret spawn timer | new feature, listed below |
| cf89387, 43e4f6c, bbc4d25 | Party chat commands, Melody message | does not apply |

## Skyblocker

| Commit | What it was | Verdict |
| --- | --- | --- |
| b7f7d94cd | Greenhouse layout link | fixed here |
| 74fc9ae67 | Slayer bar text | had it |
| 4dec02d24, edfe470fc | Shortcut keys repeat | had it: only a fresh press counts |
| 249c9cd0b, b70da011b, 8ff3f1b1d, 1196608d2 | Item protection: selling, buying back, items of others | had it |
| 3175da8bb | Terminals without ping, minister perks | had it |
| 801c48729, 7b94d10e0 | Splits and score on an unknown floor | had it |
| b1165d4b9 | Sweep details vanish from chat without the card | had it: one line replaces them, whether or not the card shows |
| 0727fa391, 1485f805f, dadd7661a, 03458f96b, 451fd213a | Hunting Box and Attribute Menu titles | had it |
| 8c5a30ffb | Rarity of an item | had it |
| faaf37914 | Unique runes | had it |
| b7631335b, efeafcf18 | Beacon tuning in Torrhus Canyon, middle clicks | had it |
| 7927b8080, 1a9f17e89, 3e382e766 | Critter marks | had it; Duplico is left out on purpose |
| 5fa577068 | Invisibug mark | had it |
| dec458987 | Shredded Sinew name | had it |
| 2479440ac, 99cd8a480 | `/auctionsearch` | had it |
| 41ee21d71, 0cc1913bf, 6ffa43f85 | Enchanted book names | had it, partly since parts A and B |
| 2c7ccac36 | Visitor's Logbook title | had it |
| 66fe328f8, 78102fb8a, 4c12ab29f | Vitality and overflow mana | had it |
| 6d0d62fbf, 29f0e8504, 40eefe4e8 | Croesus title, costs, decimals | had it |
| 73934cd2f | Chat coordinates with decimals | had it |
| ac8a09290 | Community shop slots | had it |
| e413461f7, a781051e0, 3a35437b3, cf4086d03, fa1933aab, 17adffd73, 6cd985211, 0efbd0ac2, b7c7deab4, f8c9176b2 | New icons in game text | had it, since the audit of 2026-12-21 |
| f60eb85c0 | Prehistoric Egg | had it |
| ca21f31cc, d22fe078c | Renamed loadouts, equipment sets | had it |
| e34553117, db0a9b743, 4baa3ebec | Century Raffle marks | had it |
| 30bf69574 | End Stone Protector stages | had it |
| 04605b846 | Pets menu title | had it |
| cab6a41a2 | Negative coins per hour with Replenish and no counter | had it |
| 394094d0c | Items without a price | had it |
| 4c5b3a2af | Lotus Guardian rarity | had it |
| 89a809e66, cf2dc1d47 | Day a Crystal Hollows lobby closes | left, see "Open" |
| 22612dbc6 | Forest perk labels | had it: the level comes from the lore |
| cb6fdb6b7, 99e4d0586 | Experimentation RNG menu, thrown beacon | opened, our code not compared in full |
| 1b9a44080, ff32f2137, b30f45fbc, bccd4800f, 026e69e57, 087e12247, dc4941f8c, 2b2f3e46e, e8e208b59, 54b04a56b, a79ec6cf6, 4ee8e9e27, dac3b9464, 89b5bd6a5, 8a420344d, ef7352a08, ee71e250c, 763529b94, b6c86440b, 2fd8c5c82, 0ae6b1c09, 43bb08c04, 1b362064e, 6a04ddecc, a1f4fd1f1, f2e5e63d9, c70080fd6, 57c35ca38, 5104fb5b3, 53e5fc620, 7c265767d, a164d8fc7, b9780b5f4 | Their own screens, crashes, settings and server | does not apply |

## New features, not built

- A tick timer for when a room's secrets spawn (Odin 4e5cede).
  **Left out:** the timing is not proven, no recording has a dungeon run.

## Open

- Watcher bar: Odin counts 8 plus the floor in mobs, ours 9 plus the floor (wiki, quoting a Hypixel developer on 2026-10-06).
- Crystal Hollows: Skyblocker closes a lobby on another day than ours, which follows the wiki. A recording near the end decides both.

## By title only

Opened: 99 of 135 Skyblocker and 59 of 84 Odin commits. The other 61 were judged by title only (mostly builds, settings and their own screens).
