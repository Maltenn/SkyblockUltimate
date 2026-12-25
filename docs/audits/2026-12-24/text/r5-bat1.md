# Round 5, bat1: Bingo, reminders, upgrades, cakes, clock, bulk sell, books, museum, minions, Derpy, Forge, gifts

Commits 6453b4f24, 35b6b2820, 927b1e611, 3fe2d9aa6, 7dc4b0406. About 45 texts and tables read; reminders and the clock check read no game text.

| Fixed | What was wrong live | Proof | Change |
| --- | --- | --- | --- |
| `everyday.derpy_ready` | Waited for the perk "AH Closed", which Derpy no longer has: the feature could never speak, and its advice was untrue | Live recording 2026-12-17, Election menu: QUAD TAXES!!!, TURBO MINIONS!!!, DOUBLE MOBS HP!!!, MOAR SKILLZ!!!; SkyHanni MayorData.kt lists the same four | Speaks about 4x taxes on Quad Taxes; trigger renamed to `everyday.quad_taxes_soon`; words, docs and test follow |
| Bingo tips of community goals | Found only by the exact name | SkyHanni BingoApi.kt getData compares the start of the name | A tier behind the name is dropped when the exact name is unknown |
| `everyday.advent` | Comment and docs called the needs of gifts 2 and 3 unknown | Live recording 2026-12-17, "Gifts - December 17th" and "16th" | Text corrected. Behaviour was right: gift 1 stays claimable, 2 and 3 expire that day |

**Confirmed.** Advent Calendar: title, days, gifts, `Click to open!` on three recorded pages. Bulk sale: all 1,491 product
lines and `You earn` on 393 recorded buttons match, with the slot differing by page (we go by name). Book level lists.
Cake Counter, Cake Soul, community upgrades (texts, slot 11 mark), Bingo type, done, top, hint, row, goal chat, skill goal
and the start of all level-up headings: SkyHanni and Skyblocker code. Renamed books agree with `ProductNames`; the Anvil
tops with SkyHanni-REPO's top levels (none is higher). Molten Forge and Turbo Minions: MayorData.kt.

**Noted for others.** The Advent Calendar is claimable once per account (menu text) but remembered per profile.
`PerkFlags` still registers "AH Closed" (never active). The playtest step `events.advent` still asks what the second and third
gift need, and the `events.derpy_ready` step may name the taxes. `BazaarNames` keeps its own copy of `ProductNames`' renamed books.
