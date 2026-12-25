# Text audit, second round: older patterns without a real example (old2)

137 patterns from before the 2026-12-21 audit, all checked against the live recordings, SkyHanni (9.8.0 and the
current one), Skyblocker, SBO, Odin, Feesh, SkyOcean, Skysoft and the item lore in NotEnoughUpdates-REPO. The
`sidebar.*` keys of the list belong to `r2-board.md`.

| | |
| --- | --- |
| Fixed | 3 |
| Labelled anew | 20: 15 now VERIFIED, 4 now OBSERVED, 1 down to UNVERIFIED (3 fixed ones among them) |
| Still without a reference | 38, one of them only a name filter; the rest is on the playtest list |
| Not game text | 5 (`mining.color`, `menu.dungeon.leap_format`, `menu.dungeon.terminal_prefix`, `chat.world.coord_format`, `menu.protection_excluded`) |
| Confirmed as they were | the others |

No wording changed between SkyHanni 9.8.0 and the current one for any text we read here. `ScoreboardPattern.kt` and
`ScoreboardEventActiveTablist.kt` are gone in the current one; the line we took from them is in our own recording.

## Fixes

| Key | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `menu.slot_label.bazaar_book` | A Bazaar book page names books with a number (`Angler 6`); only Roman levels were taken, so no book there had a label. A test even demanded it | Live recording 2026-12-14 | Both forms; a group such as `Wisdom 1-5` still has none |
| `menu.power_stones.tier` | The menu writes `Master Stone Power`; the word Stone was missing, so every tier was unknown and a locked power was dropped | Live recording 2026-12-14 (Select Power Stone) | Both forms |
| `menu.power_stones.stat_line` | `-324 Health` ended the block, so the stats below it were lost | NotEnoughUpdates-REPO `items/VITAMIN_LIFE.json` | A minus is taken |

Made-up examples gave way to recorded ones in `items.bazaar_top_order`, `items.bazaar.fill_inventory` and `stack`,
`items.bazaar_lore_price`, `tab.minions.entry` (`[FULL]` exists), `tab.election.vote`, `tab.fishing.event_ends`,
`menu.slot_label.guide_mark`, `item.slot_label.listed` and `item.lore.fuel`.

## For others

- `title.rift.dance_start` and `title.rift.dance_cheer` rest on the same SkyHanni setting text, which is no proof. Only
  the first was in this list and went down to UNVERIFIED; the second still says OBSERVED.
- `menu.power_stones.*` is proven in Select Power Stone, the picker of a loadout. The Thaumaturgy menu itself is not recorded.
