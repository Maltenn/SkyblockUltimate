# Tenth pass: PR 1150 (2026-12-23)

Menu panels, island chests, Enchanted Clock, Kuudra salvage, farming income, Tree Gifts and the capture changes.
Nothing was seen in the game, and the client game tests were not run.

## Fixed

| Severity | Where | Was | Now |
| --- | --- | --- | --- |
| Medium | `GameCapture.menuClosed` | Every chest menu was read again while it closed. A button clicked just before is gone from its slot on the client until the server puts it back, so features could see a SkyBlock menu without that item | Only Chest, Large Chest, Ender Chest and Backpack pages are read again |
| Medium | `FarmIncome` (seeds, Cow mushrooms) | A sack summary counted in full for 30 seconds. With one every 17 seconds the rate swung to about 1.1 and 0.6 times the truth, two summaries just under 30 seconds apart could double it, and a slightly late one brought the estimate back | Rated over the 30 seconds before the last summary, only the part inside |
| Medium | `IncomeReadings` | The Cow was forgotten when the profile id arrived after the tab list, and unknown after a warp until the pet lines changed. No mushrooms in Profit/h until then | The last reading is kept, and the remembered pet of the profile is used first |
| Low | `/sbu find` | One line for each of up to 256 chests, which pushes the rest of the chat away | The nearest 16, then "+n more chests" |

Tests: `StorageCloseTest`, `FarmIncomeTest`, `IncomeReadingsTest`, `IslandChestsTest`. The last three were seen failing without
the fix. `StorageCloseTest` covers which titles are read, not the closing itself.

## Checked, nothing to fix

- **Panels:** row click areas come from the narrowed layout, left-out parts have none, wide values keep their end, and a panel never lies on slots, buttons or the search box.
- **Island chests:** nothing is read, checked or marked before the sidebar title of this connection says it is not a guest visit. Double chest
  sides match the game's block states. Damaged records, the 512 KB and 256 chest limits, a warp and a profile switch are safe.
- **Clock:** times are saved as absolute time and shown in the PC's time zone. Per profile, survives warps and restarts, no repeated line.
- **Salvage:** never enters the best mark, the claimed profit or the session. Upgraded gear gets no advice. Nothing is clicked.
- **Income:** Bountiful, the crop, seeds and rare crops do not share a source. Pickups, sack transfers, pest and Fever loot are netted.
- **Tree Gifts:** the fold needs every line in order in the chat, unsigned and without a click. A gift counts once, also after a warp in the middle.

## Needs a live check or a decision

- **Guest title.** If Hypixel first shows `SKYBLOCK` and then `SKYBLOCK GUEST`, a remembered chest at the same coordinates could be forgotten in between.
- **Farming.** Whether the Wheat counter already holds seeds (then they count twice), and how Bountiful pays. The playtest step `farm_income_sources` answers both.
- **Tree Gifts.** Whether fixed amounts in the hover are always given.
- **A rare tree bonus is only in the chat summary** while the summary is on: no line near the crosshair and no sound. Fits the quiet defaults.
