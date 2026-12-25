# Round 7: rounds 14 and 15 of the rival gaps, items, everyday and api

Scope: `git diff 27534c272 bec76272e -- features/items features/everyday api/src/main`. All of it read; 1,807 recorded menu
pages replayed with every feature on, without an error.

| | |
| --- | --- |
| New, moved or newly used texts checked (one row each below) | 17 |
| Confirmed | 15 |
| Fixed | 2 |
| Parts of them still unproven | 3 (rows below) |

## Fixed

| Where | Wrong live | Proof | Change |
| --- | --- | --- | --- |
| `Todos` (`tab:` tasks) | Only the lines under a section's header were read. `Event: Harvest Feast`, `Area: Hub` and the like are nothing but a header, so such a task never ticked, also an imported SkyHanni one | tab lists of 2026-12-14; SkyHanni `CustomTodosGui.kt` reads every tab line | the header is read too, test |
| `TodoWords` (`tab:`, `sidebar:`) | A text copied with an icon (the glyph before the area) could not match: our sidebar and tab lines carry no icons | sidebars of 2026-12-14, `CleanText` | an icon in the text counts as a gap, test |

## Confirmed

| Text | Proof |
| --- | --- |
| Names in Bazaar orders (`OrderPatterns.PARTNERS`, `OWNER`, `OrderNames`) | Every recorded order replayed, as owner and as somebody else: all partner lines and ` + 4 others` go, the owner line goes only for the owner's own list, amount, price, `You have N items to claim!` and the click lines stay. Test added with a scrubbed order. `Vendors:` is recorded, the other three headings come from SkyHanni `BazaarOrderTooltip.kt` |
| `EXP_LEVELS` in its new place | Same pattern; SkyHanni `XPInInventories.kt`. `Apply Cost` on the recorded books gives no line, as meant |
| `ShownEnchants` | 2,391 recorded item texts read as if shown in chat: 122 with enchantments, every name known, no ability or attribute line taken for one. The hover is text (SkyHanni `EnchantParser.kt`) |
| Auction marks | Recorded `Status: Expired!` in Manage Auctions gets its red mark; `Status: Sold!` from SkyHanni `AuctionsHighlighter.kt` |
| Museum mark | `Items Donated: 100%`, SkyHanni `MuseumCategoryHighlighter.kt` |
| `ShopGoal`, `FactoryGoal`, `FactoryRank` | Balance and `All-time Chocolate` recorded in one icon; shop title and purchase line from SkyHanni `CFShopPrice.kt`, milestones from `HoppityApi.kt` |
| Beacon effect | `Profile Stat Upgrades`, `Active stat boost!`: SkyHanni `ActiveBeaconEffect.kt` |
| Tab widget settings | Titles, `Currently:` and `Click to disable!`: SkyHanni `TabWidgetSettings.kt` |
| `TodoImport` | Target names are those of SkyHanni `CustomTodo.kt`; `ACTIONBAR`, `TAB`, `SCOREBOARD` are only our tolerance |
| `Farming Toolkit` | SkyHanni `GardenApi.kt`; the Desk's button is recorded |
| `/warp moonglade` | Recorded in Fast Travel |
| Refused warp | SkyHanni `BurrowWarpHelper.kt`, whole line |
| `SHINING_COIN` in `hypixel:haunted` | Skyblocker `MultiPlayerGameModeMixin.java`, `SkyBlockBiomes.java` |
| Stash lines, folded by default now | SkyHanni `StashCompact.kt`; none recorded |
| Net worth bags | `Potion Bag` recorded; `Bait Bag` stays UNVERIFIED in its label |

`EnchantedClock`, the tracker pause and the slot label corner brought no new game text.

## Unproven

Rows for `unproven.tsv`: `menu.auction.status` in Your Bids, `Click to enable!` in a tab widget's settings, and a level price in the
Enchanting Table or Anvil. The recordings hold none of these. No row to drop or replace.

## For others

- A `tab:` task reads sections, so a player's name in the tab list never ticks one, while SkyHanni's would.
- An imported SkyHanni task that compares the start or the whole of a line looks anywhere in it here (documented).
